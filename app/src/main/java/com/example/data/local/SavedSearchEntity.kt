package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_searches")
data class SavedSearchEntity(
    @PrimaryKey val id: String,
    val label: String,
    val regionCode: String,
    val categoryId: String,
    val channelFilterName: String,
    val durationFilterName: String,
    val minViewsFilterName: String,
    val sortModeName: String,
    val videoCount: Int,
    val videosJson: String,
    val savedAtMillis: Long,
    val note: String = "",
)
