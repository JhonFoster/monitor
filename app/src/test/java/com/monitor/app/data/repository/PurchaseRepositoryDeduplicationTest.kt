package com.monitor.app.data.repository

import com.monitor.app.data.local.PaymentMethodTotal
import com.monitor.app.data.local.PurchaseDao
import com.monitor.app.data.local.PurchaseEntity
import com.monitor.app.data.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PurchaseRepositoryDeduplicationTest {

    private class FakePurchaseDao : PurchaseDao {
        val items = mutableListOf<PurchaseEntity>()
        private var nextId = 1L

        override fun observePurchasesInRange(startMillis: Long, endMillis: Long): Flow<List<PurchaseEntity>> =
            flowOf(items.filter { it.timestampMillis in startMillis until endMillis })

        override fun observeTotalCentsInRange(startMillis: Long, endMillis: Long): Flow<Long> =
            flowOf(items.filter { it.timestampMillis in startMillis until endMillis }.sumOf { it.amountCents })

        override fun observeTotalsByMethodInRange(
            startMillis: Long,
            endMillis: Long
        ): Flow<List<PaymentMethodTotal>> = flowOf(emptyList())

        override suspend fun countRecentByDedupHash(dedupHash: String, sinceMillis: Long): Int =
            items.count { it.dedupHash == dedupHash && it.timestampMillis >= sinceMillis }

        override suspend fun findRecentCrossAppDuplicate(
            amountCents: Long,
            sourcePackage: String,
            sinceMillis: Long,
            untilMillis: Long
        ): PurchaseEntity? = items
            .filter {
                !it.isManual &&
                    it.amountCents == amountCents &&
                    it.sourcePackage != sourcePackage &&
                    it.timestampMillis in sinceMillis..untilMillis
            }
            .maxByOrNull { it.timestampMillis }

        override suspend fun insert(purchase: PurchaseEntity): Long {
            val id = nextId++
            items.add(purchase.copy(id = id))
            return id
        }

        override suspend fun update(purchase: PurchaseEntity) {
            val idx = items.indexOfFirst { it.id == purchase.id }
            if (idx >= 0) items[idx] = purchase
        }

        override suspend fun deleteById(id: Long) {
            items.removeAll { it.id == id }
        }

        override suspend fun deleteAll() {
            items.clear()
        }
    }

    @Test
    fun googleWalletFollowedByBankEnrichesSingleRecordWithoutDuplicating() = runTest {
        val dao = FakePurchaseDao()
        val repo = PurchaseRepository(dao)
        val t0 = 1_700_000_000_000L

        val walletResult = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 6490L,
                merchant = "SUPERMERCADO EXTRA",
                paymentMethod = PaymentMethod.WALLET.name,
                sourceAppName = "Google Wallet",
                sourcePackage = "com.google.android.apps.walletnfcrel",
                rawNotificationText = "Google Wallet — R$ 64,90 em SUPERMERCADO EXTRA",
                timestampMillis = t0,
                dedupHash = "wallet-hash-1"
            )
        )

        val bankResult = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 6490L,
                merchant = "SUPERMERCADO EXTRA",
                paymentMethod = PaymentMethod.CREDIT.name,
                sourceAppName = "Nubank",
                sourcePackage = "com.nu.production",
                rawNotificationText = "Compra no crédito aprovada — Compra de R$ 64,90 em SUPERMERCADO EXTRA",
                timestampMillis = t0 + 10_000L, // 10 seconds later
                dedupHash = "bank-hash-1"
            )
        )

        assertEquals(RecordPurchaseResult.INSERTED, walletResult)
        assertEquals(RecordPurchaseResult.ENRICHED_EXISTING, bankResult)
        assertEquals(1, dao.items.size)
        assertEquals(PaymentMethod.CREDIT.name, dao.items.first().paymentMethod)
        assertEquals("Nubank (Google Wallet)", dao.items.first().sourceAppName)
    }

    @Test
    fun bankFollowedByGoogleWalletIgnoresDuplicate() = runTest {
        val dao = FakePurchaseDao()
        val repo = PurchaseRepository(dao)
        val t0 = 1_700_000_000_000L

        val bankResult = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 4590L,
                merchant = "PADARIA CENTRAL",
                paymentMethod = PaymentMethod.DEBIT.name,
                sourceAppName = "Itaú",
                sourcePackage = "com.itau",
                rawNotificationText = "Compra no débito de R$ 45,90 em PADARIA CENTRAL",
                timestampMillis = t0,
                dedupHash = "itau-hash-1"
            )
        )

        val walletResult = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 4590L,
                merchant = "PADARIA CENTRAL",
                paymentMethod = PaymentMethod.WALLET.name,
                sourceAppName = "Google Wallet",
                sourcePackage = "com.google.android.apps.walletnfcrel",
                rawNotificationText = "Google Wallet — R$ 45,90 em PADARIA CENTRAL",
                timestampMillis = t0 + 8_000L, // 8 seconds later
                dedupHash = "wallet-hash-2"
            )
        )

        assertEquals(RecordPurchaseResult.INSERTED, bankResult)
        assertEquals(RecordPurchaseResult.IGNORED_DUPLICATE, walletResult)
        assertEquals(1, dao.items.size)
        assertEquals("Itaú", dao.items.first().sourceAppName)
    }

    @Test
    fun sameAmountAfterTwoMinutesIsRecordedAsNewPurchase() = runTest {
        val dao = FakePurchaseDao()
        val repo = PurchaseRepository(dao)
        val t0 = 1_700_000_000_000L

        val first = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 1500L,
                merchant = "CAFE",
                paymentMethod = PaymentMethod.WALLET.name,
                sourceAppName = "Google Wallet",
                sourcePackage = "com.google.android.apps.walletnfcrel",
                rawNotificationText = "R$ 15,00 em CAFE",
                timestampMillis = t0,
                dedupHash = "hash-1"
            )
        )

        val second = repo.recordNotificationPurchase(
            PurchaseEntity(
                amountCents = 1500L,
                merchant = "CAFE",
                paymentMethod = PaymentMethod.CREDIT.name,
                sourceAppName = "Nubank",
                sourcePackage = "com.nu.production",
                rawNotificationText = "Compra de R$ 15,00 em CAFE",
                timestampMillis = t0 + 5 * 60 * 1000L, // 5 minutes later
                dedupHash = "hash-2"
            )
        )

        assertEquals(RecordPurchaseResult.INSERTED, first)
        assertEquals(RecordPurchaseResult.INSERTED, second)
        assertEquals(2, dao.items.size)
    }
}
