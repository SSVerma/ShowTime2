package com.ssverma.feature.library.ui.calendar.cache

import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private data class CachedTvScheduleEntry(
    val hint: TvScheduleHint,
    val cachedAtMillis: Long
)

/**
 * Thread-safe, bounded LRU + TTL in-memory cache for TMDB upcoming TV schedule hints.
 * Shared across visits to Release Calendar so reopening the screen within the TTL window
 * requires zero redundant TMDB API calls.
 */
@Singleton
class TvScheduleHintCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val clockMillis: () -> Long = System::currentTimeMillis
) {
    @Inject
    constructor() : this(
        maxEntries = DEFAULT_MAX_ENTRIES,
        ttlMillis = DEFAULT_TTL_MILLIS,
        clockMillis = System::currentTimeMillis
    )

    private val lock = Any()
    private val entries = LinkedHashMap<Int, CachedTvScheduleEntry>(
        maxEntries,
        0.75f,
        true
    )

    fun get(showId: Int): TvScheduleHint? {
        synchronized(lock) {
            val entry = entries[showId] ?: return null
            if (isExpired(entry)) {
                entries.remove(showId)
                return null
            }
            return entry.hint
        }
    }

    fun put(hint: TvScheduleHint) {
        synchronized(lock) {
            entries[hint.showId] = CachedTvScheduleEntry(
                hint = hint,
                cachedAtMillis = clockMillis()
            )
            trimOverflowLocked()
        }
    }

    fun snapshot(): Map<Int, TvScheduleHint> {
        synchronized(lock) {
            val expiredKeys = entries.entries
                .filter { entry -> isExpired(entry.value) }
                .map { entry -> entry.key }
            for (key in expiredKeys) {
                entries.remove(key)
            }
            return entries.mapValues { entry -> entry.value.hint }
        }
    }

    private fun isExpired(entry: CachedTvScheduleEntry): Boolean {
        return clockMillis() - entry.cachedAtMillis > ttlMillis
    }

    private fun trimOverflowLocked() {
        while (entries.size > maxEntries) {
            val iterator = entries.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            } else {
                break
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 40
        val DEFAULT_TTL_MILLIS = TimeUnit.HOURS.toMillis(6)
    }
}
