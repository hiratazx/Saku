package com.saku.finance.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.saku.finance.notification.NotificationAccess
import com.saku.finance.notification.PaymentNotificationListenerService
import com.saku.finance.ui.theme.LocalSakuColors

@Composable
fun AutoDetectSettingsCard(
    autoDetectEnabled: Boolean,
    pendingCount: Int,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sakuColors = LocalSakuColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var listenerEnabled by remember { mutableStateOf(NotificationAccess.isListenerEnabled(context)) }
    var notificationsEnabled by remember {
        mutableStateOf(NotificationAccess.hasConfirmationNotifications(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = NotificationAccess.isListenerEnabled(context)
                notificationsEnabled = NotificationAccess.hasConfirmationNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        notificationsEnabled = NotificationAccess.hasConfirmationNotifications(context)
        if (!NotificationAccess.isListenerEnabled(context)) {
            NotificationAccess.openListenerSettings(context)
        }
    }

    fun requestNotificationsOrListenerAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationAccess.hasConfirmationNotifications(context)
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!NotificationAccess.isListenerEnabled(context)) {
            NotificationAccess.openListenerSettings(context)
        } else {
            NotificationAccess.openAppNotificationSettings(context)
        }
    }

    SakuCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Deteksi Pembayaran Otomatis",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Baca notifikasi pembayaran bank/e-wallet, tebak kategori, lalu minta konfirmasi sebelum disimpan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = sakuColors.mutedText
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = autoDetectEnabled,
                onCheckedChange = { enabled ->
                    onEnabledChange(enabled)
                    if (enabled &&
                        (!NotificationAccess.isListenerEnabled(context) ||
                            !NotificationAccess.hasConfirmationNotifications(context))
                    ) {
                        requestNotificationsOrListenerAccess()
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        AccessStatusRow(
            label = "Akses baca notifikasi",
            granted = listenerEnabled,
            onOpenSettings = { NotificationAccess.openListenerSettings(context) }
        )
        Spacer(modifier = Modifier.height(6.dp))
        AccessStatusRow(
            label = "Notifikasi konfirmasi",
            granted = notificationsEnabled,
            onOpenSettings = { requestNotificationsOrListenerAccess() }
        )

        if (pendingCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "$pendingCount transaksi menunggu konfirmasi di Ringkasan.",
                style = MaterialTheme.typography.labelMedium,
                color = sakuColors.warning
            )
        }

        if (autoDetectEnabled && listenerEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Jika deteksi berhenti setelah beberapa jam atau setelah aplikasi " +
                    "dihentikan paksa, sambungkan ulang tanpa reboot.",
                style = MaterialTheme.typography.bodySmall,
                color = sakuColors.mutedText
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        PaymentNotificationListenerService.forceRebind(context)
                        Toast.makeText(
                            context,
                            "Koneksi deteksi disegarkan.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text(
                        text = "Sambungkan ulang deteksi",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Notifikasi hanya diproses di perangkat ini dan tidak diunggah ke server.",
            style = MaterialTheme.typography.bodySmall,
            color = sakuColors.mutedText
        )
    }
}

@Composable
private fun AccessStatusRow(
    label: String,
    granted: Boolean,
    onOpenSettings: () -> Unit
) {
    val sakuColors = LocalSakuColors.current
    val statusColor = if (granted) sakuColors.income else sakuColors.expense

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(statusColor)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (granted) "Aktif" else "Belum aktif",
            style = MaterialTheme.typography.labelMedium,
            color = statusColor
        )
        if (!granted) {
            TextButton(onClick = onOpenSettings) {
                Text("Buka", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
