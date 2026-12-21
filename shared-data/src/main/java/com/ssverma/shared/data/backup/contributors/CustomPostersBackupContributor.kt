package com.ssverma.shared.data.backup.contributors

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.ssverma.core.backup.contributor.BackupContributor
import com.ssverma.core.backup.model.BackupMetadata
import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomPostersBackupContributor @Inject constructor(
    private val customPosterDao: CustomPosterDao
) : BackupContributor {

    private val gson = Gson()

    override val featureKey: String = BackupMetadata.KEY_CUSTOM_POSTERS

    override suspend fun exportData(): JsonElement {
        val posters = customPosterDao.getAllCustomPosters()
        return gson.toJsonTree(posters)
    }

    override suspend fun importData(featurePayload: JsonElement?, fullSnapshot: JsonObject) {
        val array = (featurePayload as? JsonArray)
            ?: fullSnapshot.getAsJsonArray(BackupMetadata.KEY_CUSTOM_POSTERS)

        if (array != null && !array.isJsonNull && array.size() > 0) {
            val type = object : TypeToken<List<CustomPosterEntity>>() {}.type
            val items: List<CustomPosterEntity> = gson.fromJson(array, type) ?: emptyList()
            if (items.isNotEmpty()) {
                customPosterDao.insertAll(items)
            }
        }
    }

    override suspend fun getEntityCount(): Int {
        return customPosterDao.getAllCustomPosters().size
    }

    override suspend fun getDetailedCounts(): Map<String, Int> {
        return mapOf(BackupMetadata.KEY_CUSTOM_POSTERS to getEntityCount())
    }
}
