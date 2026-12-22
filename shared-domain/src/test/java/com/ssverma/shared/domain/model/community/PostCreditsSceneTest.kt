package com.ssverma.shared.domain.model.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostCreditsSceneTest {

    @Test
    fun `applyVote adds vote when user has not voted yet`() {
        val updated = PostCreditsSummary.Empty.applyVote(PostCreditsOption.MID_CREDITS)

        assertEquals(1, updated.midCreditsCount)
        assertEquals(0, updated.postCreditsCount)
        assertEquals(0, updated.noneCount)
        assertEquals(PostCreditsOption.MID_CREDITS, updated.userVote)
        assertEquals(100, updated.yesPercentage)
        assertTrue(updated.hasSceneConsensus)
        assertEquals(PostCreditsOption.MID_CREDITS, updated.leadingOption)
    }

    @Test
    fun `applyVote switches vote atomically without double counting`() {
        val initial = PostCreditsSummary(
            midCreditsCount = 3,
            postCreditsCount = 1,
            noneCount = 0,
            userVote = PostCreditsOption.MID_CREDITS
        )

        val switched = initial.applyVote(PostCreditsOption.NONE)

        assertEquals(2, switched.midCreditsCount)
        assertEquals(1, switched.postCreditsCount)
        assertEquals(1, switched.noneCount)
        assertEquals(4, switched.totalVotes)
        assertEquals(75, switched.yesPercentage)
        assertEquals(PostCreditsOption.NONE, switched.userVote)
    }

    @Test
    fun `applyVote clears vote when tapping the same option again`() {
        val initial = PostCreditsSummary(
            midCreditsCount = 0,
            postCreditsCount = 1,
            noneCount = 0,
            userVote = PostCreditsOption.POST_CREDITS
        )

        val cleared = initial.applyVote(PostCreditsOption.POST_CREDITS)

        assertEquals(0, cleared.postCreditsCount)
        assertEquals(0, cleared.totalVotes)
        assertNull(cleared.userVote)
        assertFalse(cleared.hasConsensus)
    }

    @Test
    fun `fromKey parses valid keys and rejects unknown keys`() {
        assertEquals(PostCreditsOption.MID_CREDITS, PostCreditsOption.fromKey("mid"))
        assertEquals(PostCreditsOption.POST_CREDITS, PostCreditsOption.fromKey("post"))
        assertEquals(PostCreditsOption.NONE, PostCreditsOption.fromKey("none"))
        assertNull(PostCreditsOption.fromKey("invalid"))
        assertNull(PostCreditsOption.fromKey(null))
    }
}
