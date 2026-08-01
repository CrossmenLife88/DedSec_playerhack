package com.example.dedsec_playerhack.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "music_folders")
data class MusicFolder(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uri: String,
    val displayName: String,
    val isPinned: Boolean = false,
    val dateAdded: Long,
    // Absolute path to a locally-copied cover image file, null if none set.
    val coverImagePath: String? = null
)