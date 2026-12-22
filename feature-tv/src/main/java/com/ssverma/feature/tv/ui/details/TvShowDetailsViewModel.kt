package com.ssverma.feature.tv.ui.details

import android.app.Activity
import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ssverma.core.ads.manager.RewardedAdManager
import com.ssverma.core.billing.BillingRepository
import com.ssverma.core.navigation.dispatcher.IntentDispatcher.dispatchYoutubeIntent
import com.ssverma.core.ui.UiState
import com.ssverma.feature.tv.domain.failure.TvSeasonFailure
import com.ssverma.feature.tv.domain.failure.TvShowFailure
import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import com.ssverma.feature.tv.domain.model.TvShowDetailsConfig
import com.ssverma.feature.tv.domain.usecase.FetchSeriesRatingHeatmapUseCase
import com.ssverma.feature.tv.domain.usecase.SeriesHeatmapParams
import com.ssverma.feature.tv.domain.usecase.TvShowDetailsUseCase
import com.ssverma.feature.tv.ui.details.component.AiringReminderGateConfig
import com.ssverma.feature.tv.ui.details.component.CommunityCommentsGateConfig
import com.ssverma.feature.tv.ui.details.component.CustomPosterGateConfig
import com.ssverma.feature.tv.ui.details.component.CustomPosterPassKey
import com.ssverma.shared.ads.gate.FeatureGateConfig
import com.ssverma.shared.ads.gate.PassDurations
import com.ssverma.shared.ads.quota.RewardManager
import com.ssverma.shared.domain.repository.CustomPosterRepository
import com.ssverma.shared.ui.R as SharedR
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.model.ImageShot
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.ProviderInfo
import com.ssverma.shared.domain.model.community.Comment
import com.ssverma.shared.domain.model.community.CommunityOptimizationConfig
import com.ssverma.shared.domain.model.community.DeleteCommentParams
import com.ssverma.shared.domain.model.community.DiscussionTarget
import com.ssverma.shared.domain.model.community.EditCommentArgs
import com.ssverma.shared.domain.model.community.EditCommentParams
import com.ssverma.shared.domain.model.community.MediaReactionTag
import com.ssverma.shared.domain.model.community.MediaReactions
import com.ssverma.shared.domain.model.community.PostCommentArgs
import com.ssverma.shared.domain.model.community.PostCommentParams
import com.ssverma.shared.domain.model.community.ReportCommentArgs
import com.ssverma.shared.domain.model.community.ReportCommentParams
import com.ssverma.shared.domain.model.community.ToggleCommentUpvoteParams
import com.ssverma.shared.domain.model.diary.DiaryEntry
import com.ssverma.shared.domain.model.reminder.AiringReminder
import com.ssverma.shared.domain.model.reminder.ReminderType
import com.ssverma.shared.domain.model.tv.TvSeason
import com.ssverma.shared.domain.model.tv.TvShow
import com.ssverma.shared.domain.model.tv.imageShots
import com.ssverma.shared.domain.repository.AffiliateRepository
import com.ssverma.shared.domain.repository.AppConfigRepository
import com.ssverma.shared.domain.repository.ReminderRepository
import com.ssverma.shared.domain.repository.TraktSyncRepository
import com.ssverma.feature.tv.ui.details.component.TvBingeTimeUiState
import com.ssverma.feature.tv.ui.details.component.toUiState
import com.ssverma.shared.domain.usecase.calendar.BingeTimeParams
import com.ssverma.shared.domain.usecase.calendar.ComputeBingeTimeLeftUseCase
import com.ssverma.shared.domain.usecase.community.DeleteCommentUseCase
import com.ssverma.shared.domain.usecase.community.EditCommentUseCase
import com.ssverma.shared.domain.usecase.community.GetDiscussionsUseCase
import com.ssverma.shared.domain.usecase.community.GetMediaReactionsUseCase
import com.ssverma.shared.domain.usecase.community.PostCommentResult
import com.ssverma.shared.domain.usecase.community.PostCommentUseCase
import com.ssverma.shared.domain.usecase.community.ReportCommentUseCase
import com.ssverma.shared.domain.usecase.community.ToggleCommentUpvoteUseCase
import com.ssverma.shared.domain.usecase.community.ToggleMediaReactionUseCase
import com.ssverma.shared.domain.usecase.diary.GetDiaryEntriesUseCase
import com.ssverma.shared.domain.usecase.diary.SaveDiaryEntryUseCase
import com.ssverma.shared.domain.usecase.reminder.RemoveAiringReminderUseCase
import com.ssverma.shared.domain.usecase.reminder.ScheduleAiringReminderUseCase
import com.ssverma.shared.domain.usecase.reminder.ScheduleReminderResult
import com.ssverma.shared.domain.utils.ReminderTimeCalculator
import com.ssverma.shared.domain.utils.formatLocally
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TvShowDetailsData(
    val tvShow: TvShow,
    val imageShots: List<ImageShot>
)

