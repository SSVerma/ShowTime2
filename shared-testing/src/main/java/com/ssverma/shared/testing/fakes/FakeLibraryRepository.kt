package com.ssverma.shared.testing.fakes

import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.community.CommunityCuratedList
import com.ssverma.shared.domain.model.library.CustomList
import com.ssverma.shared.domain.model.library.CustomListItem
import com.ssverma.shared.domain.model.library.JoinedSecretList
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class FakeLibraryRepository : LibraryRepository {

    private val favorites = MutableStateFlow<Map<Int, SavedMediaItem>>(emptyMap())
    private val watchlist = MutableStateFlow<Map<Int, SavedMediaItem>>(emptyMap())
    private val history = MutableStateFlow<List<SavedMediaItem>>(emptyList())

    override fun isFavoriteFlow(mediaId: Int): Flow<Boolean> {
        return favorites.map { it.containsKey(mediaId) }
    }

    override suspend fun isFavorite(mediaId: Int): Boolean {
        return favorites.value.containsKey(mediaId)
    }

    override fun isMediaActionActiveFlow(mediaId: Int): Flow<Boolean> {
        return combine(
            isFavoriteFlow(mediaId),
            isInWatchlistFlow(mediaId),
            isWatchedFlow(mediaId),
            getCustomListIdsForMediaFlow(mediaId)
        ) { fav, watch, watched, custom ->
            fav || watch || watched || custom.isNotEmpty()
        }
    }

    override suspend fun isMediaActionActive(mediaId: Int): Boolean {
        return isFavorite(mediaId) || isInWatchlist(mediaId) || isWatched(mediaId) ||
                customLists.value.any { list -> list.items.any { it.mediaId == mediaId } }
    }

    override suspend fun toggleFavorite(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        backdropImageUrl: String,
        voteAvg: Float,
        releaseDate: String
    ): Boolean {
        val current = favorites.value.toMutableMap()
        val wasFav = current.containsKey(mediaId)
        if (wasFav) {
            current.remove(mediaId)
        } else {
            current[mediaId] = SavedMediaItem(
                mediaId = mediaId,
                mediaType = mediaType,
                title = title,
                posterImageUrl = posterImageUrl,
                backdropImageUrl = backdropImageUrl,
                voteAvg = voteAvg,
                releaseDate = releaseDate,
                addedAt = System.currentTimeMillis()
            )
        }
        favorites.value = current
        return !wasFav
    }

    override suspend fun deleteFavorite(mediaId: Int) {
        val current = favorites.value.toMutableMap()
        current.remove(mediaId)
        favorites.value = current
    }

    override fun isInWatchlistFlow(mediaId: Int): Flow<Boolean> {
        return watchlist.map { it.containsKey(mediaId) }
    }

    override suspend fun isInWatchlist(mediaId: Int): Boolean {
        return watchlist.value.containsKey(mediaId)
    }

    override suspend fun toggleWatchlist(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        backdropImageUrl: String,
        voteAvg: Float,
        releaseDate: String
    ): Boolean {
        val current = watchlist.value.toMutableMap()
        val wasInWatchlist = current.containsKey(mediaId)
        if (wasInWatchlist) {
            current.remove(mediaId)
        } else {
            current[mediaId] = SavedMediaItem(
                mediaId = mediaId,
                mediaType = mediaType,
                title = title,
                posterImageUrl = posterImageUrl,
                backdropImageUrl = backdropImageUrl,
                voteAvg = voteAvg,
                releaseDate = releaseDate,
                addedAt = System.currentTimeMillis()
            )
        }
        watchlist.value = current
        return !wasInWatchlist
    }

    override suspend fun addAllToWatchlist(items: List<SavedMediaItem>): List<Int> {
        if (items.isEmpty()) return emptyList()
        val current = watchlist.value.toMutableMap()
        val now = System.currentTimeMillis()
        val addedIds = mutableListOf<Int>()
        items.distinctBy { item -> item.mediaId }.forEach { item ->
            if (!current.containsKey(item.mediaId)) {
                current[item.mediaId] = item.copy(
                    addedAt = if (item.addedAt > 0L) item.addedAt else now
                )
                addedIds.add(item.mediaId)
            }
        }
        if (addedIds.isNotEmpty()) {
            watchlist.value = current
        }
        return addedIds
    }

    override suspend fun removeAllFromWatchlist(mediaIds: List<Int>): Int {
        if (mediaIds.isEmpty()) return 0
        val current = watchlist.value.toMutableMap()
        var removedCount = 0
        mediaIds.distinct().forEach { mediaId ->
            if (current.remove(mediaId) != null) {
                removedCount++
            }
        }
        if (removedCount > 0) {
            watchlist.value = current
        }
        return removedCount
    }

    override suspend fun deleteWatchlist(mediaId: Int) {
        val current = watchlist.value.toMutableMap()
        current.remove(mediaId)
        watchlist.value = current
    }

    override fun isWatchedFlow(mediaId: Int): Flow<Boolean> {
        return history.map { list -> list.any { it.mediaId == mediaId } }
    }

    override suspend fun isWatched(mediaId: Int): Boolean {
        return history.value.any { it.mediaId == mediaId }
    }

    override suspend fun toggleWatchHistory(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        voteAvg: Float
    ): Boolean {
        val wasWatched = history.value.any { it.mediaId == mediaId }
        if (wasWatched) {
            history.value = history.value.filterNot { it.mediaId == mediaId }
        } else {
            val item = SavedMediaItem(
                mediaId = mediaId,
                mediaType = mediaType,
                title = title,
                posterImageUrl = posterImageUrl,
                backdropImageUrl = "",
                voteAvg = voteAvg,
                releaseDate = "",
                addedAt = System.currentTimeMillis()
            )
            history.value = listOf(item) + history.value.filterNot { it.mediaId == mediaId }
        }
        return !wasWatched
    }

    override suspend fun logWatchHistory(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        voteAvg: Float
    ) {
        val item = SavedMediaItem(
            mediaId = mediaId,
            mediaType = mediaType,
            title = title,
            posterImageUrl = posterImageUrl,
            backdropImageUrl = "",
            voteAvg = voteAvg,
            releaseDate = "",
            addedAt = System.currentTimeMillis()
        )
        history.value = listOf(item) + history.value.filterNot { it.mediaId == mediaId }
    }

    override suspend fun deleteWatchHistory(mediaId: Int) {
        history.value = history.value.filterNot { it.mediaId == mediaId }
    }

    override suspend fun clearWatchHistory() {
        history.value = emptyList()
    }

    override suspend fun clearFavorites() {
        favorites.value = emptyMap()
    }

    override suspend fun clearWatchlist() {
        watchlist.value = emptyMap()
    }

    override suspend fun clearAllLibrary() {
        favorites.value = emptyMap()
        watchlist.value = emptyMap()
        history.value = emptyList()
        customLists.value = emptyList()
    }

    override fun getAllFavorites(): Flow<List<SavedMediaItem>> {
        return favorites.map { it.values.toList() }
    }

    override fun getAllWatchlist(): Flow<List<SavedMediaItem>> {
        return watchlist.map { it.values.toList() }
    }

    override suspend fun getWatchlistSnapshot(): List<SavedMediaItem> {
        return watchlist.value.values.toList()
    }

    override fun getAllWatchHistory(): Flow<List<SavedMediaItem>> {
        return history
    }

    override fun getFavoriteMovies(): Flow<List<SavedMediaItem>> {
        return favorites.map { map ->
            map.values.filter { it.mediaType == MediaType.Movie }
        }
    }

    override fun getFavoriteTvShows(): Flow<List<SavedMediaItem>> {
        return favorites.map { map ->
            map.values.filter { it.mediaType == MediaType.Tv }
        }
    }

    override fun getWatchlistMovies(): Flow<List<SavedMediaItem>> {
        return watchlist.map { map ->
            map.values.filter { it.mediaType == MediaType.Movie }
        }
    }

    override fun getWatchlistTvShows(): Flow<List<SavedMediaItem>> {
        return watchlist.map { map ->
            map.values.filter { it.mediaType == MediaType.Tv }
        }
    }

    override fun getWatchHistory(): Flow<List<SavedMediaItem>> {
        return history
    }

    private val customLists = MutableStateFlow<List<CustomList>>(emptyList())
    private val joinedSecretLists = MutableStateFlow<List<JoinedSecretList>>(emptyList())

    fun getAllCustomLists(): List<CustomList> = customLists.value

    override fun getCustomListsFlow(): Flow<List<CustomList>> {
        return customLists
    }

    override fun getCustomListWithItemsFlow(listId: String): Flow<CustomList?> {
        return customLists.map { lists -> lists.find { it.listId == listId } }
    }

    override suspend fun createCustomList(
        title: String,
        description: String?,
        coverImageUrl: String?,
        isCloned: Boolean,
        sourceAuthorName: String?
    ): String {
        val id = UUID.randomUUID().toString()
        val newList = CustomList(
            listId = id,
            title = title,
            description = description,
            coverImageUrl = coverImageUrl,
            isCloned = isCloned,
            sourceAuthorName = sourceAuthorName,
            items = emptyList()
        )
        customLists.value = customLists.value + newList
        return id
    }

    override suspend fun updateCustomList(listId: String, title: String, description: String?) {
        customLists.value = customLists.value.map { list ->
            if (list.listId == listId) {
                list.copy(title = title, description = description)
            } else list
        }
    }

    override suspend fun deleteCustomList(listId: String) {
        customLists.value = customLists.value.filterNot { it.listId == listId }
    }

    override suspend fun addMediaToCustomList(
        listId: String,
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        backdropImageUrl: String,
        voteAvg: Float,
        userNotes: String?
    ) {
        val item = CustomListItem(
            listId = listId,
            mediaId = mediaId,
            mediaType = mediaType,
            title = title,
            posterImageUrl = posterImageUrl,
            backdropImageUrl = backdropImageUrl,
            voteAvg = voteAvg,
            userNotes = userNotes
        )
        customLists.value = customLists.value.map { list ->
            if (list.listId == listId) {
                list.copy(items = list.items.filterNot { it.mediaId == mediaId } + item)
            } else list
        }
    }

    override suspend fun removeMediaFromCustomList(listId: String, mediaId: Int) {
        customLists.value = customLists.value.map { list ->
            if (list.listId == listId) {
                list.copy(items = list.items.filterNot { it.mediaId == mediaId })
            } else list
        }
    }

    override fun getCustomListIdsForMediaFlow(mediaId: Int): Flow<List<String>> {
        return customLists.map { lists ->
            lists.filter { list -> list.items.any { it.mediaId == mediaId } }.map { it.listId }
        }
    }

    override suspend fun setCustomListPublicStatus(
        listId: String,
        isPublic: Boolean,
        fallbackList: CommunityCuratedList?
    ) {
        val exists = customLists.value.any { it.listId == listId }
        if (exists) {
            customLists.value = customLists.value.map { list ->
                if (list.listId == listId) {
                    list.copy(isPublic = isPublic)
                } else list
            }
        } else if (fallbackList != null) {
            val newList = CustomList(
                listId = fallbackList.listId,
                title = fallbackList.title,
                description = fallbackList.description,
                coverImageUrl = fallbackList.previewPosters.firstOrNull(),
                isPublic = isPublic,
                isCloned = false,
                sourceAuthorName = null,
                items = fallbackList.items.mapIndexed { index, item ->
                    CustomListItem(
                        listId = fallbackList.listId,
                        mediaId = item.mediaId,
                        mediaType = item.mediaType,
                        title = item.title,
                        posterImageUrl = item.posterImageUrl,
                        backdropImageUrl = item.backdropImageUrl,
                        voteAvg = item.voteAvg,
                        rankOrder = index
                    )
                }
            )
            customLists.value = customLists.value + newList
        }
    }

    override suspend fun cloneCommunityListToLocal(communityList: CommunityCuratedList): String {
        val newListId = UUID.randomUUID().toString()
        val clonedItems = communityList.items.mapIndexed { index, item ->
            CustomListItem(
                listId = newListId,
                mediaId = item.mediaId,
                mediaType = item.mediaType,
                title = item.title,
                posterImageUrl = item.posterImageUrl,
                backdropImageUrl = item.backdropImageUrl,
                voteAvg = item.voteAvg,
                rankOrder = index
            )
        }
        val newList = CustomList(
            listId = newListId,
            title = communityList.title,
            description = communityList.description,
            coverImageUrl = communityList.previewPosters.firstOrNull(),
            isPublic = false,
            isCloned = true,
            sourceAuthorName = communityList.authorName,
            sourceCommunityListId = communityList.listId,
            items = clonedItems
        )
        customLists.value = customLists.value + newList
        return newListId
    }

    override suspend fun updateCustomListSecretShareCode(listId: String, shareCode: String?) {
        customLists.value = customLists.value.map { list ->
            if (list.listId == listId) {
                list.copy(secretShareCode = shareCode, updatedAt = System.currentTimeMillis())
            } else {
                list
            }
        }
    }

    override fun getJoinedSecretListsFlow(): Flow<List<JoinedSecretList>> {
        return joinedSecretLists
    }

    override suspend fun saveJoinedSecretList(
        shareCode: String,
        title: String,
        description: String?,
        ownerName: String,
        coverImageUrl: String?,
        itemCount: Int,
        isCollaborative: Boolean
    ) {
        val entry = JoinedSecretList(
            shareCode = shareCode,
            title = title,
            description = description,
            ownerName = ownerName,
            coverImageUrl = coverImageUrl,
            itemCount = itemCount,
            isCollaborative = isCollaborative,
            lastOpenedEpochMs = System.currentTimeMillis()
        )
        val current = joinedSecretLists.value.filterNot { it.shareCode == shareCode }
        joinedSecretLists.value = listOf(entry) + current
    }

    override suspend fun removeJoinedSecretList(shareCode: String) {
        joinedSecretLists.value = joinedSecretLists.value.filterNot { it.shareCode == shareCode }
    }

    override suspend fun syncSecretSharedLists(): Result<Unit, Failure<*>> {
        return Result.Success(Unit)
    }

    override suspend fun syncCustomListWithCloud(listId: String): Result<Unit, Failure<*>> {
        return Result.Success(Unit)
    }
}
