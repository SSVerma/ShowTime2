package com.ssverma.feature.tv.domain.cache

import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private data class SeriesHeatmapCacheKey(
    val tvShowId: Int,
    val includesAllSeasons: Boolean
)

private data class CachedSeriesHeatmapEntry(
    val heatmap: SeriesRatingHeatmap,
    val cachedAtMillis: Long
)

@Singleton
class SeriesHeatmapCache(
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
    private val entries = LinkedHashMap<SeriesHeatmapCacheKey, CachedSeriesHeatmapEntry>(
        maxEntries,
        0.75f,
        true
    )

    fun get(
        tvShowId: Int,
        requiresAllSeasons: Boolean
    ): SeriesRatingHeatmap? {
        synchronized(lock) {
            val fullKey = SeriesHeatmapCacheKey(tvShowId = tvShowId, includesAllSeasons = true)
            val fullEntry = getValidEntryLocked(fullKey)
            if (fullEntry != null) {
                return fullEntry.heatmap
            }

            if (requiresAllSeasons) {
                return null
            }

            val partialKey = SeriesHeatmapCacheKey(tvShowId = tvShowId, includesAllSeasons = false)
            return getValidEntryLocked(partialKey)?.heatmap
        }
    }

    fun put(
        tvShowId: Int,
        includesAllSeasons: Boolean,
        heatmap: SeriesRatingHeatmap
    ) {
        synchronized(lock) {
            val key = SeriesHeatmapCacheKey(
                tvShowId = tvShowId,
                includesAllSeasons = includesAllSeasons
            )
            entries[key] = CachedSeriesHeatmapEntry(
                heatmap = heatmap,
                cachedAtMillis = clockMillis()
            )
            if (includesAllSeasons) {
                entries.remove(
                    SeriesHeatmapCacheKey(tvShowId = tvShowId, includesAllSeasons = false)
                )
            }
            trimOverflowLocked()
        }
    }

    private fun getValidEntryLocked(key: SeriesHeatmapCacheKey): CachedSeriesHeatmapEntry? {
        val entry = entries[key] ?: return null
        val isExpired = clockMillis() - entry.cachedAtMillis > ttlMillis
        if (isExpired) {
            entries.remove(key)
            return null
        }
        return entry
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
        const val DEFAULT_MAX_ENTRIES = 30
        val DEFAULT_TTL_MILLIS = TimeUnit.HOURS.toMillis(6)
    }
}
