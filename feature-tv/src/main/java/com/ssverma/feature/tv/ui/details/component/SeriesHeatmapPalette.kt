package com.ssverma.feature.tv.ui.details.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.ssverma.feature.tv.domain.model.EpisodeRatingTier

@Immutable
internal data class HeatmapCellColors(
    val containerColor: Color,
    val contentColor: Color
)

internal object SeriesHeatmapPalette {
    val Masterpiece = HeatmapCellColors(
        containerColor = Color(0xFF0D9488),
        contentColor = Color(0xFFFFFFFF)
    )
    val Great = HeatmapCellColors(
        containerColor = Color(0xFF16A34A),
        contentColor = Color(0xFFFFFFFF)
    )
    val Good = HeatmapCellColors(
        containerColor = Color(0xFFEAB308),
        contentColor = Color(0xFF111827)
    )
    val Mixed = HeatmapCellColors(
        containerColor = Color(0xFFF97316),
        contentColor = Color(0xFF111827)
    )
    val Low = HeatmapCellColors(
        containerColor = Color(0xFFDC2626),
        contentColor = Color(0xFFFFFFFF)
    )

    @Composable
    fun colorsForTier(tier: EpisodeRatingTier): HeatmapCellColors {
        return when (tier) {
            EpisodeRatingTier.Masterpiece -> Masterpiece
            EpisodeRatingTier.Great -> Great
            EpisodeRatingTier.Good -> Good
            EpisodeRatingTier.Mixed -> Mixed
            EpisodeRatingTier.Low -> Low
            EpisodeRatingTier.Unrated -> HeatmapCellColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
    }
}
