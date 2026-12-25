package com.monitor.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.monitor.app.BuildConfig
import com.monitor.app.data.local.PaymentMethodTotal
import com.monitor.app.data.local.PurchaseEntity
import com.monitor.app.data.model.PaymentMethod
import com.monitor.app.data.repository.PurchaseRepository
import com.monitor.app.data.repository.RecordPurchaseResult
import com.monitor.app.notification.NotificationPurchaseParser
import com.monitor.app.notification.RawNotificationData
import com.monitor.app.update.AppUpdater
import com.monitor.app.update.ReleaseInfo
import com.monitor.app.update.UpdateCheckResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class DailySpending(
    val dayOfMonth: Int,
    val totalCents: Long
)

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val isChecking: Boolean = false,
    val availableRelease: ReleaseInfo? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedApk: File? = null,
    val errorMessage: String? = null
)

data class MonitorUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val isListenerEnabled: Boolean = false,
    val totalCents: Long = 0L,
    val monthlyBudgetCents: Long = 0L,
    val purchases: List<PurchaseEntity> = emptyList(),
    val methodTotals: List<PaymentMethodTotal> = emptyList(),
    val dailySpending: List<DailySpending> = emptyList(),
    val statusMessage: String? = null
) {
    val purchaseCount: Int get() = purchases.size
    val averageCents: Long get() = if (purchases.isEmpty()) 0L else totalCents / purchases.size
    val canGoNextMonth: Boolean get() = selectedMonth < YearMonth.now()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(
    private val repository: PurchaseRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val isListenerEnabled = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val monthPurchases = selectedMonth.flatMapLatest { month ->
        repository.observeMonthPurchases(month)
    }

    private val monthTotalCents = selectedMonth.flatMapLatest { month ->
        repository.observeMonthTotalCents(month)
    }

    private val monthMethodTotals = selectedMonth.flatMapLatest { month ->
        repository.observeMonthTotalsByMethod(month)
    }

    val uiState: StateFlow<MonitorUiState> = combine(
        selectedMonth,
        isListenerEnabled,
        monthTotalCents,
        repository.monthlyBudgetCents,
        monthPurchases,
        monthMethodTotals,
        statusMessage
    ) { values ->
        val month = values[0] as YearMonth
        val listenerEnabled = values[1] as Boolean
        val total = values[2] as Long
        val budget = values[3] as Long
        @Suppress("UNCHECKED_CAST")
        val purchases = values[4] as List<PurchaseEntity>
        @Suppress("UNCHECKED_CAST")
        val methods = values[5] as List<PaymentMethodTotal>
        val message = values[6] as String?

        MonitorUiState(
            selectedMonth = month,
            isListenerEnabled = listenerEnabled,
            totalCents = total,
            monthlyBudgetCents = budget,
            purchases = purchases,
            methodTotals = methods,
            dailySpending = buildDailySpending(month, purchases),
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MonitorUiState()
    )

    fun updateListenerEnabled(enabled: Boolean) {
        isListenerEnabled.value = enabled
    }

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        val next = selectedMonth.value.plusMonths(1)
        if (next <= YearMonth.now()) {
            selectedMonth.value = next
        }
    }

    fun setMonthlyBudget(budgetCents: Long) {
        repository.setMonthlyBudgetCents(budgetCents)
    }

    fun addManualPurchase(amountCents: Long, merchant: String, method: PaymentMethod) {
        viewModelScope.launch {
            val timestamp = timestampInSelectedMonth(selectedMonth.value)
            repository.addManualPurchase(
                amountCents = amountCents,
                merchant = merchant,
                paymentMethod = method,
                timestampMillis = timestamp
            )
            statusMessage.value = "Compra adicionada manualmente."
        }
    }

    fun simulateNotification(packageName: String, appName: String, title: String, text: String) {
        viewModelScope.launch {
            val raw = RawNotificationData(
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                timestampMillis = timestampInSelectedMonth(selectedMonth.value)
            )
            val parsed = NotificationPurchaseParser.parse(raw)
            if (parsed == null) {
                statusMessage.value = "Notificação ignorada (não parece ser uma compra ou é estorno/recebimento)."
                return@launch
            }
            val result = repository.recordNotificationPurchase(
                PurchaseEntity(
                    amountCents = parsed.amountCents,
                    merchant = parsed.merchant,
                    paymentMethod = parsed.paymentMethod.name,
                    sourceAppName = parsed.sourceAppName,
                    sourcePackage = parsed.sourcePackage,
                    rawNotificationText = parsed.rawNotificationText,
                    timestampMillis = parsed.timestampMillis,
                    dedupHash = parsed.dedupHash,
                    isManual = false
                )
            )
            statusMessage.value = when (result) {
                RecordPurchaseResult.INSERTED -> "Compra detectada: ${parsed.merchant}"
                RecordPurchaseResult.ENRICHED_EXISTING -> "Mesma compra do Google/Samsung Wallet atualizada com dados de ${parsed.sourceAppName} (sem duplicar)."
                RecordPurchaseResult.IGNORED_DUPLICATE -> "Notificação duplicada ignorada (mesmo valor recente)."
            }
        }
    }

    fun deletePurchase(id: Long) {
        viewModelScope.launch {
            repository.deletePurchase(id)
            statusMessage.value = "Registro removido."
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isChecking = true,
                errorMessage = null
            )
            when (val result = AppUpdater.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        availableRelease = result.release,
                        errorMessage = null
                    )
                }
                UpdateCheckResult.UpToDate -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        availableRelease = null,
                        errorMessage = null
                    )
                    if (!silent) {
                        statusMessage.value = "Você já está na versão mais recente (v${BuildConfig.VERSION_NAME})."
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        errorMessage = if (silent) null else result.message
                    )
                    if (!silent) {
                        statusMessage.value = result.message
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context, onApkReady: (File) -> Unit) {
        val release = _updateState.value.availableRelease ?: return
        if (_updateState.value.isDownloading) return

        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isDownloading = true,
                downloadProgress = 0f,
                errorMessage = null
            )
            val result = AppUpdater.downloadApk(
                context = context.applicationContext,
                release = release,
                onProgress = { progress ->
                    _updateState.value = _updateState.value.copy(downloadProgress = progress)
                }
            )
            result.fold(
                onSuccess = { apkFile ->
                    _updateState.value = _updateState.value.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        downloadedApk = apkFile,
                        errorMessage = null
                    )
                    onApkReady(apkFile)
                },
                onFailure = { err ->
                    val msg = "Erro ao baixar atualização: ${err.localizedMessage ?: "tente novamente"}"
                    _updateState.value = _updateState.value.copy(
                        isDownloading = false,
                        errorMessage = msg
                    )
                    statusMessage.value = msg
                }
            )
        }
    }

    fun showStatusMessage(message: String) {
        statusMessage.value = message
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private fun timestampInSelectedMonth(month: YearMonth): Long {
        val now = YearMonth.now()
        if (month == now) return System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        return month.atDay(15.coerceAtMost(month.lengthOfMonth()))
            .atTime(12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    private fun buildDailySpending(
        month: YearMonth,
        purchases: List<PurchaseEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailySpending> {
        val totalsByDay = mutableMapOf<Int, Long>()
        for (purchase in purchases) {
            val day = Instant.ofEpochMilli(purchase.timestampMillis)
                .atZone(zoneId)
                .dayOfMonth
            totalsByDay[day] = (totalsByDay[day] ?: 0L) + purchase.amountCents
        }
        return (1..month.lengthOfMonth()).map { day ->
            DailySpending(dayOfMonth = day, totalCents = totalsByDay[day] ?: 0L)
        }
    }

    class Factory(private val repository: PurchaseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MonitorViewModel(repository) as T
        }
    }
}
