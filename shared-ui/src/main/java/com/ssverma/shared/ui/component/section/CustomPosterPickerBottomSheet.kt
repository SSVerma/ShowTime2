package com.ssverma.shared.ui.component.section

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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.layout.ShowTimeBottomSheet
import com.ssverma.core.ui.theme.spacing
import com.ssverma.shared.domain.model.ImageShot
import com.ssverma.shared.ui.R
import com.ssverma.shared.ui.TmdbPosterAspectRatio

private object CustomPosterPickerDefaults {
    const val GridColumns = 3
    val MaxGridHeight = 420.dp
    val CardCornerRadius = 12.dp
    val BadgeCornerRadius = 6.dp
    val ProBadgeCornerRadius = 8.dp
    val SelectedBorderWidth = 2.5.dp
    val UnselectedBorderWidth = 1.dp
    val SelectionBadgeSize = 22.dp
    val SelectionIconSize = 14.dp
    val ProIconSize = 14.dp
    val ResetIconSize = 18.dp
    val BadgeInnerPadding = 6.dp
    val ThumbnailTargetSize = Size(width = 360, height = 540)
}

private fun normalizePosterAssetKey(url: String): String {
    val cleanUrl = url.substringBefore('?').substringBefore('#')
    return cleanUrl.substringAfterLast('/')
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPosterPickerBottomSheet(
    mediaTitle: String,
    defaultPosterUrl: String,
    activeCustomPosterUrl: String?,
    availablePosters: List<ImageShot>,
    isUnlocked: Boolean,
    onSelectPoster: (String) -> Unit,
    onResetDefault: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultAssetKey = remember(defaultPosterUrl) {
        normalizePosterAssetKey(defaultPosterUrl)
    }
    val posterOptions = remember(defaultPosterUrl, defaultAssetKey, availablePosters) {
        val seenKeys = HashSet<String>()
        buildList {
            if (defaultPosterUrl.isNotBlank()) {
                seenKeys.add(defaultAssetKey)
                add(defaultPosterUrl)
            }
            availablePosters.forEach { imageShot ->
                val url = imageShot.imageUrl
                if (url.isNotBlank()) {
                    val assetKey = normalizePosterAssetKey(url)
                    if (seenKeys.add(assetKey)) {
                        add(url)
                    }
                }
            }
        }
    }
    val effectiveSelectedKey = remember(activeCustomPosterUrl, defaultPosterUrl) {
        val effectiveUrl = activeCustomPosterUrl?.takeIf { url -> url.isNotBlank() }
            ?: defaultPosterUrl
        normalizePosterAssetKey(effectiveUrl)
    }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.custom_poster_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                if (!isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(CustomPosterPickerDefaults.ProBadgeCornerRadius),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                            modifier = Modifier.padding(
                                horizontal = MaterialTheme.spacing.small,
                                vertical = MaterialTheme.spacing.extraSmall
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(CustomPosterPickerDefaults.ProIconSize)
                            )
                            Text(
                                text = stringResource(id = R.string.custom_poster_badge_pro),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

            Text(
                text = stringResource(id = R.string.custom_poster_picker_subtitle, mediaTitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

            if (posterOptions.isEmpty()) {
                Text(
                    text = stringResource(id = R.string.custom_poster_empty_msg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = MaterialTheme.spacing.large)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(CustomPosterPickerDefaults.GridColumns),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    contentPadding = PaddingValues(vertical = MaterialTheme.spacing.extraSmall),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = CustomPosterPickerDefaults.MaxGridHeight)
                ) {
                    itemsIndexed(
                        items = posterOptions,
                        key = { _, url -> url },
                        contentType = { _, _ -> "custom_poster_option" }
                    ) { optionIndex, posterUrl ->
                        val assetKey = normalizePosterAssetKey(posterUrl)
                        val isDefault = assetKey == defaultAssetKey && defaultPosterUrl.isNotBlank()
                        val isSelected = assetKey == effectiveSelectedKey
                        CustomPosterOptionCard(
                            posterUrl = posterUrl,
                            optionNumber = optionIndex + 1,
                            isDefault = isDefault,
                            isSelected = isSelected,
                            onClick = {
                                when {
                                    isDefault && activeCustomPosterUrl.isNullOrBlank() -> {
                                        onDismissRequest()
                                    }

                                    isDefault -> {
                                        onResetDefault()
                                    }

                                    isSelected -> {
                                        onDismissRequest()
                                    }

                                    else -> {
                                        onSelectPoster(posterUrl)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            if (!activeCustomPosterUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                OutlinedButton(
                    onClick = onResetDefault,
                    shape = RoundedCornerShape(CustomPosterPickerDefaults.CardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(CustomPosterPickerDefaults.ResetIconSize)
                    )
                    Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                    Text(
                        text = stringResource(id = R.string.custom_poster_reset_default),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomPosterOptionCard(
    posterUrl: String,
    optionNumber: Int,
    isDefault: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val optionDescription = stringResource(id = R.string.custom_poster_option_cd, optionNumber)
    val activeStateDescription = if (isSelected) {
        stringResource(id = R.string.custom_poster_badge_active)
    } else {
        null
    }
    val borderStroke = if (isSelected) {
        BorderStroke(
            width = CustomPosterPickerDefaults.SelectedBorderWidth,
            color = MaterialTheme.colorScheme.primary
        )
    } else {
        BorderStroke(
            width = CustomPosterPickerDefaults.UnselectedBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(CustomPosterPickerDefaults.CardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(TmdbPosterAspectRatio)
            .semantics(mergeDescendants = true) {
                contentDescription = optionDescription
                selected = isSelected
                if (activeStateDescription != null) {
                    stateDescription = activeStateDescription
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NetworkImage(
                url = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                targetSize = CustomPosterPickerDefaults.ThumbnailTargetSize,
                modifier = Modifier.fillMaxSize()
            )

            if (isSelected) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(CustomPosterPickerDefaults.BadgeInnerPadding)
                        .size(CustomPosterPickerDefaults.SelectionBadgeSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(CustomPosterPickerDefaults.SelectionIconSize)
                        )
                    }
                }
            }

            if (isDefault) {
                Surface(
                    shape = RoundedCornerShape(CustomPosterPickerDefaults.BadgeCornerRadius),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(CustomPosterPickerDefaults.BadgeInnerPadding)
                ) {
                    Text(
                        text = stringResource(id = R.string.custom_poster_badge_default),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(
                            horizontal = CustomPosterPickerDefaults.BadgeInnerPadding,
                            vertical = 2.dp
                        )
                    )
                }
            }
        }
    }
}
