package com.ssverma.shared.data.worker

import com.ssverma.api.service.tmdb.response.RemoteProviderInfo
import com.ssverma.api.service.tmdb.response.RemoteWatchProvider
import com.ssverma.shared.domain.model.release.ReleaseRadarConfig

/**
 * Pure classification outcome returned by [AvailabilityFlipEvaluator].
 */
sealed interface StreamingAvailabilityOutcome {
    data class NotifyArrival(
        val providerNames: String,
        val isFreeStreaming: Boolean
    ) : StreamingAvailabilityOutcome

    data class NotifyFlip(
        val providerNames: String,
        val isFreeStreaming: Boolean
    ) : StreamingAvailabilityOutcome

    data class BaselineAlreadyStreaming(
        val providerNames: String
    ) : StreamingAvailabilityOutcome

    data object MarkRentBuyOnly : StreamingAvailabilityOutcome

    data object NotAvailableYet : StreamingAvailabilityOutcome
}

/**
 * Evaluates TMDB watch provider availability against prior check state to detect
 * first streaming arrivals and high-intent rent/buy -> included/free flips.
 */
object AvailabilityFlipEvaluator {

    fun evaluate(
        regionProviders: RemoteWatchProvider?,
        userSubscriptions: Set<Int>,
        previousKnownProviders: String,
        isOlderCatalogTitle: Boolean
    ): StreamingAvailabilityOutcome {
        val freeOrAdsProviders = buildList<RemoteProviderInfo> {
            regionProviders?.free?.let { addAll(it) }
            regionProviders?.ads?.let { addAll(it) }
        }
        val includedProviders = buildList<RemoteProviderInfo> {
            regionProviders?.flatRate?.let { addAll(it) }
            addAll(freeOrAdsProviders)
        }

        val matchedIncluded = filterMatchedProviders(
            availableProviders = includedProviders,
            userSubscriptions = userSubscriptions
        )

        if (matchedIncluded.isNotEmpty()) {
            val providerNames = formatStreamingProviderNames(matchedIncluded)
            val hasMatchedFreeTier = freeOrAdsProviders.any { provider ->
                matchedIncluded.any { matched -> matched.providerId == provider.providerId }
            }
            val wasRentBuyOnly = previousKnownProviders == ReleaseRadarConfig.RENT_BUY_ONLY_MARKER

            return when {
                isOlderCatalogTitle && !wasRentBuyOnly -> {
                    StreamingAvailabilityOutcome.BaselineAlreadyStreaming(
                        providerNames = providerNames
                    )
                }

                wasRentBuyOnly -> {
                    StreamingAvailabilityOutcome.NotifyFlip(
                        providerNames = providerNames,
                        isFreeStreaming = hasMatchedFreeTier
                    )
                }

                else -> {
                    StreamingAvailabilityOutcome.NotifyArrival(
                        providerNames = providerNames,
                        isFreeStreaming = hasMatchedFreeTier
                    )
                }
            }
        }

        val hasRentOrBuy = !regionProviders?.rent.isNullOrEmpty() ||
                !regionProviders?.buy.isNullOrEmpty()

        return if (hasRentOrBuy) {
            StreamingAvailabilityOutcome.MarkRentBuyOnly
        } else {
            StreamingAvailabilityOutcome.NotAvailableYet
        }
    }

    fun filterMatchedProviders(
        availableProviders: List<RemoteProviderInfo>,
        userSubscriptions: Set<Int>
    ): List<RemoteProviderInfo> {
        return if (userSubscriptions.isNotEmpty()) {
            availableProviders.filter { it.providerId in userSubscriptions }
        } else {
            availableProviders
        }
    }

    fun formatStreamingProviderNames(providers: List<RemoteProviderInfo>): String {
        return providers.take(3).joinToString(", ") { it.providerName }
    }
}
