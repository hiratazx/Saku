package com.saku.finance.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saku.finance.SakuApplication
import com.saku.finance.domain.util.FinanceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        // The system does not always bind the listener right after boot or an
        // update. Force a fresh binding and make sure the periodic watchdog is queued.
        PaymentNotificationListenerService.ensureComponentEnabled(context)
        PaymentNotificationListenerService.forceRebind(context)
        ListenerWatchdogJobService.sync(context)

        val app = context.applicationContext as? SakuApplication ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val pending = app.repository.getPendingTransactionsOnce()
                if (pending.isEmpty()) return@launch
                FinanceCalculator.setRegionalPreferences(
                    currencyCode = app.preferences.currencyCode.first(),
                    languageCode = app.preferences.languageCode.first()
                )
                PaymentNotificationManager.showPendingSummary(context, pending)
            } catch (_: Exception) {
                // Nothing to recover; the in-app pending list is still the source of truth.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
