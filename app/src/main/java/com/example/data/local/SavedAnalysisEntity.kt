package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_analyses")
data class SavedAnalysisEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelTitle: String,
    val nicheLabel: String,
    val thumbnailUrl: String,
    val overallViralScore: Int,
    val classification: String,
    val videoJson: String,
    val analysisJson: String,
    val analyzedAtMillis: Long,
)
