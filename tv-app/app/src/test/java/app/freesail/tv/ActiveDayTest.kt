package app.freesail.tv

import app.freesail.tv.data.activeMarkDue
import app.freesail.tv.data.utcDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The daily active count is sent at most once per UTC day (roadmap PR 12). */
class ActiveDayTest {
    private val iso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX", java.util.Locale.US)
    private fun at(s: String) = iso.parse(s)!!.time

    @Test fun daysAreUtcLikeTheServer() {
        assertEquals("2026-12-17", utcDay(at("2026-12-17T23:59:59Z")))
        assertEquals("2026-12-18", utcDay(at("2026-12-18T00:00:00Z")))
        // Evening in New York is already the next day in UTC.
        assertEquals("2026-12-18", utcDay(at("2026-12-17T20:30:00-05:00")))
    }

    @Test fun onceADay() {
        assertTrue(activeMarkDue(null, "2026-12-17"))          // never sent
        assertFalse(activeMarkDue("2026-12-17", "2026-12-17")) // already sent today
        assertTrue(activeMarkDue("2026-12-17", "2026-12-18"))  // a new day
    }
}
