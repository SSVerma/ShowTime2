package com.ssverma.feature.account.ui.profile.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.layout.ShowTimeBottomSheet
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.account.R
import com.ssverma.shared.domain.model.library.FourFavoritesSlotItem
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.ui.TmdbPosterAspectRatio

private object FourFavoritesPickerDefaults {
    const val GridColumns = 3
    val MaxGridHeight = 400.dp
    val CardCornerRadius = 12.dp
    val BadgeCornerRadius = 6.dp
    val BadgeInnerPadding = 6.dp
    val ClearIconSize = 18.dp
    val HintIconSize = 14.dp
    val SelectedBorderWidth = 2.dp
    val UnselectedBorderWidth = 1.dp
    val ThumbnailTargetSize = Size(width = 300, height = 450)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FourFavoritesPickerBottomSheet(
    slotIndex: Int,
    allSlots: List<FourFavoritesSlotItem>,
    candidates: List<SavedMediaItem>,
    onSelectMedia: (SavedMediaItem) -> Unit,
    onClearSlot: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slotNumber = slotIndex + 1
    val currentSlotMedia = allSlots.firstOrNull { slot -> slot.slotIndex == slotIndex }?.media

    ShowTimeBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium)
                .padding(bottom = MaterialTheme.spacing.large)
        ) {
            Text(
                text = stringResource(id = R.string.four_favorites_picker_title, slotNumber),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
            Text(
                text = stringResource(id = R.string.four_favorites_picker_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

            if (candidates.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MaterialTheme.spacing.small)
                ) {
                    FourFavoritesEmptyIllustration()

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

                    Text(
                        text = stringResource(id = R.string.four_favorites_picker_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FourFavoritesPickerDefaults.HintIconSize)
                        )
                        Text(
                            text = stringResource(id = R.string.four_favorites_picker_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

                    FilledTonalButton(
                        onClick = onDismissRequest,
                        shape = RoundedCornerShape(FourFavoritesPickerDefaults.CardCornerRadius)
                    ) {
                        Text(
                            text = stringResource(id = R.string.four_favorites_picker_empty_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(FourFavoritesPickerDefaults.GridColumns),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    contentPadding = PaddingValues(vertical = MaterialTheme.spacing.extraSmall),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = FourFavoritesPickerDefaults.MaxGridHeight)
                ) {
                    items(
                        items = candidates,
                        key = { item -> "${item.mediaType}_${item.mediaId}" },
                        contentType = { "four_favorites_candidate" }
                    ) { item ->
                        val pinnedSlotNumber = allSlots
                            .firstOrNull { slot ->
                                slot.media?.mediaId == item.mediaId &&
                                        slot.media?.mediaType == item.mediaType
                            }
                            ?.slotIndex
                            ?.plus(1)
                        val isCurrentSlot = pinnedSlotNumber == slotNumber
                        FourFavoriteCandidateCard(
                            mediaItem = item,
                            pinnedSlotNumber = pinnedSlotNumber,
                            isCurrentSlot = isCurrentSlot,
                            onClick = { onSelectMedia(item) }
                        )
                    }
                }
            }

            if (currentSlotMedia != null) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                OutlinedButton(
                    onClick = onClearSlot,
                    shape = RoundedCornerShape(FourFavoritesPickerDefaults.CardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(FourFavoritesPickerDefaults.ClearIconSize)
                    )
                    Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                    Text(
                        text = stringResource(id = R.string.four_favorites_clear_slot),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun FourFavoriteCandidateCard(
    mediaItem: SavedMediaItem,
    pinnedSlotNumber: Int?,
    isCurrentSlot: Boolean,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(FourFavoritesPickerDefaults.CardCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (isCurrentSlot) {
                    FourFavoritesPickerDefaults.SelectedBorderWidth
                } else {
                    FourFavoritesPickerDefaults.UnselectedBorderWidth
                },
                color = if (isCurrentSlot) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(TmdbPosterAspectRatio)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                NetworkImage(
                    url = mediaItem.posterImageUrl,
                    contentDescription = mediaItem.title,
                    contentScale = ContentScale.Crop,
                    targetSize = FourFavoritesPickerDefaults.ThumbnailTargetSize,
                    modifier = Modifier.fillMaxSize()
                )

                if (pinnedSlotNumber != null) {
                    Surface(
                        shape = RoundedCornerShape(FourFavoritesPickerDefaults.BadgeCornerRadius),
                        color = if (isCurrentSlot) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(FourFavoritesPickerDefaults.BadgeInnerPadding)
                    ) {
                        Text(
                            text = stringResource(
                                id = R.string.four_favorites_pinned_badge,
                                pinnedSlotNumber
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrentSlot) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(
                                horizontal = FourFavoritesPickerDefaults.BadgeInnerPadding,
                                vertical = 2.dp
                            )
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
        Text(
            text = mediaItem.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
