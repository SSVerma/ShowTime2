package com.ssverma.shared.data.repository

import com.google.common.truth.Truth.assertThat
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.FourFavoritesDefaults
import com.ssverma.shared.domain.model.library.PinnedFavoriteRef
import com.ssverma.shared.domain.model.library.SavedMediaItem
import org.junit.Test

class FourFavoritesTest {

    @Test
    fun `resolveSlots maps valid pinned refs to four ordered slots and ignores out of range`() {
        val movie = SavedMediaItem(
            mediaId = 550,
            mediaType = MediaType.Movie,
            title = "Fight Club",
            posterImageUrl = "https://image.tmdb.org/t/p/w500/fc_custom.jpg",
            backdropImageUrl = "",
            voteAvg = 8.4f,
            releaseDate = "1999-10-15",
            addedAt = 100L
        )
        val tv = SavedMediaItem(
            mediaId = 1396,
            mediaType = MediaType.Tv,
            title = "Breaking Bad",
            posterImageUrl = "https://image.tmdb.org/t/p/w500/bb.jpg",
            backdropImageUrl = "",
            voteAvg = 8.9f,
            releaseDate = "2008-01-20",
            addedAt = 200L
        )

        val slots = FourFavoritesDefaults.resolveSlots(
            pinnedRefs = listOf(
                PinnedFavoriteRef(mediaId = 550, mediaType = MediaType.Movie, slotIndex = 0),
                PinnedFavoriteRef(mediaId = 1396, mediaType = MediaType.Tv, slotIndex = 3),
                PinnedFavoriteRef(mediaId = 999, mediaType = MediaType.Movie, slotIndex = 1),
                PinnedFavoriteRef(mediaId = 550, mediaType = MediaType.Movie, slotIndex = 7)
            ),
            allFavorites = listOf(movie, tv)
        )

        assertThat(slots).hasSize(FourFavoritesDefaults.MaxSlots)
        assertThat(slots[0].media).isEqualTo(movie)
        assertThat(slots[1].media).isNull()
        assertThat(slots[2].media).isNull()
        assertThat(slots[3].media).isEqualTo(tv)
    }

    @Test
    fun `codec round-trips sealed MediaType values cleanly`() {
        val refs = listOf(
            PinnedFavoriteRef(mediaId = 550, mediaType = MediaType.Movie, slotIndex = 0),
            PinnedFavoriteRef(mediaId = 1396, mediaType = MediaType.Tv, slotIndex = 2)
        )

        val encoded = FourFavoritesJsonCodec.encode(refs)
        val decoded = FourFavoritesJsonCodec.decode(encoded)

        assertThat(encoded).contains("\"mediaType\":\"movie\"")
        assertThat(encoded).contains("\"mediaType\":\"tv\"")
        assertThat(decoded).containsExactlyElementsIn(refs).inOrder()
    }

    @Test
    fun `codec returns empty list for legacy malformed sealed object json`() {
        val malformed = """[{"mediaId":333357,"mediaType":{},"slotIndex":3}]"""
        assertThat(FourFavoritesJsonCodec.decode(malformed)).isEmpty()
    }
}
