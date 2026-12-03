package com.nothingmusic.data

import android.content.Context

object AutoQueue {
    fun buildForSong(context: Context, song: Song): Pair<List<Song>, String> {
        val playlists = PlaylistStore.load(context)
        val containing = playlists.firstOrNull { song.id in it.songIds }
        return if (containing != null) {
            val songs = containing.songIds.mapNotNull { id -> MusicRepository.songs.value.firstOrNull { it.id == id } }
            val idx = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            Pair(songs, containing.name)
        } else {
            val artistSongs = MusicRepository.songs.value.filter { it.artist == song.artist }
            val idx = artistSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            // start from song, then rest sorted by title
            val rest = artistSongs.filter { it.id != song.id }.sortedBy { it.title }
            val ordered = listOf(song) + rest
            Pair(ordered, "Playing: ${song.artist}")
        }
    }
}