package com.ssverma.feature.person.ui.details

import androidx.compose.runtime.Immutable
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.person.FilmographyCompletionBadge
import com.ssverma.shared.domain.model.person.FilmographyCompletionSummary
import com.ssverma.shared.domain.model.person.MediaIdentity
import com.ssverma.shared.domain.model.person.MediaTypeCompletionStats
import com.ssverma.shared.domain.model.person.PersonMedia

@Immutable
data class MediaTypeCompletionUiModel(
    val mediaType: MediaType,
    val totalReleasedCount: Int,
    val watchedReleasedCount: Int,
    val upcomingCount: Int,
    val inWatchlistCount: Int,
    val remainingToQueueCount: Int,
    val progressFraction: Float,
    val progressPercent: Int,
    val isComplete: Boolean,
    val hasReleasedTitles: Boolean,
    val badge: FilmographyCompletionBadge
)

@Immutable
sealed interface BatchWatchlistFeedbackEvent {
    val eventId: Long

    @Immutable
    data class Added(
        override val eventId: Long,
        val addedMediaIds: List<Int>,
        val mediaType: MediaType
    ) : BatchWatchlistFeedbackEvent {
        val addedCount: Int get() = addedMediaIds.size
    }

    @Immutable
    data class Removed(
        override val eventId: Long,
        val removedCount: Int,
        val mediaType: MediaType
    ) : BatchWatchlistFeedbackEvent
}

@Immutable
data class FilmographyCompletionUiState(
    val watchedKeys: Set<MediaIdentity> = emptySet(),
    val watchlistKeys: Set<MediaIdentity> = emptySet(),
    val statsByMediaType: Map<MediaType, MediaTypeCompletionUiModel> = emptyMap(),
    val activeBatchMediaType: MediaType? = null,
    val batchFeedbackEvent: BatchWatchlistFeedbackEvent? = null
) {
    fun statsFor(mediaType: MediaType): MediaTypeCompletionUiModel? {
        return statsByMediaType[mediaType]
    }

    fun isWatched(media: PersonMedia): Boolean {
        return MediaIdentity(mediaId = media.id, mediaType = media.mediaType) in watchedKeys
    }

    fun isInWatchlist(media: PersonMedia): Boolean {
        return MediaIdentity(mediaId = media.id, mediaType = media.mediaType) in watchlistKeys
    }

    companion object {
        val Empty = FilmographyCompletionUiState()
    }
}

internal fun FilmographyCompletionSummary.toUiState(
    activeBatchMediaType: MediaType?,
    batchFeedbackEvent: BatchWatchlistFeedbackEvent?
): FilmographyCompletionUiState {
    return FilmographyCompletionUiState(
        watchedKeys = watchedKeys,
        watchlistKeys = watchlistKeys,
        statsByMediaType = statsByMediaType.mapValues { (_, stats) -> stats.toUiModel() },
        activeBatchMediaType = activeBatchMediaType,
        batchFeedbackEvent = batchFeedbackEvent
    )
}

private fun MediaTypeCompletionStats.toUiModel(): MediaTypeCompletionUiModel {
    return MediaTypeCompletionUiModel(
        mediaType = mediaType,
        totalReleasedCount = totalReleasedCount,
        watchedReleasedCount = watchedReleasedCount,
        upcomingCount = upcomingCount,
        inWatchlistCount = inWatchlistCount,
        remainingToQueueCount = remainingToQueueCount,
        progressFraction = progressFraction,
        progressPercent = progressPercent,
        isComplete = isComplete,
        hasReleasedTitles = hasReleasedTitles,
        badge = badge
    )
}
