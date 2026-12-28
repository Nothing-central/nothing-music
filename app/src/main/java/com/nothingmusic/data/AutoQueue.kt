package com.nothingmusic.data

import android.content.Context

data class AutoQueueResult(
    val queue: List<Song>,
    val label: String,
    /** IDs of the songs added after the selection (the shuffled rest). */
    val autoIds: Set<Long>
)

object AutoQueue {
    private val separators = Regex("""\s*(?:,|;|&|/|\(|\)|\[|\]|\bfeat\b\.?|\bft\b\.?|\bfeaturing\b|\sx\s)\s*""", RegexOption.IGNORE_CASE)

    private fun names(artist: String): Set<String> =
        artist.split(separators)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "<unknown>" }
            .toSet()

    fun buildForSong(context: Context, song: Song): AutoQueueResult {
        val wanted = names(song.artist)
        val others = MusicRepository.songs.value.filter { it.id != song.id }
        val (same, rest) = others.partition { s -> names(s.artist).any { it in wanted } }
        val ordered = listOf(song) + same.sortedBy { it.title.lowercase() } + rest.shuffled()
        return AutoQueueResult(ordered, "Playing: ${song.artist}", rest.map { it.id }.toSet())
    }
}
