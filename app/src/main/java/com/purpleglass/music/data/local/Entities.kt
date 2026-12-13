package com.purpleglass.music.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.Song

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val thumbnailUrl: String = "",
    val isLiked: Boolean = false,
    val isHidden: Boolean = false,
    val isBlacklisted: Boolean = false,
    val localPath: String? = null,
    val downloadQuality: String? = null,
    val downloadSizeBytes: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val youtubeVideoId: String? = null
) {
    fun toModel(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        thumbnailUrl = thumbnailUrl,
        isLiked = isLiked,
        isHidden = isHidden,
        isBlacklisted = isBlacklisted,
        localPath = localPath,
        downloadQuality = downloadQuality,
        lastPlayedAt = lastPlayedAt,
        playCount = playCount,
        youtubeVideoId = youtubeVideoId
    )

    companion object {
        fun fromModel(song: Song): SongEntity = SongEntity(
            id = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            thumbnailUrl = song.thumbnailUrl,
            isLiked = song.isLiked,
            isHidden = song.isHidden,
            isBlacklisted = song.isBlacklisted,
            localPath = song.localPath,
            downloadQuality = song.downloadQuality,
            lastPlayedAt = song.lastPlayedAt,
            youtubeVideoId = song.youtubeVideoId
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithSongs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistSongCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "songId"
        )
    )
    val songs: List<SongEntity>
) {
    fun toModel(): Playlist = Playlist(
        id = playlist.id,
        name = playlist.name,
        createdAt = playlist.createdAt,
        songs = songs.filterNot { it.isBlacklisted }.map { it.toModel() }
    )
}

@Entity(tableName = "listening_daily")
data class ListeningDayEntity(
    @PrimaryKey val dayKey: String,
    val monthKey: String,
    val durationMs: Long = 0L
)
