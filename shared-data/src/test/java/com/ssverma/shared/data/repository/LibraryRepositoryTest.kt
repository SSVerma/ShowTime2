package com.ssverma.shared.data.repository

import com.google.common.truth.Truth.assertThat
import com.ssverma.shared.data.local.db.dao.CustomListDao
import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.dao.FavoriteDao
import com.ssverma.shared.data.local.db.dao.WatchHistoryDao
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import com.ssverma.shared.data.local.db.entity.FavoriteEntity
import com.ssverma.shared.data.local.db.entity.WatchlistEntity
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.SavedMediaItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class LibraryRepositoryTest {

    private val mockFavoriteDao: FavoriteDao = mockk(relaxed = true)
    private val mockWatchlistDao: WatchlistDao = mockk(relaxed = true)
    private val mockWatchHistoryDao: WatchHistoryDao = mockk(relaxed = true)
    private val mockCustomListDao: CustomListDao = mockk(relaxed = true)

    private lateinit var repository: LibraryRepositoryImpl

    @Before
    fun setUp() {
        repository = LibraryRepositoryImpl(
            favoriteDao = mockFavoriteDao,
            watchlistDao = mockWatchlistDao,
            watchHistoryDao = mockWatchHistoryDao,
            customListDao = mockCustomListDao
        )
    }

    @Test
    fun `toggleFavorite adds to database when not currently favorite`() = runTest {
        coEvery { mockFavoriteDao.isFavorite(101) } returns false

        val isAdded = repository.toggleFavorite(
            mediaId = 101,
            mediaType = MediaType.Movie,
            title = "Inception",
            posterImageUrl = "/inception.jpg",
            backdropImageUrl = "/backdrop.jpg",
            voteAvg = 8.8f,
            releaseDate = "2010-07-16"
        )

        assertThat(isAdded).isTrue()
        coVerify {
            mockFavoriteDao.insertFavorite(
                match { it.mediaId == 101 && it.title == "Inception" && it.mediaType == "movie" }
            )
        }
    }

    @Test
    fun `toggleFavorite removes from database when already favorite`() = runTest {
        coEvery { mockFavoriteDao.isFavorite(101) } returns true

        val isAdded = repository.toggleFavorite(
            mediaId = 101,
            mediaType = MediaType.Movie,
            title = "Inception",
            posterImageUrl = "/inception.jpg",
            backdropImageUrl = "/backdrop.jpg",
            voteAvg = 8.8f,
            releaseDate = "2010-07-16"
        )

        assertThat(isAdded).isFalse()
        coVerify { mockFavoriteDao.deleteFavoriteById(101) }
    }

    @Test
    fun `toggleWatchlist adds to database when not in watchlist`() = runTest {
        coEvery { mockWatchlistDao.isInWatchlist(202) } returns false

        val isAdded = repository.toggleWatchlist(
            mediaId = 202,
            mediaType = MediaType.Tv,
            title = "Dark",
            posterImageUrl = "/dark.jpg",
            backdropImageUrl = "/dark_bg.jpg",
            voteAvg = 8.7f,
            releaseDate = "2017-12-01"
        )

        assertThat(isAdded).isTrue()
        coVerify {
            mockWatchlistDao.insertWatchlist(
                match { it.mediaId == 202 && it.title == "Dark" && it.mediaType == "tv" }
            )
        }
    }

    @Test
    fun `logWatchHistory inserts history entry into database`() = runTest {
        repository.logWatchHistory(
            mediaId = 303,
            mediaType = MediaType.Movie,
            title = "Oppenheimer",
            posterImageUrl = "/oppenheimer.jpg",
            voteAvg = 8.9f
        )

        coVerify {
            mockWatchHistoryDao.insertHistory(
                match { it.mediaId == 303 && it.title == "Oppenheimer" }
            )
        }
    }

    @Test
    fun `createCustomList inserts list into database`() = runTest {
        val listId = repository.createCustomList(
            title = "Mind-Bending Movies",
            description = "Complex plotlines"
        )

        assertThat(listId).isNotEmpty()
        coVerify {
            mockCustomListDao.insertList(
                match { it.title == "Mind-Bending Movies" && it.description == "Complex plotlines" }
            )
        }
    }

    @Test
    fun `deleteCustomList deletes list from database`() = runTest {
        repository.deleteCustomList("list-123")
        coVerify { mockCustomListDao.deleteListById("list-123") }
    }

    @Test
    fun `addMediaToCustomList inserts custom list item`() = runTest {
        repository.addMediaToCustomList(
            listId = "list-123",
            mediaId = 555,
            mediaType = MediaType.Movie,
            title = "Memento",
            posterImageUrl = "/memento.jpg"
        )

        coVerify {
            mockCustomListDao.insertListItem(
                match { it.listId == "list-123" && it.mediaId == 555 && it.title == "Memento" }
            )
        }
    }

    @Test
    fun `clearAllLibrary wipes all library tables`() =
        runTest {
            repository.clearAllLibrary()

            coVerify { mockFavoriteDao.clearFavorites() }
            coVerify { mockWatchlistDao.clearWatchlist() }
            coVerify { mockWatchHistoryDao.clearHistory() }
            coVerify { mockCustomListDao.clearAllListItems() }
            coVerify { mockCustomListDao.clearAllLists() }
        }

    @Test
    fun `custom poster overrides posterImageUrl in favorites and watchlist snapshot`() = runTest {
        val mockCustomPosterDao: CustomPosterDao = mockk()
        every { mockCustomPosterDao.getAllCustomPostersFlow() } returns flowOf(
            listOf(
                CustomPosterEntity(
                    mediaId = 101,
                    mediaType = "movie",
                    posterImageUrl = "https://image.tmdb.org/t/p/w500/custom.jpg"
                )
            )
        )
        val customRepository = LibraryRepositoryImpl(
            favoriteDao = mockFavoriteDao,
            watchlistDao = mockWatchlistDao,
            watchHistoryDao = mockWatchHistoryDao,
            customListDao = mockCustomListDao,
            customPosterDao = mockCustomPosterDao
        )
        coEvery { mockCustomPosterDao.getAllCustomPosters() } returns listOf(
            CustomPosterEntity(
                mediaId = 101,
                mediaType = "movie",
                posterImageUrl = "https://image.tmdb.org/t/p/w500/custom.jpg"
            )
        )
        every { mockFavoriteDao.getAllFavoritesFlow() } returns flowOf(
            listOf(
                FavoriteEntity(
                    mediaId = 101,
                    mediaType = "movie",
                    title = "Inception",
                    posterImageUrl = "https://image.tmdb.org/t/p/w500/default.jpg",
                    backdropImageUrl = "",
                    voteAvg = 8.8f,
                    releaseDate = "2010-07-16"
                )
            )
        )
        coEvery { mockWatchlistDao.getAllWatchlist() } returns listOf(
            WatchlistEntity(
                mediaId = 101,
                mediaType = "movie",
                title = "Inception",
                posterImageUrl = "https://image.tmdb.org/t/p/w500/default.jpg",
                backdropImageUrl = "",
                voteAvg = 8.8f,
                releaseDate = "2010-07-16"
            )
        )

        val favorites = customRepository.getAllFavorites().first()
        val watchlistSnapshot = customRepository.getWatchlistSnapshot()

        assertThat(favorites.first().posterImageUrl)
            .isEqualTo("https://image.tmdb.org/t/p/w500/custom.jpg")
        assertThat(watchlistSnapshot.first().posterImageUrl)
            .isEqualTo("https://image.tmdb.org/t/p/w500/custom.jpg")
    }

    @Test
    fun `addAllToWatchlist inserts only missing distinct items in one batch`() = runTest {
        coEvery { mockWatchlistDao.getAllWatchlist() } returns listOf(
            WatchlistEntity(
                mediaId = 10,
                mediaType = "movie",
                title = "Existing",
                posterImageUrl = "/existing.jpg",
                backdropImageUrl = "",
                voteAvg = 7.5f,
                releaseDate = "2020-01-01"
            )
        )

        val addedIds = repository.addAllToWatchlist(
            listOf(
                SavedMediaItem(
                    mediaId = 10,
                    mediaType = MediaType.Movie,
                    title = "Existing",
                    posterImageUrl = "/existing.jpg",
                    backdropImageUrl = "",
                    voteAvg = 7.5f,
                    releaseDate = "2020-01-01",
                    addedAt = 100L
                ),
                SavedMediaItem(
                    mediaId = 20,
                    mediaType = MediaType.Movie,
                    title = "New Film",
                    posterImageUrl = "/new.jpg",
                    backdropImageUrl = "/new_bg.jpg",
                    voteAvg = 8.4f,
                    releaseDate = "2024-05-01",
                    addedAt = 0L
                ),
                SavedMediaItem(
                    mediaId = 20,
                    mediaType = MediaType.Movie,
                    title = "Duplicate New Film",
                    posterImageUrl = "/new.jpg",
                    backdropImageUrl = "/new_bg.jpg",
                    voteAvg = 8.4f,
                    releaseDate = "2024-05-01",
                    addedAt = 0L
                )
            )
        )

        assertThat(addedIds).containsExactly(20)
        coVerify(exactly = 1) {
            mockWatchlistDao.insertAll(
                match { entities ->
                    entities.size == 1 && entities.first().mediaId == 20 && entities.first().mediaType == "movie"
                }
            )
        }
    }

    @Test
    fun `removeAllFromWatchlist deletes only existing matching ids`() = runTest {
        coEvery { mockWatchlistDao.getAllWatchlist() } returns listOf(
            WatchlistEntity(
                mediaId = 10,
                mediaType = "movie",
                title = "Existing",
                posterImageUrl = "/existing.jpg",
                backdropImageUrl = "",
                voteAvg = 7.5f,
                releaseDate = "2020-01-01"
            ),
            WatchlistEntity(
                mediaId = 30,
                mediaType = "movie",
                title = "Another",
                posterImageUrl = "/another.jpg",
                backdropImageUrl = "",
                voteAvg = 8.0f,
                releaseDate = "2022-01-01"
            )
        )

        val removedCount = repository.removeAllFromWatchlist(listOf(10, 99, 10))

        assertThat(removedCount).isEqualTo(1)
        coVerify(exactly = 1) { mockWatchlistDao.deleteWatchlistByIds(listOf(10)) }
    }
}
