package com.monitor.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Pix
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monitor.app.data.local.PaymentMethodTotal
import com.monitor.app.data.local.PurchaseEntity
import com.monitor.app.data.model.PaymentMethod
import com.monitor.app.ui.format.CurrencyFormatter
import com.monitor.app.update.ReleaseInfo
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen(
    uiState: MonitorUiState,
    updateState: UpdateUiState,
    onOpenNotificationSettings: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSetBudget: (Long) -> Unit,
    onAddManualPurchase: (Long, String, PaymentMethod) -> Unit,
    onSimulateNotification: (String, String, String, String) -> Unit,
    onDeletePurchase: (Long) -> Unit,
    onClearStatusMessage: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallDownloadedApk: (File) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showSimulateDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var selectedPurchase by remember { mutableStateOf<PurchaseEntity?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearStatusMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Monitor",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ListenerStatusDot(isEnabled = uiState.isListenerEnabled)
                    }
                },
                actions = {
                    IconButton(onClick = { showUpdateDialog = true }) {
                        BadgedBox(
                            badge = {
                                if (updateState.availableRelease != null) {
                                    Badge()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = "Atualizações do app"
                            )
                        }
                    }
                    IconButton(onClick = { showSimulateDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = "Testar notificação"
                        )
                    }
                    IconButton(onClick = { showBudgetDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.TrackChanges,
                            contentDescription = "Definir meta mensal"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar compra manual")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            updateState.availableRelease?.let { release ->
                item(key = "update_banner") {
                    UpdateAvailableCard(
                        release = release,
                        onOpenDialog = { showUpdateDialog = true }
                    )
                }
            }

            if (!uiState.isListenerEnabled) {
                item(key = "permission_banner") {
                    NotificationPermissionCard(onOpenSettings = onOpenNotificationSettings)
                }
            }

            item(key = "month_selector") {
                MonthSelectorBar(
                    monthLabel = CurrencyFormatter.formatMonthYear(uiState.selectedMonth),
                    canGoNext = uiState.canGoNextMonth,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth
                )
            }

            item(key = "monthly_summary") {
                MonthlySummaryCard(
                    totalCents = uiState.totalCents,
                    purchaseCount = uiState.purchaseCount,
                    averageCents = uiState.averageCents,
                    budgetCents = uiState.monthlyBudgetCents,
                    onEditBudget = { showBudgetDialog = true }
                )
            }

            if (uiState.methodTotals.isNotEmpty()) {
                item(key = "method_breakdown") {
                    PaymentMethodBreakdownRow(methodTotals = uiState.methodTotals)
                }
            }

            if (uiState.purchases.isNotEmpty()) {
                item(key = "daily_chart") {
                    DailySpendingChartCard(dailySpending = uiState.dailySpending)
                }
            }

            item(key = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Compras do mês",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${uiState.purchaseCount} ${if (uiState.purchaseCount == 1) "registro" else "registros"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.purchases.isEmpty()) {
                item(key = "empty_state") {
                    EmptyPurchasesCard(
                        isListenerEnabled = uiState.isListenerEnabled,
                        onSimulate = { showSimulateDialog = true }
                    )
                }
            } else {
                items(
                    items = uiState.purchases,
                    key = { it.id }
                ) { purchase ->
                    PurchaseListItem(
                        purchase = purchase,
                        onClick = { selectedPurchase = purchase }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddPurchaseDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { amountCents, merchant, method ->
                onAddManualPurchase(amountCents, merchant, method)
                showAddDialog = false
            }
        )
    }

    if (showBudgetDialog) {
        BudgetGoalDialog(
            currentBudgetCents = uiState.monthlyBudgetCents,
            onDismiss = { showBudgetDialog = false },
            onConfirm = { budgetCents ->
                onSetBudget(budgetCents)
                showBudgetDialog = false
            }
        )
    }

    if (showSimulateDialog) {
        SimulateNotificationDialog(
            onDismiss = { showSimulateDialog = false },
            onSimulate = { pkg, appName, title, text ->
                onSimulateNotification(pkg, appName, title, text)
                showSimulateDialog = false
            }
        )
    }

    selectedPurchase?.let { purchase ->
        PurchaseDetailDialog(
            purchase = purchase,
            onDismiss = { selectedPurchase = null },
            onDelete = {
                onDeletePurchase(purchase.id)
                selectedPurchase = null
            }
        )
    }

    if (showUpdateDialog) {
        UpdateAppDialog(
            updateState = updateState,
            onDismiss = { if (!updateState.isDownloading) showUpdateDialog = false },
            onCheckUpdates = onCheckUpdates,
            onDownloadUpdate = onDownloadUpdate,
            onInstallDownloadedApk = onInstallDownloadedApk
        )
    }
}

@Composable
private fun ListenerStatusDot(isEnabled: Boolean) {
    val bgColor = if (isEnabled) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
    val contentColor = if (isEnabled) Color(0xFF166534) else Color(0xFF991B1B)
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isEnabled) "Ativo" else "Pausado",
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun NotificationPermissionCard(onOpenSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Ative a leitura de notificações",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "Para registrar compras automaticamente (Nubank, Itaú, Inter, Pix, carteiras etc.), autorize o Monitor nas configurações de Acesso a Notificações do Android. Tudo fica salvo apenas no seu celular.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Permitir acesso")
            }
        }
    }
}

