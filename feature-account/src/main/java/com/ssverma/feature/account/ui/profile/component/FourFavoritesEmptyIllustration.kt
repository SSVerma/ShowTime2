package com.ssverma.feature.account.ui.profile.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing

private object FourFavoritesIllustrationDefaults {
    const val FloatRangePx = 4f
    const val SideCardRotationDeg = 14f
    val ContainerHeight = 168.dp
    val HaloSize = 156.dp
    val SidePosterWidth = 64.dp
    val SidePosterHeight = 96.dp
    val CenterPosterWidth = 78.dp
    val CenterPosterHeight = 116.dp
    val SidePosterOffsetX = 48.dp
    val SidePosterOffsetY = 8.dp
    val PosterCornerRadius = 12.dp
    val HeartBadgeSize = 36.dp
    val HeartIconSize = 20.dp
    val FilmIconSize = 20.dp
    val SparkleIconSize = 16.dp
    val SparkleOffsetX = 58.dp
    val SparkleOffsetY = (-44).dp
}

@Composable
fun FourFavoritesEmptyIllustration(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "four_favorites_empty_motion")

    val centerFloatY by infiniteTransition.animateFloat(
        initialValue = -FourFavoritesIllustrationDefaults.FloatRangePx,
        targetValue = FourFavoritesIllustrationDefaults.FloatRangePx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "center_poster_float"
    )

    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(FourFavoritesIllustrationDefaults.ContainerHeight)
    ) {
        // Ambient radial glow behind the fanned poster stack
        Box(
            modifier = Modifier
                .size(FourFavoritesIllustrationDefaults.HaloSize)
                .graphicsLayer {
                    scaleX = haloScale
                    scaleY = haloScale
                }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        // Left fanned poster placeholder
        PlaceholderPosterCard(
            width = FourFavoritesIllustrationDefaults.SidePosterWidth,
            height = FourFavoritesIllustrationDefaults.SidePosterHeight,
            rotationDegrees = -FourFavoritesIllustrationDefaults.SideCardRotationDeg,
            offsetX = -FourFavoritesIllustrationDefaults.SidePosterOffsetX,
            offsetY = FourFavoritesIllustrationDefaults.SidePosterOffsetY,
            floatOffsetY = -centerFloatY * 0.45f
        )

        // Right fanned poster placeholder
        PlaceholderPosterCard(
            width = FourFavoritesIllustrationDefaults.SidePosterWidth,
            height = FourFavoritesIllustrationDefaults.SidePosterHeight,
            rotationDegrees = FourFavoritesIllustrationDefaults.SideCardRotationDeg,
            offsetX = FourFavoritesIllustrationDefaults.SidePosterOffsetX,
            offsetY = FourFavoritesIllustrationDefaults.SidePosterOffsetY,
            floatOffsetY = -centerFloatY * 0.45f
        )

        // Subtle floating sparkle accent
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = primaryColor.copy(alpha = 0.7f),
            modifier = Modifier
                .offset(
                    x = FourFavoritesIllustrationDefaults.SparkleOffsetX,
                    y = FourFavoritesIllustrationDefaults.SparkleOffsetY
                )
                .size(FourFavoritesIllustrationDefaults.SparkleIconSize)
                .graphicsLayer {
                    translationY = -centerFloatY * 0.7f
                }
        )

        // Center hero poster card with heart badge
        Surface(
            shape = RoundedCornerShape(FourFavoritesIllustrationDefaults.PosterCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.5.dp,
                color = primaryColor.copy(alpha = 0.65f)
            ),
            shadowElevation = 6.dp,
            modifier = Modifier
                .width(FourFavoritesIllustrationDefaults.CenterPosterWidth)
                .height(FourFavoritesIllustrationDefaults.CenterPosterHeight)
                .graphicsLayer {
                    translationY = centerFloatY
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.14f),
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(MaterialTheme.spacing.small)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = primaryColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(FourFavoritesIllustrationDefaults.HeartBadgeSize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(FourFavoritesIllustrationDefaults.HeartIconSize)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.smallMedium))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(5.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceholderPosterCard(
    width: Dp,
    height: Dp,
    rotationDegrees: Float,
    offsetX: Dp,
    offsetY: Dp,
    floatOffsetY: Float
) {
    Surface(
        shape = RoundedCornerShape(FourFavoritesIllustrationDefaults.PosterCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .width(width)
            .height(height)
            .graphicsLayer {
                rotationZ = rotationDegrees
                translationY = floatOffsetY
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalMovies,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                modifier = Modifier.size(FourFavoritesIllustrationDefaults.FilmIconSize)
            )
        }
    }
}
