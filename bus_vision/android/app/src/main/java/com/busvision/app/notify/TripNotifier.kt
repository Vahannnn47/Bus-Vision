package com.busvision.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.busvision.app.Config
import com.busvision.app.data.Notif
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Posts the notifications that the backend computed for a chosen route ("board bus 44 now",
 * "next stop: get off", ...). The timeline is scheduled with coroutines (works while the app process is alive).
 * For production use a foreground service + location, WorkManager, or push (FCM).
 */
object TripNotifier {
    private const val CHANNEL_ID = "trip"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    fun start(context: Context, notifs: List<Notif>, speedup: Float = Config.DEMO_SPEEDUP): Boolean {
        val app = context.applicationContext
        ensureChannel(app)
        val enabled = NotificationManagerCompat.from(app).areNotificationsEnabled()
        job?.cancel()
        job = scope.launch {
            var last = 0.0
            notifs.sortedBy { it.offsetS }.forEachIndexed { i, n ->
                val waitMs = ((n.offsetS - last) * 1000.0 / speedup).toLong().coerceAtLeast(0L)
                delay(waitMs)
                last = n.offsetS
                post(app, i, n)
            }
        }
        return enabled
    }

    fun cancel() {
        job?.cancel()
    }

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Trip updates", NotificationManager.IMPORTANCE_HIGH)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun post(ctx: Context, id: Int, n: Notif) {
        val hy = Locale.getDefault().language == "hy"
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(if (hy) n.titleHy else n.title)
            .setContentText(if (hy) n.textHy else n.text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(1000 + id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS permission not granted
        }
    }
}
