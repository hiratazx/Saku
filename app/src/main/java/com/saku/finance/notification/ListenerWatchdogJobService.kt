package com.saku.finance.notification

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log

/**
 * Periodic safety net for the notification listener.
 *
 * Android can silently leave a listener unbound after a process death or a long
 * idle period, and it does not always call onListenerDisconnected() when that
 * happens. The in-process connection flag can therefore be stale, so the watchdog
 * forces a fresh bind instead of trusting it.
 */
class ListenerWatchdogJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        if (NotificationAccess.isListenerEnabled(this)) {
            Log.d(
                TAG,
                "Refreshing listener binding; connected=" +
                    PaymentNotificationListenerService.isConnected()
            )
            PaymentNotificationListenerService.forceRebind(this)
        }
        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        private const val TAG = "ListenerWatchdog"
        private const val JOB_ID = 0x53414B55
        private const val INTERVAL_MILLIS = 15 * 60 * 1000L
        private const val FLEX_MILLIS = 5 * 60 * 1000L

        /**
         * Keeps the watchdog scheduled only while notification access is granted.
         * The auto-detect preference is deliberately not checked: binding is harmless
         * when detection is off, and the listener is ready the moment it is turned on.
         */
        fun sync(context: Context) {
            if (NotificationAccess.isListenerEnabled(context)) {
                schedule(context)
            } else {
                cancel(context)
            }
        }

        private fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return

            val component = ComponentName(context, ListenerWatchdogJobService::class.java)
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(INTERVAL_MILLIS, FLEX_MILLIS)
                .setPersisted(true)
                .build()

            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
                Log.w(TAG, "Unable to schedule notification listener watchdog")
            }
        }

        private fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        }
    }
}
