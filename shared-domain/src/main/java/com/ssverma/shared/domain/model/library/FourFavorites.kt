package com.ssverma.shared.domain.model.library

import com.ssverma.shared.domain.model.MediaType

data class PinnedFavoriteRef(
    val mediaId: Int,
    val mediaType: MediaType,
    val slotIndex: Int
)

data class FourFavoritesSlotItem(
    val slotIndex: Int,
    val media: SavedMediaItem? = null
)

object FourFavoritesDefaults {
    const val MaxSlots = 4

    fun emptySlots(): List<FourFavoritesSlotItem> {
        return List(size = MaxSlots) { slotIndex ->
            FourFavoritesSlotItem(slotIndex = slotIndex, media = null)
        }
    }

    fun resolveSlots(
        pinnedRefs: List<PinnedFavoriteRef>,
        allFavorites: List<SavedMediaItem>
    ): List<FourFavoritesSlotItem> {
        val favoritesByKey = allFavorites.associateBy { item ->
            CustomPosterKey(mediaId = item.mediaId, mediaType = item.mediaType)
        }
        val refsBySlot = pinnedRefs
            .filter { ref -> ref.slotIndex in 0 until MaxSlots }
            .associateBy { ref -> ref.slotIndex }

        return List(size = MaxSlots) { slotIndex ->
            val ref = refsBySlot[slotIndex]
            val resolvedMedia = ref?.let { pinned ->
                favoritesByKey[
                    CustomPosterKey(
                        mediaId = pinned.mediaId,
                        mediaType = pinned.mediaType
                    )
                ]
            }
            FourFavoritesSlotItem(
                slotIndex = slotIndex,
                media = resolvedMedia
            )
        }
    }
}
