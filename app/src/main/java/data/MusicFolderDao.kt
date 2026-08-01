package com.example.dedsec_playerhack.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicFolderDao {
    @Query("SELECT * FROM music_folders ORDER BY isPinned DESC, displayName ASC")
    fun getAllSortedByName(): Flow<List<MusicFolder>>

    @Query("SELECT * FROM music_folders ORDER BY isPinned DESC, dateAdded DESC")
    fun getAllSortedByDate(): Flow<List<MusicFolder>>

    @Insert
    suspend fun insert(folder: MusicFolder): Long

    @Delete
    suspend fun delete(folder: MusicFolder)

    @Query("UPDATE music_folders SET isPinned = :pinned WHERE id = :folderId")
    suspend fun setPinned(folderId: Long, pinned: Boolean)

    @Query("UPDATE music_folders SET coverImagePath = :path WHERE id = :folderId")
    suspend fun setCoverImagePath(folderId: Long, path: String?)
}