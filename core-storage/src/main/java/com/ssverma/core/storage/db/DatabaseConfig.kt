package com.ssverma.core.storage.db

import androidx.room.RoomDatabase
import androidx.room.migration.Migration

data class DatabaseConfig<T : RoomDatabase>(
    val databaseName: String,
    val databaseClass: Class<T>,
    val migrations: List<Migration> = emptyList()
)
