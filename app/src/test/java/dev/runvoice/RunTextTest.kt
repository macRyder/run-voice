package dev.runvoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunTextTest {
    private fun parse(vararg lines: String) = RunText.parse(lines.toList())

    /** The format Google Health 5.13.1 uses. */
    @Test fun readsRealGoogleHealthText() {
        assertEquals(RunStats(0.0, 3_000, 88), parse("Run in progress", "0 km • 88 BPM • 00:03"))
        assertEquals(RunStats(50.0, 21_000, 120), parse("Run in progress", "0.05 km • 120 BPM • 00:21"))
    }

    @Test fun readsLongRunsMilesAndDecimalCommas() {
        assertEquals(RunStats(10_500.0, 3_723_000, 148), parse("10,5 km • 148 BPM • 1:02:03"))
        assertEquals(3218.688, parse("2 mi • 148 BPM • 18:00")!!.metres, 0.001)
    }

    @Test fun copesWithoutHeartRateOrDistance() {
        assertEquals(RunStats(1200.0, 400_000, null), parse("1.2 km • -- BPM • 06:40"))
        assertEquals(RunStats(0.0, 400_000, 120), parse("120 BPM • 06:40"))
        // Seen on the phone: the distance vanished near the end of a run.
        assertEquals(RunStats(5020.0, 1_600_000, 140), RunText.parse(listOf("Run in progress", "140 BPM • 26:40"), 5020.0))
    }

    @Test fun otherNotificationsAreNotRuns() {
        assertNull(parse("Connected GPS is running"))
        assertNull(parse("Google Health", "You ran 5 km at 5:17 /km"))
        assertNull(parse("Bedtime reminder", "Wind down at 10:30 PM"))
    }
}
