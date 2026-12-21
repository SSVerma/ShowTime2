package com.ssverma.feature.account.ui.profile.component

import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.theme.spacing
import com.ssverma.core.ui.util.ShareImageHelper
import com.ssverma.feature.account.R
import com.ssverma.shared.domain.model.library.FourFavoritesSlotItem
import com.ssverma.shared.ui.TmdbPosterAspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object FourFavoritesShowcaseDefaults {
    val CardCornerRadius = 16.dp
    val PosterCornerRadius = 10.dp
    val BorderWidth = 1.dp
    val FooterIconSize = 14.dp
    val AddCircleSize = 34.dp
    val AddIconSize = 22.dp
    val ShareIconSize = 20.dp
    val PosterTargetSize = Size(width = 240, height = 360)
}

@Composable
fun FourFavoritesShowcase(
    displayName: String,
    slots: List<FourFavoritesSlotItem>,
    onSlotClick: (Int) -> Unit,
    onShareFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val bannerGraphicsLayer = rememberGraphicsLayer()
    val shareChooserTitle = stringResource(id = R.string.four_favorites_share_chooser)
    val hasPinnedItem = slots.any { slot -> slot.media != null }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.four_favorites_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(id = R.string.four_favorites_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (hasPinnedItem) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            val imageBitmap = runCatching {
                                bannerGraphicsLayer.toImageBitmap()
                            }.getOrNull()
                            if (imageBitmap == null) {
                                onShareFailed()
                                return@launch
                            }
                            val shared = withContext(Dispatchers.IO) {
                                val androidBitmap = imageBitmap.asAndroidBitmap()
                                val softwareBitmap =
                                    if (androidBitmap.config == Bitmap.Config.HARDWARE) {
                                        androidBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                    } else {
                                        androidBitmap
                                    }
                                ShareImageHelper.shareBitmap(
                                    context = context,
                                    bitmap = softwareBitmap,
                                    chooserTitle = shareChooserTitle
                                )
                            }
                            if (!shared) {
                                onShareFailed()
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(id = R.string.four_favorites_share_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FourFavoritesShowcaseDefaults.ShareIconSize)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.smallMedium))

        Surface(
            shape = RoundedCornerShape(FourFavoritesShowcaseDefaults.CardCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = FourFavoritesShowcaseDefaults.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    bannerGraphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(bannerGraphicsLayer)
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.spacing.smallMedium)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    slots.forEach { slot ->
                        FourFavoriteSlotCard(
                            slot = slot,
                            onClick = { onSlotClick(slot.slotIndex) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (hasPinnedItem) {
                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FourFavoritesShowcaseDefaults.FooterIconSize)
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(id = R.string.four_favorites_brand_footer),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FourFavoriteSlotCard(
    slot: FourFavoritesSlotItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaItem = slot.media
    val slotNumber = slot.slotIndex + 1
    val slotDescription = if (mediaItem == null) {
        stringResource(id = R.string.four_favorites_slot_add_cd, slotNumber)
    } else {
        stringResource(id = R.string.four_favorites_slot_replace_cd, slotNumber, mediaItem.title)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(FourFavoritesShowcaseDefaults.PosterCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = FourFavoritesShowcaseDefaults.BorderWidth,
            color = if (mediaItem == null) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            }
        ),
        modifier = modifier
            .aspectRatio(TmdbPosterAspectRatio)
            .semantics(mergeDescendants = true) {
                contentDescription = slotDescription
            }
    ) {
        if (mediaItem == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(FourFavoritesShowcaseDefaults.AddCircleSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(FourFavoritesShowcaseDefaults.AddIconSize)
                        )
                    }
                }
            }
        } else {
            NetworkImage(
                url = mediaItem.posterImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                targetSize = FourFavoritesShowcaseDefaults.PosterTargetSize,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
