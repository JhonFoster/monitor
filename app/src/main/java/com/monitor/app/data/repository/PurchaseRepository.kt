package com.monitor.app.data.repository

import android.content.Context
import com.monitor.app.data.local.PaymentMethodTotal
import com.monitor.app.data.local.PurchaseDao
import com.monitor.app.data.local.PurchaseEntity
import com.monitor.app.data.model.PaymentMethod
import com.monitor.app.notification.KnownAppCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

enum class RecordPurchaseResult {
    INSERTED,
    ENRICHED_EXISTING,
    IGNORED_DUPLICATE
}

class PurchaseRepository(
    private val purchaseDao: PurchaseDao,
    context: Context? = null
) {
    private val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _monthlyBudgetCents = MutableStateFlow(
        prefs?.getLong(KEY_MONTHLY_BUDGET_CENTS, 0L) ?: 0L
    )
    val monthlyBudgetCents: StateFlow<Long> = _monthlyBudgetCents.asStateFlow()

    fun setMonthlyBudgetCents(budgetCents: Long) {
        val sanitized = budgetCents.coerceAtLeast(0L)
        prefs?.edit()?.putLong(KEY_MONTHLY_BUDGET_CENTS, sanitized)?.apply()
        _monthlyBudgetCents.value = sanitized
    }

    fun observeMonthPurchases(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<List<PurchaseEntity>> {
        val (start, end) = monthRangeMillis(yearMonth, zoneId)
        return purchaseDao.observePurchasesInRange(start, end)
    }

    fun observeMonthTotalCents(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<Long> {
        val (start, end) = monthRangeMillis(yearMonth, zoneId)
        return purchaseDao.observeTotalCentsInRange(start, end)
    }

    fun observeMonthTotalsByMethod(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<List<PaymentMethodTotal>> {
        val (start, end) = monthRangeMillis(yearMonth, zoneId)
        return purchaseDao.observeTotalsByMethodInRange(start, end)
    }

    /**
     * Inserts a notification-captured purchase with two layers of deduplication:
     * 1. Exact same notification hash from the same app within [SAME_APP_DEDUP_WINDOW_MILLIS].
     * 2. Same exact amount from a different app within [CROSS_APP_DEDUP_WINDOW_MILLIS]
     *    (e.g., Google Wallet + bank app notifying the same purchase seconds apart).
     *    If the existing record was created by a digital wallet and the incoming notification
     *    is from the bank app, the existing record is enriched in place instead of duplicated.
     */
    suspend fun recordNotificationPurchase(purchase: PurchaseEntity): RecordPurchaseResult {
        val sameAppSince = purchase.timestampMillis - SAME_APP_DEDUP_WINDOW_MILLIS
        if (purchaseDao.countRecentByDedupHash(purchase.dedupHash, sameAppSince) > 0) {
            return RecordPurchaseResult.IGNORED_DUPLICATE
        }

        val crossAppDuplicate = purchaseDao.findRecentCrossAppDuplicate(
            amountCents = purchase.amountCents,
            sourcePackage = purchase.sourcePackage,
            sinceMillis = purchase.timestampMillis - CROSS_APP_DEDUP_WINDOW_MILLIS,
            untilMillis = purchase.timestampMillis + CROSS_APP_DEDUP_WINDOW_MILLIS
        )

        if (crossAppDuplicate != null) {
            val existingIsWallet = crossAppDuplicate.sourcePackage in KnownAppCatalog.walletPackages
            val incomingIsWallet = purchase.sourcePackage in KnownAppCatalog.walletPackages

            if (existingIsWallet && !incomingIsWallet) {
                // Keep a single purchase record, enriching it with the bank's richer details
                val enriched = crossAppDuplicate.copy(
                    paymentMethod = purchase.paymentMethod,
                    sourceAppName = "${purchase.sourceAppName} (${crossAppDuplicate.sourceAppName})",
                    sourcePackage = purchase.sourcePackage,
                    merchant = preferredMerchant(
                        existing = crossAppDuplicate.merchant,
                        incoming = purchase.merchant
                    ),
                    rawNotificationText = "${purchase.rawNotificationText}\n\n[Carteira] ${crossAppDuplicate.rawNotificationText}"
                )
                purchaseDao.update(enriched)
                return RecordPurchaseResult.ENRICHED_EXISTING
            }

            return RecordPurchaseResult.IGNORED_DUPLICATE
        }

        purchaseDao.insert(purchase)
        return RecordPurchaseResult.INSERTED
    }

    private fun preferredMerchant(existing: String, incoming: String): String {
        val incomingIsGeneric = incoming.startsWith("Compra (", ignoreCase = true)
        val existingIsGeneric = existing.startsWith("Compra (", ignoreCase = true)
        return when {
            !incomingIsGeneric -> incoming
            !existingIsGeneric -> existing
            else -> incoming
        }
    }

    suspend fun addManualPurchase(
        amountCents: Long,
        merchant: String,
        paymentMethod: PaymentMethod,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val cleanMerchant = merchant.trim().ifBlank { "Compra manual" }
        val entity = PurchaseEntity(
            amountCents = amountCents,
            merchant = cleanMerchant,
            paymentMethod = paymentMethod.name,
            sourceAppName = "Manual",
            sourcePackage = "manual",
            rawNotificationText = "Adicionado manualmente",
            timestampMillis = timestampMillis,
            dedupHash = "manual-${UUID.randomUUID()}",
            isManual = true
        )
        purchaseDao.insert(entity)
    }

    suspend fun deletePurchase(id: Long) {
        purchaseDao.deleteById(id)
    }

    companion object {
        private const val PREFS_NAME = "monitor_prefs"
        private const val KEY_MONTHLY_BUDGET_CENTS = "monthly_budget_cents"
        const val SAME_APP_DEDUP_WINDOW_MILLIS = 3 * 60 * 1000L // 3 minutes
        const val CROSS_APP_DEDUP_WINDOW_MILLIS = 2 * 60 * 1000L // 2 minutes

        fun monthRangeMillis(
            yearMonth: YearMonth,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Pair<Long, Long> {
            val start = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            return start to end
        }
    }
}
