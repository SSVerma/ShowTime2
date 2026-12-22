package com.ssverma.feature.movie.ui.details.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.movie.R
import com.ssverma.shared.domain.model.community.PostCreditsOption
import com.ssverma.shared.domain.model.community.PostCreditsSummary

@Immutable
data class PostCreditsUiState(
    val midCreditsCount: Int,
    val postCreditsCount: Int,
    val noneCount: Int,
    val totalVotes: Int,
    val yesPercentage: Int,
    val hasConsensus: Boolean,
    val hasSceneConsensus: Boolean,
    val userVote: PostCreditsOption?
)

fun PostCreditsSummary.toUiState(): PostCreditsUiState {
    return PostCreditsUiState(
        midCreditsCount = midCreditsCount,
        postCreditsCount = postCreditsCount,
        noneCount = noneCount,
        totalVotes = totalVotes,
        yesPercentage = yesPercentage,
        hasConsensus = hasConsensus,
        hasSceneConsensus = hasSceneConsensus,
        userVote = userVote
    )
}

fun LazyListScope.moviePostCreditsSection(
    state: PostCreditsUiState,
    isUpcoming: Boolean,
    isEnabled: Boolean,
    onVoteClick: (PostCreditsOption) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isEnabled || isUpcoming) return

    item(key = "movie_post_credits", contentType = "post_credits") {
        MoviePostCreditsCard(
            state = state,
            onVoteClick = onVoteClick,
            modifier = modifier
        )
    }
}

@Composable
fun MoviePostCreditsCard(
    state: PostCreditsUiState,
    onVoteClick: (PostCreditsOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val hasScene = state.hasConsensus && state.hasSceneConsensus
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val showVotingControls = isExpanded || hasScene || state.userVote != null

    Card(
        onClick = { isExpanded = !isExpanded },
        shape = if (showVotingControls) MaterialTheme.shapes.large else MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (hasScene) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasScene) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.spacing.medium,
                    vertical = if (showVotingControls) {
                        MaterialTheme.spacing.medium
                    } else {
                        MaterialTheme.spacing.smallMedium
                    }
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (hasScene) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(if (showVotingControls) 38.dp else 30.dp)
                ) {
                    Icon(
                        imageVector = if (hasScene) {
                            Icons.Rounded.CheckCircle
                        } else if (state.hasConsensus) {
                            Icons.Rounded.NoPhotography
                        } else {
                            Icons.Rounded.MovieFilter
                        },
                        contentDescription = stringResource(R.string.post_credits_title),
                        tint = if (hasScene) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(if (showVotingControls) MaterialTheme.spacing.small else 6.dp)
                            .size(if (showVotingControls) 20.dp else 16.dp)
                    )
                }

                if (showVotingControls) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.post_credits_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when {
                            !state.hasConsensus -> stringResource(R.string.post_credits_no_votes_yet)
                            state.hasSceneConsensus -> stringResource(
                                R.string.post_credits_consensus_yes,
                                state.yesPercentage
                            )

                            else -> stringResource(
                                R.string.post_credits_consensus_no,
                                100 - state.yesPercentage
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (hasScene) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (hasScene) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else {
                    val compactText = if (state.hasConsensus) {
                        stringResource(
                            R.string.post_credits_consensus_no,
                            100 - state.yesPercentage
                        )
                    } else {
                        stringResource(R.string.post_credits_compact_prompt)
                    }
                    Text(
                        text = compactText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (state.totalVotes > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.post_credits_votes_count,
                                count = state.totalVotes,
                                state.totalVotes
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = MaterialTheme.spacing.small,
                                vertical = MaterialTheme.spacing.extraSmall
                            )
                        )
                    }
                }

                if (!hasScene && state.userVote == null) {
                    Icon(
                        imageVector = if (isExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = stringResource(
                            if (isExpanded) {
                                R.string.post_credits_collapse_cd
                            } else {
                                R.string.post_credits_expand_cd
                            }
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showVotingControls,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.smallMedium))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PostCreditsVoteChip(
                            label = stringResource(R.string.post_credits_option_mid),
                            count = state.midCreditsCount,
                            isSelected = state.userVote == PostCreditsOption.MID_CREDITS,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onVoteClick(PostCreditsOption.MID_CREDITS)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PostCreditsVoteChip(
                            label = stringResource(R.string.post_credits_option_post),
                            count = state.postCreditsCount,
                            isSelected = state.userVote == PostCreditsOption.POST_CREDITS,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onVoteClick(PostCreditsOption.POST_CREDITS)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PostCreditsVoteChip(
                            label = stringResource(R.string.post_credits_option_none),
                            count = state.noneCount,
                            isSelected = state.userVote == PostCreditsOption.NONE,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onVoteClick(PostCreditsOption.NONE)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCreditsVoteChip(
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        modifier = modifier.semantics { selected = isSelected }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.spacing.extraSmall,
                    vertical = MaterialTheme.spacing.small
                )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
