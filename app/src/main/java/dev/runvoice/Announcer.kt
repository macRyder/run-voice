package dev.runvoice

import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

data class SpeechPlan(
    val miles: Boolean = false,
    /** Speak every this many kilometres or miles. 0 turns it off. */
    val everyUnits: Double = 1.0,
    /** Speak every this many minutes. 0 turns it off. */
    val everyMinutes: Int = 0,
    val distance: Boolean = true,
    val time: Boolean = true,
    val pace: Boolean = true,
    val averagePace: Boolean = false,
    val heartRate: Boolean = true,
) {
    val unitMetres get() = if (miles) 1609.344 else 1000.0
}

/** Decides when to speak and what to say. */
class Announcer(private val plan: SpeechPlan) {
    private var last = RunStats(0.0, 0, null)
    private var distanceCount = 0
    private var minuteCount = 0

    /** Call on every update. Returns the words to speak, or null to stay quiet. */
    fun update(now: RunStats): String? {
        val stepMetres = plan.everyUnits * plan.unitMetres
        if (stepMetres > 0) {
            // Google Health rounds to 10 m, so allow for 2 miles arriving as 3218.6 of 3218.7 m.
            val count = floor(now.metres / stepMetres + 0.001).toInt()
            if (count > distanceCount) {
                distanceCount = count
                val exact = count * stepMetres
                return speak(now, if (now.metres - exact < 50) exact else now.metres)
            }
        }
        if (plan.everyMinutes > 0) {
            val count = (now.elapsedMs / (plan.everyMinutes * 60_000L)).toInt()
            if (count > minuteCount) {
                minuteCount = count
                // Don't repeat everything right after a distance announcement.
                if (last.elapsedMs == 0L || now.elapsedMs - last.elapsedMs >= 30_000) return speak(now, now.metres)
            }
        }
        return null
    }

    fun sayNow(now: RunStats) = speak(now, now.metres, mark = false)

    fun finish(now: RunStats): String {
        val parts = mutableListOf("Run finished", distanceWords(now.metres), durationWords(now.elapsedMs))
        paceWords(now.elapsedMs, now.metres)?.let { parts += "Average pace $it" }
        return parts.joinToString(". ") + "."
    }

    private fun speak(now: RunStats, spokenMetres: Double, mark: Boolean = true): String {
        val parts = mutableListOf<String>()
        if (plan.distance) parts += distanceWords(spokenMetres)
        if (plan.time) parts += "Time ${durationWords(now.elapsedMs)}"
        if (plan.pace) recentPace(now)?.let { parts += "Pace $it" }
        if (plan.averagePace) paceWords(now.elapsedMs, now.metres)?.let { parts += "Average pace $it" }
        if (plan.heartRate) parts += now.heartRate?.let { "Heart rate $it" } ?: "No heart rate"
        if (mark) last = now
        return parts.joinToString(". ") + "."
    }

    /** Pace since the last announcement, or the average if too little ground was covered since. */
    private fun recentPace(now: RunStats): String? {
        val metres = now.metres - last.metres
        return if (metres < 200) {
            paceWords(now.elapsedMs, now.metres)
        } else {
            paceWords(now.elapsedMs - last.elapsedMs, metres)
        }
    }

    private fun distanceWords(metres: Double): String {
        val value = String.format(Locale.US, "%.2f", metres / plan.unitMetres).trimEnd('0').trimEnd('.')
        val unit = if (plan.miles) "mile" else "kilometre"
        return "$value $unit" + if (value == "1") "" else "s"
    }

    private fun paceWords(ms: Long, metres: Double): String? {
        if (metres < 50 || ms <= 0) return null
        val seconds = (ms / 1000.0 / (metres / plan.unitMetres)).roundToInt()
        if (seconds > 30 * 60) return null
        val rest = seconds % 60
        return "${count(seconds / 60, "minute")}${if (rest == 0) "" else " $rest"}"
    }

    private fun durationWords(ms: Long): String {
        val total = ms / 1000
        val h = (total / 3600).toInt()
        val m = (total % 3600 / 60).toInt()
        val s = (total % 60).toInt()
        return listOfNotNull(
            count(h, "hour").takeIf { h > 0 },
            count(m, "minute").takeIf { m > 0 },
            count(s, "second").takeIf { s > 0 || total == 0L },
        ).joinToString(" ")
    }

    private fun count(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"
}
