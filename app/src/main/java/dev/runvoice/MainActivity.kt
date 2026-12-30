package dev.runvoice

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.provider.Settings as PhoneSettings

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settings: Settings
    private lateinit var page: LinearLayout
    private lateinit var status: TextView
    private lateinit var reader: Button
    private lateinit var battery: Button
    private lateinit var notifications: Button
    private var sample: Voice? = null

    private val brightText by lazy {
        val style = obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary))
        style.getColorStateList(0).also { style.recycle() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        settings = Settings(this)
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(24))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(scroll)

        text("Run Voice", 34f, bold = true)
        status = text("", 17f)

        heading("Setup")
        reader = button { startActivity(Intent(PhoneSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        battery = button { keepRunning() }
        notifications = button { allowNotifications() }

        val p = settings.plan
        heading("Speak every")
        choice(DISTANCES.map { it.first }, DISTANCES.indexOfFirst { it.second == p.miles to p.everyUnits }) {
            val (miles, every) = DISTANCES[it].second
            settings.plan = settings.plan.copy(miles = miles, everyUnits = every)
        }
        choice(MINUTES.map { if (it == 0) "No timed updates" else "$it min" }, MINUTES.indexOf(p.everyMinutes)) {
            settings.plan = settings.plan.copy(everyMinutes = MINUTES[it])
        }

        heading("Say")
        check("Distance", p.distance) { copy(distance = it) }
        check("Time", p.time) { copy(time = it) }
        check("Pace since the last update", p.pace) { copy(pace = it) }
        check("Average pace", p.averagePace) { copy(averagePace = it) }
        check("Heart rate", p.heartRate) { copy(heartRate = it) }
        button { hearSample() }.text = "Hear a sample"
        button { showLog() }.text = "Last run log"
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        handler.removeCallbacksAndMessages(null)
        super.onPause()
    }

    override fun onDestroy() {
        sample?.close()
        super.onDestroy()
    }

    private fun refresh() {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(::refresh, 1000)
        val canRead = GoogleHealth.allowed(this)
        status.text = when {
            packageManager.getLaunchIntentForPackage(GoogleHealth.PACKAGE) == null ->
                "Install Google Health first. Run Voice speaks the runs it records."
            !canRead || !keepsRunning() -> "Finish the setup below, then just start a run in Google Health."
            GoogleHealth.onChange != null -> "Speaking your run\n${GoogleHealth.shownText}"
            GoogleHealth.run != null -> "Run found, voice is off\n${GoogleHealth.shownText}"
            else -> "Ready. Start a run in Google Health and the voice starts too."
        }
        reader.text = if (canRead) "✓ Can read Google Health runs" else "1. Allow reading Google Health's run"
        battery.text = if (keepsRunning()) "✓ Keeps speaking with the screen off" else "2. Keep speaking with the screen off"
        notifications.text = if (canNotify()) "✓ Notifications allowed" else "3. Allow notifications"
    }

    private fun keepsRunning() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    // Play Store policy limits this request, but the app is installed directly.
    @SuppressLint("BatteryLife")
    private fun keepRunning() {
        if (keepsRunning()) return
        startActivity(Intent(PhoneSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", packageName, null)))
    }

    private fun canNotify() = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !canNotify()) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun hearSample() {
        val voice = sample ?: Voice(this).also { sample = it }
        val unit = settings.plan.unitMetres
        voice.say(Announcer(settings.plan).sayNow(RunStats(2 * unit, 11 * 60_000L + 4_000, 152)))
    }

    private fun showLog() {
        val log = RunService.logFile(this).takeIf { it.exists() }?.readText() ?: "No run yet."
        AlertDialog.Builder(this)
            .setTitle("Last run log")
            .setMessage(log.takeLast(20_000))
            .setPositiveButton("Close", null)
            .show()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun <T : View> add(view: T, top: Int = 0): T {
        page.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) })
        return view
    }

    private fun text(value: String, size: Float, bold: Boolean = false, top: Int = 0) = add(TextView(this), top).apply {
        text = value
        textSize = size
        // The default label colour is too dim to read outdoors.
        setTextColor(brightText)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun heading(value: String) {
        text(value, 18f, bold = true, top = 24).isAccessibilityHeading = true
    }

    private fun button(onClick: () -> Unit) = add(Button(this), 8).apply {
        isAllCaps = false
        minHeight = dp(52)
        setOnClickListener { onClick() }
    }

    private fun check(label: String, on: Boolean, change: SpeechPlan.(Boolean) -> SpeechPlan) {
        add(CheckBox(this)).apply {
            text = label
            textSize = 16f
            minHeight = dp(48)
            isChecked = on
            setOnCheckedChangeListener { _, checked -> settings.plan = settings.plan.change(checked) }
        }
    }

    private fun choice(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        add(Spinner(this)).apply {
            minimumHeight = dp(48)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(selected.coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = onPick(position)
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
    }

    private companion object {
        val DISTANCES = listOf(
            "1 km" to (false to 1.0),
            "500 m" to (false to 0.5),
            "2 km" to (false to 2.0),
            "1 mile" to (true to 1.0),
            "Half a mile" to (true to 0.5),
            "No distance updates" to (false to 0.0),
        )
        val MINUTES = listOf(0, 1, 2, 5, 10)
    }
}
