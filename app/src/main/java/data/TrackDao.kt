package com.example.dedsec_playerhack.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE folderId = :folderId")
    fun getByFolder(folderId: Long): Flow<List<Track>>

    @Insert
    suspend fun insertAll(tracks: List<Track>)

    @Query("DELETE FROM tracks WHERE folderId = :folderId")
    suspend fun deleteByFolder(folderId: Long)

    @Query("UPDATE tracks SET customTitle = :customTitle WHERE id = :trackId")
    suspend fun setCustomTitle(trackId: Long, customTitle: String?)
}