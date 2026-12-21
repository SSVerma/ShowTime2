package com.ssverma.shared.domain.repository

import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.CustomPosterOverrides
import kotlinx.coroutines.flow.Flow

interface CustomPosterRepository {
    fun observeCustomPosterUrl(
        mediaId: Int,
        mediaType: MediaType
    ): Flow<String?>

    fun observeAllCustomPosters(): Flow<CustomPosterOverrides>

    suspend fun setCustomPoster(
        mediaId: Int,
        mediaType: MediaType,
        posterImageUrl: String
    )

    suspend fun clearCustomPoster(
        mediaId: Int,
        mediaType: MediaType
    )
}
