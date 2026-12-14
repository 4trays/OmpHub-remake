package id.omphub

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PanelBg = Color(0xFF15181C)
private val RowBg = Color(0xFF1D2228)
private val Muted = Color(0xFF858D98)
private val Red = Color(0xFFFF3B30)

@Composable
fun NotificationBell(onClick: () -> Unit) {
    val unread = NotifCenter.items.value.any { !it.read }
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(PanelBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.NotificationsNone, contentDescription = "Notifikasi", tint = Color.LightGray)
        if (unread) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 9.dp)
                    .size(9.dp).clip(CircleShape).background(Red)
            )
        }
    }
}

private fun iconFor(t: NotifType): Pair<ImageVector, Color> = when (t) {
    NotifType.SUCCESS -> Icons.Default.CheckCircle to Color(0xFF35D49A)
    NotifType.ERROR -> Icons.Default.Error to Red
    NotifType.UPDATE -> Icons.Default.SystemUpdate to Color(0xFFF4B544)
    NotifType.INFO -> Icons.Default.Info to Color(0xFF4FC1FF)
}

@Composable
fun NotificationDialog(onDismiss: () -> Unit) {
    val list by NotifCenter.items
    val uri = LocalUriHandler.current
    val fmt = SimpleDateFormat("d MMM HH:mm", Locale.getDefault())
    DisposableEffect(Unit) { onDispose { NotifCenter.markAllRead() } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = PanelBg,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Notifikasi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (list.any { it.type != NotifType.UPDATE }) {
                        IconButton(onClick = { NotifCenter.clear() }) { Icon(Icons.Default.DeleteSweep, contentDescription = "Hapus semua") }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Tutup") }
                }
                if (list.isEmpty()) {
                    Text("Belum ada notifikasi.", color = Muted, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list.size) { i ->
                            val n = list[i]
                            val link = n.url
                            val (icon, tint) = iconFor(n.type)
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(RowBg)
                                    .then(if (link != null) Modifier.clickable { uri.openUri(link) } else Modifier)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            n.title,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (n.type == NotifType.UPDATE && n.version != null) {
                                            Spacer(Modifier.width(8.dp))
                                            Text("v${n.version}", color = Color(0xFFF4B544), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    if (n.message.isNotBlank()) Text(n.message, color = Muted, fontSize = 12.sp)
                                    Text(fmt.format(Date(n.time)), color = Muted, fontSize = 10.sp)
                                }
                                if (!n.read) {
                                    Box(Modifier.padding(top = 4.dp).size(8.dp).clip(CircleShape).background(Red))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
