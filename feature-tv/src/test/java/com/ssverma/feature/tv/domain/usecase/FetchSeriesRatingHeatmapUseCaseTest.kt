package com.ssverma.feature.tv.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.ssverma.feature.tv.domain.cache.SeriesHeatmapCache
import com.ssverma.feature.tv.domain.failure.TvSeasonFailure
import com.ssverma.feature.tv.domain.model.EpisodeRatingTier
import com.ssverma.feature.tv.domain.model.TvSeasonConfig
import com.ssverma.feature.tv.domain.model.classifyEpisodeRatingTier
import com.ssverma.feature.tv.domain.repository.TvShowRepository
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.tv.TvEpisode
import com.ssverma.shared.domain.model.tv.TvSeason
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FetchSeriesRatingHeatmapUseCaseTest {

    private val testDispatcher = StandardTestDispatcher()
    private val tvShowRepository: TvShowRepository = mockk()
    private val seriesHeatmapCache = SeriesHeatmapCache()
    private val useCase = FetchSeriesRatingHeatmapUseCase(
        coroutineDispatcher = testDispatcher,
        tvShowRepository = tvShowRepository,
        seriesHeatmapCache = seriesHeatmapCache
    )

    @Test
    fun `classifyEpisodeRatingTier handles boundaries and unrated episodes`() {
        assertThat(classifyEpisodeRatingTier(voteAvg = 9.0f, voteCount = 12)).isEqualTo(
            EpisodeRatingTier.Masterpiece
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 8.5f, voteCount = 10)).isEqualTo(
            EpisodeRatingTier.Great
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 7.0f, voteCount = 8)).isEqualTo(
            EpisodeRatingTier.Good
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 6.2f, voteCount = 5)).isEqualTo(
            EpisodeRatingTier.Mixed
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 5.1f, voteCount = 4)).isEqualTo(
            EpisodeRatingTier.Low
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 9.8f, voteCount = 0)).isEqualTo(
            EpisodeRatingTier.Unrated
        )
        assertThat(classifyEpisodeRatingTier(voteAvg = 0.0f, voteCount = 5)).isEqualTo(
            EpisodeRatingTier.Unrated
        )
    }

    @Test
    fun `execute filters specials caps initial seasons and exposes hasMoreSeasons`() =
        runTest(testDispatcher) {
            val seasonNumbers = (0..14).toList()
            coEvery { tvShowRepository.fetchTvSeasonDetails(any()) } answers {
                val config = firstArg<TvSeasonConfig>()
                Result.Success(
                    fakeSeason(
                        seasonNumber = config.seasonNumber,
                        episodes = listOf(
                            fakeEpisode(
                                seasonNumber = config.seasonNumber,
                                episodeNumber = 1,
                                voteAvg = 8.0f,
                                voteCount = 10
                            )
                        )
                    )
                )
            }

            val initialResult = useCase(
                SeriesHeatmapParams(
                    tvShowId = 100,
                    regularSeasonNumbers = seasonNumbers
                )
            )

            assertThat(initialResult).isInstanceOf(Result.Success::class.java)
            val initialHeatmap = (initialResult as Result.Success).data
            assertThat(initialHeatmap.seasons).hasSize(8)
            assertThat(initialHeatmap.seasons.size).isEqualTo(SeriesHeatmapParams.DEFAULT_INITIAL_SEASON_LIMIT)
            assertThat(initialHeatmap.seasons.none { row -> row.seasonNumber == 0 }).isTrue()
            assertThat(initialHeatmap.totalRegularSeasons).isEqualTo(14)
            assertThat(initialHeatmap.hasMoreSeasons).isTrue()
            coVerify(exactly = 0) {
                tvShowRepository.fetchTvSeasonDetails(
                    match { config -> config.seasonNumber == 0 }
                )
            }

            val fullResult = useCase(
                SeriesHeatmapParams(
                    tvShowId = 100,
                    regularSeasonNumbers = seasonNumbers,
                    maxSeasonsToLoad = 14
                )
            )
            val fullHeatmap = (fullResult as Result.Success).data
            assertThat(fullHeatmap.seasons).hasSize(14)
            assertThat(fullHeatmap.hasMoreSeasons).isFalse()
        }

    @Test
    fun `execute serves cached heatmap without extra network calls and forceRefresh bypasses cache`() =
        runTest(testDispatcher) {
            coEvery { tvShowRepository.fetchTvSeasonDetails(any()) } returns Result.Success(
                fakeSeason(
                    seasonNumber = 1,
                    episodes = listOf(
                        fakeEpisode(
                            seasonNumber = 1,
                            episodeNumber = 1,
                            voteAvg = 8.6f,
                            voteCount = 20
                        )
                    )
                )
            )

            val params = SeriesHeatmapParams(
                tvShowId = 99,
                regularSeasonNumbers = listOf(1)
            )

            val firstResult = useCase(params)
            val secondResult = useCase(params)

            assertThat(firstResult).isInstanceOf(Result.Success::class.java)
            assertThat(secondResult).isInstanceOf(Result.Success::class.java)
            coVerify(exactly = 1) { tvShowRepository.fetchTvSeasonDetails(any()) }

            useCase(params.copy(forceRefresh = true))
            coVerify(exactly = 2) { tvShowRepository.fetchTvSeasonDetails(any()) }
        }

    @Test
    fun `execute computes averages best episode and top season excluding unrated episodes`() =
        runTest(testDispatcher) {
            val seasonOne = fakeSeason(
                seasonNumber = 1,
                episodes = listOf(
                    fakeEpisode(
                        seasonNumber = 1,
                        episodeNumber = 1,
                        voteAvg = 7.0f,
                        voteCount = 20
                    ),
                    fakeEpisode(
                        seasonNumber = 1,
                        episodeNumber = 2,
                        voteAvg = 9.0f,
                        voteCount = 15
                    ),
                    fakeEpisode(seasonNumber = 1, episodeNumber = 3, voteAvg = 0.0f, voteCount = 0)
                )
            )
            val seasonTwo = fakeSeason(
                seasonNumber = 2,
                episodes = listOf(
                    fakeEpisode(
                        seasonNumber = 2,
                        episodeNumber = 1,
                        voteAvg = 9.5f,
                        voteCount = 30
                    ),
                    fakeEpisode(seasonNumber = 2, episodeNumber = 2, voteAvg = 8.5f, voteCount = 25)
                )
            )

            coEvery {
                tvShowRepository.fetchTvSeasonDetails(match { config -> config.seasonNumber == 1 })
            } returns Result.Success(seasonOne)
            coEvery {
                tvShowRepository.fetchTvSeasonDetails(match { config -> config.seasonNumber == 2 })
            } returns Result.Success(seasonTwo)

            val result = useCase(
                SeriesHeatmapParams(
                    tvShowId = 42,
                    regularSeasonNumbers = listOf(1, 2)
                )
            )

            val heatmap = (result as Result.Success).data
            assertThat(heatmap.ratedEpisodeCount).isEqualTo(4)
            assertThat(heatmap.totalEpisodeCount).isEqualTo(5)
            assertThat(heatmap.maxEpisodeCount).isEqualTo(3)
            assertThat(heatmap.formattedOverallAverage).isEqualTo("8.5")
            assertThat(heatmap.seasons[0].formattedAverage).isEqualTo("8.0")
            assertThat(heatmap.seasons[1].formattedAverage).isEqualTo("9.0")
            assertThat(heatmap.seasons[0].episodes[2].tier).isEqualTo(EpisodeRatingTier.Unrated)
            assertThat(heatmap.highestRatedEpisode?.seasonNumber).isEqualTo(2)
            assertThat(heatmap.highestRatedEpisode?.episodeNumber).isEqualTo(1)
            assertThat(heatmap.highestRatedEpisode?.formattedRating).isEqualTo("9.5")
            assertThat(heatmap.topSeason?.seasonNumber).isEqualTo(2)
        }

    @Test
    fun `execute returns partial success when one season fails and error when all fail`() =
        runTest(testDispatcher) {
            coEvery {
                tvShowRepository.fetchTvSeasonDetails(match { config -> config.seasonNumber == 1 })
            } returns Result.Error(Failure.CoreFailure.NetworkFailure)
            coEvery {
                tvShowRepository.fetchTvSeasonDetails(match { config -> config.seasonNumber == 2 })
            } returns Result.Success(
                fakeSeason(
                    seasonNumber = 2,
                    episodes = listOf(
                        fakeEpisode(
                            seasonNumber = 2,
                            episodeNumber = 1,
                            voteAvg = 8.4f,
                            voteCount = 12
                        )
                    )
                )
            )

            val partialResult = useCase(
                SeriesHeatmapParams(
                    tvShowId = 77,
                    regularSeasonNumbers = listOf(1, 2)
                )
            )

            assertThat(partialResult).isInstanceOf(Result.Success::class.java)
            val partialHeatmap = (partialResult as Result.Success).data
            assertThat(partialHeatmap.seasons).hasSize(1)
            assertThat(partialHeatmap.seasons.first().seasonNumber).isEqualTo(2)

            coEvery {
                tvShowRepository.fetchTvSeasonDetails(match { config -> config.seasonNumber == 2 })
            } returns Result.Error(Failure.FeatureFailure(TvSeasonFailure.NotFound))

            val totalFailureResult = useCase(
                SeriesHeatmapParams(
                    tvShowId = 77,
                    regularSeasonNumbers = listOf(1, 2)
                )
            )

            assertThat(totalFailureResult).isInstanceOf(Result.Error::class.java)
        }

    private fun fakeSeason(
        seasonNumber: Int,
        episodes: List<TvEpisode>
    ): TvSeason {
        return TvSeason(
            id = seasonNumber * 10,
            title = "Season $seasonNumber",
            posterImageUrl = "",
            overview = "",
            displayAirDate = null,
            seasonNumber = seasonNumber,
            episodeCount = episodes.size,
            episodes = episodes,
            casts = emptyList(),
            crews = emptyList(),
            posters = emptyList(),
            videos = emptyList()
        )
    }

    private fun fakeEpisode(
        seasonNumber: Int,
        episodeNumber: Int,
        voteAvg: Float,
        voteCount: Int
    ): TvEpisode {
        return TvEpisode(
            id = seasonNumber * 100 + episodeNumber,
            title = "Episode $episodeNumber",
            posterImageUrl = "",
            overview = "",
            displayAirDate = "2024-01-01",
            episodeNumber = episodeNumber,
            seasonNumber = seasonNumber,
            voteAvg = voteAvg,
            voteCount = voteCount,
            casts = emptyList(),
            guestStars = emptyList(),
            crews = emptyList(),
            stills = emptyList(),
            videos = emptyList()
        )
    }
}
