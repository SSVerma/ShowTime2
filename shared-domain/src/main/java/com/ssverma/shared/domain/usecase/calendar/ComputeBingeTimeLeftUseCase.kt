package com.ssverma.shared.domain.usecase.calendar

import com.ssverma.shared.domain.model.calendar.BingeTimeEstimate
import javax.inject.Inject

data class BingeTimeParams(
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val averageRuntimeMinutes: Int? = null
)

/**
 * Computes remaining binge duration for a TV series using TMDB episode runtime
 * with a transparent fallback estimate when TMDB omits runtime metadata.
 */
class ComputeBingeTimeLeftUseCase @Inject constructor() {

    operator fun invoke(params: BingeTimeParams): BingeTimeEstimate? {
        if (params.totalEpisodes <= 0) {
            return null
        }

        val safeWatched = params.watchedEpisodes.coerceIn(0, params.totalEpisodes)
        val remainingEpisodes = (params.totalEpisodes - safeWatched).coerceAtLeast(0)
        val knownRuntime = params.averageRuntimeMinutes?.takeIf { it > 0 }
        val resolvedRuntime = knownRuntime ?: DEFAULT_ESTIMATED_EPISODE_MINUTES
        val isEstimated = knownRuntime == null

        return BingeTimeEstimate(
            totalEpisodes = params.totalEpisodes,
            watchedEpisodes = safeWatched,
            remainingEpisodes = remainingEpisodes,
            averageRuntimeMinutes = resolvedRuntime,
            remainingMinutes = remainingEpisodes * resolvedRuntime,
            totalMinutes = params.totalEpisodes * resolvedRuntime,
            isEstimated = isEstimated
        )
    }

    companion object {
        const val DEFAULT_ESTIMATED_EPISODE_MINUTES = 45
    }
}
