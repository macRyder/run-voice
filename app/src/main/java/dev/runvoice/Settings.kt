package dev.runvoice

import android.content.Context
import android.content.SharedPreferences

class Settings(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var plan: SpeechPlan
        get() {
            val d = SpeechPlan()
            return SpeechPlan(
                miles = store.getBoolean("miles", d.miles),
                everyUnits = store.getFloat("everyUnits", d.everyUnits.toFloat()).toDouble(),
                everyMinutes = store.getInt("everyMinutes", d.everyMinutes),
                distance = store.getBoolean("distance", d.distance),
                time = store.getBoolean("time", d.time),
                pace = store.getBoolean("pace", d.pace),
                averagePace = store.getBoolean("averagePace", d.averagePace),
                heartRate = store.getBoolean("heartRate", d.heartRate),
            )
        }
        set(p) = store.edit {
            putBoolean("miles", p.miles)
            putFloat("everyUnits", p.everyUnits.toFloat())
            putInt("everyMinutes", p.everyMinutes)
            putBoolean("distance", p.distance)
            putBoolean("time", p.time)
            putBoolean("pace", p.pace)
            putBoolean("averagePace", p.averagePace)
            putBoolean("heartRate", p.heartRate)
        }

    private fun SharedPreferences.edit(change: SharedPreferences.Editor.() -> Unit) = edit().apply(change).apply()
}
