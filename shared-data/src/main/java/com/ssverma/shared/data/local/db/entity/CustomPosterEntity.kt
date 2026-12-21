package com.ssverma.shared.data.local.db.entity

import androidx.room.Entity

@Entity(
    tableName = "custom_posters",
    primaryKeys = ["mediaId", "mediaType"]
)
data class CustomPosterEntity(
    val mediaId: Int,
    val mediaType: String,
    val posterImageUrl: String,
    val updatedAt: Long = System.currentTimeMillis()
)
