package com.ssverma.shared.data.mapper

import com.ssverma.api.service.tmdb.response.RemoteTvEpisode
import com.ssverma.api.service.tmdb.response.RemoteTvShow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvShowMapperRuntimeTest {

    private val mapper = TvShowMapper()

    private fun episodeWithRuntime(runtime: Int?): RemoteTvEpisode {
        return RemoteTvEpisode(
            id = 1,
            title = "Pilot",
            posterPath = null,
            overview = null,
            airDate = "2026-12-01",
            episodeNumber = 1,
            seasonNumber = 1,
            voteAvg = 8.0f,
            voteCount = 12,
            credit = null,
            guestStars = null,
            imagePayload = null,
            videoPayload = null,
            runtime = runtime
        )
    }

    private fun showWithRuntimes(
        episodeRunTime: List<Int>?,
        lastEpisodeRuntime: Int? = null,
        nextEpisodeRuntime: Int? = null
    ): RemoteTvShow {
        return RemoteTvShow(
            id = 99,
            backdropPath = null,
            posterPath = null,
            title = "Test Series",
            tagline = null,
            overview = null,
            status = "Returning Series",
            voteAvg = 8.1f,
            voteCount = 50,
            firstAirDate = "2026-01-01",
            popularity = 20f,
            originalLanguage = "en",
            seasonCount = 1,
            episodeCount = 8,
            credit = null,
            keywordPayload = null,
            imagePayload = null,
            videoPayload = null,
            genres = null,
            reviews = null,
            similarTvShows = null,
            recommendations = null,
            seasons = null,
            watchProviders = null,
            nextEpisodeToAir = nextEpisodeRuntime?.let { episodeWithRuntime(it) },
            lastEpisodeToAir = lastEpisodeRuntime?.let { episodeWithRuntime(it) },
            episodeRunTime = episodeRunTime
        )
    }

    @Test
    fun `averages positive values from episodeRunTime and ignores zeros`() = runTest {
        val result = mapper.map(
            showWithRuntimes(
                episodeRunTime = listOf(40, 0, -5, 50),
                lastEpisodeRuntime = 60
            )
        )

        assertEquals(45, result.episodeRuntimeMinutes)
    }

    @Test
    fun `falls back to lastEpisodeToAir runtime when episodeRunTime is empty`() = runTest {
        val result = mapper.map(
            showWithRuntimes(
                episodeRunTime = emptyList(),
                lastEpisodeRuntime = 38,
                nextEpisodeRuntime = 55
            )
        )

        assertEquals(38, result.episodeRuntimeMinutes)
    }

    @Test
    fun `falls back to nextEpisodeToAir runtime when both episodeRunTime and lastEpisode are missing`() =
        runTest {
            val result = mapper.map(
                showWithRuntimes(
                    episodeRunTime = null,
                    lastEpisodeRuntime = 0,
                    nextEpisodeRuntime = 52
                )
            )

            assertEquals(52, result.episodeRuntimeMinutes)
        }

    @Test
    fun `returns null when no positive runtime is available`() = runTest {
        val result = mapper.map(
            showWithRuntimes(
                episodeRunTime = listOf(0),
                lastEpisodeRuntime = null,
                nextEpisodeRuntime = null
            )
        )

        assertNull(result.episodeRuntimeMinutes)
    }
}