@Composable
private fun MonthSelectorBar(
    monthLabel: String,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Mês anterior"
            )
        }
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Próximo mês"
            )
        }
    }
}

@Composable
private fun MonthlySummaryCard(
    totalCents: Long,
    purchaseCount: Int,
    averageCents: Long,
    budgetCents: Long,
    onEditBudget: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Total gasto no mês",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
            Text(
                text = CurrencyFormatter.formatBrl(totalCents),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Compras",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "$purchaseCount",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Média por compra",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                    )
                    Text(
                        text = CurrencyFormatter.formatBrl(averageCents),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            if (budgetCents > 0L) {
                val ratio = (totalCents.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f)
                val percent = ((totalCents.toDouble() / budgetCents.toDouble()) * 100).toInt()
                val progressColor = when {
                    percent >= 100 -> Color(0xFFFCA5A5)
                    percent >= 80 -> Color(0xFFFDE68A)
                    else -> Color(0xFF99F6E4)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onEditBudget),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Meta: ${CurrencyFormatter.formatBrl(budgetCents)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = progressColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = progressColor,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                    )
                }
            } else {
                Text(
                    text = "Toque no ícone de alvo acima para definir uma meta mensal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                    modifier = Modifier.clickable(onClick = onEditBudget)
                )
            }
        }
    }
}

