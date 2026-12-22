package com.ssverma.shared.domain.usecase.community

import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.failure.Failure
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.community.MediaReactions
import com.ssverma.shared.domain.model.community.PostCreditsOption
import com.ssverma.shared.domain.repository.CommunityRepository
import javax.inject.Inject

data class VotePostCreditsParams(
    val mediaType: MediaType,
    val mediaId: Int,
    val option: PostCreditsOption
)

class VotePostCreditsUseCase @Inject constructor(
    private val communityRepository: CommunityRepository
) {
    suspend operator fun invoke(
        params: VotePostCreditsParams
    ): Result<MediaReactions, Failure.CoreFailure> {
        return communityRepository.votePostCredits(
            mediaType = params.mediaType,
            mediaId = params.mediaId,
            option = params.option
        )
    }
}
