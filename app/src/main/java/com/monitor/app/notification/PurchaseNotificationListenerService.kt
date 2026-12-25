package com.monitor.app.notification

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.monitor.app.MonitorApplication
import com.monitor.app.data.local.PurchaseEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PurchaseNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // Ignore our own notifications and ongoing/group-summary system notifications
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        if (sbn.isOngoing) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val regularText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val text = bigText?.takeIf { it.isNotBlank() } ?: regularText.orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val appLabel = resolveAppLabel(sbn.packageName)
        val friendlyName = KnownAppCatalog.friendlyName(sbn.packageName, appLabel)

        val rawData = RawNotificationData(
            packageName = sbn.packageName,
            appName = friendlyName,
            title = title,
            text = text,
            timestampMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        )

        val parsed = NotificationPurchaseParser.parse(rawData) ?: return

        val repository = (application as? MonitorApplication)?.repository ?: return
        serviceScope.launch {
            try {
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
                Log.d(TAG, "Notification result=$result merchant=${parsed.merchant} amount=${parsed.amountCents}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save captured purchase", e)
            }
        }
    }

    private fun resolveAppLabel(packageName: String): String? {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "MonitorNotifListener"
    }
}
