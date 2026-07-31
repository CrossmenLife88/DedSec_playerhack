package com.example.dedsec_playerhack.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class Track(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val folderId: Long,
    val uri: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val hasCoverArt: Boolean,
    val dateAdded: Long = System.currentTimeMillis()
)