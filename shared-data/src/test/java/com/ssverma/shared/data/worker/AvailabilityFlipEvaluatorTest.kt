package com.ssverma.shared.data.worker

import com.ssverma.api.service.tmdb.response.RemoteProviderInfo
import com.ssverma.api.service.tmdb.response.RemoteWatchProvider
import com.ssverma.shared.domain.model.release.ReleaseRadarConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvailabilityFlipEvaluatorTest {

    private fun provider(id: Int, name: String) = RemoteProviderInfo(
        logoPath = null,
        providerId = id,
        providerName = name,
        displayPriority = 1
    )

    @Test
    fun `rent buy only returns MarkRentBuyOnly`() {
        val outcome = AvailabilityFlipEvaluator.evaluate(
            regionProviders = RemoteWatchProvider(
                link = null,
                flatRate = null,
                rent = listOf(provider(2, "Apple TV")),
                buy = null,
                free = null,
                ads = null
            ),
            userSubscriptions = emptySet(),
            previousKnownProviders = "",
            isOlderCatalogTitle = true
        )

        assertEquals(StreamingAvailabilityOutcome.MarkRentBuyOnly, outcome)
    }

    @Test
    fun `previously rent buy movie flipping to free returns NotifyFlip with isFreeStreaming true`() {
        val outcome = AvailabilityFlipEvaluator.evaluate(
            regionProviders = RemoteWatchProvider(
                link = null,
                flatRate = null,
                rent = listOf(provider(2, "Apple TV")),
                buy = null,
                free = listOf(provider(300, "Pluto TV")),
                ads = null
            ),
            userSubscriptions = emptySet(),
            previousKnownProviders = ReleaseRadarConfig.RENT_BUY_ONLY_MARKER,
            isOlderCatalogTitle = true
        )

        assertTrue(outcome is StreamingAvailabilityOutcome.NotifyFlip)
        val flip = outcome as StreamingAvailabilityOutcome.NotifyFlip
        assertEquals("Pluto TV", flip.providerNames)
        assertTrue(flip.isFreeStreaming)
    }

    @Test
    fun `older catalog movie already on subscription without prior rent buy marker baselines silently`() {
        val outcome = AvailabilityFlipEvaluator.evaluate(
            regionProviders = RemoteWatchProvider(
                link = null,
                flatRate = listOf(provider(8, "Netflix")),
                rent = null,
                buy = null,
                free = null,
                ads = null
            ),
            userSubscriptions = setOf(8),
            previousKnownProviders = "",
            isOlderCatalogTitle = true
        )

        assertEquals(
            StreamingAvailabilityOutcome.BaselineAlreadyStreaming("Netflix"),
            outcome
        )
    }

    @Test
    fun `recent release first streaming arrival returns NotifyArrival`() {
        val outcome = AvailabilityFlipEvaluator.evaluate(
            regionProviders = RemoteWatchProvider(
                link = null,
                flatRate = listOf(provider(8, "Netflix")),
                rent = null,
                buy = null,
                free = null,
                ads = null
            ),
            userSubscriptions = setOf(8),
            previousKnownProviders = "",
            isOlderCatalogTitle = false
        )

        assertTrue(outcome is StreamingAvailabilityOutcome.NotifyArrival)
        val arrival = outcome as StreamingAvailabilityOutcome.NotifyArrival
        assertEquals("Netflix", arrival.providerNames)
        assertFalse(arrival.isFreeStreaming)
    }

    @Test
    fun `no matching providers and no rent buy returns NotAvailableYet`() {
        val outcome = AvailabilityFlipEvaluator.evaluate(
            regionProviders = RemoteWatchProvider(
                link = null,
                flatRate = listOf(provider(119, "Prime Video")),
                rent = null,
                buy = null,
                free = null,
                ads = null
            ),
            userSubscriptions = setOf(8),
            previousKnownProviders = "",
            isOlderCatalogTitle = false
        )

        assertEquals(StreamingAvailabilityOutcome.NotAvailableYet, outcome)
    }
}
