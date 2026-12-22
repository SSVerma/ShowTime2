package com.ssverma.shared.domain.usecase.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputeBingeTimeLeftUseCaseTest {

    private val useCase = ComputeBingeTimeLeftUseCase()

    @Test
    fun `returns null when total episodes is zero or negative`() {
        assertNull(useCase(BingeTimeParams(totalEpisodes = 0, watchedEpisodes = 0)))
        assertNull(useCase(BingeTimeParams(totalEpisodes = -5, watchedEpisodes = 2)))
    }

    @Test
    fun `uses exact runtime when provided by TMDB`() {
        val result = useCase(
            BingeTimeParams(
                totalEpisodes = 12,
                watchedEpisodes = 4,
                averageRuntimeMinutes = 50
            )
        )

        assertEquals(8, result?.remainingEpisodes)
        assertEquals(50, result?.averageRuntimeMinutes)
        assertEquals(400, result?.remainingMinutes)
        assertEquals(600, result?.totalMinutes)
        assertFalse(result?.isEstimated ?: true)
        assertTrue(result?.hasRemaining ?: false)
    }

    @Test
    fun `falls back to 45m estimate when runtime is missing or zero`() {
        val result = useCase(
            BingeTimeParams(
                totalEpisodes = 10,
                watchedEpisodes = 2,
                averageRuntimeMinutes = null
            )
        )

        assertEquals(8, result?.remainingEpisodes)
        assertEquals(45, result?.averageRuntimeMinutes)
        assertEquals(360, result?.remainingMinutes)
        assertTrue(result?.isEstimated ?: false)
    }

    @Test
    fun `clamps watched episodes above total episodes`() {
        val result = useCase(
            BingeTimeParams(
                totalEpisodes = 6,
                watchedEpisodes = 9,
                averageRuntimeMinutes = 30
            )
        )

        assertEquals(6, result?.watchedEpisodes)
        assertEquals(0, result?.remainingEpisodes)
        assertEquals(0, result?.remainingMinutes)
        assertFalse(result?.hasRemaining ?: true)
    }
}
