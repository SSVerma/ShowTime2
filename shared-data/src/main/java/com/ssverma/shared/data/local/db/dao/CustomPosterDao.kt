package com.ssverma.shared.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomPosterDao {
    @Query("SELECT * FROM custom_posters")
    fun getAllCustomPostersFlow(): Flow<List<CustomPosterEntity>>

    @Query("SELECT * FROM custom_posters")
    suspend fun getAllCustomPosters(): List<CustomPosterEntity>

    @Query(
        "SELECT posterImageUrl FROM custom_posters WHERE mediaId = :mediaId AND mediaType = :mediaType LIMIT 1"
    )
    fun observeCustomPosterUrl(mediaId: Int, mediaType: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomPoster(entity: CustomPosterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CustomPosterEntity>)

    @Query("DELETE FROM custom_posters WHERE mediaId = :mediaId AND mediaType = :mediaType")
    suspend fun deleteCustomPoster(mediaId: Int, mediaType: String)
}
