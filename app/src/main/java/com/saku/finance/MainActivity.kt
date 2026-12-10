package com.saku.finance

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saku.finance.domain.model.ThemeMode
import com.saku.finance.domain.util.FinanceCalculator
import com.saku.finance.notification.ListenerWatchdogJobService
import com.saku.finance.notification.PaymentNotificationListenerService
import com.saku.finance.notification.PendingNotificationContract
import com.saku.finance.ui.SakuApp
import com.saku.finance.ui.SakuViewModel
import com.saku.finance.ui.theme.SakuTheme

class MainActivity : ComponentActivity() {
    private val pendingEditId = mutableStateOf<Long?>(null)
    private val showPendingReviewRequest = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleNotificationIntent(intent)

        val app = application as SakuApplication
        val factory = SakuViewModel.Factory(app.repository, app.preferences, app.backupManager)

        setContent {
            val viewModel: SakuViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val isDark = when (uiState.themeMode) {
                ThemeMode.AMOLED_DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            SideEffect {
                FinanceCalculator.setRegionalPreferences(
                    currencyCode = uiState.currencyCode,
                    languageCode = uiState.languageCode
                )
            }

            SideEffect {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            SakuTheme(themeMode = uiState.themeMode) {
                SakuApp(
                    uiState = uiState,
                    viewModel = viewModel,
                    pendingEditId = pendingEditId.value,
                    showPendingReviewRequest = showPendingReviewRequest.value,
                    onPendingEditConsumed = { pendingEditId.value = null },
                    onShowPendingReviewConsumed = { showPendingReviewRequest.value = false }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Android can leave a notification listener unbound after a process death,
        // force-stop, or long idle period. A fresh bind here makes opening Saku a
        // reliable recovery path.
        PaymentNotificationListenerService.forceRebind(this)
        // Access may have been granted or revoked while the app was in the background.
        ListenerWatchdogJobService.sync(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        pendingEditId.value = intent
            ?.getLongExtra(PendingNotificationContract.EXTRA_EDIT_PENDING_ID, -1L)
            ?.takeIf { it > 0L }
        showPendingReviewRequest.value = intent
            ?.getBooleanExtra(PendingNotificationContract.EXTRA_SHOW_PENDING_REVIEW, false)
            ?: false
        // Extras are one-shot. Removing them keeps a configuration change from
        // reopening the editor or review sheet for an already handled tap.
        intent?.removeExtra(PendingNotificationContract.EXTRA_EDIT_PENDING_ID)
        intent?.removeExtra(PendingNotificationContract.EXTRA_SHOW_PENDING_REVIEW)
    }
}
