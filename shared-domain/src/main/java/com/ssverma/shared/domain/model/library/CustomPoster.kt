package com.ssverma.shared.domain.model.library

import com.ssverma.shared.domain.model.MediaType

data class CustomPosterKey(
    val mediaId: Int,
    val mediaType: MediaType
)

data class CustomPoster(
    val key: CustomPosterKey,
    val posterImageUrl: String,
    val updatedAt: Long = 0L
)

data class CustomPosterOverrides(
    val postersByKey: Map<CustomPosterKey, String> = emptyMap()
) {
    fun resolvePosterUrl(
        mediaId: Int,
        mediaType: MediaType,
        fallbackPosterUrl: String
    ): String {
        val overrideUrl = postersByKey[CustomPosterKey(mediaId = mediaId, mediaType = mediaType)]
        return overrideUrl?.takeIf { url -> url.isNotBlank() } ?: fallbackPosterUrl
    }

    companion object {
        val Empty = CustomPosterOverrides()
    }
}
