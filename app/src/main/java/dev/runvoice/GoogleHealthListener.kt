package dev.runvoice

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

/** The run Google Health is showing right now. Only touched on the main thread. */
object GoogleHealth {
    const val PACKAGE = "com.fitbit.FitbitMobile"

    /** Null when no run is showing. */
    var run: RunStats? = null
    /** The exact text last read, for the log. */
    var shownText = ""
    /** True once the user stopped the voice for this run, so it doesn't start again by itself. */
    var silenced = false
    var onChange: (() -> Unit)? = null

    fun allowed(context: Context): Boolean = context.getSystemService(NotificationManager::class.java)
        .isNotificationListenerAccessGranted(ComponentName(context, GoogleHealthListener::class.java))
}

/** Reads the notification Google Health shows during a run. Every other app's is ignored. */
class GoogleHealthListener : NotificationListenerService() {
    private var runKey: String? = null

    override fun onListenerConnected() {
        runCatching { activeNotifications }.getOrNull()?.forEach(::onNotificationPosted)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val fromGoogleHealth = sbn.packageName == GoogleHealth.PACKAGE && sbn.isOngoing
        if (!fromGoogleHealth && !isTest(sbn)) return
        val lines = textOf(sbn.notification)
        if (!fromGoogleHealth && lines.any { it == "end" }) {
            cancelNotification(sbn.key)
            return
        }
        val sameRun = sbn.key == runKey
        val stats = RunText.parse(lines, GoogleHealth.run?.metres.takeIf { sameRun } ?: 0.0) ?: return

        runKey = sbn.key
        GoogleHealth.run = stats
        GoogleHealth.shownText = lines.joinToString(" | ")
        val listening = GoogleHealth.onChange
        if (listening != null) listening() else if (!GoogleHealth.silenced) RunService.startFor(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, ranking: RankingMap?, reason: Int) {
        if (sbn.key != runKey) return
        // Swiping the notification away does not end the run. The next update brings it back.
        if (reason == REASON_CANCEL || reason == REASON_CANCEL_ALL) return
        runKey = null
        GoogleHealth.run = null
        GoogleHealth.silenced = false
        RunService.withdrawOffer(this)
        GoogleHealth.onChange?.invoke()
    }

    /** Debug builds also accept a pretend run sent from a computer with adb. */
    private fun isTest(sbn: StatusBarNotification) = sbn.packageName == "com.android.shell" &&
        sbn.tag == "runvoice-test" && applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private fun textOf(n: Notification): List<String> {
        // Google Health uses its own layouts, so draw them off screen and read the labels.
        val labels = mutableListOf<String>()
        @Suppress("DEPRECATION")
        for (layout in listOfNotNull(n.contentView, n.bigContentView)) {
            runCatching { collect(layout.apply(this, FrameLayout(this)), labels) }
        }
        return labels.distinct().ifEmpty { plainText(n.extras) }
    }

    private fun collect(view: View, into: MutableList<String>) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView && view.text.isNotBlank()) into += view.text.toString()
        if (view is ViewGroup) for (i in 0 until view.childCount) collect(view.getChildAt(i), into)
    }

    private fun plainText(extras: Bundle): List<String> =
        listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT)
            .mapNotNull { extras.getCharSequence(it)?.toString() }
}
