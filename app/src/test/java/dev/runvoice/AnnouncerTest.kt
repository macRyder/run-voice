package dev.runvoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnnouncerTest {
    @Test fun speaksEachKilometreOnce() {
        val a = Announcer(SpeechPlan())
        assertNull(a.update(RunStats(990.0, 327_000, 150)))
        assertEquals(
            "1 kilometre. Time 5 minutes 30 seconds. Pace 5 minutes 30. Heart rate 152.",
            a.update(RunStats(1000.0, 330_000, 152)),
        )
        assertNull(a.update(RunStats(1000.0, 331_000, 152)))
        assertEquals(
            "2 kilometres. Time 10 minutes 30 seconds. Pace 5 minutes. Heart rate 160.",
            a.update(RunStats(2000.0, 630_000, 160)),
        )
    }

    @Test fun minuteAnnouncementsStayQuietJustAfterADistanceOne() {
        val a = Announcer(SpeechPlan(everyMinutes = 5, pace = false))
        a.update(RunStats(1000.0, 290_000, null))
        assertNull(a.update(RunStats(1030.0, 300_000, null)))
        assertEquals("1.95 kilometres. Time 10 minutes. No heart rate.", a.update(RunStats(1950.0, 600_000, null)))
    }

    @Test fun aLateStartSpeaksTheRealDistance() {
        val a = Announcer(SpeechPlan(time = false, heartRate = false))
        assertEquals("3.42 kilometres. Pace 5 minutes.", a.update(RunStats(3420.0, 1_026_000, 150)))
        assertNull(a.update(RunStats(3990.0, 1_197_000, 150)))
        assertEquals("4 kilometres. Pace 5 minutes.", a.update(RunStats(4000.0, 1_200_000, 150)))
    }

    @Test fun milesAreSpokenOnTime() {
        val a = Announcer(SpeechPlan(miles = true, time = false, heartRate = false))
        assertEquals("1 mile. Pace 9 minutes.", a.update(RunStats(1609.344, 540_000, null)))
        assertEquals("2 miles. Pace 8 minutes 30.", a.update(RunStats(3218.688, 1_050_000, null)))
    }

    @Test fun finish() = assertEquals(
        "Run finished. 5 kilometres. 1 hour 1 second. Average pace 12 minutes.",
        Announcer(SpeechPlan()).finish(RunStats(5000.0, 3_601_000, null)),
    )
}
