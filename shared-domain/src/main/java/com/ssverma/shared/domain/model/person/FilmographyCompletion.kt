package com.ssverma.shared.domain.model.person

import com.ssverma.shared.domain.model.MediaType

data class MediaIdentity(
    val mediaId: Int,
    val mediaType: MediaType
)

enum class FilmographyCompletionBadge {
    NONE,
    RISING,
    FAN,
    SUPERFAN,
    COMPLETIONIST
}

data class MediaTypeCompletionStats(
    val mediaType: MediaType,
    val totalReleasedCount: Int,
    val watchedReleasedCount: Int,
    val upcomingCount: Int,
    val inWatchlistCount: Int,
    val remainingToQueueItems: List<PersonMedia>,
    val queuedMediaIds: List<Int>,
    val badge: FilmographyCompletionBadge
) {
    val progressFraction: Float
        get() = if (totalReleasedCount <= 0) {
            0f
        } else {
            (watchedReleasedCount.toFloat() / totalReleasedCount.toFloat()).coerceIn(0f, 1f)
        }

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    val remainingToQueueCount: Int
        get() = remainingToQueueItems.size

    val isComplete: Boolean
        get() = totalReleasedCount > 0 && watchedReleasedCount >= totalReleasedCount

    val hasReleasedTitles: Boolean
        get() = totalReleasedCount > 0
}

data class FilmographyCompletionSummary(
    val watchedKeys: Set<MediaIdentity> = emptySet(),
    val watchlistKeys: Set<MediaIdentity> = emptySet(),
    val statsByMediaType: Map<MediaType, MediaTypeCompletionStats> = emptyMap()
) {
    fun statsFor(mediaType: MediaType): MediaTypeCompletionStats? {
        return statsByMediaType[mediaType]
    }

    fun isWatched(media: PersonMedia): Boolean {
        return MediaIdentity(mediaId = media.id, mediaType = media.mediaType) in watchedKeys
    }

    fun isInWatchlist(media: PersonMedia): Boolean {
        return MediaIdentity(mediaId = media.id, mediaType = media.mediaType) in watchlistKeys
    }

    companion object {
        val Empty = FilmographyCompletionSummary()
    }
}
