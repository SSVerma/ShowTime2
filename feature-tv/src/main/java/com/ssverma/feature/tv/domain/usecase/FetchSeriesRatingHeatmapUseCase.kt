package com.ssverma.feature.tv.domain.usecase

import com.ssverma.core.di.DefaultDispatcher
import com.ssverma.feature.tv.domain.failure.TvSeasonFailure
import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import com.ssverma.feature.tv.domain.model.TvSeasonConfig
import com.ssverma.feature.tv.domain.model.buildSeriesRatingHeatmap
import com.ssverma.feature.tv.domain.repository.TvShowRepository
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.tv.TvSeason
import com.ssverma.shared.domain.usecase.UseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

data class SeriesHeatmapParams(
    val tvShowId: Int,
    val regularSeasonNumbers: List<Int>,
    val maxSeasonsToLoad: Int = DEFAULT_INITIAL_SEASON_LIMIT
) {
    companion object {
        const val DEFAULT_INITIAL_SEASON_LIMIT = 12
        const val MAX_CONCURRENT_REQUESTS = 4
    }
}

class FetchSeriesRatingHeatmapUseCase @Inject constructor(
    @DefaultDispatcher coroutineDispatcher: CoroutineDispatcher,
    private val tvShowRepository: TvShowRepository
) : UseCase<SeriesHeatmapParams, Result<SeriesRatingHeatmap, Failure<TvSeasonFailure>>>(
    coroutineDispatcher
) {

    override suspend fun execute(
        params: SeriesHeatmapParams
    ): Result<SeriesRatingHeatmap, Failure<TvSeasonFailure>> {
        val filteredSeasons = params.regularSeasonNumbers
            .filter { seasonNumber -> seasonNumber > 0 }
            .distinct()
            .sorted()

        if (filteredSeasons.isEmpty()) {
            return Result.Success(
                buildSeriesRatingHeatmap(
                    fetchedSeasons = emptyList(),
                    totalRegularSeasons = 0
                )
            )
        }

        val targetSeasons = filteredSeasons.take(params.maxSeasonsToLoad.coerceAtLeast(1))
        val concurrencyGate = Semaphore(permits = SeriesHeatmapParams.MAX_CONCURRENT_REQUESTS)

        val seasonResults = coroutineScope {
            targetSeasons.map { seasonNumber ->
                async {
                    concurrencyGate.withPermit {
                        tvShowRepository.fetchTvSeasonDetails(
                            seasonConfig = TvSeasonConfig(
                                tvShowId = params.tvShowId,
                                seasonNumber = seasonNumber,
                                appendable = emptyList()
                            )
                        )
                    }
                }
            }.awaitAll()
        }

        val fetchedSeasons = mutableListOf<TvSeason>()
        var firstFailure: Failure<TvSeasonFailure>? = null

        seasonResults.forEach { seasonResult ->
            when (seasonResult) {
                is Result.Success -> fetchedSeasons.add(seasonResult.data)
                is Result.Error -> {
                    if (firstFailure == null) {
                        firstFailure = seasonResult.error
                    }
                }
            }
        }

        val failureToReport = firstFailure
        if (fetchedSeasons.isEmpty() && failureToReport != null) {
            return Result.Error(failureToReport)
        }

        return Result.Success(
            buildSeriesRatingHeatmap(
                fetchedSeasons = fetchedSeasons,
                totalRegularSeasons = filteredSeasons.size
            )
        )
    }
}
