package com.ssverma.feature.library.ui.calendar.cache

import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TvScheduleHintCacheTest {

    private var fakeClockMs = 1_000L

    private fun createHint(showId: Int, title: String = "Show $showId"): TvScheduleHint {
        return TvScheduleHint(
            showId = showId,
            title = title,
            posterImageUrl = ""
        )
    }

    @Test
    fun `get returns cached hint before TTL expires and null after expiry`() {
        val cache = TvScheduleHintCache(
            maxEntries = 10,
            ttlMillis = 1_000L,
            clockMillis = { fakeClockMs }
        )

        cache.put(createHint(showId = 1, title = "Severance"))
        assertNotNull(cache.get(1))

        fakeClockMs += 999L
        assertEquals("Severance", cache.get(1)?.title)

        fakeClockMs += 2L
        assertNull(cache.get(1))
    }

    @Test
    fun `evicts least recently used entry when capacity is exceeded`() {
        val cache = TvScheduleHintCache(
            maxEntries = 2,
            ttlMillis = 10_000L,
            clockMillis = { fakeClockMs }
        )

        cache.put(createHint(showId = 1))
        cache.put(createHint(showId = 2))
        // Touch entry 1 so entry 2 becomes least recently used
        cache.get(1)
        cache.put(createHint(showId = 3))

        assertNotNull(cache.get(1))
        assertNull(cache.get(2))
        assertNotNull(cache.get(3))
    }

    @Test
    fun `snapshot excludes expired entries`() {
        val cache = TvScheduleHintCache(
            maxEntries = 10,
            ttlMillis = 1_000L,
            clockMillis = { fakeClockMs }
        )

        cache.put(createHint(showId = 1))
        fakeClockMs += 600L
        cache.put(createHint(showId = 2))
        fakeClockMs += 500L

        val result = cache.snapshot()
        assertEquals(setOf(2), result.keys)
    }
}
