package com.ssverma.feature.community.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.ssverma.core.backup.auth.GoogleAuthClient
import com.ssverma.core.ccm.AppConfigProvider
import com.ssverma.core.storage.keyvalue.KeyValueStorage
import com.ssverma.core.storage.keyvalue.KeyValueStorageClient
import com.ssverma.core.storage.keyvalue.KeyValueStorageConfig
import com.ssverma.core.storage.keyvalue.observe
import com.ssverma.core.storage.keyvalue.read
import com.ssverma.core.storage.keyvalue.write
import com.ssverma.shared.analytics.community.FirestoreAuditTracker
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.community.Comment
import com.ssverma.shared.domain.model.community.CommunityCuratedList
import com.ssverma.shared.domain.model.community.CommunityCuratedListItem
import com.ssverma.shared.domain.model.community.CommunityListCategories
import com.ssverma.shared.domain.model.community.CommunityModerationConfig
import com.ssverma.shared.domain.model.community.CommunityOptimizationConfig
import com.ssverma.shared.domain.model.community.DailyPoll
import com.ssverma.shared.domain.model.community.DailyPollQuestion
import com.ssverma.shared.domain.model.community.DailyPollQuestionBank
import com.ssverma.shared.domain.model.community.DeleteCommentParams
import com.ssverma.shared.domain.model.community.DiscussionTarget
import com.ssverma.shared.domain.model.community.EditCommentParams
import com.ssverma.shared.domain.model.community.MediaReactionTag
import com.ssverma.shared.domain.model.community.MediaReactions
import com.ssverma.shared.domain.model.community.PostCommentParams
import com.ssverma.shared.domain.model.community.PostCreditsOption
import com.ssverma.shared.domain.model.community.PostCreditsSummary
import com.ssverma.shared.domain.model.community.PublishCustomListParams
import com.ssverma.shared.domain.model.community.ReportCommentParams
import com.ssverma.shared.domain.model.community.ReportCommunityListParams
import com.ssverma.shared.domain.model.community.ToggleCommentUpvoteParams
import com.ssverma.shared.domain.model.community.ToggleListUpvoteParams
import com.ssverma.shared.domain.model.community.TrendingDiscussion
import com.ssverma.shared.domain.model.community.UnpublishCustomListParams
import com.ssverma.shared.domain.repository.CommunityRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class CommunityRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val googleAuthClient: GoogleAuthClient,
    private val appConfigProvider: AppConfigProvider,
    private val firestoreAuditTracker: FirestoreAuditTracker,
    keyValueStorageClient: KeyValueStorageClient
) : CommunityRepository {

    private val storage: KeyValueStorage = keyValueStorageClient.createKeyValueStorage(
        context = context,
        config = KeyValueStorageConfig(fileName = "community_prefs")
    )

    private val gson = Gson()
    private val repositoryScope = CoroutineScope(Dispatchers.IO)

    private val isDebug: Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    private val colPrefix = if (isDebug) "dev_" else ""
    private val colDailyPollCatalog get() = "${colPrefix}daily_poll_catalog"
    private val colMediaReactions get() = "${colPrefix}media_reactions"
    private val colUserMediaReactions get() = "${colPrefix}user_media_reactions"
    private val colDailyPolls get() = "${colPrefix}daily_polls"
    private val colUserDailyPollVotes get() = "${colPrefix}user_daily_poll_votes"
    private val colMediaDiscussions get() = "${colPrefix}media_discussions"
    private val colCommunityCuratedLists get() = "${colPrefix}community_curated_lists"
    private val colUserListInteractions get() = "${colPrefix}user_list_interactions"

    private val installationIdKey = stringPreferencesKey("community_installation_id")
    private val keyPollCatalogJson = stringPreferencesKey("poll_catalog_json")
    private val keyPollCatalogVersion = intPreferencesKey("poll_catalog_version")
    private val keyPollCatalogLastFetched = longPreferencesKey("poll_catalog_last_fetched_epoch")
    private val keyPollEnabled = booleanPreferencesKey("poll_enabled")
    private fun scopedUpvotedKey(userId: String): Preferences.Key<String> {
        return stringPreferencesKey("community_upvoted_list_ids_$userId")
    }

    private fun scopedClonedKey(userId: String): Preferences.Key<String> {
        return stringPreferencesKey("community_cloned_list_ids_$userId")
    }

    private suspend fun getCachedUpvotedListIds(): MutableSet<String> {
        val userId = getEffectiveUserId()
        val json: String = storage.read(key = scopedUpvotedKey(userId)) ?: return mutableSetOf()
        return try {
            gson.fromJson<Set<String>>(json, object : TypeToken<Set<String>>() {}.type)
                .toMutableSet()
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    private suspend fun getCachedClonedListIds(): MutableSet<String> {
        val userId = getEffectiveUserId()
        val json: String = storage.read(key = scopedClonedKey(userId)) ?: return mutableSetOf()
        return try {
            gson.fromJson<Set<String>>(json, object : TypeToken<Set<String>>() {}.type)
                .toMutableSet()
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    private fun scopedBlockedUsersKey(userId: String): Preferences.Key<String> {
        return stringPreferencesKey("community_blocked_user_ids_$userId")
    }

    private val blockedUserIdsFlow = MutableStateFlow<Set<String>>(emptySet())

    private suspend fun getCachedBlockedUserIds(): MutableSet<String> {
        val userId = getEffectiveUserId()
        val json: String =
            storage.read(key = scopedBlockedUsersKey(userId)) ?: return mutableSetOf()
        return try {
            gson.fromJson<Set<String>>(json, object : TypeToken<Set<String>>() {}.type)
                .toMutableSet()
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    // In-memory cache for instant 0ms optimistic updates
    private val optimisticReactionsCache =
        ConcurrentHashMap<String, MutableStateFlow<MediaReactions>>()

    private val reactionsFetchTimestamps =
        ConcurrentHashMap<String, Long>()

    private val cachedAggregateReactions =
        ConcurrentHashMap<String, CachedAggregateReactions>()

    private val cachedUserReactions =
        ConcurrentHashMap<String, CachedUserReactions>()

    private data class CachedAggregateReactions(
        val tagCounts: Map<MediaReactionTag, Int> = emptyMap(),
        val totalReactions: Int = 0,
        val postCredits: PostCreditsSummary = PostCreditsSummary.Empty
    )

    private data class CachedUserReactions(
        val selectedTags: Set<MediaReactionTag> = emptySet(),
        val postCreditsVote: PostCreditsOption? = null
    )

    private val optimisticDailyPollCache =
        ConcurrentHashMap<String, MutableStateFlow<DailyPoll>>()

    private val dailyPollFetchTimestamps =
        ConcurrentHashMap<String, Long>()

    private var cachedTrendingDiscussions: List<TrendingDiscussion>? = null
    private var lastTrendingDiscussionsFetchMs: Long = 0L

    private fun scopedPollVotedKey(userId: String, dateStr: String): Preferences.Key<Boolean> {
        return booleanPreferencesKey("community_poll_voted_${userId}_$dateStr")
    }

    private val optimisticDiscussionsCache =
        ConcurrentHashMap<String, MutableStateFlow<List<Comment>>>()

    private data class CommentOverride(
        val upvotesCount: Int? = null,
        val isUpvotedByMe: Boolean? = null,
        val content: String? = null,
        val isSpoiler: Boolean? = null,
        val isEdited: Boolean? = null,
        val isDeleted: Boolean = false
    )

    private val optimisticCommentOverrides =
        ConcurrentHashMap<String, MutableStateFlow<Map<String, CommentOverride>>>()

    private val latestCommentsCache =
        ConcurrentHashMap<String, Map<String, Comment>>()

    private val threadSessionTimestamps =
        ConcurrentHashMap<String, Long>()

    private val cachedThreadComments =
        ConcurrentHashMap<String, List<Comment>>()

    private val latestCommunityListsCache =
        ConcurrentHashMap<String, CommunityCuratedList>()

    private var cachedCommunityCuratedLists: List<CommunityCuratedList>? = null
    private var lastCommunityListsFetchTimestamp: Long = 0L

    private val upvoteLocks = ConcurrentHashMap<String, Mutex>()
    private val listUpvoteLocks = ConcurrentHashMap<String, Mutex>()

    /**
     * Encapsulates session-stable ordering for community lists to prevent
     * visual fluctuation and jumping when users like/unlike or clone lists.
     */
    private class StableListOrderTracker {
        private val rankMap = ConcurrentHashMap<String, Int>()

        fun updateRanks(
            rawLists: List<CommunityCuratedList>,
            currentUserId: String
        ) {
            if (rankMap.isEmpty()) {
                // Initial baseline sort by popularity score, then recency
                val initialSorted = rawLists.sortedWith(
                    compareByDescending<CommunityCuratedList> { it.upvotesCount * 2 + it.clonesCount }
                        .thenByDescending { it.createdAtEpochMs }
                )
                initialSorted.forEachIndexed { index, list ->
                    rankMap[list.listId] = index
                }
            } else {
                // Incorporate any newly discovered lists without disturbing existing item ranks
                rawLists.forEach { list ->
                    if (!rankMap.containsKey(list.listId)) {
                        val newRank = if (list.authorId == currentUserId) {
                            -1 // Anchor user's newly published list at the top
                        } else {
                            rankMap.size
                        }
                        rankMap[list.listId] = newRank
                    }
                }
            }
        }

        fun sortByStableOrder(lists: List<CommunityCuratedList>): List<CommunityCuratedList> {
            return lists.sortedWith(
                compareBy<CommunityCuratedList> { rankMap[it.listId] ?: Int.MAX_VALUE }
                    .thenByDescending { it.createdAtEpochMs }
            )
        }
    }

    private data class ListOverride(
        val upvotesCount: Long? = null,
        val isUpvotedByMe: Boolean? = null,
        val clonesCount: Long? = null,
        val isClonedByMe: Boolean? = null,
        val isPublished: Boolean? = null
    )

    private val optimisticListOverrides =
        MutableStateFlow<Map<String, ListOverride>>(emptyMap())

    private val keyCommunityGuidelinesAccepted =
        booleanPreferencesKey("community_guidelines_accepted")
    private val acceptedGuidelinesFlow = MutableStateFlow(false)

    init {
        repositoryScope.launch {
            blockedUserIdsFlow.value = getCachedBlockedUserIds()
            acceptedGuidelinesFlow.value =
                storage.read(key = keyCommunityGuidelinesAccepted, default = false)
        }
        // Trigger background catalog sync on startup
        repositoryScope.launch {
            syncCatalogIfStale()
        }
    }

    private suspend fun syncCatalogIfStale() {
        try {
            val lastFetched = storage.read(key = keyPollCatalogLastFetched, default = 0L)
            val now = System.currentTimeMillis()
            val isStale = (now - lastFetched) > TimeUnit.HOURS.toMillis(24)

            if (isStale) {
                val doc = firestore.collection(colDailyPollCatalog)
                    .document("active_catalog")
                    .get()
                    .await()

                if (doc != null && doc.exists()) {
                    val remoteVersion = doc.getLong("catalogVersion")?.toInt() ?: 1
                    val isEnabled = doc.getBoolean("enabled") ?: true
                    val rawQuestions = doc.get("questions") as? List<*>

                    if (rawQuestions != null) {
                        val parsedQuestions = mutableListOf<DailyPollQuestion>()
                        for (item in rawQuestions) {
                            val map = item as? Map<*, *> ?: continue
                            val id = (map["id"] as? Number)?.toInt() ?: 0
                            val question = map["question"]?.toString().orEmpty()
                            val options =
                                (map["options"] as? List<*>)?.map { it.toString() } ?: emptyList()
                            val scheduledDate = map["scheduledDate"]?.toString()
                            if (question.isNotBlank() && options.isNotEmpty()) {
                                parsedQuestions.add(
                                    DailyPollQuestion(
                                        id = id,
                                        question = question,
                                        options = options,
                                        scheduledDate = scheduledDate
                                    )
                                )
                            }
                        }

                        if (parsedQuestions.isNotEmpty()) {
                            val jsonString = gson.toJson(parsedQuestions)
                            storage.write(key = keyPollCatalogJson, value = jsonString)
                            storage.write(key = keyPollCatalogVersion, value = remoteVersion)
                            storage.write(key = keyPollEnabled, value = isEnabled)
                            storage.write(key = keyPollCatalogLastFetched, value = now)
                        }
                    }
                } else {
                    // Seed questions from assets to Firestore if not yet populated on Firebase
                    val assetQuestions = loadQuestionsFromAsset()
                    if (assetQuestions.isNotEmpty()) {
                        val seedDoc = mapOf(
                            "catalogVersion" to 1,
                            "enabled" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "questions" to assetQuestions.map { q ->
                                val map = mutableMapOf<String, Any>(
                                    "id" to q.id,
                                    "question" to q.question,
                                    "options" to q.options
                                )
                                q.scheduledDate?.let { map["scheduledDate"] = it }
                                map
                            }
                        )
                        firestore.collection(colDailyPollCatalog)
                            .document("active_catalog")
                            .set(seedDoc)
                            .await()

                        storage.write(key = keyPollCatalogJson, value = gson.toJson(assetQuestions))
                        storage.write(key = keyPollCatalogVersion, value = 1)
                        storage.write(key = keyPollEnabled, value = true)
                        storage.write(key = keyPollCatalogLastFetched, value = now)
                    }
                }
            }
        } catch (_: Exception) {
            // Fail gracefully, use cached catalog
        }
    }

    private suspend fun getActiveQuestions(): List<DailyPollQuestion> {
        val cachedJson = storage.read(key = keyPollCatalogJson)
        if (!cachedJson.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<DailyPollQuestion>>() {}.type
                val parsed: List<DailyPollQuestion>? = gson.fromJson(cachedJson, type)
                val sanitized =
                    parsed?.filter { !it.question.isNullOrBlank() && !it.options.isNullOrEmpty() }
                if (!sanitized.isNullOrEmpty()) {
                    return sanitized
                }
            } catch (_: Exception) {
                // Ignore error, fallback to asset
            }
        }
        val assetQuestions = loadQuestionsFromAsset()
        val validAssetQuestions =
            assetQuestions.filter { !it.question.isNullOrBlank() && !it.options.isNullOrEmpty() }
        if (validAssetQuestions.isNotEmpty()) {
            storage.write(key = keyPollCatalogJson, value = gson.toJson(validAssetQuestions))
            return validAssetQuestions
        }
        return emptyList()
    }

    private fun loadQuestionsFromAsset(): List<DailyPollQuestion> {
        return try {
            context.assets.open("daily_polls_catalog.json").use { inputStream ->
                val jsonString = inputStream.bufferedReader().readText()
                val jsonObject = gson.fromJson(jsonString, Map::class.java)
                val rawQuestions = jsonObject["questions"] as? List<*> ?: return emptyList()
                val parsed = mutableListOf<DailyPollQuestion>()
                for (item in rawQuestions) {
                    val map = item as? Map<*, *> ?: continue
                    val id = (map["id"] as? Number)?.toInt() ?: 0
                    val question = map["question"]?.toString().orEmpty()
                    val options = (map["options"] as? List<*>)?.map { it.toString() } ?: emptyList()
                    val scheduledDate = map["scheduledDate"]?.toString()
                    if (question.isNotBlank() && options.isNotEmpty()) {
                        parsed.add(
                            DailyPollQuestion(
                                id = id,
                                question = question,
                                options = options,
                                scheduledDate = scheduledDate
                            )
                        )
                    }
                }
                parsed
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun getEffectiveUserId(): String {
        return googleAuthClient.getEffectiveUserId()
    }

    private fun getMediaDocKey(mediaType: MediaType, mediaId: Int): String {
        val typeStr = when (mediaType) {
            MediaType.Movie -> "movie"
            MediaType.Tv -> "tv"
            MediaType.Person -> "person"
            MediaType.Unknown -> "unknown"
        }
        return "${typeStr}_$mediaId"
    }

    private fun getUserDocKey(userId: String, mediaType: MediaType, mediaId: Int): String {
        val typeStr = when (mediaType) {
            MediaType.Movie -> "movie"
            MediaType.Tv -> "tv"
            MediaType.Person -> "person"
            MediaType.Unknown -> "unknown"
        }
        return "${userId}_${typeStr}_$mediaId"
    }

    private fun MediaType.toStorageKey(): String = when (this) {
        MediaType.Movie -> "movie"
        MediaType.Tv -> "tv"
        MediaType.Person -> "person"
        MediaType.Unknown -> "unknown"
    }

    override fun getMediaReactions(mediaType: MediaType, mediaId: Int): Flow<MediaReactions> {
        val mediaKey = getMediaDocKey(mediaType = mediaType, mediaId = mediaId)
        val optimisticFlow = optimisticReactionsCache.getOrPut(mediaKey) {
            MutableStateFlow(
                MediaReactions.empty(mediaType = mediaType, mediaId = mediaId)
            )
        }

        val now = System.currentTimeMillis()
        val lastFetch = reactionsFetchTimestamps[mediaKey] ?: 0L
        val ttlMinutes = appConfigProvider.getLong(
            CommunityOptimizationConfig.REMOTE_KEY_REACTIONS_CACHE_TTL_MINUTES,
            TimeUnit.MILLISECONDS.toMinutes(CommunityOptimizationConfig.DEFAULT_REACTIONS_CACHE_TTL_MS)
        )
        val ttlMs = TimeUnit.MINUTES.toMillis(ttlMinutes)
        val isSessionValid =
            (lastFetch > 0L) && (now - lastFetch < ttlMs) && cachedAggregateReactions.containsKey(
                mediaKey
            )

        val aggregateFlow = callbackFlow {
            val queryStartTime = System.currentTimeMillis()
            if (isSessionValid) {
                firestoreAuditTracker.trackQuery(
                    queryTag = "reactions_aggregate",
                    screenName = null,
                    docsCount = 1,
                    isFromCache = true,
                    durationMs = 0L
                )
                trySend(cachedAggregateReactions[mediaKey] ?: CachedAggregateReactions())
            }

            val docRef = firestore.collection(colMediaReactions).document(mediaKey)
            val listener = docRef.addSnapshotListener { snapshot, error ->
                val durationMs = System.currentTimeMillis() - queryStartTime
                if (error != null) {
                    firestoreAuditTracker.trackFirestoreError(
                        queryTag = "reactions_aggregate",
                        throwable = error,
                        durationMs = durationMs
                    )
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    firestoreAuditTracker.trackQuery(
                        queryTag = "reactions_aggregate",
                        screenName = null,
                        docsCount = if (snapshot.exists()) 1 else 0,
                        isFromCache = snapshot.metadata.isFromCache,
                        durationMs = durationMs
                    )
                }

                if (snapshot != null && snapshot.exists()) {
                    val rawTagCounts = snapshot.get("tagCounts") as? Map<*, *>
                    val parsedTagCounts = mutableMapOf<MediaReactionTag, Int>()

                    rawTagCounts?.forEach { (k, v) ->
                        val tag = MediaReactionTag.fromTagKey(k.toString())
                        val count = (v as? Number)?.toInt() ?: 0
                        if (tag != null && count > 0) {
                            parsedTagCounts[tag] = count
                        }
                    }

                    val totalReactions = (snapshot.getLong("totalReactions"))?.toInt()
                        ?: parsedTagCounts.values.sum()

                    val rawPostCredits = snapshot.get("postCredits") as? Map<*, *>
                    val parsedPostCredits = PostCreditsSummary(
                        midCreditsCount = (rawPostCredits?.get(PostCreditsOption.MID_CREDITS.key) as? Number)
                            ?.toInt()?.coerceAtLeast(0) ?: 0,
                        postCreditsCount = (rawPostCredits?.get(PostCreditsOption.POST_CREDITS.key) as? Number)
                            ?.toInt()?.coerceAtLeast(0) ?: 0,
                        noneCount = (rawPostCredits?.get(PostCreditsOption.NONE.key) as? Number)
                            ?.toInt()?.coerceAtLeast(0) ?: 0
                    )

                    val result = CachedAggregateReactions(
                        tagCounts = parsedTagCounts,
                        totalReactions = totalReactions,
                        postCredits = parsedPostCredits
                    )
                    cachedAggregateReactions[mediaKey] = result
                    reactionsFetchTimestamps[mediaKey] = System.currentTimeMillis()
                    trySend(result)
                } else {
                    val result = CachedAggregateReactions()
                    cachedAggregateReactions[mediaKey] = result
                    reactionsFetchTimestamps[mediaKey] = System.currentTimeMillis()
                    trySend(result)
                }
            }
            awaitClose { listener.remove() }
        }

        val userReactionFlow = callbackFlow {
            val queryStartTime = System.currentTimeMillis()
            val userId = getEffectiveUserId()
            val userDocKey =
                getUserDocKey(userId = userId, mediaType = mediaType, mediaId = mediaId)

            if (isSessionValid) {
                firestoreAuditTracker.trackQuery(
                    queryTag = "reactions_user",
                    screenName = null,
                    docsCount = 1,
                    isFromCache = true,
                    durationMs = 0L
                )
                trySend(cachedUserReactions[userDocKey] ?: CachedUserReactions())
            }

            val docRef = firestore.collection(colUserMediaReactions).document(userDocKey)

            val listener = docRef.addSnapshotListener { snapshot, error ->
                val durationMs = System.currentTimeMillis() - queryStartTime
                if (error != null) {
                    firestoreAuditTracker.trackFirestoreError(
                        queryTag = "reactions_user",
                        throwable = error,
                        durationMs = durationMs
                    )
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    firestoreAuditTracker.trackQuery(
                        queryTag = "reactions_user",
                        screenName = null,
                        docsCount = if (snapshot.exists()) 1 else 0,
                        isFromCache = snapshot.metadata.isFromCache,
                        durationMs = durationMs
                    )
                }

                if (snapshot != null && snapshot.exists()) {
                    val rawSelectedTags = snapshot.get("selectedTags") as? List<*>
                    val selectedTags = rawSelectedTags?.mapNotNull {
                        MediaReactionTag.fromTagKey(it.toString())
                    }?.toSet() ?: emptySet()
                    val postCreditsVote =
                        PostCreditsOption.fromKey(snapshot.getString("postCreditsVote"))

                    val userReactions = CachedUserReactions(
                        selectedTags = selectedTags,
                        postCreditsVote = postCreditsVote
                    )
                    cachedUserReactions[userDocKey] = userReactions
                    trySend(userReactions)
                } else {
                    val emptyUserReactions = CachedUserReactions()
                    cachedUserReactions[userDocKey] = emptyUserReactions
                    trySend(emptyUserReactions)
                }
            }
            awaitClose { listener.remove() }
        }

        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_COMMUNITY_REACTIONS_ENABLED, true)

        return combine(
            optimisticFlow,
            aggregateFlow,
            userReactionFlow,
            remoteEnabledFlow
        ) { optimistic, aggregate, userState, isRemotelyEnabled ->
            if (!isRemotelyEnabled) {
                return@combine MediaReactions.empty(mediaType = mediaType, mediaId = mediaId)
                    .copy(isEnabled = false)
            }

            val mergedTagCounts = if (aggregate.tagCounts.isNotEmpty()) {
                aggregate.tagCounts
            } else {
                optimistic.tagCounts
            }

            val mergedTotal = if (aggregate.totalReactions > 0) {
                aggregate.totalReactions
            } else {
                optimistic.totalReactions
            }

            val mergedUserTags = if (userState.selectedTags.isNotEmpty()) {
                userState.selectedTags
            } else {
                optimistic.userSelectedTags
            }

            val mergedPostCredits = if (aggregate.postCredits.hasConsensus) {
                aggregate.postCredits.copy(userVote = userState.postCreditsVote)
            } else {
                optimistic.postCredits.copy(
                    userVote = userState.postCreditsVote ?: optimistic.postCredits.userVote
                )
            }

            MediaReactions(
                mediaType = mediaType,
                mediaId = mediaId,
                tagCounts = mergedTagCounts,
                totalReactions = mergedTotal,
                userSelectedTags = mergedUserTags,
                postCredits = mergedPostCredits,
                isEnabled = isRemotelyEnabled
            )
        }
    }

    override suspend fun toggleMediaReaction(
        mediaType: MediaType,
        mediaId: Int,
        tag: MediaReactionTag
    ): Result<MediaReactions, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_REACTIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            val mediaKey = getMediaDocKey(mediaType = mediaType, mediaId = mediaId)
            val userId = getEffectiveUserId()
            val userDocKey =
                getUserDocKey(userId = userId, mediaType = mediaType, mediaId = mediaId)

            val optimisticFlow = optimisticReactionsCache.getOrPut(mediaKey) {
                MutableStateFlow(MediaReactions.empty(mediaType = mediaType, mediaId = mediaId))
            }
            val current = optimisticFlow.value

            val isSelected = current.isTagSelected(tag = tag)
            val newSelectedTags = if (isSelected) {
                current.userSelectedTags - tag
            } else {
                current.userSelectedTags + tag
            }

            val currentCount = current.getCountForTag(tag = tag)
            val newCount = if (isSelected) {
                (currentCount - 1).coerceAtLeast(0)
            } else {
                currentCount + 1
            }

            val newTagCounts = current.tagCounts.toMutableMap().apply {
                if (newCount > 0) {
                    put(tag, newCount)
                } else {
                    remove(tag)
                }
            }

            val newTotal = if (isSelected) {
                (current.totalReactions - 1).coerceAtLeast(0)
            } else {
                current.totalReactions + 1
            }

            val optimisticUpdated = current.copy(
                tagCounts = newTagCounts,
                totalReactions = newTotal,
                userSelectedTags = newSelectedTags
            )

            // Emit instant 0ms local state update
            optimisticFlow.value = optimisticUpdated

            // Update in-memory session cache
            cachedAggregateReactions[mediaKey] = CachedAggregateReactions(
                tagCounts = newTagCounts,
                totalReactions = newTotal,
                postCredits = current.postCredits.copy(userVote = null)
            )
            cachedUserReactions[userDocKey] = CachedUserReactions(
                selectedTags = newSelectedTags,
                postCreditsVote = current.postCredits.userVote
            )
            reactionsFetchTimestamps[mediaKey] = System.currentTimeMillis()

            // Background Firestore Batch Update
            val batch = firestore.batch()
            val mediaDocRef = firestore.collection(colMediaReactions).document(mediaKey)
            val userDocRef = firestore.collection(colUserMediaReactions).document(userDocKey)

            val incrementVal = if (isSelected) -1L else 1L
            val tagFieldPath = "tagCounts.${tag.tagKey}"

            batch.set(
                mediaDocRef,
                mapOf(
                    tagFieldPath to FieldValue.increment(incrementVal),
                    "totalReactions" to FieldValue.increment(incrementVal),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            val userTagsUpdate = if (isSelected) {
                FieldValue.arrayRemove(tag.tagKey)
            } else {
                FieldValue.arrayUnion(tag.tagKey)
            }

            batch.set(
                userDocRef,
                mapOf(
                    "selectedTags" to userTagsUpdate,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            batch.commit().await()

            Result.Success(optimisticUpdated)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun votePostCredits(
        mediaType: MediaType,
        mediaId: Int,
        option: PostCreditsOption
    ): Result<MediaReactions, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_REACTIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            val mediaKey = getMediaDocKey(mediaType = mediaType, mediaId = mediaId)
            val userId = getEffectiveUserId()
            val userDocKey =
                getUserDocKey(userId = userId, mediaType = mediaType, mediaId = mediaId)

            val optimisticFlow = optimisticReactionsCache.getOrPut(mediaKey) {
                MutableStateFlow(MediaReactions.empty(mediaType = mediaType, mediaId = mediaId))
            }
            val currentAggregate = cachedAggregateReactions[mediaKey]
            val currentUser = cachedUserReactions[userDocKey]
            val basePostCredits =
                (currentAggregate?.postCredits ?: optimisticFlow.value.postCredits)
                    .copy(
                        userVote = currentUser?.postCreditsVote
                            ?: optimisticFlow.value.postCredits.userVote
                    )
            val optimisticPostCredits = basePostCredits.applyVote(option)
            val optimisticUpdated = optimisticFlow.value.copy(
                postCredits = optimisticPostCredits
            )

            // Instant local update
            optimisticFlow.value = optimisticUpdated
            cachedAggregateReactions[mediaKey] = CachedAggregateReactions(
                tagCounts = currentAggregate?.tagCounts ?: optimisticUpdated.tagCounts,
                totalReactions = currentAggregate?.totalReactions
                    ?: optimisticUpdated.totalReactions,
                postCredits = optimisticPostCredits.copy(userVote = null)
            )
            cachedUserReactions[userDocKey] = CachedUserReactions(
                selectedTags = currentUser?.selectedTags ?: optimisticUpdated.userSelectedTags,
                postCreditsVote = optimisticPostCredits.userVote
            )
            reactionsFetchTimestamps[mediaKey] = System.currentTimeMillis()

            val mediaDocRef = firestore.collection(colMediaReactions).document(mediaKey)
            val userDocRef = firestore.collection(colUserMediaReactions).document(userDocKey)

            firestore.runTransaction { transaction ->
                val userSnapshot = transaction.get(userDocRef)
                val previousVote = PostCreditsOption.fromKey(
                    userSnapshot.getString("postCreditsVote")
                )
                val nextVote = if (previousVote == option) null else option

                val mediaUpdates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (previousVote != null) {
                    mediaUpdates["postCredits.${previousVote.key}"] = FieldValue.increment(-1L)
                }
                if (nextVote != null) {
                    mediaUpdates["postCredits.${nextVote.key}"] = FieldValue.increment(1L)
                }
                transaction.set(mediaDocRef, mediaUpdates, SetOptions.merge())

                val userUpdates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "postCreditsVote" to (nextVote?.key ?: FieldValue.delete())
                )
                transaction.set(userDocRef, userUpdates, SetOptions.merge())
            }.await()

            Result.Success(optimisticUpdated)
        } catch (_: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override fun isTodayPollVotedFlow(date: LocalDate): Flow<Boolean> {
        val dateStr = date.toString()
        val optimisticFlow = optimisticDailyPollCache.getOrPut(dateStr) {
            MutableStateFlow(DailyPoll.empty(date))
        }

        return callbackFlow {
            val userId = getEffectiveUserId()
            val key = scopedPollVotedKey(userId = userId, dateStr = dateStr)
            val storageFlow = storage.observe(key = key, default = false)

            val job = repositoryScope.launch {
                combine(storageFlow, optimisticFlow) { isStoredVoted, optimisticPoll ->
                    isStoredVoted || optimisticPoll.hasVoted
                }.collect { voted ->
                    trySend(voted)
                }
            }
            awaitClose { job.cancel() }
        }
    }

    override fun getDailyPoll(date: LocalDate, forceRefresh: Boolean): Flow<DailyPoll> {
        val dateStr = date.toString()
        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_DAILY_POLLS_ENABLED, true)

        val optimisticFlow = optimisticDailyPollCache.getOrPut(dateStr) {
            MutableStateFlow(DailyPoll.empty(date))
        }

        return callbackFlow {
            val questions = getActiveQuestions()
            val resolvedQuestion = DailyPollQuestionBank.resolveQuestionForDate(
                date = date,
                questions = questions
            )
            val isEnabled = storage.read(key = keyPollEnabled, default = true)

            if (resolvedQuestion == null || resolvedQuestion.options.isEmpty() || !isEnabled) {
                trySend(DailyPoll.empty(date).copy(isEnabled = false))
                awaitClose { }
                return@callbackFlow
            }

            val ttlMinutes = appConfigProvider.getLong(
                CommunityOptimizationConfig.REMOTE_KEY_DAILY_POLL_CACHE_TTL_MINUTES,
                TimeUnit.MILLISECONDS.toMinutes(CommunityOptimizationConfig.DEFAULT_DAILY_POLL_CACHE_TTL_MS)
            )
            val ttlMs = TimeUnit.MINUTES.toMillis(ttlMinutes)
            val lastFetch = dailyPollFetchTimestamps[dateStr] ?: 0L
            val now = System.currentTimeMillis()
            val isCacheValid = !forceRefresh && (lastFetch > 0L) && (now - lastFetch < ttlMs)

            if (isCacheValid) {
                firestoreAuditTracker.trackQuery(
                    queryTag = "poll_active",
                    screenName = null,
                    docsCount = 1,
                    isFromCache = true,
                    durationMs = 0L
                )
                trySend(optimisticFlow.value)
                awaitClose { }
                return@callbackFlow
            }

            val queryStartTime = System.currentTimeMillis()
            try {
                val userId = getEffectiveUserId()
                val userVoteDocKey = "${userId}_$dateStr"

                // One-shot fetch aggregate poll doc
                val pollDoc = firestore.collection(colDailyPolls).document(dateStr).get().await()

                val rawVoteCounts = pollDoc?.get("voteCounts") as? Map<*, *>
                val optionsCount = resolvedQuestion.options.size
                val parsedVoteCounts = MutableList(optionsCount) { 0 }

                rawVoteCounts?.forEach { (k, v) ->
                    val index = k.toString().toIntOrNull()
                    val count = (v as? Number)?.toInt() ?: 0
                    if (index != null && index in 0 until optionsCount) {
                        parsedVoteCounts[index] = count.coerceAtLeast(0)
                    }
                }

                // Also check for flat keys like "voteCounts.0"
                for (i in 0 until optionsCount) {
                    val flatVal = pollDoc?.getLong("voteCounts.$i")?.toInt()
                    if (flatVal != null && parsedVoteCounts[i] == 0) {
                        parsedVoteCounts[i] = flatVal.coerceAtLeast(0)
                    }
                }

                val totalVotes = pollDoc?.getLong("totalVotes")?.toInt() ?: parsedVoteCounts.sum()

                // One-shot fetch user vote doc
                val userDoc =
                    firestore.collection(colUserDailyPollVotes).document(userVoteDocKey).get()
                        .await()
                val selectedIndex = userDoc?.getLong("selectedOptionIndex")?.toInt()

                val durationMs = System.currentTimeMillis() - queryStartTime
                val fetchedDocsCount = (if (pollDoc != null && pollDoc.exists()) 1 else 0) +
                        (if (userDoc != null && userDoc.exists()) 1 else 0)
                firestoreAuditTracker.trackQuery(
                    queryTag = "poll_active",
                    screenName = null,
                    docsCount = fetchedDocsCount,
                    isFromCache = pollDoc?.metadata?.isFromCache ?: false,
                    durationMs = durationMs
                )

                if (selectedIndex != null) {
                    storage.write(
                        key = scopedPollVotedKey(userId = userId, dateStr = dateStr),
                        value = true
                    )
                }

                val mergedDailyPoll = DailyPoll(
                    dateString = dateStr,
                    questionId = resolvedQuestion.id,
                    question = resolvedQuestion.question,
                    options = resolvedQuestion.options,
                    voteCounts = parsedVoteCounts.toList(),
                    totalVotes = totalVotes,
                    selectedOptionIndex = selectedIndex ?: optimisticFlow.value.selectedOptionIndex,
                    isEnabled = true
                )

                optimisticFlow.value = mergedDailyPoll
                dailyPollFetchTimestamps[dateStr] = now
                trySend(mergedDailyPoll)
            } catch (e: Exception) {
                val durationMs = System.currentTimeMillis() - queryStartTime
                firestoreAuditTracker.trackFirestoreError(
                    queryTag = "poll_active",
                    throwable = e,
                    durationMs = durationMs
                )
                trySend(optimisticFlow.value)
            }

            awaitClose { }
        }.combine(remoteEnabledFlow) { poll, isRemotelyEnabled ->
            poll.copy(isEnabled = poll.isEnabled && isRemotelyEnabled)
        }
    }

    override suspend fun voteDailyPoll(
        date: LocalDate,
        optionIndex: Int
    ): Result<DailyPoll, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_DAILY_POLLS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val dateStr = date.toString()
            val userId = getEffectiveUserId()
            val userVoteDocKey = "${userId}_$dateStr"

            val questions = getActiveQuestions()
            val resolvedQuestion = DailyPollQuestionBank.resolveQuestionForDate(
                date = date,
                questions = questions
            )
            if (resolvedQuestion == null || resolvedQuestion.options.isEmpty() || optionIndex !in resolvedQuestion.options.indices) {
                return Result.Error(Failure.CoreFailure.UnexpectedFailure)
            }

            val optimisticFlow = optimisticDailyPollCache.getOrPut(dateStr) {
                MutableStateFlow(
                    DailyPoll(
                        dateString = dateStr,
                        questionId = resolvedQuestion.id,
                        question = resolvedQuestion.question,
                        options = resolvedQuestion.options,
                        voteCounts = List(resolvedQuestion.options.size) { 0 },
                        totalVotes = 0,
                        selectedOptionIndex = null,
                        isEnabled = true
                    )
                )
            }

            val current = optimisticFlow.value
            if (current.selectedOptionIndex != null) {
                // Already voted today; lock vote to prevent extra writes
                return Result.Success(current)
            }

            val newVoteCounts = current.voteCounts.toMutableList()

            // If switching vote or initial vote
            if (optionIndex in newVoteCounts.indices) {
                newVoteCounts[optionIndex] = newVoteCounts[optionIndex] + 1
            }

            val newTotalVotes = current.totalVotes + 1

            val optimisticUpdated = DailyPoll(
                dateString = dateStr,
                questionId = resolvedQuestion.id,
                question = resolvedQuestion.question,
                options = resolvedQuestion.options,
                voteCounts = newVoteCounts.toList(),
                totalVotes = newTotalVotes,
                selectedOptionIndex = optionIndex,
                isEnabled = current.isEnabled
            )

            // 0ms Optimistic local update
            optimisticFlow.value = optimisticUpdated

            // Record vote locally in storage for instant offline resolution
            storage.write(
                key = scopedPollVotedKey(userId = userId, dateStr = dateStr),
                value = true
            )

            // Background Firestore Batch Write
            val batch = firestore.batch()
            val pollDocRef = firestore.collection(colDailyPolls).document(dateStr)
            val userDocRef = firestore.collection(colUserDailyPollVotes).document(userVoteDocKey)

            val voteCountsMap = mutableMapOf<String, Any>(
                optionIndex.toString() to FieldValue.increment(1L)
            )

            batch.set(
                pollDocRef,
                mapOf(
                    "questionId" to resolvedQuestion.id,
                    "question" to resolvedQuestion.question,
                    "options" to resolvedQuestion.options,
                    "voteCounts" to voteCountsMap,
                    "totalVotes" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            batch.set(
                userDocRef,
                mapOf(
                    "selectedOptionIndex" to optionIndex,
                    "questionId" to resolvedQuestion.id,
                    "votedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            batch.commit().await()

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "poll_vote",
                screenName = null,
                docsCount = 2,
                isFromCache = false,
                durationMs = durationMs
            )

            Result.Success(optimisticUpdated)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "poll_vote",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    private fun parseCommentDocument(
        doc: DocumentSnapshot,
        userId: String,
        maxReportThreshold: Int
    ): Comment? {
        val id = doc.id
        val authorId = doc.getString("authorId") ?: return null
        val authorName = doc.getString("authorName") ?: "Cinephile"
        val authorAvatarUrl = doc.getString("authorAvatarUrl")
        val content = doc.getString("content") ?: return null
        val isSpoiler = doc.getBoolean("isSpoiler") ?: false
        val upvotesCount = doc.getLong("upvotesCount")?.toInt() ?: 0
        val upvoterIds = doc.get("upvoterIds") as? List<*> ?: emptyList<Any>()
        val isUpvotedByMe = upvoterIds.any { it.toString() == userId }
        val isOwner = authorId == userId
        val isEdited = doc.getBoolean("isEdited") ?: false
        val isProUser = doc.getBoolean("isProUser") ?: false
        val parentId = doc.getString("parentId")
        val replyToAuthorName = doc.getString("replyToAuthorName")
        val repliesCount = doc.getLong("repliesCount")?.toInt() ?: 0
        val reportCount = doc.getLong("reportCount")?.toInt() ?: 0
        val createdAtEpochMs = doc.getLong("createdAtEpochMs")
            ?: doc.getTimestamp("createdAt")?.toDate()?.time
            ?: System.currentTimeMillis()

        return if (reportCount < maxReportThreshold) {
            Comment(
                id = id,
                authorId = authorId,
                authorName = authorName,
                authorAvatarUrl = authorAvatarUrl,
                content = content,
                isSpoiler = isSpoiler,
                upvotesCount = upvotesCount,
                isUpvotedByMe = isUpvotedByMe,
                isOwner = isOwner,
                isEdited = isEdited,
                isProUser = isProUser,
                parentId = parentId,
                replyToAuthorName = replyToAuthorName,
                repliesCount = repliesCount,
                reportCount = reportCount,
                createdAtEpochMs = createdAtEpochMs
            )
        } else null
    }

    override fun getDiscussions(
        target: DiscussionTarget,
        limit: Int?
    ): Flow<List<Comment>> {
        val pathKey = getDiscussionPathKey(target)
        val optimisticFlow = optimisticDiscussionsCache.getOrPut(pathKey) {
            MutableStateFlow(emptyList())
        }

        val effectiveLimit = (limit?.toLong()) ?: appConfigProvider.getLong(
            CommunityOptimizationConfig.REMOTE_KEY_DISCUSSION_COMMENTS_LIMIT,
            CommunityOptimizationConfig.DEFAULT_DISCUSSION_COMMENTS_LIMIT
        )

        val now = System.currentTimeMillis()
        val lastFetch = threadSessionTimestamps[pathKey] ?: 0L
        val ttlMinutes = appConfigProvider.getLong(
            CommunityOptimizationConfig.REMOTE_KEY_DISCUSSION_SESSION_CACHE_TTL_MINUTES,
            TimeUnit.MILLISECONDS.toMinutes(CommunityOptimizationConfig.DEFAULT_DISCUSSION_SESSION_CACHE_TTL_MS)
        )
        val ttlMs = TimeUnit.MINUTES.toMillis(ttlMinutes)
        val cached = cachedThreadComments[pathKey]
        val isSessionValid = (lastFetch > 0L) && (now - lastFetch < ttlMs) && (cached != null) &&
                (limit != null || cached.size >= effectiveLimit || cached.size < CommunityOptimizationConfig.DEFAULT_DISCUSSION_PREVIEW_LIMIT)

        val queryTag = if (limit != null) "discussions_preview" else "discussions_thread"

        if (isSessionValid) {
            optimisticFlow.value = cachedThreadComments[pathKey].orEmpty()
        }

        val firestoreFlow = callbackFlow {
            val queryStartTime = System.currentTimeMillis()
            if (isSessionValid) {
                firestoreAuditTracker.trackQuery(
                    queryTag = queryTag,
                    screenName = null,
                    docsCount = cachedThreadComments[pathKey]?.size ?: 0,
                    isFromCache = true,
                    durationMs = 0L
                )
                trySend(cachedThreadComments[pathKey].orEmpty())
            }

            val userId = getEffectiveUserId()
            val maxReportThreshold = appConfigProvider.getLong(
                REMOTE_KEY_COMMUNITY_MAX_REPORT_THRESHOLD,
                CommunityModerationConfig.DEFAULT_MAX_REPORT_THRESHOLD
            ).toInt()

            val commentsCollection = if (isSessionValid) {
                firestore
                    .collection(colMediaDiscussions)
                    .document(pathKey)
                    .collection("comments")
                    .whereGreaterThan("createdAtEpochMs", lastFetch)
                    .orderBy(
                        "createdAtEpochMs",
                        com.google.firebase.firestore.Query.Direction.DESCENDING
                    )
            } else {
                firestore
                    .collection(colMediaDiscussions)
                    .document(pathKey)
                    .collection("comments")
                    .orderBy(
                        "createdAtEpochMs",
                        com.google.firebase.firestore.Query.Direction.DESCENDING
                    )
                    .limit(effectiveLimit)
            }

            val listener = commentsCollection.addSnapshotListener { snapshot, error ->
                val durationMs = System.currentTimeMillis() - queryStartTime
                if (error != null) {
                    firestoreAuditTracker.trackFirestoreError(
                        queryTag = queryTag,
                        throwable = error,
                        durationMs = durationMs
                    )
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    firestoreAuditTracker.trackQuery(
                        queryTag = queryTag,
                        screenName = null,
                        docsCount = snapshot.documents.size,
                        isFromCache = snapshot.metadata.isFromCache,
                        durationMs = durationMs
                    )

                    val parsedComments = snapshot.documents.mapNotNull { doc ->
                        parseCommentDocument(doc, userId, maxReportThreshold)
                    }

                    if (isSessionValid) {
                        val currentCached = cachedThreadComments[pathKey].orEmpty()
                        val merged = (parsedComments + currentCached).distinctBy { it.id }
                            .sortedByDescending { it.createdAtEpochMs }
                        cachedThreadComments[pathKey] = merged
                        threadSessionTimestamps[pathKey] = System.currentTimeMillis()
                        trySend(merged)
                    } else {
                        cachedThreadComments[pathKey] = parsedComments
                        threadSessionTimestamps[pathKey] = System.currentTimeMillis()
                        trySend(parsedComments)
                    }
                }
            }
            awaitClose { listener.remove() }
        }

        val overridesFlow = optimisticCommentOverrides.getOrPut(pathKey) {
            MutableStateFlow(emptyMap())
        }

        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)

        return combine(
            firestoreFlow,
            overridesFlow,
            optimisticFlow,
            remoteEnabledFlow
        ) { firestoreList, overrides, optimistic, isRemotelyEnabled ->
            if (!isRemotelyEnabled) {
                return@combine emptyList()
            }

            val firestoreIds = firestoreList.map { it.id }.toSet()
            val pendingLocal = optimistic.filter { it.id !in firestoreIds }
            val combined = pendingLocal + firestoreList

            val allFlat = combined.mapNotNull { comment ->
                val override = overrides[comment.id]
                if (override?.isDeleted == true) {
                    null
                } else if (override != null) {
                    comment.copy(
                        upvotesCount = override.upvotesCount ?: comment.upvotesCount,
                        isUpvotedByMe = override.isUpvotedByMe ?: comment.isUpvotedByMe,
                        content = override.content ?: comment.content,
                        isSpoiler = override.isSpoiler ?: comment.isSpoiler,
                        isEdited = override.isEdited ?: comment.isEdited
                    )
                } else {
                    comment
                }
            }

            latestCommentsCache[pathKey] = allFlat.associateBy { it.id }

            val allIds = allFlat.map { it.id }.toSet()
            // Direct roots have parentId == null. If parentId points to an ID not in allFlat, treat as root so it's not lost.
            val roots = allFlat.filter { it.parentId == null || it.parentId !in allIds }
            val childrenByParent = allFlat.filter { it.parentId != null && it.parentId in allIds }
                .groupBy { it.parentId!! }

            fun getAllDescendants(
                parentId: String,
                visited: Set<String> = emptySet()
            ): List<Comment> {
                if (parentId in visited) return emptyList()
                val direct = childrenByParent[parentId].orEmpty()
                return direct + direct.flatMap { getAllDescendants(it.id, visited + parentId) }
            }

            val mappedRoots = roots.map { root ->
                val threadReplies =
                    getAllDescendants(root.id).distinctBy { it.id }.sortedBy { it.createdAtEpochMs }
                root.copy(
                    replies = threadReplies,
                    repliesCount = if (threadReplies.isNotEmpty()) threadReplies.size else root.repliesCount
                )
            }
            if (limit != null) mappedRoots.take(limit) else mappedRoots
        }
    }

    override suspend fun loadMoreDiscussions(
        target: DiscussionTarget,
        lastCommentEpochMs: Long
    ): Result<List<Comment>, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val pathKey = getDiscussionPathKey(target)
            val userId = getEffectiveUserId()
            val pageSize = appConfigProvider.getLong(
                CommunityOptimizationConfig.REMOTE_KEY_DISCUSSION_PAGE_SIZE,
                CommunityOptimizationConfig.DEFAULT_DISCUSSION_PAGE_SIZE
            )
            val maxReportThreshold = appConfigProvider.getLong(
                REMOTE_KEY_COMMUNITY_MAX_REPORT_THRESHOLD,
                CommunityModerationConfig.DEFAULT_MAX_REPORT_THRESHOLD
            ).toInt()

            val snapshot = firestore
                .collection(colMediaDiscussions)
                .document(pathKey)
                .collection("comments")
                .whereLessThan("createdAtEpochMs", lastCommentEpochMs)
                .orderBy(
                    "createdAtEpochMs",
                    com.google.firebase.firestore.Query.Direction.DESCENDING
                )
                .limit(pageSize)
                .get()
                .await()

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "discussions_pagination",
                screenName = null,
                docsCount = snapshot.documents.size,
                isFromCache = snapshot.metadata.isFromCache,
                durationMs = durationMs
            )

            val olderComments = snapshot.documents.mapNotNull { doc ->
                parseCommentDocument(doc, userId, maxReportThreshold)
            }

            val currentCached = cachedThreadComments[pathKey].orEmpty()
            val merged = (currentCached + olderComments).distinctBy { it.id }
                .sortedByDescending { it.createdAtEpochMs }
            cachedThreadComments[pathKey] = merged

            val optimisticFlow = optimisticDiscussionsCache.getOrPut(pathKey) {
                MutableStateFlow(emptyList())
            }
            optimisticFlow.value = merged

            Result.Success(olderComments)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "discussions_pagination",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun postComment(
        params: PostCommentParams
    ): Result<Comment, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val pathKey = getDiscussionPathKey(params.target)
            val userId = getEffectiveUserId()
            val googleUser = googleAuthClient.currentUser.value
            val authorName = googleUser?.displayName?.takeIf { it.isNotBlank() }
                ?: googleUser?.email?.substringBefore("@")
                ?: "Cinephile #${abs(userId.hashCode() % 900) + 100}"
            val authorAvatarUrl = googleUser?.photoUrl

            val commentId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()

            val newComment = Comment(
                id = commentId,
                authorId = userId,
                authorName = authorName,
                authorAvatarUrl = authorAvatarUrl,
                content = params.content.trim(),
                isSpoiler = params.isSpoiler,
                upvotesCount = 0,
                isUpvotedByMe = false,
                isOwner = true,
                isEdited = false,
                isProUser = params.isProUser,
                parentId = params.parentId,
                replyToAuthorName = params.replyToAuthorName,
                repliesCount = 0,
                reportCount = 0,
                createdAtEpochMs = now
            )

            // 0ms Optimistic local update
            val optimisticFlow = optimisticDiscussionsCache.getOrPut(pathKey) {
                MutableStateFlow(emptyList())
            }
            optimisticFlow.value = listOf(newComment) + optimisticFlow.value

            // Save to Firestore
            val commentDoc = mutableMapOf(
                "authorId" to userId,
                "authorName" to authorName,
                "authorAvatarUrl" to authorAvatarUrl,
                "content" to params.content.trim(),
                "isSpoiler" to params.isSpoiler,
                "isProUser" to params.isProUser,
                "upvotesCount" to 0L,
                "upvoterIds" to emptyList<String>(),
                "parentId" to params.parentId,
                "replyToAuthorName" to params.replyToAuthorName,
                "repliesCount" to 0L,
                "reportCount" to 0L,
                "isEdited" to false,
                "createdAtEpochMs" to now,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val mediaDoc = firestore.collection(colMediaDiscussions).document(pathKey)
            val mediaMetadata = mutableMapOf<String, Any>(
                "mediaId" to params.target.mediaId,
                "mediaType" to if (params.target.mediaType == MediaType.Tv) "tv" else "movie",
                "discussionCount" to FieldValue.increment(1L),
                "latestCommentSnippet" to params.content.trim().take(100),
                "lastCommentedAt" to FieldValue.serverTimestamp()
            )
            params.mediaTitle?.let { mediaMetadata["title"] = it }
            params.posterImageUrl?.let { mediaMetadata["posterImageUrl"] = it }
            params.backdropImageUrl?.let { mediaMetadata["backdropImageUrl"] = it }
            params.target.seasonNumber?.let { mediaMetadata["seasonNumber"] = it }
            params.target.episodeNumber?.let { mediaMetadata["episodeNumber"] = it }

            val batch = firestore.batch()
            batch.set(mediaDoc, mediaMetadata, SetOptions.merge())
            val parentId = params.parentId
            if (parentId != null) {
                val parentDoc = mediaDoc.collection("comments").document(parentId)
                batch.set(
                    parentDoc,
                    mapOf("repliesCount" to FieldValue.increment(1L)),
                    SetOptions.merge()
                )
            }
            batch.set(mediaDoc.collection("comments").document(commentId), commentDoc)
            batch.commit().await()

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "post_comment",
                screenName = null,
                docsCount = 1,
                isFromCache = false,
                durationMs = durationMs
            )

            Result.Success(newComment)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "post_comment",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun editComment(
        params: EditCommentParams
    ): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val pathKey = getDiscussionPathKey(params.target)
            val userId = getEffectiveUserId()

            // 0ms Optimistic local update
            val overridesFlow = optimisticCommentOverrides.getOrPut(pathKey) {
                MutableStateFlow(emptyMap())
            }
            overridesFlow.value += (params.commentId to CommentOverride(
                content = params.newContent.trim(),
                isSpoiler = params.isSpoiler,
                isEdited = true
            ))

            val commentDocRef = firestore
                .collection(colMediaDiscussions)
                .document(pathKey)
                .collection("comments")
                .document(params.commentId)

            val doc = commentDocRef.get().await()
            if (doc.getString("authorId") == userId) {
                commentDocRef.set(
                    mapOf(
                        "content" to params.newContent.trim(),
                        "isSpoiler" to params.isSpoiler,
                        "isEdited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "edit_comment",
                screenName = null,
                docsCount = 1,
                isFromCache = false,
                durationMs = durationMs
            )

            Result.Success(Unit)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "edit_comment",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun reportComment(
        params: ReportCommentParams
    ): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val pathKey = getDiscussionPathKey(params.target)
            val userId = getEffectiveUserId()

            val commentDocRef = firestore
                .collection(colMediaDiscussions)
                .document(pathKey)
                .collection("comments")
                .document(params.commentId)

            val batch = firestore.batch()
            batch.update(commentDocRef, "reportCount", FieldValue.increment(1L))
            val reportDoc =
                commentDocRef.collection("reports").document(UUID.randomUUID().toString())
            batch.set(
                reportDoc,
                mapOf(
                    "reporterId" to userId,
                    "reason" to params.reason,
                    "reportedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "report_comment",
                screenName = null,
                docsCount = 1,
                isFromCache = false,
                durationMs = durationMs
            )

            Result.Success(Unit)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "report_comment",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun toggleCommentUpvote(
        params: ToggleCommentUpvoteParams
    ): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val lock = upvoteLocks.getOrPut(params.commentId) { Mutex() }
        val startTime = System.currentTimeMillis()
        return lock.withLock {
            try {
                val pathKey = getDiscussionPathKey(params.target)
                val userId = getEffectiveUserId()

                val commentDocRef = firestore
                    .collection(colMediaDiscussions)
                    .document(pathKey)
                    .collection("comments")
                    .document(params.commentId)

                val overridesFlow = optimisticCommentOverrides.getOrPut(pathKey) {
                    MutableStateFlow(emptyMap())
                }
                val currentOverrides = overridesFlow.value
                val existingOverride = currentOverrides[params.commentId]
                val cachedComment = latestCommentsCache[pathKey]?.get(params.commentId)

                val currentIsUpvoted =
                    existingOverride?.isUpvotedByMe ?: cachedComment?.isUpvotedByMe ?: false
                val currentCount =
                    existingOverride?.upvotesCount ?: cachedComment?.upvotesCount ?: 0

                val newIsUpvoted = !currentIsUpvoted
                val newCount =
                    if (newIsUpvoted) currentCount + 1 else (currentCount - 1).coerceAtLeast(0)

                // 1. Instant 0ms Optimistic UI update (NO NETWORK WAIT!)
                overridesFlow.update { current ->
                    current + (params.commentId to CommentOverride(
                        upvotesCount = newCount,
                        isUpvotedByMe = newIsUpvoted
                    ))
                }

                // 2. Resilient Firestore update (0 extra reads, serialized)
                if (newIsUpvoted) {
                    commentDocRef.set(
                        mapOf(
                            "upvotesCount" to FieldValue.increment(1L),
                            "upvoterIds" to FieldValue.arrayUnion(userId)
                        ),
                        SetOptions.merge()
                    ).await()
                } else {
                    commentDocRef.set(
                        mapOf(
                            "upvotesCount" to FieldValue.increment(-1L),
                            "upvoterIds" to FieldValue.arrayRemove(userId)
                        ),
                        SetOptions.merge()
                    ).await()
                }

                val durationMs = System.currentTimeMillis() - startTime
                firestoreAuditTracker.trackQuery(
                    queryTag = "toggle_comment_upvote",
                    screenName = null,
                    docsCount = 1,
                    isFromCache = false,
                    durationMs = durationMs
                )

                Result.Success(Unit)
            } catch (e: Exception) {
                val durationMs = System.currentTimeMillis() - startTime
                firestoreAuditTracker.trackFirestoreError(
                    queryTag = "toggle_comment_upvote",
                    throwable = e,
                    durationMs = durationMs
                )
                Result.Error(Failure.CoreFailure.UnexpectedFailure)
            }
        }
    }

    override suspend fun deleteComment(
        params: DeleteCommentParams
    ): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val startTime = System.currentTimeMillis()
        return try {
            val pathKey = getDiscussionPathKey(params.target)
            val userId = getEffectiveUserId()

            // 0ms Optimistic local update
            val overridesFlow = optimisticCommentOverrides.getOrPut(pathKey) {
                MutableStateFlow(emptyMap())
            }
            overridesFlow.value += (params.commentId to CommentOverride(isDeleted = true))

            val commentDocRef = firestore
                .collection(colMediaDiscussions)
                .document(pathKey)
                .collection("comments")
                .document(params.commentId)

            val doc = commentDocRef.get().await()
            if (doc.getString("authorId") == userId) {
                val mediaDoc = firestore.collection(colMediaDiscussions).document(pathKey)
                val batch = firestore.batch()
                batch.delete(commentDocRef)
                batch.set(
                    mediaDoc,
                    mapOf("discussionCount" to FieldValue.increment(-1L)),
                    SetOptions.merge()
                )
                batch.commit().await()
            }

            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackQuery(
                queryTag = "delete_comment",
                screenName = null,
                docsCount = 1,
                isFromCache = false,
                durationMs = durationMs
            )

            Result.Success(Unit)
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            firestoreAuditTracker.trackFirestoreError(
                queryTag = "delete_comment",
                throwable = e,
                durationMs = durationMs
            )
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override fun getTrendingDiscussions(forceRefresh: Boolean): Flow<List<TrendingDiscussion>> {
        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED, true)

        return flow {
            val ttlMinutes = appConfigProvider.getLong(
                CommunityOptimizationConfig.REMOTE_KEY_TRENDING_DISCUSSIONS_CACHE_TTL_MINUTES,
                TimeUnit.MILLISECONDS.toMinutes(CommunityOptimizationConfig.DEFAULT_TRENDING_DISCUSSIONS_CACHE_TTL_MS)
            )
            val ttlMs = TimeUnit.MINUTES.toMillis(ttlMinutes)
            val now = System.currentTimeMillis()

            if (!forceRefresh && cachedTrendingDiscussions != null && (now - lastTrendingDiscussionsFetchMs) < ttlMs) {
                firestoreAuditTracker.trackQuery(
                    queryTag = "trending_discussions",
                    screenName = null,
                    docsCount = cachedTrendingDiscussions?.size ?: 0,
                    isFromCache = true,
                    durationMs = 0L
                )
                emit(cachedTrendingDiscussions.orEmpty())
                return@flow
            }

            val limit = appConfigProvider.getLong(
                CommunityOptimizationConfig.REMOTE_KEY_TRENDING_DISCUSSIONS_LIMIT,
                CommunityOptimizationConfig.DEFAULT_TRENDING_DISCUSSIONS_LIMIT
            )

            val queryStartTime = System.currentTimeMillis()
            try {
                val snapshot = firestore
                    .collection(colMediaDiscussions)
                    .whereGreaterThan("discussionCount", 0)
                    .orderBy(
                        "discussionCount",
                        com.google.firebase.firestore.Query.Direction.DESCENDING
                    )
                    .limit(limit)
                    .get()
                    .await()

                val durationMs = System.currentTimeMillis() - queryStartTime
                firestoreAuditTracker.trackQuery(
                    queryTag = "trending_discussions",
                    screenName = null,
                    docsCount = snapshot.documents.size,
                    isFromCache = snapshot.metadata.isFromCache,
                    durationMs = durationMs
                )

                val trendingList = snapshot.documents.mapNotNull { doc ->
                    val mediaId = doc.getLong("mediaId")?.toInt() ?: return@mapNotNull null
                    val mediaTypeStr = doc.getString("mediaType") ?: "movie"
                    val mediaType = if (mediaTypeStr == "tv") MediaType.Tv else MediaType.Movie
                    val title = doc.getString("title") ?: "Discussion"
                    val backdropImageUrl = doc.getString("backdropImageUrl")
                    val posterImageUrl = doc.getString("posterImageUrl")
                    val discussionCount = doc.getLong("discussionCount")?.toInt() ?: 0
                    val latestSnippet = doc.getString("latestCommentSnippet") ?: ""
                    val seasonNumber = doc.getLong("seasonNumber")?.toInt()
                    val episodeNumber = doc.getLong("episodeNumber")?.toInt()

                    if (discussionCount > 0) {
                        TrendingDiscussion(
                            mediaId = mediaId,
                            mediaType = mediaType,
                            title = title,
                            backdropImageUrl = backdropImageUrl,
                            posterImageUrl = posterImageUrl,
                            discussionCount = discussionCount,
                            latestCommentSnippet = latestSnippet,
                            seasonNumber = seasonNumber,
                            episodeNumber = episodeNumber
                        )
                    } else null
                }

                cachedTrendingDiscussions = trendingList
                lastTrendingDiscussionsFetchMs = now
                emit(trendingList)
            } catch (e: Exception) {
                val durationMs = System.currentTimeMillis() - queryStartTime
                firestoreAuditTracker.trackFirestoreError(
                    queryTag = "trending_discussions",
                    throwable = e,
                    durationMs = durationMs
                )
                emit(cachedTrendingDiscussions.orEmpty())
            }
        }.combine(remoteEnabledFlow) { trendingList, isRemotelyEnabled ->
            if (!isRemotelyEnabled) emptyList() else trendingList
        }
    }

    override fun getCommunityCuratedLists(
        category: String?,
        limit: Int
    ): Flow<List<CommunityCuratedList>> {
        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)

        val orderTracker = StableListOrderTracker()

        val now = System.currentTimeMillis()
        val ttlMinutes = appConfigProvider.getLong(
            CommunityOptimizationConfig.REMOTE_KEY_COMMUNITY_LISTS_CACHE_TTL_MINUTES,
            TimeUnit.MILLISECONDS.toMinutes(CommunityOptimizationConfig.DEFAULT_COMMUNITY_LISTS_CACHE_TTL_MS)
        )
        val ttlMs = TimeUnit.MINUTES.toMillis(ttlMinutes)
        val effectiveLimit = appConfigProvider.getLong(
            CommunityOptimizationConfig.REMOTE_KEY_COMMUNITY_LISTS_LIMIT,
            limit.toLong()
        )
        val isSessionValid = (lastCommunityListsFetchTimestamp > 0L)
                && (now - lastCommunityListsFetchTimestamp < ttlMs)
                && (cachedCommunityCuratedLists != null)

        return callbackFlow {
            val queryStartTime = System.currentTimeMillis()
            val currentUserId = getEffectiveUserId()
            val upvotedSet = getCachedUpvotedListIds()
            val clonedSet = getCachedClonedListIds()

            if (isSessionValid) {
                firestoreAuditTracker.trackQuery(
                    queryTag = "curated_lists",
                    screenName = null,
                    docsCount = cachedCommunityCuratedLists?.size ?: 0,
                    isFromCache = true,
                    durationMs = 0L
                )
                trySend(cachedCommunityCuratedLists.orEmpty())
            }

            val collectionRef = firestore.collection(colCommunityCuratedLists)
                .whereEqualTo("isPublished", true)
                .limit(effectiveLimit)

            val listener = collectionRef.addSnapshotListener { snapshot, error ->
                val durationMs = System.currentTimeMillis() - queryStartTime
                if (error != null) {
                    firestoreAuditTracker.trackFirestoreError(
                        queryTag = "curated_lists",
                        throwable = error,
                        durationMs = durationMs
                    )
                    trySend(cachedCommunityCuratedLists.orEmpty())
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    firestoreAuditTracker.trackQuery(
                        queryTag = "curated_lists",
                        screenName = null,
                        docsCount = snapshot.documents.size,
                        isFromCache = snapshot.metadata.isFromCache,
                        durationMs = durationMs
                    )
                }

                val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val listId = doc.getString("listId") ?: doc.id
                    doc.toCommunityCuratedList(
                        currentUserId = currentUserId,
                        isUpvoted = upvotedSet.contains(listId),
                        isCloned = clonedSet.contains(listId)
                    )
                }

                cachedCommunityCuratedLists = list
                lastCommunityListsFetchTimestamp = System.currentTimeMillis()

                trySend(list)
            }

            awaitClose { listener.remove() }
        }.combine(optimisticListOverrides) { rawList, overrides ->
            val currentUserId = getEffectiveUserId()

            // Update in-memory cache for latest community curated lists
            rawList.forEach { list ->
                latestCommunityListsCache[list.listId] = list
            }

            // Update session stable order without disturbing existing item positions
            orderTracker.updateRanks(rawLists = rawList, currentUserId = currentUserId)

            val mergedLists = rawList.mapNotNull { list ->
                val override = overrides[list.listId]
                if (override?.isPublished == false) {
                    null
                } else {
                    list.copy(
                        upvotesCount = override?.upvotesCount ?: list.upvotesCount,
                        isUpvotedByMe = override?.isUpvotedByMe ?: list.isUpvotedByMe,
                        clonesCount = override?.clonesCount ?: list.clonesCount,
                        isClonedByMe = override?.isClonedByMe ?: list.isClonedByMe
                    )
                }
            }.filter { list ->
                if (category.isNullOrBlank() || category == CommunityListCategories.ALL) {
                    true
                } else {
                    list.categoryTag.equals(category, ignoreCase = true)
                }
            }

            orderTracker.sortByStableOrder(mergedLists)
        }.combine(blockedUserIdsFlow) { list, blockedUsers ->
            val maxReportThreshold = appConfigProvider.getLong(
                CommunityModerationConfig.REMOTE_KEY_COMMUNITY_LISTS_MAX_REPORT_THRESHOLD,
                CommunityModerationConfig.DEFAULT_COMMUNITY_LISTS_MAX_REPORT_THRESHOLD
            )
            val flagThreshold = appConfigProvider.getLong(
                CommunityModerationConfig.REMOTE_KEY_COMMUNITY_LISTS_FLAG_THRESHOLD,
                CommunityModerationConfig.DEFAULT_COMMUNITY_LISTS_FLAG_THRESHOLD
            )
            list
                .filter { item ->
                    item.reportCount < maxReportThreshold && item.authorId !in blockedUsers
                }
                .map { item ->
                    item.copy(isFlagged = item.reportCount >= flagThreshold)
                }
        }.combine(remoteEnabledFlow) { list, isRemotelyEnabled ->
            if (!isRemotelyEnabled) emptyList() else list
        }
    }

    override fun getCommunityListDetails(listId: String): Flow<CommunityCuratedList?> {
        val remoteEnabledFlow =
            appConfigProvider.observeBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)

        return callbackFlow {
            val queryStartTime = System.currentTimeMillis()
            val currentUserId = getEffectiveUserId()
            val upvotedSet = getCachedUpvotedListIds()
            val clonedSet = getCachedClonedListIds()

            val cachedList = latestCommunityListsCache[listId]
            if (cachedList != null) {
                trySend(cachedList)
            }

            val docRef = firestore.collection(colCommunityCuratedLists).document(listId)
            val listener = docRef.addSnapshotListener { snapshot, error ->
                val durationMs = System.currentTimeMillis() - queryStartTime
                if (error != null) {
                    firestoreAuditTracker.trackFirestoreError(
                        queryTag = "curated_list_details",
                        throwable = error,
                        durationMs = durationMs
                    )
                    trySend(cachedList)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    firestoreAuditTracker.trackQuery(
                        queryTag = "curated_list_details",
                        screenName = null,
                        docsCount = if (snapshot.exists()) 1 else 0,
                        isFromCache = snapshot.metadata.isFromCache,
                        durationMs = durationMs
                    )
                }
                if (snapshot == null || !snapshot.exists()) {
                    trySend(cachedList)
                    return@addSnapshotListener
                }
                val item = snapshot.toCommunityCuratedList(
                    currentUserId = currentUserId,
                    isUpvoted = upvotedSet.contains(listId),
                    isCloned = clonedSet.contains(listId)
                )
                if (item != null) {
                    latestCommunityListsCache[listId] = item
                }
                trySend(item)
            }
            awaitClose { listener.remove() }
        }.combine(optimisticListOverrides) { rawList, overrides ->
            if (rawList == null) null
            else {
                val override = overrides[rawList.listId]
                if (override?.isPublished == false) null
                else {
                    rawList.copy(
                        upvotesCount = override?.upvotesCount ?: rawList.upvotesCount,
                        isUpvotedByMe = override?.isUpvotedByMe ?: rawList.isUpvotedByMe,
                        clonesCount = override?.clonesCount ?: rawList.clonesCount,
                        isClonedByMe = override?.isClonedByMe ?: rawList.isClonedByMe
                    )
                }
            }
        }.combine(blockedUserIdsFlow) { details, blockedUsers ->
            val maxReportThreshold = appConfigProvider.getLong(
                CommunityModerationConfig.REMOTE_KEY_COMMUNITY_LISTS_MAX_REPORT_THRESHOLD,
                CommunityModerationConfig.DEFAULT_COMMUNITY_LISTS_MAX_REPORT_THRESHOLD
            )
            val flagThreshold = appConfigProvider.getLong(
                CommunityModerationConfig.REMOTE_KEY_COMMUNITY_LISTS_FLAG_THRESHOLD,
                CommunityModerationConfig.DEFAULT_COMMUNITY_LISTS_FLAG_THRESHOLD
            )
            if (details == null || details.reportCount >= maxReportThreshold || details.authorId in blockedUsers) {
                null
            } else {
                details.copy(isFlagged = details.reportCount >= flagThreshold)
            }
        }.combine(remoteEnabledFlow) { details, isRemotelyEnabled ->
            if (!isRemotelyEnabled) null else details
        }
    }

    override suspend fun publishCustomList(params: PublishCustomListParams): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            val currentUserId = getEffectiveUserId()
            val user = googleAuthClient.currentUser.value
            val authorName =
                user?.displayName ?: "Cinephile #${abs(currentUserId.hashCode() % 1000)}"
            val authorAvatarUrl = user?.photoUrl

            val local = params.localList
            val itemsData = local.items.mapIndexed { index, item ->
                mapOf(
                    "mediaId" to item.mediaId,
                    "mediaType" to item.mediaType.toStorageKey(),
                    "title" to item.title,
                    "posterImageUrl" to item.posterImageUrl,
                    "backdropImageUrl" to item.backdropImageUrl,
                    "voteAvg" to item.voteAvg.toDouble(),
                    "rankOrder" to index
                )
            }

            val docData = hashMapOf(
                "listId" to local.listId,
                "title" to local.title,
                "description" to (local.description ?: ""),
                "authorId" to currentUserId,
                "authorName" to authorName,
                "authorAvatarUrl" to (authorAvatarUrl ?: ""),
                "categoryTag" to params.categoryTag,
                "itemCount" to local.items.size.toLong(),
                "items" to itemsData,
                "previewPosters" to local.previewPosters,
                "upvotesCount" to 0L,
                "clonesCount" to 0L,
                "reportCount" to 0L,
                "isPublished" to true,
                "createdAt" to local.createdAt,
                "updatedAt" to System.currentTimeMillis()
            )

            // Update optimistic overrides immediately
            val currentOverrides = optimisticListOverrides.value.toMutableMap()
            currentOverrides[local.listId] = ListOverride(isPublished = true)
            optimisticListOverrides.value = currentOverrides

            firestore.collection(colCommunityCuratedLists)
                .document(local.listId)
                .set(docData, SetOptions.merge())
                .await()

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun unpublishCustomList(params: UnpublishCustomListParams): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            // Optimistic 0ms update
            val currentOverrides = optimisticListOverrides.value.toMutableMap()
            currentOverrides[params.listId] = ListOverride(isPublished = false)
            optimisticListOverrides.value = currentOverrides

            firestore.collection(colCommunityCuratedLists)
                .document(params.listId)
                .update("isPublished", false)
                .await()

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun toggleCommunityListUpvote(params: ToggleListUpvoteParams): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        val lock = listUpvoteLocks.getOrPut(params.listId) { Mutex() }
        return lock.withLock {
            try {
                val currentUserId = getEffectiveUserId()
                val upvotedSet = getCachedUpvotedListIds()
                val isAlreadyUpvoted = optimisticListOverrides.value[params.listId]?.isUpvotedByMe
                    ?: upvotedSet.contains(params.listId)
                val newUpvoted = !isAlreadyUpvoted

                if (newUpvoted) {
                    upvotedSet.add(params.listId)
                } else {
                    upvotedSet.remove(params.listId)
                }
                storage.write(
                    key = scopedUpvotedKey(currentUserId),
                    value = gson.toJson(upvotedSet)
                )

                // 0ms Optimistic UI update
                val currentOverrides = optimisticListOverrides.value.toMutableMap()
                val existingOverride = currentOverrides[params.listId]
                val currentUpvotes = existingOverride?.upvotesCount
                    ?: latestCommunityListsCache[params.listId]?.upvotesCount
                    ?: 0L
                val delta = if (newUpvoted) 1L else -1L
                val nextUpvotes = (currentUpvotes + delta).coerceAtLeast(0L)
                currentOverrides[params.listId] = (existingOverride ?: ListOverride()).copy(
                    isUpvotedByMe = newUpvoted,
                    upvotesCount = nextUpvotes
                )
                optimisticListOverrides.value = currentOverrides

                repositoryScope.launch {
                    try {
                        val listRef =
                            firestore.collection(colCommunityCuratedLists).document(params.listId)
                        val userInteractionRef = firestore.collection(colUserListInteractions)
                            .document("${currentUserId}_${params.listId}")
                        val batch = firestore.batch()
                        batch.set(
                            userInteractionRef,
                            mapOf(
                                "userId" to currentUserId,
                                "listId" to params.listId,
                                "isUpvoted" to newUpvoted,
                                "updatedAt" to System.currentTimeMillis()
                            ),
                            SetOptions.merge()
                        )

                        batch.set(
                            listRef,
                            mapOf("upvotesCount" to FieldValue.increment(delta)),
                            SetOptions.merge()
                        )

                        batch.commit().await()
                    } catch (_: Exception) {
                        // Non-blocking firestore sync
                    }
                }
                Result.Success(Unit)
            } catch (e: Exception) {
                Result.Error(Failure.CoreFailure.UnexpectedFailure)
            }
        }
    }

    override suspend fun recordListClone(listId: String): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            val currentUserId = getEffectiveUserId()
            val clonedSet = getCachedClonedListIds()
            clonedSet.add(listId)
            storage.write(key = scopedClonedKey(currentUserId), value = gson.toJson(clonedSet))

            // 0ms Optimistic UI update
            val currentOverrides = optimisticListOverrides.value.toMutableMap()
            val existingOverride = currentOverrides[listId]
            val currentClones = existingOverride?.clonesCount
                ?: latestCommunityListsCache[listId]?.clonesCount
                ?: 0L
            val nextClones = currentClones + 1L
            currentOverrides[listId] = (existingOverride ?: ListOverride()).copy(
                isClonedByMe = true,
                clonesCount = nextClones
            )
            optimisticListOverrides.value = currentOverrides

            repositoryScope.launch {
                try {
                    val batch = firestore.batch()
                    val userInteractionRef = firestore.collection(colUserListInteractions)
                        .document("${currentUserId}_${listId}")
                    batch.set(
                        userInteractionRef,
                        mapOf(
                            "userId" to currentUserId,
                            "listId" to listId,
                            "isCloned" to true,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    batch.set(
                        firestore.collection(colCommunityCuratedLists).document(listId),
                        mapOf("clonesCount" to FieldValue.increment(1L)),
                        SetOptions.merge()
                    )
                    batch.commit().await()
                } catch (_: Exception) {
                    // Non-blocking firestore sync
                }
            }

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun removeListClone(listId: String): Result<Unit, Failure.CoreFailure> {
        return try {
            val currentUserId = getEffectiveUserId()
            val clonedSet = getCachedClonedListIds()
            clonedSet.remove(listId)
            storage.write(key = scopedClonedKey(currentUserId), value = gson.toJson(clonedSet))

            // Reset optimistic override for clone state
            val currentOverrides = optimisticListOverrides.value.toMutableMap()
            val existingOverride = currentOverrides[listId]
            if (existingOverride != null) {
                currentOverrides[listId] = existingOverride.copy(isClonedByMe = false)
            } else {
                currentOverrides[listId] = ListOverride(isClonedByMe = false)
            }
            optimisticListOverrides.value = currentOverrides

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun deleteCommunityList(listId: String): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            // Optimistic removal from UI
            val currentOverrides = optimisticListOverrides.value.toMutableMap()
            currentOverrides[listId] = ListOverride(isPublished = false)
            optimisticListOverrides.value = currentOverrides
            latestCommunityListsCache.remove(listId)

            // Permanent deletion from Firestore
            firestore.collection(colCommunityCuratedLists)
                .document(listId)
                .delete()
                .await()

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun reportCommunityList(
        params: ReportCommunityListParams
    ): Result<Unit, Failure.CoreFailure> {
        if (!appConfigProvider.getBoolean(REMOTE_KEY_COMMUNITY_LISTS_ENABLED, true)) {
            return Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
        return try {
            val userId = getEffectiveUserId()
            val listDocRef = firestore
                .collection(colCommunityCuratedLists)
                .document(params.listId)

            val reportDoc = listDocRef.collection("reports").document(userId)

            firestore.runTransaction { transaction ->
                val reportSnapshot = transaction.get(reportDoc)
                val reportData = mapOf(
                    "reporterId" to userId,
                    "authorId" to params.authorId,
                    "reason" to params.reason.name,
                    "details" to (params.details ?: ""),
                    "reportedAt" to FieldValue.serverTimestamp()
                )
                if (reportSnapshot.exists()) {
                    transaction.set(reportDoc, reportData, SetOptions.merge())
                } else {
                    transaction.set(reportDoc, reportData)
                    transaction.update(listDocRef, "reportCount", FieldValue.increment(1L))
                }
            }.await()

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun blockUser(authorId: String): Result<Unit, Failure.CoreFailure> {
        return try {
            val userId = getEffectiveUserId()
            val currentBlocked = getCachedBlockedUserIds()
            currentBlocked.add(authorId)
            storage.write(
                key = scopedBlockedUsersKey(userId),
                value = gson.toJson(currentBlocked)
            )
            blockedUserIdsFlow.value = currentBlocked.toSet()
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override suspend fun unblockUser(authorId: String): Result<Unit, Failure.CoreFailure> {
        return try {
            val userId = getEffectiveUserId()
            val currentBlocked = getCachedBlockedUserIds()
            currentBlocked.remove(authorId)
            storage.write(
                key = scopedBlockedUsersKey(userId),
                value = gson.toJson(currentBlocked)
            )
            blockedUserIdsFlow.value = currentBlocked.toSet()
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(Failure.CoreFailure.UnexpectedFailure)
        }
    }

    override fun getBlockedUserIdsFlow(): Flow<Set<String>> = blockedUserIdsFlow

    override fun getCommunitySevereBlockedRegex(): String {
        return appConfigProvider.getString(
            CommunityModerationConfig.REMOTE_KEY_COMMUNITY_SEVERE_BLOCKED_REGEX,
            CommunityModerationConfig.DEFAULT_SEVERE_BLOCKED_REGEX
        )
    }

    override fun getCommunitySensitiveConfirmRegex(): String {
        return appConfigProvider.getString(
            CommunityModerationConfig.REMOTE_KEY_COMMUNITY_SENSITIVE_CONFIRM_REGEX,
            CommunityModerationConfig.DEFAULT_SENSITIVE_CONFIRM_REGEX
        )
    }

    override fun hasAcceptedCommunityGuidelinesFlow(): Flow<Boolean> = acceptedGuidelinesFlow

    override suspend fun setCommunityGuidelinesAccepted(accepted: Boolean) {
        storage.write(key = keyCommunityGuidelinesAccepted, value = accepted)
        acceptedGuidelinesFlow.value = accepted
    }

    private fun DocumentSnapshot.toCommunityCuratedList(
        currentUserId: String,
        isUpvoted: Boolean = false,
        isCloned: Boolean = false
    ): CommunityCuratedList? {
        val listId = getString("listId") ?: id
        val title = getString("title") ?: return null
        val description = getString("description")
        val authorId = getString("authorId") ?: "unknown"
        val authorName = getString("authorName") ?: "Cinephile"
        val authorAvatarUrl = getString("authorAvatarUrl")
        val categoryTag = getString("categoryTag") ?: "Cinephile Favorites"
        val itemCount = getLong("itemCount")?.toInt() ?: 0
        val upvotesCount = getLong("upvotesCount") ?: 0L
        val clonesCount = getLong("clonesCount") ?: 0L
        val createdAt = getLong("createdAt") ?: System.currentTimeMillis()
        val updatedAt = getLong("updatedAt") ?: System.currentTimeMillis()
        val reportCount = getLong("reportCount") ?: 0L

        @Suppress("UNCHECKED_CAST")
        val rawItems = get("items") as? List<Map<String, Any>> ?: emptyList()
        val items = rawItems.mapNotNull { itemMap ->
            val mediaId = (itemMap["mediaId"] as? Number)?.toInt() ?: return@mapNotNull null
            val mediaTypeStr = itemMap["mediaType"] as? String ?: "movie"
            val mediaType = if (mediaTypeStr == "tv") MediaType.Tv else MediaType.Movie
            val itemTitle = itemMap["title"] as? String ?: ""
            val posterImageUrl = itemMap["posterImageUrl"] as? String ?: ""
            val backdropImageUrl = itemMap["backdropImageUrl"] as? String ?: ""
            val voteAvg = (itemMap["voteAvg"] as? Number)?.toFloat() ?: 0f
            val rankOrder = (itemMap["rankOrder"] as? Number)?.toInt() ?: 0

            CommunityCuratedListItem(
                mediaId = mediaId,
                mediaType = mediaType,
                title = itemTitle,
                posterImageUrl = posterImageUrl,
                backdropImageUrl = backdropImageUrl,
                voteAvg = voteAvg,
                rankOrder = rankOrder
            )
        }

        @Suppress("UNCHECKED_CAST")
        val previewPosters = get("previewPosters") as? List<String>
            ?: items.map { it.posterImageUrl }.filter { it.isNotBlank() }.take(4)

        val flagThreshold = appConfigProvider.getLong(
            CommunityModerationConfig.REMOTE_KEY_COMMUNITY_LISTS_FLAG_THRESHOLD,
            CommunityModerationConfig.DEFAULT_COMMUNITY_LISTS_FLAG_THRESHOLD
        )
        val isFlagged = reportCount >= flagThreshold

        return CommunityCuratedList(
            listId = listId,
            title = title,
            description = description,
            authorId = authorId,
            authorName = authorName,
            authorAvatarUrl = authorAvatarUrl,
            categoryTag = categoryTag,
            itemCount = itemCount.coerceAtLeast(items.size),
            items = items,
            previewPosters = previewPosters,
            upvotesCount = upvotesCount,
            clonesCount = clonesCount,
            reportCount = reportCount,
            isFlagged = isFlagged,
            isMine = (authorId == currentUserId),
            isUpvotedByMe = isUpvoted,
            isClonedByMe = isCloned,
            createdAtEpochMs = createdAt,
            updatedAtEpochMs = updatedAt
        )
    }

    private fun getDiscussionPathKey(
        target: DiscussionTarget
    ): String {
        return if (target.seasonNumber != null && target.episodeNumber != null) {
            "tv_${target.mediaId}_s${target.seasonNumber}_e${target.episodeNumber}"
        } else {
            val typeStr = when (target.mediaType) {
                MediaType.Movie -> "movie"
                MediaType.Tv -> "tv"
                MediaType.Person -> "person"
                MediaType.Unknown -> "unknown"
            }
            "${typeStr}_${target.mediaId}"
        }
    }

    companion object {
        const val REMOTE_KEY_COMMUNITY_LISTS_ENABLED = "remote_community_lists_enabled"
        const val REMOTE_KEY_COMMUNITY_DISCUSSIONS_ENABLED = "remote_discussions_enabled"
        const val REMOTE_KEY_COMMUNITY_REACTIONS_ENABLED = "remote_reactions_enabled"
        const val REMOTE_KEY_DAILY_POLLS_ENABLED = "remote_daily_polls_enabled"
        const val REMOTE_KEY_COMMUNITY_MAX_REPORT_THRESHOLD =
            "remote_discussions_max_report_threshold"
    }
}
