package com.ssverma.shared.data.worker

import android.content.Context
import com.ssverma.api.service.tmdb.TmdbApiService
import com.ssverma.api.service.tmdb.response.RemoteProviderInfo
import com.ssverma.core.analytics.Analytics
import com.ssverma.core.ccm.AppConfigProvider
import com.ssverma.core.networking.adapter.ApiResponse
import com.ssverma.core.notifications.ShowTimeNotificationManager
import com.ssverma.shared.analytics.radar.ReleaseRadarAnalyticsEvent
import com.ssverma.shared.data.R
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.domain.model.release.ReleaseRadarConfig
import com.ssverma.shared.domain.repository.AppConfigRepository
import com.ssverma.shared.domain.utils.DateUtils
import com.ssverma.shared.domain.utils.formatAsIso
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result state returned by [ReleaseRadarProcessor].
 */
enum class ReleaseRadarResult {
    Success,
    Retry
}

/**
 * Robust execution engine for the Smart Release Radar background task.
 * Evaluates theatrical releases (0 network calls) and subscription streaming arrivals (strictly rate-limited).
 */
@Singleton
class ReleaseRadarProcessor @Inject constructor(
    private val watchlistDao: WatchlistDao,
    private val tmdbApiService: TmdbApiService,
    private val appConfigRepository: AppConfigRepository,
    private val appConfigProvider: AppConfigProvider,
    private val notificationManager: ShowTimeNotificationManager,
    private val analytics: Analytics,
    @param:ApplicationContext private val context: Context
) {
    /**
     * Executes the daily radar check for watchlist titles.
     *
     * @param currentDate Current date to evaluate against release dates. Defaults to system date.
     * @return [ReleaseRadarResult.Success] on clean completion or intentional no-op, [ReleaseRadarResult.Retry] on fatal exception.
     */
    suspend fun executeRadar(currentDate: LocalDate = DateUtils.currentDate()): ReleaseRadarResult {
        var theatricalNotifiedCount = 0
        var streamingCheckedCount = 0
        var streamingNotifiedCount = 0

        return try {
            // 1. Remote Kill-Switch Check
            val isRemotelyEnabled = appConfigProvider.getBoolean(
                ReleaseRadarConfig.REMOTE_KEY_RELEASE_RADAR_ENABLED,
                ReleaseRadarConfig.DEFAULT_RELEASE_RADAR_ENABLED
            )
            if (!isRemotelyEnabled) {
                return ReleaseRadarResult.Success
            }

            // 2. Local User Preference & Notification Settings
            val isNotificationsEnabled = appConfigRepository.isNotificationsEnabled.first()
            val isReleaseRadarEnabled = appConfigRepository.isReleaseRadarEnabled.first()
            if (!isNotificationsEnabled || !isReleaseRadarEnabled) {
                return ReleaseRadarResult.Success
            }

            // 3. Android System Notification Permission
            if (!notificationManager.hasNotificationPermission()) {
                return ReleaseRadarResult.Success
            }

            val todayIso = currentDate.formatAsIso().orEmpty()
            if (todayIso.isBlank()) {
                return ReleaseRadarResult.Success
            }

            var notificationDispatched = false

            // Tier 1: Theatrical Premiere Radar (0 TMDB API calls - pure local Room query)
            val theatricalCandidates = watchlistDao.getTheatricalReleaseAlertCandidates(todayIso)
            for (candidate in theatricalCandidates) {
                if (candidate.title.isNotBlank() && !notificationDispatched) {
                    val title = context.getString(
                        R.string.release_radar_theatrical_title,
                        candidate.title
                    )
                    val message = context.getString(
                        R.string.release_radar_theatrical_desc
                    )
                    val imageUrl = candidate.posterImageUrl.ifBlank { candidate.backdropImageUrl }
                    val deepLink = buildMovieDeepLink(candidate.mediaId)

                    notificationManager.showReminderNotification(
                        title = title,
                        message = message,
                        imageUrl = imageUrl.ifBlank { null },
                        deepLink = deepLink
                    )
                    notificationDispatched = true
                    theatricalNotifiedCount++
                    analytics.logEvent(
                        ReleaseRadarAnalyticsEvent.TheatricalAlertTriggered(
                            mediaId = candidate.mediaId,
                            title = candidate.title
                        )
                    )
                }
                // Always mark as notified to prevent re-alerts
                watchlistDao.markTheatricalNotified(candidate.mediaId)
            }

            // Tier 2: Streaming Arrival & Availability Flip Radar (Strictly Capped: Max 3 total TMDB API calls/day)
            // If already notified for theatrical premiere today, skip streaming checks to avoid notification spam
            if (!notificationDispatched) {
                val nowEpochMs = System.currentTimeMillis()
                val minReleaseDateIso =
                    currentDate.minusDays(ReleaseRadarConfig.STREAMING_WINDOW_MAX_DAYS)
                        .formatAsIso().orEmpty()
                val maxReleaseDateIso =
                    currentDate.minusDays(ReleaseRadarConfig.STREAMING_WINDOW_MIN_DAYS)
                        .formatAsIso().orEmpty()
                val minRecheckEpochMs =
                    nowEpochMs - TimeUnit.DAYS.toMillis(ReleaseRadarConfig.STREAMING_RECHECK_COOLDOWN_DAYS)

                val recentCandidates = watchlistDao.getStreamingRadarCandidates(
                    minReleaseDateIso = minReleaseDateIso,
                    maxReleaseDateIso = maxReleaseDateIso,
                    minRecheckEpochMs = minRecheckEpochMs,
                    limit = ReleaseRadarConfig.MAX_STREAMING_CALLS_PER_DAY
                )

                val remainingBudget =
                    (ReleaseRadarConfig.MAX_STREAMING_CALLS_PER_DAY - recentCandidates.size)
                        .coerceAtLeast(0)
                val flipCandidates = if (remainingBudget > 0) {
                    val flipRecheckEpochMs =
                        nowEpochMs - TimeUnit.DAYS.toMillis(
                            ReleaseRadarConfig.AVAILABILITY_FLIP_RECHECK_COOLDOWN_DAYS
                        )
                    watchlistDao.getAvailabilityFlipCandidates(
                        maxReleaseDateIso = minReleaseDateIso,
                        minRecheckEpochMs = flipRecheckEpochMs,
                        limit = remainingBudget
                    )
                } else {
                    emptyList()
                }

                val region =
                    appConfigRepository.watchProviderRegion.value.ifBlank { ReleaseRadarConfig.DEFAULT_REGION }
                        .uppercase()
                val userSubscriptions = appConfigRepository.userStreamingSubscriptions.first()

                val evaluationQueue = buildList {
                    recentCandidates.forEach { candidate -> add(candidate to false) }
                    flipCandidates.forEach { candidate -> add(candidate to true) }
                }

                for ((candidate, isOlderCatalog) in evaluationQueue) {
                    if (candidate.title.isBlank()) {
                        continue
                    }

                    // Extra safety check on date format
                    val parsedReleaseDate = DateUtils.parseIsoDate(candidate.releaseDate)
                    if (parsedReleaseDate == null) {
                        // Malformed release date in db, mark checked to avoid spinning
                        watchlistDao.updateStreamingCheckStatus(
                            mediaId = candidate.mediaId,
                            checkEpochMs = System.currentTimeMillis(),
                            providers = "",
                            hasNotified = false
                        )
                        continue
                    }

                    streamingCheckedCount++

                    try {
                        val response = tmdbApiService.getMovieWatchProviders(candidate.mediaId)
                        if (response is ApiResponse.Success) {
                            val results = response.body.results
                            val regionProviders = results?.get(region) ?: results?.get(
                                ReleaseRadarConfig.DEFAULT_REGION
                            )

                            val outcome = AvailabilityFlipEvaluator.evaluate(
                                regionProviders = regionProviders,
                                userSubscriptions = userSubscriptions,
                                previousKnownProviders = candidate.knownStreamingProviders,
                                isOlderCatalogTitle = isOlderCatalog
                            )

                            when (outcome) {
                                is StreamingAvailabilityOutcome.NotifyArrival,
                                is StreamingAvailabilityOutcome.NotifyFlip -> {
                                    val isFlip = outcome is StreamingAvailabilityOutcome.NotifyFlip
                                    val providerNames = when (outcome) {
                                        is StreamingAvailabilityOutcome.NotifyArrival -> outcome.providerNames
                                        is StreamingAvailabilityOutcome.NotifyFlip -> outcome.providerNames
                                    }
                                    val isFree = when (outcome) {
                                        is StreamingAvailabilityOutcome.NotifyArrival -> outcome.isFreeStreaming
                                        is StreamingAvailabilityOutcome.NotifyFlip -> outcome.isFreeStreaming
                                    }

                                    if (!notificationDispatched) {
                                        val titleRes = when {
                                            isFlip && isFree -> R.string.release_radar_flip_free_title
                                            isFlip -> R.string.release_radar_flip_title
                                            else -> R.string.release_radar_streaming_title
                                        }
                                        val descRes = when {
                                            isFlip && isFree -> R.string.release_radar_flip_free_desc
                                            isFlip -> R.string.release_radar_flip_desc
                                            else -> R.string.release_radar_streaming_desc
                                        }

                                        val title = context.getString(titleRes, candidate.title)
                                        val message = context.getString(descRes, providerNames)
                                        val imageUrl =
                                            candidate.posterImageUrl.ifBlank { candidate.backdropImageUrl }
                                        val deepLink = buildMovieDeepLink(candidate.mediaId)

                                        notificationManager.showReminderNotification(
                                            title = title,
                                            message = message,
                                            imageUrl = imageUrl.ifBlank { null },
                                            deepLink = deepLink
                                        )
                                        notificationDispatched = true
                                        streamingNotifiedCount++
                                        analytics.logEvent(
                                            ReleaseRadarAnalyticsEvent.StreamingAlertTriggered(
                                                mediaId = candidate.mediaId,
                                                title = candidate.title,
                                                providers = providerNames,
                                                isAvailabilityFlip = isFlip,
                                                isFreeStreaming = isFree
                                            )
                                        )
                                        watchlistDao.updateStreamingCheckStatus(
                                            mediaId = candidate.mediaId,
                                            checkEpochMs = System.currentTimeMillis(),
                                            providers = providerNames,
                                            hasNotified = true
                                        )
                                    } else {
                                        // Notification budget already spent today: preserve prior marker so flips aren't lost
                                        val preservedProviders = if (isFlip) {
                                            ReleaseRadarConfig.RENT_BUY_ONLY_MARKER
                                        } else {
                                            providerNames
                                        }
                                        watchlistDao.updateStreamingCheckStatus(
                                            mediaId = candidate.mediaId,
                                            checkEpochMs = System.currentTimeMillis(),
                                            providers = preservedProviders,
                                            hasNotified = false
                                        )
                                    }
                                }

                                is StreamingAvailabilityOutcome.BaselineAlreadyStreaming -> {
                                    // Silently baseline older catalog movies already on streaming to avoid spam
                                    watchlistDao.updateStreamingCheckStatus(
                                        mediaId = candidate.mediaId,
                                        checkEpochMs = System.currentTimeMillis(),
                                        providers = outcome.providerNames,
                                        hasNotified = true
                                    )
                                }

                                StreamingAvailabilityOutcome.MarkRentBuyOnly -> {
                                    // Armed for future rent/buy -> included/free flip detection
                                    watchlistDao.updateStreamingCheckStatus(
                                        mediaId = candidate.mediaId,
                                        checkEpochMs = System.currentTimeMillis(),
                                        providers = ReleaseRadarConfig.RENT_BUY_ONLY_MARKER,
                                        hasNotified = false
                                    )
                                }

                                StreamingAvailabilityOutcome.NotAvailableYet -> {
                                    watchlistDao.updateStreamingCheckStatus(
                                        mediaId = candidate.mediaId,
                                        checkEpochMs = System.currentTimeMillis(),
                                        providers = "",
                                        hasNotified = false
                                    )
                                }
                            }
                        } else {
                            // Non-success TMDB response (e.g. 404/rate-limit): enforce cooldown to avoid daily churn
                            watchlistDao.updateStreamingCheckStatus(
                                mediaId = candidate.mediaId,
                                checkEpochMs = System.currentTimeMillis(),
                                providers = candidate.knownStreamingProviders,
                                hasNotified = false
                            )
                        }
                    } catch (_: Exception) {
                        // Transient network or serialization error: enforce cooldown while preserving prior state
                        watchlistDao.updateStreamingCheckStatus(
                            mediaId = candidate.mediaId,
                            checkEpochMs = System.currentTimeMillis(),
                            providers = candidate.knownStreamingProviders,
                            hasNotified = false
                        )
                    }
                }
            }

            val hadActivity = theatricalNotifiedCount > 0 ||
                    streamingCheckedCount > 0 ||
                    streamingNotifiedCount > 0
            if (hadActivity) {
                analytics.logEvent(
                    ReleaseRadarAnalyticsEvent.SyncCompleted(
                        theatricalNotifiedCount = theatricalNotifiedCount,
                        streamingCheckedCount = streamingCheckedCount,
                        streamingNotifiedCount = streamingNotifiedCount,
                        success = true
                    )
                )
            }

            ReleaseRadarResult.Success
        } catch (e: Exception) {
            analytics.logEvent(
                ReleaseRadarAnalyticsEvent.SyncCompleted(
                    theatricalNotifiedCount = theatricalNotifiedCount,
                    streamingCheckedCount = streamingCheckedCount,
                    streamingNotifiedCount = streamingNotifiedCount,
                    success = false
                )
            )
            ReleaseRadarResult.Retry
        }
    }

    companion object {
        fun buildMovieDeepLink(mediaId: Int): String {
            return "showtime://showtime.ssverma.in/movie/$mediaId"
        }

        fun filterMatchedProviders(
            availableProviders: List<RemoteProviderInfo>,
            userSubscriptions: Set<Int>
        ): List<RemoteProviderInfo> {
            return AvailabilityFlipEvaluator.filterMatchedProviders(
                availableProviders = availableProviders,
                userSubscriptions = userSubscriptions
            )
        }

        fun formatStreamingProviderNames(providers: List<RemoteProviderInfo>): String {
            return AvailabilityFlipEvaluator.formatStreamingProviderNames(providers)
        }
    }
}
