package id.omphub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SetupService : Service() {
    companion object {
        private const val CHANNEL = "omphub_setup"
        private const val PROGRESS_ID = 2
        private const val RESULT_ID = 3
        private val PCT = Regex("""unduh\s+(\d+)%""")

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, SetupService::class.java))
        }
    }

    private data class Snap(val title: String, val text: String, val pct: Int?)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wake: PowerManager.WakeLock? = null
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        ServiceCompat.startForeground(
            this, PROGRESS_ID,
            build(Snap("Menyiapkan OmpHub", "Memulai…", null)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        if (wake == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "omphub:setup").apply { acquire(3 * 60 * 60 * 1000L) }
        }
        if (job == null) job = scope.launch { watch() }
        return START_NOT_STICKY
    }

    private suspend fun watch() {
        val nm = getSystemService(NotificationManager::class.java)
        val updates = scope.launch {
            Controller.setupLog.lines.map { parse(it) }.distinctUntilChanged().collect {
                nm.notify(PROGRESS_ID, build(it))
            }
        }
        Controller.setupBusy.first { !it }
        delay(400)
        updates.cancel()
        val lines = Controller.setupLog.lines.value
        val tail = lines.drop(lines.indexOfLast { it.startsWith("( ") }.coerceAtLeast(0))
        val error = tail.lastOrNull { it.startsWith("[ERROR]") }
        val ok = tail.lastOrNull { it.startsWith("[Sukses]") }
        val name = tail.firstOrNull { it.startsWith("( ") }?.removePrefix("( ")?.removeSuffix(" )") ?: "Setup"
        if (error != null) NotifCenter.add(NotifType.ERROR, "$name gagal", error.substringAfter("] "))
        else if (ok != null) NotifCenter.add(NotifType.SUCCESS, "$name berhasil", ok.substringAfter("] "))
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (!AppToast.hostActive && (error != null || ok != null)) {
            nm.notify(RESULT_ID, result(if (error != null) "Unduhan gagal" else "Unduhan selesai", (error ?: ok).orEmpty().substringAfter("] ")))
        }
        stopSelf()
    }

    private fun parse(lines: List<String>): Snap {
        val title = lines.lastOrNull { it.startsWith("( ") }?.removePrefix("( ")?.removeSuffix(" )") ?: "Menyiapkan OmpHub"
        val last = lines.lastOrNull { it.isNotBlank() }?.trim().orEmpty()
        val pct = PCT.find(last)?.groupValues?.get(1)?.toIntOrNull()
        return Snap(title, if (pct != null) "Mengunduh · $pct%" else last, pct)
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun build(s: Snap): Notification {
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(s.title)
            .setContentText(s.text)
            .setContentIntent(openIntent())
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
        if (s.pct != null) b.setProgress(100, s.pct, false) else b.setProgress(0, 0, true)
        return b.build()
    }

    private fun result(title: String, text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent())
            .setAutoCancel(true)
            .build()

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Unduhan", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        scope.cancel()
        super.onDestroy()
    }
}
