package io.github.kamrul3288.networkinspector.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import io.github.kamrul3288.networkinspector.NetworkInspector
import io.github.kamrul3288.networkinspector.R
import io.github.kamrul3288.networkinspector.data.TransactionStore
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A silent notification summarising the session ("42 calls · 3 failed" + the latest few); tapping it opens
 * the inspector. At most one update a second. Skipped quietly when the app may not post notifications,
 * and off entirely when the host sets `ni_show_notification` to false.
 */
internal class InspectorNotifier(private val context: Context, private val store: TransactionStore) {

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val handler by lazy { Handler(HandlerThread("network-inspector-notify").apply { start() }.looper) }
    private val scheduled = AtomicBoolean(false)

    fun attach() {
        if (!context.resources.getBoolean(R.bool.ni_show_notification)) return
        store.addListener {
            if (scheduled.compareAndSet(false, true)) {
                handler.postDelayed({
                    scheduled.set(false)
                    runCatching { post() }
                }, UPDATE_INTERVAL_MS)
            }
        }
    }

    private fun post() {
        if (!canPost()) return
        val total = store.count()
        if (total == 0) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        val summary = context.resources.getQuantityString(R.plurals.ni_calls_summary, total, total, store.failedCount())
        val style = Notification.InboxStyle().setSummaryText(summary)
        store.summaries(limit = LINES).forEach { s ->
            val status = when {
                s.error != null -> "ERR"
                s.responseCode == null -> "…"
                else -> s.responseCode.toString()
            }
            style.addLine("$status  ${s.method} ${s.path}")
        }
        val open = PendingIntent.getActivity(
            context, 0, NetworkInspector.launchIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = builder()
            .setSmallIcon(R.drawable.ni_ic_shortcut)
            .setContentTitle(context.getString(R.string.ni_title))
            .setContentText(summary)
            .setStyle(style)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun builder(): Notification.Builder =
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID, context.getString(R.string.ni_notification_channel), NotificationManager.IMPORTANCE_LOW,
                ).apply { setShowBadge(false) },
            )
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context).setPriority(Notification.PRIORITY_LOW)
        }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return Build.VERSION.SDK_INT < 24 || manager.areNotificationsEnabled()
    }

    private companion object {
        const val CHANNEL_ID = "network_inspector"
        const val NOTIFICATION_ID = 0x4E1
        const val UPDATE_INTERVAL_MS = 1_000L
        const val LINES = 5
    }
}
