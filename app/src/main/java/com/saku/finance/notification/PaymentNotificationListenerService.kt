package com.saku.finance.notification

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.saku.finance.SakuApplication
import com.saku.finance.data.local.entity.PendingTransactionEntity
import com.saku.finance.domain.notification.PaymentNotificationParser
import com.saku.finance.domain.notification.PaymentNotificationPayload
import com.saku.finance.domain.util.FinanceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        instance = this
        PaymentNotificationManager.ensureChannel(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        mainHandler.removeCallbacksAndMessages(null)
        Log.d(TAG, "Notification listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connected = false
        Log.w(TAG, "Notification listener disconnected; requesting rebind")

        // The system does not always rebind a listener after a process death,
        // force-stop, or long idle period. requestRebind() is explicitly safe
        // to call from this callback.
        mainHandler.postDelayed({
            if (NotificationAccess.isListenerEnabled(this)) {
                requestRebind(this)
            }
        }, REBIND_DELAY_MILLIS)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.isOngoing) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString("\n")
            .orEmpty()

        if (title.isBlank() && text.isBlank() && bigText.isBlank() && subText.isBlank() && textLines.isBlank()) {
            return
        }

        serviceScope.launch {
            runCatching {
                val app = application as? SakuApplication ?: return@runCatching
                if (!app.preferences.autoDetectPayments.first()) return@runCatching
                FinanceCalculator.setRegionalPreferences(
                    currencyCode = app.preferences.currencyCode.first(),
                    languageCode = app.preferences.languageCode.first()
                )

                val parsed = PaymentNotificationParser.parse(
                    PaymentNotificationPayload(
                        packageName = sbn.packageName,
                        title = title,
                        text = text,
                        bigText = listOf(bigText, textLines)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString("\n"),
                        subText = subText,
                        postTimeMillis = sbn.postTime
                    )
                ) ?: return@runCatching

                var categoryId = app.repository.resolveAutoCategoryId(
                    type = parsed.type,
                    merchant = parsed.merchant,
                    rawText = parsed.rawText
                )
                if (categoryId == null) {
                    app.repository.ensureDefaultCategories()
                    categoryId = app.repository.resolveAutoCategoryId(
                        type = parsed.type,
                        merchant = parsed.merchant,
                        rawText = parsed.rawText
                    )
                }
                if (categoryId == null) return@runCatching

                val detectedAt = System.currentTimeMillis()
                val pending = PendingTransactionEntity(
                    type = parsed.type,
                    amount = parsed.amount,
                    merchant = parsed.merchant,
                    rawTitle = parsed.rawTitle,
                    rawText = parsed.rawText,
                    sourcePackage = sbn.packageName,
                    categoryId = categoryId,
                    timestampMillis = parsed.timestampMillis,
                    detectedAtMillis = detectedAt,
                    notificationKey = sbn.key.orEmpty(),
                    notificationPostTime = sbn.postTime
                )
                val pendingId = app.repository.addPendingTransaction(pending) ?: return@runCatching
                Log.d(TAG, "Pending ${parsed.type} detected from ${sbn.packageName}")
                PaymentNotificationManager.showPendingConfirmation(
                    applicationContext,
                    pending.copy(id = pendingId)
                )
            }
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        connected = false
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PaymentListener"
        private const val REBIND_DELAY_MILLIS = 2_000L

        @Volatile
        private var connected = false

        @Volatile
        private var instance: PaymentNotificationListenerService? = null

        fun isConnected(): Boolean = connected

        fun ensureComponentEnabled(context: Context) {
            val component = ComponentName(
                context,
                PaymentNotificationListenerService::class.java
            )
            try {
                val packageManager = context.packageManager
                val state = packageManager.getComponentEnabledSetting(component)
                if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                ) {
                    packageManager.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to ensure listener component is enabled", error)
            }
        }

        fun requestRebind(context: Context) {
            if (!NotificationAccess.isListenerEnabled(context)) return
            val component = ComponentName(
                context,
                PaymentNotificationListenerService::class.java
            )
            try {
                NotificationListenerService.requestRebind(component)
                Log.d(TAG, "Requested notification listener rebind")
            } catch (error: Exception) {
                Log.w(TAG, "Unable to request notification listener rebind", error)
            }
        }

        fun forceRebind(context: Context) {
            if (!NotificationAccess.isListenerEnabled(context)) return
            val component = ComponentName(
                context,
                PaymentNotificationListenerService::class.java
            )
            try {
                unbindForRebind(context, component)
            } catch (error: Exception) {
                Log.w(TAG, "Unable to unbind notification listener", error)
            } finally {
                // requestRebind() only clears a snoozed listener, so it must be
                // preceded by an explicit unbind to recover a stale binding.
                requestRebind(context)
            }
        }

        private fun unbindForRebind(context: Context, component: ComponentName) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                NotificationListenerService.requestUnbind(component)
                return
            }

            // requestUnbind(ComponentName) is only public on Android 14+. On
            // older releases, unbind the live service instance when possible and
            // fall back to toggling the component.
            val listener = instance
            if (connected && listener != null) {
                try {
                    listener.requestUnbind()
                    return
                } catch (error: Exception) {
                    Log.w(TAG, "Unable to unbind notification listener instance", error)
                }
            }

            val packageManager = context.packageManager
            packageManager.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            packageManager.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
