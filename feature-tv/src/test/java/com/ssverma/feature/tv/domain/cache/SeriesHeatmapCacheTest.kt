package com.ssverma.feature.tv.domain.cache

import com.google.common.truth.Truth.assertThat
import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import org.junit.Test

class SeriesHeatmapCacheTest {

    @Test
    fun `get returns null on miss and returns cached heatmap on hit`() {
        val cache = SeriesHeatmapCache()
        val heatmap = fakeHeatmap(totalRegularSeasons = 4, hasMoreSeasons = false)

        assertThat(cache.get(tvShowId = 1, requiresAllSeasons = false)).isNull()

        cache.put(tvShowId = 1, includesAllSeasons = true, heatmap = heatmap)

        assertThat(cache.get(tvShowId = 1, requiresAllSeasons = false)).isEqualTo(heatmap)
        assertThat(cache.get(tvShowId = 1, requiresAllSeasons = true)).isEqualTo(heatmap)
    }

    @Test
    fun `partial cache entry does not satisfy full season request and full replaces partial`() {
        val cache = SeriesHeatmapCache()
        val partialHeatmap = fakeHeatmap(totalRegularSeasons = 10, hasMoreSeasons = true)
        val fullHeatmap = fakeHeatmap(totalRegularSeasons = 10, hasMoreSeasons = false)

        cache.put(tvShowId = 10, includesAllSeasons = false, heatmap = partialHeatmap)

        assertThat(cache.get(tvShowId = 10, requiresAllSeasons = false)).isEqualTo(partialHeatmap)
        assertThat(cache.get(tvShowId = 10, requiresAllSeasons = true)).isNull()

        cache.put(tvShowId = 10, includesAllSeasons = true, heatmap = fullHeatmap)

        assertThat(cache.get(tvShowId = 10, requiresAllSeasons = false)).isEqualTo(fullHeatmap)
        assertThat(cache.get(tvShowId = 10, requiresAllSeasons = true)).isEqualTo(fullHeatmap)
    }

    @Test
    fun `expired entries are evicted and return null`() {
        var nowMillis = 1_000L
        val cache = SeriesHeatmapCache(
            maxEntries = 5,
            ttlMillis = 5_000L,
            clockMillis = { nowMillis }
        )
        val heatmap = fakeHeatmap(totalRegularSeasons = 2, hasMoreSeasons = false)

        cache.put(tvShowId = 7, includesAllSeasons = true, heatmap = heatmap)
        assertThat(cache.get(tvShowId = 7, requiresAllSeasons = false)).isEqualTo(heatmap)

        nowMillis = 6_001L
        assertThat(cache.get(tvShowId = 7, requiresAllSeasons = false)).isNull()
    }

    @Test
    fun `cache evicts least recently used entry when maxEntries is exceeded`() {
        val cache = SeriesHeatmapCache(maxEntries = 2, ttlMillis = 60_000L)
        val heatmapOne = fakeHeatmap(totalRegularSeasons = 1, hasMoreSeasons = false)
        val heatmapTwo = fakeHeatmap(totalRegularSeasons = 2, hasMoreSeasons = false)
        val heatmapThree = fakeHeatmap(totalRegularSeasons = 3, hasMoreSeasons = false)

        cache.put(tvShowId = 1, includesAllSeasons = true, heatmap = heatmapOne)
        cache.put(tvShowId = 2, includesAllSeasons = true, heatmap = heatmapTwo)
        // Touch show 1 so show 2 becomes least recently used
        assertThat(cache.get(tvShowId = 1, requiresAllSeasons = false)).isEqualTo(heatmapOne)

        cache.put(tvShowId = 3, includesAllSeasons = true, heatmap = heatmapThree)

        assertThat(cache.get(tvShowId = 1, requiresAllSeasons = false)).isEqualTo(heatmapOne)
        assertThat(cache.get(tvShowId = 2, requiresAllSeasons = false)).isNull()
        assertThat(cache.get(tvShowId = 3, requiresAllSeasons = false)).isEqualTo(heatmapThree)
    }

    private fun fakeHeatmap(
        totalRegularSeasons: Int,
        hasMoreSeasons: Boolean
    ): SeriesRatingHeatmap {
        return SeriesRatingHeatmap(
            seasons = emptyList(),
            maxEpisodeCount = 0,
            overallAverage = null,
            formattedOverallAverage = "",
            ratedEpisodeCount = 0,
            totalEpisodeCount = 0,
            highestRatedEpisode = null,
            topSeason = null,
            totalRegularSeasons = totalRegularSeasons,
            hasMoreSeasons = hasMoreSeasons
        )
    }
}
