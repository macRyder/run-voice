package dev.runvoice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import java.io.File

/**
 * Speaks the run Google Health is showing. It saves and uploads nothing.
 *
 * It has to be a visible service: Android 17 mutes background speech from anything else.
 */
class RunService : Service() {
    private lateinit var announcer: Announcer
    private lateinit var voice: Voice
    private lateinit var wakeLock: PowerManager.WakeLock
    private var latest = RunStats(0.0, 0, null)
    private var running = false
    private var ending = false
    private var updates = 0
    private var shownAt = 0L
    private var loggedMinute = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START -> if (!running) begin()
            SPEAK -> if (running) say(announcer.sayNow(latest)) else stopSelf()
            else -> {
                GoogleHealth.silenced = GoogleHealth.run != null
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        startForeground(RUN_ID, notification("Listening to Google Health"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        withdrawOffer(this)
        running = true
        announcer = Announcer(Settings(this).plan)
        voice = Voice(this)
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RunVoice:speak")
        runCatching { logFile(this).writeText("Run Voice log\n") }
        say("Run Voice on.")
        GoogleHealth.onChange = ::changed
        changed()
    }

    private fun changed() {
        if (ending) return
        val run = GoogleHealth.run
        if (run == null) {
            // Act now, never on a timer: with the screen off, OnePlus phones freeze this app
            // seconds after each Google Health update and a timer would not fire.
            finish()
            return
        }
        latest = run
        updates++
        announcer.update(run)?.let(::say)

        val now = SystemClock.elapsedRealtime()
        if (now - shownAt >= 5_000) {
            shownAt = now
            getSystemService(NotificationManager::class.java).notify(RUN_ID, notification(GoogleHealth.shownText))
        }
        val minute = run.elapsedMs / 60_000
        if (minute != loggedMinute) {
            loggedMinute = minute
            write("$updates updates. Google Health shows: ${GoogleHealth.shownText}")
        }
    }

    private fun say(words: String) {
        // Keep the phone awake long enough to finish the sentence with the screen off.
        wakeLock.acquire(20_000)
        voice.say(words)
        write("SAID $words")
    }

    private fun finish() {
        ending = true
        if (latest.metres > 50) say(announcer.finish(latest))
        voice.afterSpeaking { stopSelf() }
    }

    override fun onDestroy() {
        if (running) {
            GoogleHealth.onChange = null
            voice.close()
            if (wakeLock.isHeld) wakeLock.release()
        }
        running = false
        super.onDestroy()
    }

    private fun write(line: String) {
        runCatching { logFile(this).appendText(line + "\n") }
    }

    private fun notification(text: String): Notification {
        createChannels(this)
        fun action(name: String, code: Int, title: String): Notification.Action {
            val intent = Intent(this, RunService::class.java).setAction(name)
            val pending = PendingIntent.getService(this, code, intent, PendingIntent.FLAG_IMMUTABLE)
            return Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_voice), title, pending).build()
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = Notification.Builder(this, "run")
            .setSmallIcon(R.drawable.ic_voice)
            .setContentTitle("Speaking your run")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(action(SPEAK, 10, "Say it now"))
            .addAction(action(STOP, 11, "Stop"))
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return builder.build()
    }

    companion object {
        const val START = "dev.runvoice.START"
        const val SPEAK = "dev.runvoice.SPEAK"
        const val STOP = "dev.runvoice.STOP"
        private const val RUN_ID = 1
        private const val OFFER_ID = 2

        fun logFile(context: Context) = File(context.filesDir, "last-run.txt")

        /** Starts speaking, or asks for a tap if Android won't let the app start on its own. */
        fun startFor(context: Context) {
            val start = Intent(context, RunService::class.java).setAction(START)
            // Allowed on Android 17 while the notification reader is connected. A refusal throws.
            if (runCatching { context.startForegroundService(start) }.isSuccess) return
            createChannels(context)
            val tap = PendingIntent.getForegroundService(context, 1, start, PendingIntent.FLAG_IMMUTABLE)
            context.getSystemService(NotificationManager::class.java).notify(
                OFFER_ID,
                Notification.Builder(context, "offer")
                    .setSmallIcon(R.drawable.ic_voice)
                    .setContentTitle("Google Health is tracking a workout")
                    .setContentText("Tap to hear it in your headphones")
                    .setContentIntent(tap)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .build(),
            )
        }

        fun withdrawOffer(context: Context) =
            context.getSystemService(NotificationManager::class.java).cancel(OFFER_ID)

        private fun createChannels(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannels(
                listOf(
                    NotificationChannel("run", "Run in progress", NotificationManager.IMPORTANCE_LOW),
                    NotificationChannel("offer", "Run detected", NotificationManager.IMPORTANCE_HIGH),
                ),
            )
        }
    }
}
