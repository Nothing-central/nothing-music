package com.nothingmusic.data

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val artistId: Long,
    val genre: String,
    val duration: Long, // ms
    val uri: String, // file path for playback
    val contentUri: String? = null, // content:// uri for metadata/thumbnails
    val albumArtUri: String? = null
) {
    val artKey: String get() = (contentUri ?: uri) + "\n" + (albumArtUri ?: "")
}