package com.ssverma.shared.ui.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.foundation.Emphasize
import com.ssverma.core.ui.theme.spacing
import com.ssverma.shared.ui.R
import com.ssverma.shared.ui.TmdbPosterAspectRatio

private object DetailsPosterTitleDefaults {
    const val CrossFadeDurationMs = 260
    const val TitleMaxLines = 2
    const val TaglineMaxLines = 2
    val PosterWidth = 76.dp
    val PosterCornerRadius = 10.dp
    val PosterBorderWidth = 1.dp
    val ActivePosterBorderWidth = 1.5.dp
    val EditBadgeSize = 22.dp
    val EditIconSize = 12.dp
    val ChipCornerRadius = 6.dp
    val ChipIconSize = 12.dp
    val PosterBadgePadding = 4.dp
    val PosterTargetSize = Size(width = 228, height = 342)
}

@Composable
fun DetailsPosterTitleRow(
    title: String,
    tagline: String?,
    defaultPosterUrl: String,
    activeCustomPosterUrl: String?,
    modifier: Modifier = Modifier,
    onPosterClick: (() -> Unit)? = null
) {
    val effectivePosterUrl = activeCustomPosterUrl?.takeIf { url -> url.isNotBlank() }
        ?: defaultPosterUrl
    val isCustomPosterActive = !activeCustomPosterUrl.isNullOrBlank()
    val hasPosterImage = effectivePosterUrl.isNotBlank()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.medium)
    ) {
        if (hasPosterImage) {
            DetailsPosterThumbnail(
                title = title,
                posterUrl = effectivePosterUrl,
                isCustomPosterActive = isCustomPosterActive,
                onClick = onPosterClick
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = DetailsPosterTitleDefaults.TitleMaxLines,
                overflow = TextOverflow.Ellipsis
            )

            if (!tagline.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                Emphasize {
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = DetailsPosterTitleDefaults.TaglineMaxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isCustomPosterActive) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                Surface(
                    shape = RoundedCornerShape(DetailsPosterTitleDefaults.ChipCornerRadius),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                        modifier = Modifier.padding(
                            horizontal = MaterialTheme.spacing.small,
                            vertical = 2.dp
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(DetailsPosterTitleDefaults.ChipIconSize)
                        )
                        Text(
                            text = stringResource(id = R.string.custom_poster_active_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsPosterThumbnail(
    title: String,
    posterUrl: String,
    isCustomPosterActive: Boolean,
    onClick: (() -> Unit)?
) {
    val borderStroke = if (isCustomPosterActive) {
        BorderStroke(
            width = DetailsPosterTitleDefaults.ActivePosterBorderWidth,
            color = MaterialTheme.colorScheme.primary
        )
    } else {
        BorderStroke(
            width = DetailsPosterTitleDefaults.PosterBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
    val posterDescription = if (onClick != null) {
        stringResource(id = R.string.custom_poster_preview_cd, title)
    } else {
        title
    }
    val thumbnailContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = posterUrl,
                label = "details_poster_crossfade",
                animationSpec = tween(
                    durationMillis = DetailsPosterTitleDefaults.CrossFadeDurationMs
                )
            ) { targetUrl ->
                NetworkImage(
                    url = targetUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    targetSize = DetailsPosterTitleDefaults.PosterTargetSize,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (onClick != null) {
                Surface(
                    shape = CircleShape,
                    color = if (isCustomPosterActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(DetailsPosterTitleDefaults.PosterBadgePadding)
                        .size(DetailsPosterTitleDefaults.EditBadgeSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = if (isCustomPosterActive) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(DetailsPosterTitleDefaults.EditIconSize)
                        )
                    }
                }
            }
        }
    }

    val thumbnailModifier = Modifier
        .width(DetailsPosterTitleDefaults.PosterWidth)
        .aspectRatio(TmdbPosterAspectRatio)
        .semantics(mergeDescendants = true) {
            contentDescription = posterDescription
        }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(DetailsPosterTitleDefaults.PosterCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = borderStroke,
            modifier = thumbnailModifier,
            content = thumbnailContent
        )
    } else {
        Surface(
            shape = RoundedCornerShape(DetailsPosterTitleDefaults.PosterCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = borderStroke,
            modifier = thumbnailModifier,
            content = thumbnailContent
        )
    }
}
