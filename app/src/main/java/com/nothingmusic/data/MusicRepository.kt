package com.nothingmusic.data

import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

object MusicRepository {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    suspend fun scan(context: Context) {
        _scanning.value = true
        val result = withContext(Dispatchers.IO) {
            val list = mutableListOf<Song>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.ARTIST_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.GENRE
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown"
                    val artist = cursor.getString(artistCol) ?: "Unknown Artist"
                    val album = cursor.getString(albumCol) ?: "Unknown Album"
                    val albumId = cursor.getLong(albumIdCol)
                    val artistId = cursor.getLong(artistIdCol)
                    val dur = cursor.getLong(durCol)
                    val data = cursor.getString(dataCol) ?: ""
                    val genre = if (genreCol >= 0) cursor.getString(genreCol) ?: "Unknown" else "Unknown"
                    val contentUri = "${MediaStore.Audio.Media.EXTERNAL_CONTENT_URI}/$id"
                    val artUri = "content://media/external/audio/albumart/$albumId"
                    val path = if (data.isNotBlank()) data else contentUri
                    list.add(Song(id, title, artist, album, albumId, artistId, genre, dur, path, contentUri, artUri))
                }
            }
            list
        }
        _songs.value = result
        _scanning.value = false
        _ready.value = true
    }

    fun artists(): List<String> = _songs.value.map { it.artist }.distinct().sorted()
    fun albums(): List<Pair<String, String>> = _songs.value.map { it.album to it.artist }.distinct().sortedBy { it.first }
    fun genres(): List<String> = _songs.value.map { it.genre }.distinct().sorted()

    fun songsByArtist(artist: String): List<Song> = _songs.value.filter { it.artist == artist }
    fun songsByAlbum(album: String): List<Song> = _songs.value.filter { it.album == album }
    fun songsByGenre(genre: String): List<Song> = _songs.value.filter { it.genre == genre }
}