package dev.runvoice

/** The numbers Google Health shows for a run in progress, such as "0.05 km • 94 BPM • 01:04". */
data class RunStats(val metres: Double, val elapsedMs: Long, val heartRate: Int?)

object RunText {
    private const val METRES_PER_MILE = 1609.344

    private val distance = Regex(
        """(?<![\d.,:/])(\d{1,3}(?:[.,]\d{1,3})?)\s*(km|mi|miles?)\b(?!\s*/)""", RegexOption.IGNORE_CASE,
    )
    // Not a pace ("5:17 /km") and not a time of day ("7:32 AM").
    private val clock = Regex(
        """(?<![\d:.])(?:(\d{1,2}):)?(\d{1,2}):([0-5]\d)(?![\d:])(?!\s*(?:min)?\s*/)(?!\s*[ap]\.?m\b)""",
        RegexOption.IGNORE_CASE,
    )
    private val bpm = Regex("""(?<!\d)(\d{2,3})\s*bpm\b""", RegexOption.IGNORE_CASE)

    /**
     * Null unless the text has a running clock, which only a workout in progress does.
     * Google Health sometimes drops the distance for a moment, so [lastMetres] stands in for it.
     */
    fun parse(lines: List<String>, lastMetres: Double = 0.0): RunStats? {
        val text = lines.joinToString("\n")
        val (h, m, s) = clock.find(text)?.destructured ?: return null
        val seconds = (h.ifEmpty { "0" }.toLong() * 60 + m.toLong()) * 60 + s.toLong()
        val metres = distance.find(text)?.destructured?.let { (number, unit) ->
            number.replace(',', '.').toDouble() * if (unit.equals("km", ignoreCase = true)) 1000.0 else METRES_PER_MILE
        }
        return RunStats(metres ?: lastMetres, seconds * 1000, bpm.find(text)?.groupValues?.get(1)?.toInt())
    }
}
