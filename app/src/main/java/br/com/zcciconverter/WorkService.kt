package br.com.zcciconverter

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/** Mantém o processo vivo, com notificação, enquanto há trabalho. */
class WorkService : Service() {
    private var lock: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, notification(this, "Processando...", 0))
        if (lock == null) lock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zcci:work").apply { acquire(6 * 60 * 60 * 1000L) }
        if (!Job.busy) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        lock?.let { if (it.isHeld) it.release() }
        stopForeground(true)
        super.onDestroy()
    }

    companion object {
        // canal via reflexão: o SDK usado na compilação é anterior ao Android 8
        fun notification(c: Context, text: String, percent: Int): Notification {
            val manager = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val type = Class.forName("android.app.NotificationChannel")
            val channel = type.getConstructor(String::class.java, CharSequence::class.java, Int::class.javaPrimitiveType)
                .newInstance("work", "Progresso", 2)
            NotificationManager::class.java.getMethod("createNotificationChannel", type).invoke(manager, channel)
            val b = Notification.Builder(c)
            Notification.Builder::class.java.getMethod("setChannelId", String::class.java).invoke(b, "work")
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), 0x04000000)
            return b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("ZCCI Converter")
                .setContentText(text).setProgress(100, percent, false).setOnlyAlertOnce(true)
                .setOngoing(true).setContentIntent(open).build()
        }

        fun update(c: Context, text: String, percent: Int) {
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(1, notification(c, text, percent))
        }
    }
}

/** Estado do trabalho, independente da tela. */
object Job {
    @Volatile var busy = false
    @Volatile var cancel = false
    var message = "Escolha um arquivo ou uma pasta."
    var percent = 0
    var screen: MainActivity? = null
    fun checkCancel() { if (cancel) throw java.util.concurrent.CancellationException("cancelado") }
}
