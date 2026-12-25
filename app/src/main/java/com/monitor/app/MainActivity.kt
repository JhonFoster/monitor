package com.monitor.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monitor.app.notification.NotificationPermissionHelper
import com.monitor.app.ui.MonitorScreen
import com.monitor.app.ui.MonitorViewModel
import com.monitor.app.ui.theme.MonitorTheme
import com.monitor.app.update.AppUpdater
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MonitorViewModel by viewModels {
        MonitorViewModel.Factory((application as MonitorApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MonitorTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val updateState by viewModel.updateState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(Unit) {
                    viewModel.checkForUpdates(silent = true)
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.updateListenerEnabled(
                                NotificationPermissionHelper.isNotificationListenerEnabled(this@MainActivity)
                            )
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                MonitorScreen(
                    uiState = uiState,
                    updateState = updateState,
                    onOpenNotificationSettings = {
                        NotificationPermissionHelper.openNotificationListenerSettings(this@MainActivity)
                    },
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onSetBudget = viewModel::setMonthlyBudget,
                    onAddManualPurchase = viewModel::addManualPurchase,
                    onSimulateNotification = viewModel::simulateNotification,
                    onDeletePurchase = viewModel::deletePurchase,
                    onClearStatusMessage = viewModel::clearStatusMessage,
                    onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                    onDownloadUpdate = {
                        viewModel.downloadAndInstallUpdate(this@MainActivity) { apkFile ->
                            installOrRequestPermission(apkFile)
                        }
                    },
                    onInstallDownloadedApk = { apkFile ->
                        installOrRequestPermission(apkFile)
                    }
                )
            }
        }
    }

    private fun installOrRequestPermission(apkFile: File) {
        if (!AppUpdater.canRequestPackageInstalls(this)) {
            viewModel.showStatusMessage("Autorize 'Instalar apps desconhecidos' para o Monitor e toque em Instalar novamente.")
            AppUpdater.openUnknownAppSourcesSettings(this)
            return
        }
        AppUpdater.launchApkInstaller(this, apkFile)
    }
}
