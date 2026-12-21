package com.ssverma.shared.data.repository

import com.google.common.truth.Truth.assertThat
import com.google.gson.JsonObject
import com.ssverma.shared.data.backup.contributors.CustomPostersBackupContributor
import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.CustomPosterKey
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CustomPosterRepositoryTest {

    private val customPosterDao: CustomPosterDao = mockk(relaxed = true)
    private val repository = CustomPosterRepositoryImpl(customPosterDao = customPosterDao)

    @Test
    fun `setCustomPoster upserts entity and blank url clears entry`() = runTest {
        repository.setCustomPoster(
            mediaId = 550,
            mediaType = MediaType.Movie,
            posterImageUrl = "https://image.tmdb.org/t/p/w500/custom.jpg"
        )

        coVerify {
            customPosterDao.upsertCustomPoster(
                match { entity ->
                    entity.mediaId == 550 &&
                            entity.mediaType == "movie" &&
                            entity.posterImageUrl == "https://image.tmdb.org/t/p/w500/custom.jpg"
                }
            )
        }

        repository.setCustomPoster(
            mediaId = 550,
            mediaType = MediaType.Movie,
            posterImageUrl = "   "
        )

        coVerify {
            customPosterDao.deleteCustomPoster(mediaId = 550, mediaType = "movie")
        }
    }

    @Test
    fun `observeAllCustomPosters maps storage keys to typed CustomPosterOverrides`() = runTest {
        every { customPosterDao.getAllCustomPostersFlow() } returns flowOf(
            listOf(
                CustomPosterEntity(mediaId = 1, mediaType = "movie", posterImageUrl = "url_movie"),
                CustomPosterEntity(mediaId = 2, mediaType = "tv", posterImageUrl = "url_tv")
            )
        )

        val result = repository.observeAllCustomPosters().first()

        assertThat(result.postersByKey).containsExactly(
            CustomPosterKey(mediaId = 1, mediaType = MediaType.Movie), "url_movie",
            CustomPosterKey(mediaId = 2, mediaType = MediaType.Tv), "url_tv"
        )
        assertThat(
            result.resolvePosterUrl(
                mediaId = 1,
                mediaType = MediaType.Movie,
                fallbackPosterUrl = "default_movie"
            )
        ).isEqualTo("url_movie")
        assertThat(
            result.resolvePosterUrl(
                mediaId = 99,
                mediaType = MediaType.Movie,
                fallbackPosterUrl = "default_movie"
            )
        ).isEqualTo("default_movie")
    }

    @Test
    fun `backup contributor exports and imports custom posters`() = runTest {
        val entities = listOf(
            CustomPosterEntity(
                mediaId = 1396,
                mediaType = "tv",
                posterImageUrl = "https://image.tmdb.org/t/p/w500/bb.jpg",
                updatedAt = 1234L
            )
        )
        coEvery { customPosterDao.getAllCustomPosters() } returns entities

        val contributor = CustomPostersBackupContributor(customPosterDao = customPosterDao)
        val exported = contributor.exportData()

        assertThat(contributor.getEntityCount()).isEqualTo(1)

        contributor.importData(featurePayload = exported, fullSnapshot = JsonObject())

        coVerify {
            customPosterDao.insertAll(
                match { imported ->
                    imported.size == 1 &&
                            imported.first().mediaId == 1396 &&
                            imported.first().mediaType == "tv" &&
                            imported.first().posterImageUrl == "https://image.tmdb.org/t/p/w500/bb.jpg"
                }
            )
        }
    }
}
