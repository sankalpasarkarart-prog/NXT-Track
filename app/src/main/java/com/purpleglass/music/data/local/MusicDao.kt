package com.purpleglass.music.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 AND isBlacklisted = 0 AND isHidden = 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentSongs(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 AND isBlacklisted = 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeHistorySongs(limit: Int = 150): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isLiked = 1 AND isBlacklisted = 0 ORDER BY lastPlayedAt DESC")
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE localPath IS NOT NULL AND localPath != '' AND isBlacklisted = 0")
    fun observeDownloadedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isBlacklisted = 1 ORDER BY title ASC")
    fun observeBlacklistedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getSongById(id: String): SongEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(song: SongEntity): Long

    @Query(
        """
        UPDATE songs SET 
            title = :title,
            artist = :artist,
            album = CASE WHEN :album != '' THEN :album ELSE album END,
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
            thumbnailUrl = CASE WHEN :thumbnailUrl != '' THEN :thumbnailUrl ELSE thumbnailUrl END,
            youtubeVideoId = COALESCE(:youtubeVideoId, youtubeVideoId)
        WHERE id = :id
        """
    )
    suspend fun updateMetadata(
        id: String,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        thumbnailUrl: String,
        youtubeVideoId: String?
    )

    @Transaction
    suspend fun upsertPreservingState(song: SongEntity) {
        val inserted = insertIgnore(song)
        if (inserted == -1L) {
            updateMetadata(
                id = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationMs = song.durationMs,
                thumbnailUrl = song.thumbnailUrl,
                youtubeVideoId = song.youtubeVideoId
            )
        }
    }

    @Query("UPDATE songs SET lastPlayedAt = :timestamp, playCount = playCount + 1 WHERE id = :id")
    suspend fun markPlayed(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE songs SET lastPlayedAt = 0, playCount = 0")
    suspend fun clearHistory()

    @Query("UPDATE songs SET isLiked = :liked WHERE id = :id")
    suspend fun setLiked(id: String, liked: Boolean)

    @Query("UPDATE songs SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE songs SET isHidden = 0")
    suspend fun unhideAll()

    @Query("UPDATE songs SET isBlacklisted = :blacklisted WHERE id = :id")
    suspend fun setBlacklisted(id: String, blacklisted: Boolean)

    @Query("UPDATE songs SET localPath = :localPath, downloadQuality = :quality, downloadSizeBytes = :sizeBytes WHERE id = :id")
    suspend fun setDownloaded(id: String, localPath: String?, quality: String?, sizeBytes: Long)

    @Query("UPDATE songs SET localPath = NULL, downloadQuality = NULL, downloadSizeBytes = 0")
    suspend fun clearAllDownloads()

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongs>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertListeningDayIgnore(entity: ListeningDayEntity)

    @Query("UPDATE listening_daily SET durationMs = durationMs + :deltaMs WHERE dayKey = :dayKey")
    suspend fun incrementListeningDay(dayKey: String, deltaMs: Long)

    @Transaction
    suspend fun addListeningMs(dayKey: String, monthKey: String, deltaMs: Long) {
        insertListeningDayIgnore(ListeningDayEntity(dayKey = dayKey, monthKey = monthKey, durationMs = 0L))
        incrementListeningDay(dayKey = dayKey, deltaMs = deltaMs)
    }

    @Query("SELECT * FROM listening_daily ORDER BY dayKey DESC")
    fun observeDailyListening(): Flow<List<ListeningDayEntity>>
}