@Composable
private fun PaymentMethodBreakdownRow(methodTotals: List<PaymentMethodTotal>) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(methodTotals, key = { it.paymentMethod }) { item ->
            val method = PaymentMethod.fromName(item.paymentMethod)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = methodIcon(method),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "${method.label} (${item.count})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.formatBrl(item.totalCents),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailySpendingChartCard(dailySpending: List<DailySpending>) {
    val maxCents = dailySpending.maxOfOrNull { it.totalCents }?.coerceAtLeast(1L) ?: 1L
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gastos por dia",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pico: ${CurrencyFormatter.formatBrl(maxCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                dailySpending.forEach { day ->
                    val fraction = (day.totalCents.toFloat() / maxCents.toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction = if (day.totalCents > 0L) fraction.coerceAtLeast(0.08f) else 0.03f)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(
                                    if (day.totalCents > 0L) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Dia 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Dia 15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Dia ${dailySpending.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PurchaseListItem(
    purchase: PurchaseEntity,
    onClick: () -> Unit
) {
    val method = PaymentMethod.fromName(purchase.paymentMethod)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = methodIcon(method),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = purchase.merchant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${purchase.sourceAppName} • ${method.label} • ${CurrencyFormatter.formatDayTime(purchase.timestampMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = CurrencyFormatter.formatBrl(purchase.amountCents),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EmptyPurchasesCard(
    isListenerEnabled: Boolean,
    onSimulate: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Nenhuma compra registrada neste mês",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isListenerEnabled) {
                    "Assim que você receber uma notificação de compra ou Pix enviado, ela aparecerá aqui automaticamente."
                } else {
                    "Ative a permissão de notificações acima ou simule uma notificação para testar o Monitor."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(onClick = onSimulate) {
                Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simular notificação")
            }
        }
    }
}

@Composable
private fun AddPurchaseDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long, String, PaymentMethod) -> Unit
) {
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.CREDIT) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova compra manual") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Estabelecimento / Descrição") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        showError = false
                    },
                    label = { Text("Valor (ex.: 49,90)") },
                    prefix = { Text("R$ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showError,
                    supportingText = if (showError) {
                        { Text("Informe um valor válido maior que zero.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentMethod.entries) { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = CurrencyFormatter.parseUserInputToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        showError = true
                    } else {
                        onConfirm(cents, merchant, selectedMethod)
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun BudgetGoalDialog(
    currentBudgetCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var input by remember {
        mutableStateOf(
            if (currentBudgetCents > 0L) "%.2f".format(currentBudgetCents / 100.0).replace('.', ',')
            else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meta de gastos mensal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Defina um limite mensal para acompanhar seu progresso (deixe em branco para remover a meta).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Limite mensal") },
                    prefix = { Text("R$ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = if (input.isBlank()) 0L else CurrencyFormatter.parseUserInputToCents(input) ?: 0L
                    onConfirm(cents)
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun SimulateNotificationDialog(
    onDismiss: () -> Unit,
    onSimulate: (String, String, String, String) -> Unit
) {
    var appName by remember { mutableStateOf("Nubank") }
    var packageName by remember { mutableStateOf("com.nu.production") }
    var title by remember { mutableStateOf("Compra no crédito aprovada") }
    var text by remember {
        mutableStateOf("Compra de R$ 64,90 APROVADA em SUPERMERCADO EXTRA para o cartão final 1234.")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Simular notificação") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Teste o motor de detecção com exemplos reais ou texto personalizado:",
                    style = MaterialTheme.typography.bodySmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = packageName == "com.google.android.apps.walletnfcrel",
                            onClick = {
                                packageName = "com.google.android.apps.walletnfcrel"
                                appName = "Google Wallet"
                                title = "Google Wallet"
                                text = "R$ 64,90 em SUPERMERCADO EXTRA"
                            },
                            label = { Text("Google Wallet") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = packageName == "com.nu.production" && title.contains("crédito"),
                            onClick = {
                                packageName = "com.nu.production"
                                appName = "Nubank"
                                title = "Compra no crédito aprovada"
                                text = "Compra de R$ 64,90 APROVADA em SUPERMERCADO EXTRA para o cartão final 1234."
                            },
                            label = { Text("Nubank Crédito") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = title.contains("Pix"),
                            onClick = {
                                packageName = "br.com.intermedium"
                                appName = "Inter"
                                title = "Pix enviado"
                                text = "Você enviou um Pix de R$ 120,00 para Padaria Central."
                            },
                            label = { Text("Inter Pix") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = packageName == "com.mercadopago.wallet",
                            onClick = {
                                packageName = "com.mercadopago.wallet"
                                appName = "Mercado Pago"
                                title = "Pagamento aprovado"
                                text = "Você pagou R$ 159,90 para Amazon Brasil com Mercado Pago."
                            },
                            label = { Text("Mercado Pago") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = text.contains("recebeu"),
                            onClick = {
                                packageName = "com.nu.production"
                                appName = "Nubank"
                                title = "Transferência recebida"
                                text = "Você recebeu um Pix de R$ 250,00 de Maria Silva."
                            },
                            label = { Text("Pix recebido (ignorar)") }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título da notificação") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texto da notificação") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSimulate(packageName, appName, title, text) }) {
                Text("Processar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
private fun PurchaseDetailDialog(
    purchase: PurchaseEntity,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val method = PaymentMethod.fromName(purchase.paymentMethod)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(purchase.merchant) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = CurrencyFormatter.formatBrl(purchase.amountCents),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                HorizontalDivider()
                Text("Origem: ${purchase.sourceAppName}", style = MaterialTheme.typography.bodyMedium)
                Text("Método: ${method.label}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Data: ${CurrencyFormatter.formatDayTime(purchase.timestampMillis)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (purchase.rawNotificationText.isNotBlank()) {
                    HorizontalDivider()
                    Text(
                        text = "Notificação capturada:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = purchase.rawNotificationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Excluir", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

@Composable
private fun UpdateAvailableCard(
    release: ReleaseInfo,
    onOpenDialog: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDialog)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Atualização v${release.versionName} disponível",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Toque para baixar e instalar direto pelo app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Button(onClick = onOpenDialog) {
                Text("Atualizar")
            }
        }
    }
}

@Composable
private fun UpdateAppDialog(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallDownloadedApk: (File) -> Unit
) {
    val release = updateState.availableRelease
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atualizações do Monitor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Versão instalada: v${updateState.currentVersion}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                when {
                    updateState.isChecking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Verificando GitHub Releases...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    updateState.isDownloading -> {
                        val percent = (updateState.downloadProgress * 100).toInt()
                        Text(
                            text = "Baixando v${release?.versionName ?: ""}... $percent%",
                            style = MaterialTheme.typography.bodySmall
                        )
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                    release != null -> {
                        val sizeMb = if (release.assetSizeBytes > 0L) {
                            " • %.1f MB".format(release.assetSizeBytes / (1024.0 * 1024.0))
                        } else ""
                        Text(
                            text = "Nova versão: v${release.versionName}$sizeMb",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (release.releaseNotes.isNotBlank()) {
                            HorizontalDivider()
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "O Monitor verifica novas versões diretamente nas Releases do GitHub, sem limite de tamanho do APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                updateState.errorMessage?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                updateState.isDownloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Baixando...")
                    }
                }
                updateState.downloadedApk != null && release != null -> {
                    Button(onClick = { onInstallDownloadedApk(updateState.downloadedApk) }) {
                        Text("Instalar agora")
                    }
                }
                release != null -> {
                    Button(onClick = onDownloadUpdate) {
                        Text("Baixar e instalar")
                    }
                }
                else -> {
                    Button(
                        onClick = onCheckUpdates,
                        enabled = !updateState.isChecking
                    ) {
                        Text("Verificar agora")
                    }
                }
            }
        },
        dismissButton = {
            if (!updateState.isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar")
                }
            }
        }
    )
}

private fun methodIcon(method: PaymentMethod): ImageVector = when (method) {
    PaymentMethod.CREDIT -> Icons.Default.CreditCard
    PaymentMethod.DEBIT -> Icons.Default.CreditCard
    PaymentMethod.PIX -> Icons.Default.Pix
    PaymentMethod.WALLET -> Icons.Default.AccountBalanceWallet
    PaymentMethod.OTHER -> Icons.AutoMirrored.Filled.ReceiptLong
}
