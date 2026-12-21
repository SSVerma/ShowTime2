package com.ssverma.shared.data.repository

import com.ssverma.shared.data.local.db.dao.CustomListDao
import com.ssverma.shared.data.local.db.dao.CustomListWithItems
import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.dao.FavoriteDao
import com.ssverma.shared.data.local.db.dao.JoinedSecretListDao
import com.ssverma.shared.data.local.db.dao.WatchHistoryDao
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.data.local.db.entity.CustomListEntity
import com.ssverma.shared.data.local.db.entity.CustomListItemEntity
import com.ssverma.shared.data.local.db.entity.FavoriteEntity
import com.ssverma.shared.data.local.db.entity.JoinedSecretListEntity
import com.ssverma.shared.data.local.db.entity.WatchHistoryEntity
import com.ssverma.shared.data.local.db.entity.WatchlistEntity
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.community.CommunityCuratedList
import com.ssverma.shared.domain.model.library.CustomList
import com.ssverma.shared.domain.model.library.CustomListItem
import com.ssverma.shared.domain.model.library.CustomPosterKey
import com.ssverma.shared.domain.model.library.CustomPosterOverrides
import com.ssverma.shared.domain.model.library.JoinedSecretList
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.library.SecretSharedListItem
import com.ssverma.shared.domain.notifier.WidgetSyncNotifier
import com.ssverma.shared.domain.repository.LibraryRepository
import com.ssverma.shared.domain.repository.SecretSharedListRepository
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val watchlistDao: WatchlistDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val customListDao: CustomListDao,
    private val joinedSecretListDao: JoinedSecretListDao? = null,
    private val widgetSyncNotifier: WidgetSyncNotifier? = null,
    private val secretSharedListRepository: Lazy<SecretSharedListRepository>? = null,
    private val customPosterDao: CustomPosterDao? = null
) : LibraryRepository {

    private val customPosterOverridesFlow: Flow<CustomPosterOverrides> =
        customPosterDao?.getAllCustomPostersFlow()
            ?.map { entities ->
                CustomPosterOverrides(
                    postersByKey = entities.associate { entity ->
                        CustomPosterKey(
                            mediaId = entity.mediaId,
                            mediaType = entity.mediaType.toMediaType()
                        ) to entity.posterImageUrl
                    }
                )
            }
            ?.distinctUntilChanged()
            ?.flowOn(Dispatchers.Default)
            ?: flowOf(CustomPosterOverrides.Empty)

    override fun isFavoriteFlow(mediaId: Int): Flow<Boolean> {
        return favoriteDao.isFavoriteFlow(mediaId)
    }

    override suspend fun isFavorite(mediaId: Int): Boolean {
        return favoriteDao.isFavorite(mediaId)
    }

    override fun isMediaActionActiveFlow(mediaId: Int): Flow<Boolean> {
        return favoriteDao.isMediaActionActiveFlow(mediaId)
    }

    override suspend fun isMediaActionActive(mediaId: Int): Boolean {
        return favoriteDao.isMediaActionActive(mediaId)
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
        val currentlyFavorite = favoriteDao.isFavorite(mediaId)
        val result = if (currentlyFavorite) {
            favoriteDao.deleteFavoriteById(mediaId)
            false
        } else {
            favoriteDao.insertFavorite(
                FavoriteEntity(
                    mediaId = mediaId,
                    mediaType = mediaType.toStorageKey(),
                    title = title,
                    posterImageUrl = posterImageUrl,
                    backdropImageUrl = backdropImageUrl,
                    voteAvg = voteAvg,
                    releaseDate = releaseDate,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
        widgetSyncNotifier?.notifyWidgetDataChanged()
        return result
    }

    override suspend fun deleteFavorite(mediaId: Int) {
        favoriteDao.deleteFavoriteById(mediaId)
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override fun isInWatchlistFlow(mediaId: Int): Flow<Boolean> {
        return watchlistDao.isInWatchlistFlow(mediaId)
    }

    override suspend fun isInWatchlist(mediaId: Int): Boolean {
        return watchlistDao.isInWatchlist(mediaId)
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
        val currentlyInWatchlist = watchlistDao.isInWatchlist(mediaId)
        val result = if (currentlyInWatchlist) {
            watchlistDao.deleteWatchlistById(mediaId)
            false
        } else {
            watchlistDao.insertWatchlist(
                WatchlistEntity(
                    mediaId = mediaId,
                    mediaType = mediaType.toStorageKey(),
                    title = title,
                    posterImageUrl = posterImageUrl,
                    backdropImageUrl = backdropImageUrl,
                    voteAvg = voteAvg,
                    releaseDate = releaseDate,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
        widgetSyncNotifier?.notifyWidgetDataChanged()
        return result
    }

    override suspend fun addAllToWatchlist(items: List<SavedMediaItem>): List<Int> {
        if (items.isEmpty()) return emptyList()

        val existingIds = watchlistDao.getAllWatchlist().mapTo(mutableSetOf()) { entity ->
            entity.mediaId
        }
        val now = System.currentTimeMillis()
        val entitiesToInsert = items
            .distinctBy { item -> item.mediaId }
            .filterNot { item -> item.mediaId in existingIds }
            .map { item ->
                WatchlistEntity(
                    mediaId = item.mediaId,
                    mediaType = item.mediaType.toStorageKey(),
                    title = item.title,
                    posterImageUrl = item.posterImageUrl,
                    backdropImageUrl = item.backdropImageUrl,
                    voteAvg = item.voteAvg,
                    releaseDate = item.releaseDate,
                    addedAt = if (item.addedAt > 0L) item.addedAt else now
                )
            }

        if (entitiesToInsert.isEmpty()) return emptyList()

        watchlistDao.insertAll(entitiesToInsert)
        widgetSyncNotifier?.notifyWidgetDataChanged()
        return entitiesToInsert.map { entity -> entity.mediaId }
    }

    override suspend fun removeAllFromWatchlist(mediaIds: List<Int>): Int {
        val uniqueIds = mediaIds.distinct()
        if (uniqueIds.isEmpty()) return 0

        val existingIds = watchlistDao.getAllWatchlist().mapTo(mutableSetOf()) { entity ->
            entity.mediaId
        }
        val idsToDelete = uniqueIds.filter { mediaId -> mediaId in existingIds }
        if (idsToDelete.isEmpty()) return 0

        idsToDelete.chunked(BATCH_DELETE_CHUNK_SIZE).forEach { chunk ->
            watchlistDao.deleteWatchlistByIds(chunk)
        }
        widgetSyncNotifier?.notifyWidgetDataChanged()
        return idsToDelete.size
    }

    override suspend fun deleteWatchlist(mediaId: Int) {
        watchlistDao.deleteWatchlistById(mediaId)
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override fun isWatchedFlow(mediaId: Int): Flow<Boolean> {
        return watchHistoryDao.isWatchedFlow(mediaId)
    }

    override suspend fun isWatched(mediaId: Int): Boolean {
        return watchHistoryDao.isWatched(mediaId)
    }

    override suspend fun toggleWatchHistory(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        voteAvg: Float
    ): Boolean {
        val currentlyWatched = watchHistoryDao.isWatched(mediaId)
        val result = if (currentlyWatched) {
            watchHistoryDao.deleteHistoryById(mediaId)
            false
        } else {
            watchHistoryDao.insertHistory(
                WatchHistoryEntity(
                    mediaId = mediaId,
                    mediaType = mediaType.toStorageKey(),
                    title = title,
                    posterImageUrl = posterImageUrl,
                    voteAvg = voteAvg,
                    watchedAt = System.currentTimeMillis()
                )
            )
            true
        }
        widgetSyncNotifier?.notifyWidgetDataChanged()
        return result
    }

    override suspend fun logWatchHistory(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterImageUrl: String,
        voteAvg: Float
    ) {
        watchHistoryDao.insertHistory(
            WatchHistoryEntity(
                mediaId = mediaId,
                mediaType = mediaType.toStorageKey(),
                title = title,
                posterImageUrl = posterImageUrl,
                voteAvg = voteAvg,
                watchedAt = System.currentTimeMillis()
            )
        )
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override suspend fun deleteWatchHistory(mediaId: Int) {
        watchHistoryDao.deleteHistoryById(mediaId)
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override suspend fun clearWatchHistory() {
        watchHistoryDao.clearHistory()
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override suspend fun clearFavorites() {
        favoriteDao.clearFavorites()
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override suspend fun clearWatchlist() {
        watchlistDao.clearWatchlist()
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override suspend fun clearAllLibrary() {
        favoriteDao.clearFavorites()
        watchlistDao.clearWatchlist()
        watchHistoryDao.clearHistory()
        customListDao.clearAllListItems()
        customListDao.clearAllLists()
        widgetSyncNotifier?.notifyWidgetDataChanged()
    }

    override fun getAllFavorites(): Flow<List<SavedMediaItem>> {
        return combine(
            favoriteDao.getAllFavoritesFlow(),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getAllWatchlist(): Flow<List<SavedMediaItem>> {
        return combine(
            watchlistDao.getAllWatchlistFlow(),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override suspend fun getWatchlistSnapshot(): List<SavedMediaItem> {
        val customPosters = customPosterDao?.getAllCustomPosters()
            ?.let { entities ->
                CustomPosterOverrides(
                    postersByKey = entities.associate { entity ->
                        CustomPosterKey(
                            mediaId = entity.mediaId,
                            mediaType = entity.mediaType.toMediaType()
                        ) to entity.posterImageUrl
                    }
                )
            }
            ?: CustomPosterOverrides.Empty
        return watchlistDao.getAllWatchlist()
            .map { entity -> entity.toSavedMediaItem(customPosters) }
    }

    override fun getAllWatchHistory(): Flow<List<SavedMediaItem>> {
        return combine(
            watchHistoryDao.getAllHistoryFlow(),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getFavoriteMovies(): Flow<List<SavedMediaItem>> {
        return combine(
            favoriteDao.getFavoritesByTypeFlow("movie"),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getFavoriteTvShows(): Flow<List<SavedMediaItem>> {
        return combine(
            favoriteDao.getFavoritesByTypeFlow("tv"),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getWatchlistMovies(): Flow<List<SavedMediaItem>> {
        return combine(
            watchlistDao.getWatchlistByTypeFlow("movie"),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getWatchlistTvShows(): Flow<List<SavedMediaItem>> {
        return combine(
            watchlistDao.getWatchlistByTypeFlow("tv"),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getWatchHistory(): Flow<List<SavedMediaItem>> {
        return combine(
            watchHistoryDao.getAllHistoryFlow(),
            customPosterOverridesFlow
        ) { list, customPosters ->
            list.map { entity -> entity.toSavedMediaItem(customPosters) }
        }
    }

    override fun getCustomListsFlow(): Flow<List<CustomList>> {
        return combine(
            customListDao.getAllListsWithItemsFlow(),
            customPosterOverridesFlow
        ) { lists, customPosters ->
            lists.map { listWithItems -> listWithItems.toCustomList(customPosters) }
        }
    }

    override fun getCustomListWithItemsFlow(listId: String): Flow<CustomList?> {
        return combine(
            customListDao.getListWithItemsFlow(listId),
            customPosterOverridesFlow
        ) { listWithItems, customPosters ->
            listWithItems?.toCustomList(customPosters)
        }
    }

    override suspend fun createCustomList(
        title: String,
        description: String?,
        coverImageUrl: String?,
        isCloned: Boolean,
        sourceAuthorName: String?
    ): String {
        val listId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        customListDao.insertList(
            CustomListEntity(
                listId = listId,
                title = title,
                description = description,
                coverImageUrl = coverImageUrl,
                isPublic = false,
                isCloned = isCloned,
                sourceAuthorName = sourceAuthorName,
                createdAt = now,
                updatedAt = now
            )
        )
        return listId
    }

    override suspend fun updateCustomList(
        listId: String,
        title: String,
        description: String?
    ) {
        customListDao.updateList(
            listId = listId,
            title = title,
            description = description,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun deleteCustomList(listId: String) {
        customListDao.deleteListById(listId)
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
        val now = System.currentTimeMillis()
        customListDao.insertListItem(
            CustomListItemEntity(
                listId = listId,
                mediaId = mediaId,
                mediaType = mediaType.toStorageKey(),
                title = title,
                posterImageUrl = posterImageUrl,
                backdropImageUrl = backdropImageUrl,
                voteAvg = voteAvg,
                userNotes = userNotes,
                rankOrder = 0,
                addedAt = now
            )
        )

        val list = customListDao.getListWithItemsFlow(listId).firstOrNull()?.list
        val shareCode = list?.secretShareCode
        if (!shareCode.isNullOrBlank()) {
            secretSharedListRepository?.get()?.addMediaToSharedList(
                shareCode = shareCode,
                item = SecretSharedListItem(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = title,
                    posterImageUrl = posterImageUrl,
                    backdropImageUrl = backdropImageUrl,
                    voteAvg = voteAvg,
                    addedByName = null,
                    addedByUserId = null,
                    addedAtEpochMs = now
                )
            )
        }
    }

    override suspend fun removeMediaFromCustomList(listId: String, mediaId: Int) {
        val list = customListDao.getListWithItemsFlow(listId).firstOrNull()?.list
        val shareCode = list?.secretShareCode

        customListDao.deleteListItem(listId, mediaId)

        if (!shareCode.isNullOrBlank()) {
            secretSharedListRepository?.get()?.removeMediaFromSharedList(shareCode, mediaId)
        }
    }

    override fun getCustomListIdsForMediaFlow(mediaId: Int): Flow<List<String>> {
        return customListDao.getListIdsForMediaFlow(mediaId)
    }

    override suspend fun setCustomListPublicStatus(
        listId: String,
        isPublic: Boolean,
        fallbackList: CommunityCuratedList?
    ) {
        val existing = customListDao.getListWithItemsFlow(listId).firstOrNull()
        if (existing != null) {
            customListDao.updatePublicStatus(listId = listId, isPublic = isPublic)
        } else if (fallbackList != null) {
            val now = System.currentTimeMillis()
            customListDao.insertList(
                CustomListEntity(
                    listId = fallbackList.listId,
                    title = fallbackList.title,
                    description = fallbackList.description,
                    coverImageUrl = fallbackList.previewPosters.firstOrNull(),
                    isPublic = isPublic,
                    isCloned = false,
                    sourceAuthorName = null,
                    createdAt = fallbackList.createdAtEpochMs,
                    updatedAt = now
                )
            )
            fallbackList.items.forEachIndexed { index, item ->
                customListDao.insertListItem(
                    CustomListItemEntity(
                        listId = fallbackList.listId,
                        mediaId = item.mediaId,
                        mediaType = item.mediaType.toStorageKey(),
                        title = item.title,
                        posterImageUrl = item.posterImageUrl,
                        backdropImageUrl = item.backdropImageUrl,
                        voteAvg = item.voteAvg,
                        userNotes = null,
                        rankOrder = index,
                        addedAt = now
                    )
                )
            }
        }
    }

    override suspend fun cloneCommunityListToLocal(communityList: CommunityCuratedList): String {
        val newListId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        // Insert new CustomListEntity in Room
        customListDao.insertList(
            CustomListEntity(
                listId = newListId,
                title = communityList.title,
                description = communityList.description,
                coverImageUrl = communityList.previewPosters.firstOrNull(),
                isPublic = false,
                isCloned = true,
                sourceAuthorName = communityList.authorName,
                sourceCommunityListId = communityList.listId,
                createdAt = now,
                updatedAt = now
            )
        )

        // Insert each item
        communityList.items.forEachIndexed { index, item ->
            customListDao.insertListItem(
                CustomListItemEntity(
                    listId = newListId,
                    mediaId = item.mediaId,
                    mediaType = item.mediaType.toStorageKey(),
                    title = item.title,
                    posterImageUrl = item.posterImageUrl,
                    backdropImageUrl = item.backdropImageUrl,
                    voteAvg = item.voteAvg,
                    userNotes = null,
                    rankOrder = index,
                    addedAt = now
                )
            )
        }

        return newListId
    }

    override suspend fun updateCustomListSecretShareCode(listId: String, shareCode: String?) {
        customListDao.updateSecretShareCode(listId, shareCode)
    }

    override fun getJoinedSecretListsFlow(): Flow<List<JoinedSecretList>> {
        return joinedSecretListDao?.getAllJoinedListsFlow()?.map { list ->
            list.map { it.toJoinedSecretList() }
        } ?: flowOf(emptyList())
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
        joinedSecretListDao?.insertOrUpdate(
            JoinedSecretListEntity(
                shareCode = shareCode,
                title = title,
                description = description,
                ownerName = ownerName,
                coverImageUrl = coverImageUrl,
                itemCount = itemCount,
                isCollaborative = isCollaborative,
                lastOpenedEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun removeJoinedSecretList(shareCode: String) {
        joinedSecretListDao?.deleteByShareCode(shareCode)
    }

    override suspend fun syncSecretSharedLists(): Result<Unit, Failure<*>> {
        val repo = secretSharedListRepository?.get() ?: return Result.Success(Unit)
        return try {
            val allLists = customListDao.getAllLists()
            for (customList in allLists) {
                val shareCode = customList.secretShareCode
                if (!shareCode.isNullOrBlank()) {
                    syncCustomListWithCloud(customList.listId)
                }
            }

            val joinedDao = joinedSecretListDao
            if (joinedDao != null) {
                val allJoined = joinedDao.getAllJoinedLists()
                for (joined in allJoined) {
                    val result = repo.getSecretSharedList(joined.shareCode)
                    if (result is Result.Success) {
                        val cloudList = result.data
                        if (cloudList.isRevoked) {
                            joinedDao.deleteByShareCode(joined.shareCode)
                        } else {
                            joinedDao.insertOrUpdate(
                                joined.copy(
                                    title = cloudList.title,
                                    description = cloudList.description,
                                    ownerName = cloudList.ownerName,
                                    coverImageUrl = cloudList.previewPosters.firstOrNull(),
                                    itemCount = cloudList.items.size,
                                    isCollaborative = cloudList.isCollaborative
                                )
                            )
                        }
                    }
                }
            }
            Result.Success(Unit)
        } catch (_: Exception) {
            Result.Error(Failure.CoreFailure.NetworkFailure)
        }
    }

    override suspend fun syncCustomListWithCloud(listId: String): Result<Unit, Failure<*>> {
        val repo = secretSharedListRepository?.get() ?: return Result.Success(Unit)
        return try {
            val listWithItems = customListDao.getListWithItemsFlow(listId).firstOrNull()
                ?: return Result.Success(Unit)
            val shareCode = listWithItems.list.secretShareCode ?: return Result.Success(Unit)

            val result = repo.getSecretSharedList(shareCode)
            if (result is Result.Success) {
                val cloudList = result.data
                if (cloudList.isRevoked) {
                    customListDao.updateSecretShareCode(listId, null)
                    return Result.Success(Unit)
                }

                val existingItems = listWithItems.items
                val existingMediaIds = existingItems.map { it.mediaId }.toSet()
                val cloudItems = cloudList.items
                val cloudMediaIds = cloudItems.map { it.mediaId }.toSet()

                for (cloudItem in cloudItems) {
                    if (!existingMediaIds.contains(cloudItem.mediaId)) {
                        customListDao.insertListItem(
                            CustomListItemEntity(
                                listId = listId,
                                mediaId = cloudItem.mediaId,
                                mediaType = cloudItem.mediaType.toStorageKey(),
                                title = cloudItem.title,
                                posterImageUrl = cloudItem.posterImageUrl,
                                backdropImageUrl = cloudItem.backdropImageUrl,
                                voteAvg = cloudItem.voteAvg,
                                userNotes = null,
                                rankOrder = existingItems.size,
                                addedAt = if (cloudItem.addedAtEpochMs > 0) cloudItem.addedAtEpochMs else System.currentTimeMillis()
                            )
                        )
                    }
                }

                for (localItem in existingItems) {
                    if (!cloudMediaIds.contains(localItem.mediaId)) {
                        customListDao.deleteListItem(listId, localItem.mediaId)
                    }
                }

                customListDao.updateList(
                    listId = listId,
                    title = cloudList.title.ifBlank { listWithItems.list.title },
                    description = cloudList.description ?: listWithItems.list.description,
                    updatedAt = cloudList.updatedAtEpochMs
                )
            }
            Result.Success(Unit)
        } catch (_: Exception) {
            Result.Error(Failure.CoreFailure.NetworkFailure)
        }
    }

    private fun JoinedSecretListEntity.toJoinedSecretList(): JoinedSecretList {
        return JoinedSecretList(
            shareCode = shareCode,
            title = title,
            description = description,
            ownerName = ownerName,
            coverImageUrl = coverImageUrl,
            itemCount = itemCount,
            isCollaborative = isCollaborative,
            lastOpenedEpochMs = lastOpenedEpochMs
        )
    }

    private fun CustomListWithItems.toCustomList(): CustomList {
        return CustomList(
            listId = list.listId,
            title = list.title,
            description = list.description,
            coverImageUrl = list.coverImageUrl,
            isPublic = list.isPublic,
            isCloned = list.isCloned,
            sourceAuthorName = list.sourceAuthorName,
            secretShareCode = list.secretShareCode,
            sourceCommunityListId = list.sourceCommunityListId,
            items = items.map { it.toCustomListItem() },
            createdAt = list.createdAt,
            updatedAt = list.updatedAt
        )
    }

    private fun CustomListWithItems.toCustomList(
        customPosters: CustomPosterOverrides
    ): CustomList {
        return CustomList(
            listId = list.listId,
            title = list.title,
            description = list.description,
            coverImageUrl = list.coverImageUrl,
            isPublic = list.isPublic,
            isCloned = list.isCloned,
            sourceAuthorName = list.sourceAuthorName,
            secretShareCode = list.secretShareCode,
            sourceCommunityListId = list.sourceCommunityListId,
            items = items.map { entity -> entity.toCustomListItem(customPosters) },
            createdAt = list.createdAt,
            updatedAt = list.updatedAt
        )
    }

    private fun CustomListItemEntity.toCustomListItem(
        customPosters: CustomPosterOverrides = CustomPosterOverrides.Empty
    ): CustomListItem {
        val resolvedMediaType = mediaType.toMediaType()
        return CustomListItem(
            listId = listId,
            mediaId = mediaId,
            mediaType = resolvedMediaType,
            title = title,
            posterImageUrl = customPosters.resolvePosterUrl(
                mediaId = mediaId,
                mediaType = resolvedMediaType,
                fallbackPosterUrl = posterImageUrl
            ),
            backdropImageUrl = backdropImageUrl,
            voteAvg = voteAvg,
            userNotes = userNotes,
            rankOrder = rankOrder,
            addedAt = addedAt
        )
    }

    private fun FavoriteEntity.toSavedMediaItem(
        customPosters: CustomPosterOverrides = CustomPosterOverrides.Empty
    ): SavedMediaItem {
        val resolvedMediaType = mediaType.toMediaType()
        return SavedMediaItem(
            mediaId = mediaId,
            mediaType = resolvedMediaType,
            title = title,
            posterImageUrl = customPosters.resolvePosterUrl(
                mediaId = mediaId,
                mediaType = resolvedMediaType,
                fallbackPosterUrl = posterImageUrl
            ),
            backdropImageUrl = backdropImageUrl,
            voteAvg = voteAvg,
            releaseDate = releaseDate,
            addedAt = addedAt
        )
    }

    private fun WatchlistEntity.toSavedMediaItem(
        customPosters: CustomPosterOverrides = CustomPosterOverrides.Empty
    ): SavedMediaItem {
        val resolvedMediaType = mediaType.toMediaType()
        return SavedMediaItem(
            mediaId = mediaId,
            mediaType = resolvedMediaType,
            title = title,
            posterImageUrl = customPosters.resolvePosterUrl(
                mediaId = mediaId,
                mediaType = resolvedMediaType,
                fallbackPosterUrl = posterImageUrl
            ),
            backdropImageUrl = backdropImageUrl,
            voteAvg = voteAvg,
            releaseDate = releaseDate,
            addedAt = addedAt
        )
    }

    private fun WatchHistoryEntity.toSavedMediaItem(
        customPosters: CustomPosterOverrides = CustomPosterOverrides.Empty
    ): SavedMediaItem {
        val resolvedMediaType = mediaType.toMediaType()
        return SavedMediaItem(
            mediaId = mediaId,
            mediaType = resolvedMediaType,
            title = title,
            posterImageUrl = customPosters.resolvePosterUrl(
                mediaId = mediaId,
                mediaType = resolvedMediaType,
                fallbackPosterUrl = posterImageUrl
            ),
            backdropImageUrl = "",
            voteAvg = voteAvg,
            releaseDate = "",
            addedAt = watchedAt
        )
    }

    private fun MediaType.toStorageKey(): String = when (this) {
        MediaType.Movie -> "movie"
        MediaType.Tv -> "tv"
        MediaType.Person -> "person"
        MediaType.Unknown -> "unknown"
    }

    private fun String.toMediaType(): MediaType = when (this.lowercase()) {
        "movie" -> MediaType.Movie
        "tv" -> MediaType.Tv
        "person" -> MediaType.Person
        else -> MediaType.Unknown
    }

    private companion object {
        const val BATCH_DELETE_CHUNK_SIZE = 500
    }
}

