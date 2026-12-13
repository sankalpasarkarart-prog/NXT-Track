package com.purpleglass.music.model

enum class DownloadQuality(val label: String, val targetKbps: Int, val description: String) {
    LOW("Data Saver", 64, "~64 kbps • Smallest size"),
    MEDIUM("Balanced", 128, "~128 kbps • Crisp & light"),
    HIGH("Studio", 320, "Highest available bitrate")
}

enum class ChartRegion(val label: String) {
    GLOBAL("Global"),
    INDIA("India")
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class SleepTimerOption(val label: String, val durationMs: Long?) {
    MIN_5("5 minutes", 5 * 60_000L),
    MIN_10("10 minutes", 10 * 60_000L),
    MIN_15("15 minutes", 15 * 60_000L),
    MIN_30("30 minutes", 30 * 60_000L),
    HOUR_1("1 hour", 60 * 60_000L),
    HOUR_1_30("1 hr 30 min", 90 * 60_000L),
    HOUR_2("2 hours", 120 * 60_000L),
    HOUR_2_30("2 hr 30 min", 150 * 60_000L),
    END_OF_TRACK("End of current track", null),
    END_OF_PLAYLIST("End of playlist", null)
}

data class Song(
    val id: String,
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
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val chartRank: Int? = null,
    val chartMovement: String? = null,
    val youtubeVideoId: String? = null
) {
    val isDownloaded: Boolean get() = !localPath.isNullOrBlank()
    val effectiveVideoId: String?
        get() = youtubeVideoId ?: id.takeIf { !it.startsWith("sp:") }
}

data class Playlist(
    val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val songs: List<Song> = emptyList()
) {
    val coverUrl: String? get() = songs.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
}

data class ArtistProfile(
    val browseId: String,
    val name: String,
    val subscribers: String = "",
    val thumbnailUrl: String = "",
    val topSongs: List<Song> = emptyList(),
    val playlists: List<RemotePlaylist> = emptyList()
)

data class RemotePlaylist(
    val browseId: String,
    val playlistId: String,
    val title: String,
    val author: String = "",
    val trackCountText: String = "",
    val thumbnailUrl: String = "",
    val songs: List<Song> = emptyList()
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val songId: String,
    val plainLyrics: String = "",
    val syncedLines: List<LyricLine> = emptyList(),
    val source: String = ""
) {
    val isAvailable: Boolean get() = syncedLines.isNotEmpty() || plainLyrics.isNotBlank()
}

data class DownloadProgress(
    val songId: String,
    val progress: Float,
    val status: String
)

data class MonthlyPlaybackStat(
    val monthKey: String,
    val label: String,
    val durationMs: Long,
    val isCurrentMonth: Boolean,
    val isPreviousMonth: Boolean
)

data class FavoriteArtistStat(
    val artistName: String,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val artworkUrl: String
)

data class ProfileStatsSnapshot(
    val todayMs: Long = 0L,
    val thisMonthMs: Long = 0L,
    val previousMonthMs: Long = 0L,
    val allTimeMs: Long = 0L,
    val todayLabel: String = "Today",
    val thisMonthLabel: String = "This Month",
    val previousMonthLabel: String = "Previous Month",
    val monthlyBreakdown: List<MonthlyPlaybackStat> = emptyList(),
    val favoriteArtists: List<FavoriteArtistStat> = emptyList(),
    val mostReplayedSongs: List<Song> = emptyList()
)
