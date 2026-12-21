package com.ssverma.shared.data.repository

import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.CustomPosterKey
import com.ssverma.shared.domain.model.library.CustomPosterOverrides
import com.ssverma.shared.domain.repository.CustomPosterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomPosterRepositoryImpl @Inject constructor(
    private val customPosterDao: CustomPosterDao
) : CustomPosterRepository {

    override fun observeCustomPosterUrl(
        mediaId: Int,
        mediaType: MediaType
    ): Flow<String?> {
        return customPosterDao.observeCustomPosterUrl(
            mediaId = mediaId,
            mediaType = mediaType.toStorageKey()
        ).distinctUntilChanged()
    }

    override fun observeAllCustomPosters(): Flow<CustomPosterOverrides> {
        return customPosterDao.getAllCustomPostersFlow()
            .map { entities ->
                CustomPosterOverrides(
                    postersByKey = entities.associate { entity ->
                        CustomPosterKey(
                            mediaId = entity.mediaId,
                            mediaType = entity.mediaType.toMediaType()
                        ) to entity.posterImageUrl
                    }
                )
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    override suspend fun setCustomPoster(
        mediaId: Int,
        mediaType: MediaType,
        posterImageUrl: String
    ) {
        if (posterImageUrl.isBlank()) {
            clearCustomPoster(mediaId = mediaId, mediaType = mediaType)
            return
        }
        customPosterDao.upsertCustomPoster(
            CustomPosterEntity(
                mediaId = mediaId,
                mediaType = mediaType.toStorageKey(),
                posterImageUrl = posterImageUrl,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun clearCustomPoster(
        mediaId: Int,
        mediaType: MediaType
    ) {
        customPosterDao.deleteCustomPoster(
            mediaId = mediaId,
            mediaType = mediaType.toStorageKey()
        )
    }

    private fun MediaType.toStorageKey(): String = when (this) {
        MediaType.Movie -> "movie"
        MediaType.Tv -> "tv"
        MediaType.Person -> "person"
        MediaType.Unknown -> "unknown"
    }

    private fun String.toMediaType(): MediaType = when (lowercase()) {
        "movie" -> MediaType.Movie
        "tv" -> MediaType.Tv
        "person" -> MediaType.Person
        else -> MediaType.Unknown
    }
}
