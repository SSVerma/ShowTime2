package com.ssverma.shared.domain.model.community

enum class PostCreditsOption(val key: String) {
    MID_CREDITS(key = "mid"),
    POST_CREDITS(key = "post"),
    NONE(key = "none");

    companion object {
        fun fromKey(key: String?): PostCreditsOption? {
            return entries.firstOrNull { option -> option.key == key }
        }
    }
}

/**
 * Aggregated community vote counts and current user's vote for post-credits scenes.
 * Stored separately from [MediaReactions.tagCounts] so existing live clients remain 100% isolated.
 */
data class PostCreditsSummary(
    val midCreditsCount: Int = 0,
    val postCreditsCount: Int = 0,
    val noneCount: Int = 0,
    val userVote: PostCreditsOption? = null
) {
    val totalVotes: Int
        get() = midCreditsCount + postCreditsCount + noneCount

    val yesVotes: Int
        get() = midCreditsCount + postCreditsCount

    val yesPercentage: Int
        get() = if (totalVotes > 0) {
            ((yesVotes.toFloat() / totalVotes.toFloat()) * 100f).toInt()
        } else {
            0
        }

    val hasConsensus: Boolean
        get() = totalVotes > 0

    val hasSceneConsensus: Boolean
        get() = yesVotes > noneCount

    val leadingOption: PostCreditsOption?
        get() = when {
            !hasConsensus -> null
            noneCount >= yesVotes -> PostCreditsOption.NONE
            midCreditsCount >= postCreditsCount -> PostCreditsOption.MID_CREDITS
            else -> PostCreditsOption.POST_CREDITS
        }

    fun applyVote(tappedOption: PostCreditsOption): PostCreditsSummary {
        val previousVote = userVote
        var updatedMid = midCreditsCount
        var updatedPost = postCreditsCount
        var updatedNone = noneCount

        if (previousVote != null) {
            when (previousVote) {
                PostCreditsOption.MID_CREDITS -> updatedMid = (updatedMid - 1).coerceAtLeast(0)
                PostCreditsOption.POST_CREDITS -> updatedPost = (updatedPost - 1).coerceAtLeast(0)
                PostCreditsOption.NONE -> updatedNone = (updatedNone - 1).coerceAtLeast(0)
            }
        }

        val nextVote = if (previousVote == tappedOption) {
            null
        } else {
            when (tappedOption) {
                PostCreditsOption.MID_CREDITS -> updatedMid++
                PostCreditsOption.POST_CREDITS -> updatedPost++
                PostCreditsOption.NONE -> updatedNone++
            }
            tappedOption
        }

        return PostCreditsSummary(
            midCreditsCount = updatedMid,
            postCreditsCount = updatedPost,
            noneCount = updatedNone,
            userVote = nextVote
        )
    }

    companion object {
        val Empty = PostCreditsSummary()
    }
}
