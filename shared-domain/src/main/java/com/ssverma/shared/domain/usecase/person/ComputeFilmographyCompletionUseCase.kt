package com.ssverma.shared.domain.usecase.person

import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.person.FilmographyCompletionBadge
import com.ssverma.shared.domain.model.person.FilmographyCompletionSummary
import com.ssverma.shared.domain.model.person.MediaIdentity
import com.ssverma.shared.domain.model.person.MediaTypeCompletionStats
import com.ssverma.shared.domain.model.person.PersonMedia
import java.time.LocalDate
import javax.inject.Inject

class ComputeFilmographyCompletionUseCase @Inject constructor() {

    operator fun invoke(
        mediaByType: Map<MediaType, List<PersonMedia>>,
        watchedItems: List<SavedMediaItem>,
        watchlistItems: List<SavedMediaItem>,
        referenceDate: LocalDate = LocalDate.now()
    ): FilmographyCompletionSummary {

        if (mediaByType.isEmpty()) {
            return FilmographyCompletionSummary.Empty
        }

        val watchedKeys = watchedItems.mapTo(mutableSetOf()) { item ->
            MediaIdentity(mediaId = item.mediaId, mediaType = item.mediaType)
        }
        val watchlistKeys = watchlistItems.mapTo(mutableSetOf()) { item ->
            MediaIdentity(mediaId = item.mediaId, mediaType = item.mediaType)
        }
        val watchlistMediaIds = watchlistItems.mapTo(mutableSetOf()) { item ->
            item.mediaId
        }

        val statsByMediaType = buildMap {
            mediaByType.forEach { (mediaType, credits) ->
                if (mediaType != MediaType.Movie && mediaType != MediaType.Tv) {
                    return@forEach
                }

                val uniqueCredits = credits.distinctBy { credit ->
                    MediaIdentity(mediaId = credit.id, mediaType = credit.mediaType)
                }

                val releasedCredits = uniqueCredits.filter { credit ->
                    credit.releaseDate != null && !credit.releaseDate.isAfter(referenceDate)
                }
                val upcomingCredits = uniqueCredits.filter { credit ->
                    credit.releaseDate == null || credit.releaseDate.isAfter(referenceDate)
                }

                val watchedReleasedCount = releasedCredits.count { credit ->
                    MediaIdentity(mediaId = credit.id, mediaType = credit.mediaType) in watchedKeys
                }

                val queuedMediaIds = uniqueCredits
                    .filter { credit ->
                        val identity =
                            MediaIdentity(mediaId = credit.id, mediaType = credit.mediaType)
                        identity !in watchedKeys && identity in watchlistKeys
                    }
                    .map { credit -> credit.id }
                    .distinct()

                val remainingToQueueItems = releasedCredits.filter { credit ->
                    val identity = MediaIdentity(mediaId = credit.id, mediaType = credit.mediaType)
                    identity !in watchedKeys &&
                            identity !in watchlistKeys &&
                            credit.id !in watchlistMediaIds
                }

                val badge = resolveBadge(
                    watchedReleasedCount = watchedReleasedCount,
                    totalReleasedCount = releasedCredits.size
                )

                put(
                    mediaType,
                    MediaTypeCompletionStats(
                        mediaType = mediaType,
                        totalReleasedCount = releasedCredits.size,
                        watchedReleasedCount = watchedReleasedCount,
                        upcomingCount = upcomingCredits.size,
                        inWatchlistCount = queuedMediaIds.size,
                        remainingToQueueItems = remainingToQueueItems,
                        queuedMediaIds = queuedMediaIds,
                        badge = badge
                    )
                )
            }
        }

        return FilmographyCompletionSummary(
            watchedKeys = watchedKeys,
            watchlistKeys = watchlistKeys,
            statsByMediaType = statsByMediaType
        )
    }

    private fun resolveBadge(
        watchedReleasedCount: Int,
        totalReleasedCount: Int
    ): FilmographyCompletionBadge {
        if (totalReleasedCount <= 0 || watchedReleasedCount <= 0) {
            return FilmographyCompletionBadge.NONE
        }

        val ratio = watchedReleasedCount.toFloat() / totalReleasedCount.toFloat()

        return when {
            watchedReleasedCount >= totalReleasedCount -> FilmographyCompletionBadge.COMPLETIONIST
            ratio >= SUPERFAN_THRESHOLD -> FilmographyCompletionBadge.SUPERFAN
            ratio >= FAN_THRESHOLD -> FilmographyCompletionBadge.FAN
            ratio >= RISING_THRESHOLD -> FilmographyCompletionBadge.RISING
            else -> FilmographyCompletionBadge.NONE
        }
    }

    private companion object {
        const val RISING_THRESHOLD = 0.25f
        const val FAN_THRESHOLD = 0.50f
        const val SUPERFAN_THRESHOLD = 0.75f
    }
}
