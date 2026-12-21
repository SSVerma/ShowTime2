package com.ssverma.shared.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.FourFavoritesDefaults
import com.ssverma.shared.domain.model.library.PinnedFavoriteRef

/**
 * Serializes [PinnedFavoriteRef] entries using primitive fields so sealed [MediaType] values
 * round-trip reliably through Gson across DataStore and Cloud Backup snapshots.
 */
object FourFavoritesJsonCodec {
    private val gson = Gson()
    private val storageListType = object : TypeToken<List<StoredPinnedFavoriteRef>>() {}.type

    fun encode(refs: List<PinnedFavoriteRef>): String {
        val normalized = refs
            .filter { ref -> ref.slotIndex in 0 until FourFavoritesDefaults.MaxSlots }
            .distinctBy { ref -> ref.slotIndex }
            .sortedBy { ref -> ref.slotIndex }
        if (normalized.isEmpty()) return ""
        val storageItems = normalized.map { ref ->
            StoredPinnedFavoriteRef(
                mediaId = ref.mediaId,
                mediaType = ref.mediaType.toStorageKey(),
                slotIndex = ref.slotIndex
            )
        }
        return gson.toJson(storageItems)
    }

    fun decode(rawJson: String): List<PinnedFavoriteRef> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val storageItems =
                gson.fromJson<List<StoredPinnedFavoriteRef>>(rawJson, storageListType).orEmpty()
            storageItems
                .filter { item ->
                    item.slotIndex in 0 until FourFavoritesDefaults.MaxSlots &&
                            item.mediaType.isNotBlank()
                }
                .map { item ->
                    PinnedFavoriteRef(
                        mediaId = item.mediaId,
                        mediaType = item.mediaType.toMediaType(),
                        slotIndex = item.slotIndex
                    )
                }
                .distinctBy { ref -> ref.slotIndex }
                .sortedBy { ref -> ref.slotIndex }
        }.getOrDefault(emptyList())
    }

    private fun MediaType.toStorageKey(): String = when (this) {
        MediaType.Movie -> "movie"
        MediaType.Tv -> "tv"
        MediaType.Person -> "person"
        MediaType.Unknown -> "unknown"
    }

    private fun String.toMediaType(): MediaType = when (lowercase()) {
        "movie" -> MediaType.Movie
        "tv" -> MediaType.Tv
        "person" -> MediaType.Person
        else -> MediaType.Unknown
    }

    private data class StoredPinnedFavoriteRef(
        val mediaId: Int = 0,
        val mediaType: String = "",
        val slotIndex: Int = -1
    )
}
