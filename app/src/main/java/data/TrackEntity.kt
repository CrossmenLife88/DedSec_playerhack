package com.example.dedsec_playerhack.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val dataPath: String,
    val durationMs: Long,
    val coverUriString: String? // Сохраняем Uri как String, так как Room не умеет сохранять Uri напрямую
)