data class TvProviderActionPayload(
    val provider: ProviderInfo,
    val category: String
)

@HiltViewModel(assistedFactory = TvShowDetailsViewModel.Factory::class)
class TvShowDetailsViewModel @AssistedInject constructor(
    private val application: Application,
    @Assisted val tvShowId: Int,
    private val tvShowDetailsUseCase: TvShowDetailsUseCase,
    private val fetchSeriesRatingHeatmapUseCase: FetchSeriesRatingHeatmapUseCase,
    private val computeBingeTimeLeftUseCase: ComputeBingeTimeLeftUseCase,
    private val getMediaReactionsUseCase: GetMediaReactionsUseCase,
    private val toggleMediaReactionUseCase: ToggleMediaReactionUseCase,
    private val getDiscussionsUseCase: GetDiscussionsUseCase,
    private val postCommentUseCase: PostCommentUseCase,
    private val editCommentUseCase: EditCommentUseCase,
    private val reportCommentUseCase: ReportCommentUseCase,
    private val toggleCommentUpvoteUseCase: ToggleCommentUpvoteUseCase,
    private val deleteCommentUseCase: DeleteCommentUseCase,
    private val getDiaryEntriesUseCase: GetDiaryEntriesUseCase,
    private val saveDiaryEntryUseCase: SaveDiaryEntryUseCase,
    val appConfigRepository: AppConfigRepository,
    val affiliateRepository: AffiliateRepository,
    private val traktSyncRepository: TraktSyncRepository,
    val reminderRepository: ReminderRepository,
    private val scheduleAiringReminderUseCase: ScheduleAiringReminderUseCase,
    private val removeAiringReminderUseCase: RemoveAiringReminderUseCase,
    val billingRepository: BillingRepository,
    val rewardManager: RewardManager,
    val rewardedAdManager: RewardedAdManager,
    private val customPosterRepository: CustomPosterRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(tvShowId: Int): TvShowDetailsViewModel
    }

    val hasReminder: StateFlow<Boolean> = reminderRepository
        .getReminderForMedia(tvShowId, MediaType.Tv)
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    private val _activeGateConfig = MutableStateFlow<FeatureGateConfig?>(null)
    val activeGateConfig: StateFlow<FeatureGateConfig?> = _activeGateConfig.asStateFlow()

    val isQuotaGateVisible: StateFlow<Boolean> = _activeGateConfig
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    private val _reminderSnackbarEvent = MutableStateFlow<String?>(null)
    val reminderSnackbarEvent: StateFlow<String?> = _reminderSnackbarEvent.asStateFlow()

    private var pendingCommentParams: PostCommentParams? = null
    private var pendingCustomPosterUrl: String? = null

    val activeCustomPosterUrl: StateFlow<String?> = customPosterRepository
        .observeCustomPosterUrl(mediaId = tvShowId, mediaType = MediaType.Tv)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val isCustomPosterUnlocked: StateFlow<Boolean> = combine(
        billingRepository.isProActive,
        rewardManager.isPassActive(CustomPosterPassKey)
    ) { isPro, hasPass ->
        isPro || hasPass
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    private val _isCustomPosterSheetVisible = MutableStateFlow(false)
    val isCustomPosterSheetVisible: StateFlow<Boolean> = _isCustomPosterSheetVisible.asStateFlow()

    private val _isReminderSheetVisible = MutableStateFlow(false)
    val isReminderSheetVisible: StateFlow<Boolean> = _isReminderSheetVisible.asStateFlow()

    val reminderLeadDays: StateFlow<Int> = appConfigRepository.reminderLeadDays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val reminderNotificationHour: StateFlow<Int> = appConfigRepository.reminderNotificationHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 9)

    val reminderNotificationMinute: StateFlow<Int> = appConfigRepository.reminderNotificationMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedProviderForAction = MutableStateFlow<TvProviderActionPayload?>(null)
    val selectedProviderForAction: StateFlow<TvProviderActionPayload?> =
        _selectedProviderForAction.asStateFlow()

    private val _uiState = MutableStateFlow<UiState<TvShowDetailsData, TvShowFailure>>(UiState.Idle)
    val uiState: StateFlow<UiState<TvShowDetailsData, TvShowFailure>> = _uiState.asStateFlow()

    private val _heatmapState =
        MutableStateFlow<UiState<SeriesRatingHeatmap, TvSeasonFailure>>(UiState.Idle)
    val heatmapState: StateFlow<UiState<SeriesRatingHeatmap, TvSeasonFailure>> =
        _heatmapState.asStateFlow()

    private val _isLoadingAllHeatmapSeasons = MutableStateFlow(false)
    val isLoadingAllHeatmapSeasons: StateFlow<Boolean> =
        _isLoadingAllHeatmapSeasons.asStateFlow()

    private var heatmapJob: Job? = null

    val watchedSeasons: StateFlow<Set<Int>> = traktSyncRepository
        .getWatchedSeasonsFlow(tvShowId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val seasonWatchCounts: StateFlow<Map<Int, Int>> = traktSyncRepository
        .getSeasonWatchCountsFlow(tvShowId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val bingeTimeState: StateFlow<TvBingeTimeUiState?> = combine(
        uiState,
        seasonWatchCounts
    ) { state, countsBySeason ->
        val tvShow = (state as? UiState.Success)?.data?.tvShow ?: return@combine null
        val watchedRegularEpisodes = countsBySeason
            .filterKeys { seasonNumber -> seasonNumber > 0 }
            .values
            .sum()
        computeBingeTimeLeftUseCase(
            BingeTimeParams(
                totalEpisodes = tvShow.episodeCount,
                watchedEpisodes = watchedRegularEpisodes,
                averageRuntimeMinutes = tvShow.episodeRuntimeMinutes
            )
        )?.toUiState()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val diaryEntries: StateFlow<List<DiaryEntry>> =
        getDiaryEntriesUseCase.forMedia(tvShowId, MediaType.Tv).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val imageShots: StateFlow<List<ImageShot>> = uiState
        .map { (it as? UiState.Success)?.data?.imageShots ?: emptyList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val watchProviderRegion: StateFlow<String> = appConfigRepository.watchProviderRegion

    val mediaReactions: StateFlow<MediaReactions> = getMediaReactionsUseCase(
        mediaType = MediaType.Tv,
        mediaId = tvShowId
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MediaReactions.empty(mediaType = MediaType.Tv, mediaId = tvShowId)
    )

    private val discussionTarget = DiscussionTarget.tvShow(tvShowId)

    val discussions: StateFlow<List<Comment>> =
        getDiscussionsUseCase(
            target = discussionTarget,
            limit = CommunityOptimizationConfig.DEFAULT_DISCUSSION_PREVIEW_LIMIT.toInt()
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        fetchTvShowDetails()
    }

    fun openCustomPosterPicker() {
        _isCustomPosterSheetVisible.value = true
    }

    fun dismissCustomPosterPicker() {
        _isCustomPosterSheetVisible.value = false
    }

    fun selectCustomPoster(posterUrl: String, showTitle: String) {
        viewModelScope.launch {
            val isAllowed = rewardManager.isFeatureAllowed(
                key = CustomPosterPassKey,
                isProActive = billingRepository.isProActive.value
            )
            if (isAllowed) {
                customPosterRepository.setCustomPoster(
                    mediaId = tvShowId,
                    mediaType = MediaType.Tv,
                    posterImageUrl = posterUrl
                )
                _isCustomPosterSheetVisible.value = false
                _reminderSnackbarEvent.value = application.getString(
                    SharedR.string.custom_poster_saved_snackbar,
                    showTitle
                )
            } else {
                pendingCustomPosterUrl = posterUrl
                _isCustomPosterSheetVisible.value = false
                _activeGateConfig.value = CustomPosterGateConfig
                rewardedAdManager.loadAd()
            }
        }
    }

    fun resetCustomPoster(showTitle: String) {
        viewModelScope.launch {
            customPosterRepository.clearCustomPoster(
                mediaId = tvShowId,
                mediaType = MediaType.Tv
            )
            _isCustomPosterSheetVisible.value = false
            _reminderSnackbarEvent.value = application.getString(
                SharedR.string.custom_poster_reset_snackbar,
                showTitle
            )
        }
    }

    fun dismissQuotaGate() {
        _activeGateConfig.value = null
        _isAdLoading.value = false
        pendingCommentParams = null
        pendingCustomPosterUrl = null
    }

    fun clearReminderSnackbarEvent() {
        _reminderSnackbarEvent.value = null
    }

    fun openReminderSheet() {
        _isReminderSheetVisible.value = true
    }

    fun dismissReminderSheet() {
        _isReminderSheetVisible.value = false
    }

    fun scheduleReminder(
        tvShow: TvShow,
        leadDays: Int,
        hour: Int,
        minute: Int
    ) {
        viewModelScope.launch {
            _isReminderSheetVisible.value = false

            val nextEpisode = tvShow.nextEpisodeToAir
            val targetAirDate = nextEpisode?.airDate
            if (nextEpisode == null || targetAirDate == null) {
                _reminderSnackbarEvent.value =
                    "No upcoming episodes scheduled for ${tvShow.title}"
                return@launch
            }

            val providerName = tvShow.watchProviders.values
                .firstNotNullOfOrNull {
                    it.flatrate.firstOrNull()?.providerName
                        ?: it.rent.firstOrNull()?.providerName
                }

            val result = scheduleAiringReminderUseCase(
                mediaId = tvShow.id,
                mediaType = MediaType.Tv,
                mediaTitle = tvShow.title,
                posterImageUrl = tvShow.posterImageUrl.orEmpty(),
                targetAirDate = targetAirDate,
                leadDays = leadDays,
                hour = hour,
                minute = minute,
                isProActive = billingRepository.isProActive.value,
                seasonNumber = nextEpisode.seasonNumber,
                episodeNumber = nextEpisode.episodeNumber,
                episodeTitle = nextEpisode.title.takeIf { it.isNotBlank() },
                providerName = providerName
            )

            when (result) {
                is ScheduleReminderResult.Success -> {
                    val epInfo = "S${nextEpisode.seasonNumber}E${nextEpisode.episodeNumber}"
                    _reminderSnackbarEvent.value = "Reminder set for ${tvShow.title} ($epInfo)!"
                }

                is ScheduleReminderResult.QuotaExceeded -> {
                    _activeGateConfig.value = AiringReminderGateConfig
                    rewardedAdManager.loadAd()
                }

                is ScheduleReminderResult.TimePassed -> {
                    _reminderSnackbarEvent.value = "Scheduled reminder time has already passed"
                }

                is ScheduleReminderResult.NoSchedule -> {
                    _reminderSnackbarEvent.value =
                        "No upcoming episodes scheduled for ${tvShow.title}"
                }

                is ScheduleReminderResult.Error -> {
                    _reminderSnackbarEvent.value = result.message ?: "Failed to set reminder"
                }
            }
        }
    }

    fun removeReminder(tvShow: TvShow) {
        viewModelScope.launch {
            _isReminderSheetVisible.value = false
            removeAiringReminderUseCase(tvShow.id, MediaType.Tv)
            _reminderSnackbarEvent.value = "Reminder removed for ${tvShow.title}"
        }
    }

    fun toggleReminder(tvShow: TvShow) {
        viewModelScope.launch {
            if (hasReminder.value) {
                removeReminder(tvShow)
            } else {
                val hour = appConfigRepository.reminderNotificationHour.first()
                val minute = appConfigRepository.reminderNotificationMinute.first()
                val leadDays = appConfigRepository.reminderLeadDays.first()
                scheduleReminder(tvShow, leadDays, hour, minute)
            }
        }
    }

    fun onWatchAdForActiveGate(activity: Activity, tvShow: TvShow) {
        val gateConfig = _activeGateConfig.value ?: return
        _isAdLoading.value = true
        rewardedAdManager.showRewardedAdIfReady(
            activity = activity,
            onAdDismissed = { _isAdLoading.value = false }
        ) {
            viewModelScope.launch {
                _isAdLoading.value = false
                when (gateConfig) {
                    AiringReminderGateConfig -> {
                        rewardManager.grantReminderPass()
                        _activeGateConfig.value = null
                        toggleReminder(tvShow)
                    }

                    CommunityCommentsGateConfig -> {
                        rewardManager.grantCommentPass()
                        _activeGateConfig.value = null
                        pendingCommentParams?.let { params ->
                            postCommentUseCase(params)
                            pendingCommentParams = null
                        }
                    }

                    CustomPosterGateConfig -> {
                        rewardManager.grantTimedPass(
                            key = CustomPosterPassKey,
                            durationMs = PassDurations.DAILY_PASS_MS
                        )
                        _activeGateConfig.value = null
                        val pendingUrl = pendingCustomPosterUrl
                        pendingCustomPosterUrl = null
                        if (!pendingUrl.isNullOrBlank()) {
                            customPosterRepository.setCustomPoster(
                                mediaId = tvShowId,
                                mediaType = MediaType.Tv,
                                posterImageUrl = pendingUrl
                            )
                            _reminderSnackbarEvent.value = application.getString(
                                SharedR.string.custom_poster_saved_snackbar,
                                tvShow.title
                            )
                        } else {
                            _isCustomPosterSheetVisible.value = true
                        }
                    }

                    else -> {
                        _activeGateConfig.value = null
                    }
                }
            }
        }
    }

    fun onWatchAdForReminderPass(activity: Activity, tvShow: TvShow) =
        onWatchAdForActiveGate(activity, tvShow)

    fun onProviderSelectedForAction(provider: ProviderInfo, category: String) {
        _selectedProviderForAction.value =
            TvProviderActionPayload(provider = provider, category = category)
    }

    fun dismissProviderAction() {
        _selectedProviderForAction.value = null
    }

    fun saveDiaryEntry(entry: DiaryEntry) {
        viewModelScope.launch {
            saveDiaryEntryUseCase(entry)
        }
    }

    fun fetchTvShowDetails() {
        _uiState.update { UiState.Loading }
        _heatmapState.value = UiState.Idle
        _isLoadingAllHeatmapSeasons.value = false
        heatmapJob?.cancel()

        val config = TvShowDetailsConfig(tvShowId = tvShowId)

        viewModelScope.launch {
            val result = tvShowDetailsUseCase(config)
            _uiState.update {
                when (result) {
                    is Result.Error -> UiState.Error(result.error)
                    is Result.Success -> UiState.Success(
                        TvShowDetailsData(
                            tvShow = result.data,
                            imageShots = result.data.imageShots()
                        )
                    )
                }
            }
        }
    }

    fun loadSeriesHeatmapIfNeeded() {
        if (_heatmapState.value !is UiState.Idle || heatmapJob?.isActive == true) {
            return
        }
        val currentShow = (_uiState.value as? UiState.Success)?.data?.tvShow ?: return
        fetchSeriesHeatmap(
            tvShow = currentShow,
            loadAll = false,
            forceRefresh = false
        )
    }

    fun retrySeriesHeatmap() {
        val currentShow = (_uiState.value as? UiState.Success)?.data?.tvShow ?: return
        fetchSeriesHeatmap(
            tvShow = currentShow,
            loadAll = false,
            forceRefresh = true
        )
    }

    fun loadAllHeatmapSeasons() {
        val currentShow = (_uiState.value as? UiState.Success)?.data?.tvShow ?: return
        fetchSeriesHeatmap(
            tvShow = currentShow,
            loadAll = true,
            forceRefresh = false
        )
    }

    private fun fetchSeriesHeatmap(
        tvShow: TvShow,
        loadAll: Boolean,
        forceRefresh: Boolean
    ) {
        val regularSeasonNumbers = tvShow.seasons
            .filter { season -> season.seasonNumber > 0 && season.episodeCount > 0 }
            .map { season -> season.seasonNumber }

        if (regularSeasonNumbers.isEmpty()) {
            _heatmapState.value = UiState.Idle
            _isLoadingAllHeatmapSeasons.value = false
            return
        }

        heatmapJob?.cancel()
        if (loadAll) {
            _isLoadingAllHeatmapSeasons.value = true
        } else {
            _isLoadingAllHeatmapSeasons.value = false
            _heatmapState.value = UiState.Loading
        }

        val maxSeasonsToLoad = if (loadAll) {
            regularSeasonNumbers.size
        } else {
            SeriesHeatmapParams.DEFAULT_INITIAL_SEASON_LIMIT
        }

        heatmapJob = viewModelScope.launch {
            val result = fetchSeriesRatingHeatmapUseCase(
                params = SeriesHeatmapParams(
                    tvShowId = tvShow.id,
                    regularSeasonNumbers = regularSeasonNumbers,
                    maxSeasonsToLoad = maxSeasonsToLoad,
                    forceRefresh = forceRefresh
                )
            )
            _heatmapState.value = when (result) {
                is Result.Success -> UiState.Success(result.data)
                is Result.Error -> if (loadAll && _heatmapState.value is UiState.Success) {
                    _heatmapState.value
                } else {
                    UiState.Error(result.error)
                }
            }
            _isLoadingAllHeatmapSeasons.value = false
        }
    }

    fun onReactionTagClicked(tag: MediaReactionTag) {
        viewModelScope.launch {
            toggleMediaReactionUseCase(
                mediaType = MediaType.Tv,
                mediaId = tvShowId,
                tag = tag
            )
        }
    }

    fun toggleSeasonWatched(tvSeason: TvSeason) {
        viewModelScope.launch {
            val watchedCount = seasonWatchCounts.value[tvSeason.seasonNumber] ?: 0
            val isFullyWatched = tvSeason.episodeCount > 0 && watchedCount >= tvSeason.episodeCount
            val episodeNumbers = if (isFullyWatched) {
                emptyList()
            } else {
                (1..tvSeason.episodeCount).toList()
            }
            val show = (_uiState.value as? UiState.Success)?.data?.tvShow
            val totalEpisodes =
                show?.seasons?.sumOf { it.episodeCount } ?: (tvSeason.episodeCount * 2)

            traktSyncRepository.markSeasonWatched(
                showTmdbId = tvShowId,
                season = tvSeason.seasonNumber,
                episodeNumbers = episodeNumbers,
                showTitle = show?.title.orEmpty(),
                showPosterPath = show?.posterImageUrl,
                totalAired = totalEpisodes
            )
        }
    }

    fun openYoutubeApp(videoId: String) {
        application.dispatchYoutubeIntent(videoId = videoId)
    }

    fun postComment(content: String, isSpoiler: Boolean) {
        viewModelScope.launch {
            val tvShow = (_uiState.value as? UiState.Success)?.data?.tvShow
            val params = PostCommentParams(
                target = discussionTarget,
                content = content,
                isSpoiler = isSpoiler,
                mediaTitle = tvShow?.title,
                posterImageUrl = tvShow?.posterImageUrl,
                backdropImageUrl = tvShow?.backdropImageUrl,
                isProUser = billingRepository.isProActive.value
            )
            when (val result = postCommentUseCase(params)) {
                is PostCommentResult.Success -> {
                    pendingCommentParams = null
                }

                is PostCommentResult.QuotaExceeded -> {
                    pendingCommentParams = params
                    _activeGateConfig.value = CommunityCommentsGateConfig
                    rewardedAdManager.loadAd()
                }

                is PostCommentResult.Error -> {
                    pendingCommentParams = null
                }
            }
        }
    }

    fun postComment(args: PostCommentArgs) = postComment(args.content, args.isSpoiler)

    fun editComment(commentId: String, newContent: String, isSpoiler: Boolean) {
        viewModelScope.launch {
            editCommentUseCase(
                EditCommentParams(
                    target = discussionTarget,
                    commentId = commentId,
                    newContent = newContent,
                    isSpoiler = isSpoiler
                )
            )
        }
    }

    fun editComment(args: EditCommentArgs) =
        editComment(args.commentId, args.newContent, args.isSpoiler)

    fun reportComment(commentId: String, reason: String) {
        viewModelScope.launch {
            reportCommentUseCase(
                ReportCommentParams(
                    target = discussionTarget,
                    commentId = commentId,
                    reason = reason
                )
            )
        }
    }

    fun reportComment(args: ReportCommentArgs) = reportComment(args.commentId, args.reason)

    fun toggleCommentUpvote(commentId: String) {
        viewModelScope.launch {
            toggleCommentUpvoteUseCase(
                ToggleCommentUpvoteParams(
                    target = discussionTarget,
                    commentId = commentId
                )
            )
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            deleteCommentUseCase(
                DeleteCommentParams(
                    target = discussionTarget,
                    commentId = commentId
                )
            )
        }
    }

    fun onPlayTrailerClicked(tvShow: TvShow) {
        tvShow.primaryTrailer?.let {
            openYoutubeApp(it.key)
        }
    }
}
