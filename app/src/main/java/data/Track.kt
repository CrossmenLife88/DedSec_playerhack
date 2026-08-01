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
    val dateAdded: Long = System.currentTimeMillis(),
    // In-app display name override. The actual file and its tags are never
    // touched — this only changes what the player shows.
    val customTitle: String? = null
)

// What the UI should actually show: the custom name if one was set, else the
// title read from the file's tags.
val Track.displayTitle: String
    get() = customTitle?.takeIf { it.isNotBlank() } ?: title