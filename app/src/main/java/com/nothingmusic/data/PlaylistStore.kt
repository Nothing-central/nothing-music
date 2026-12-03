package com.nothingmusic.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object PlaylistStore {
    private const val PREFS = "nothing_playlists"
    private const val KEY = "playlists"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): MutableList<Playlist> {
        val json = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(json)
        val list = mutableListOf<Playlist>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val ids = o.getJSONArray("ids")
            val idList = mutableListOf<Long>()
            for (j in 0 until ids.length()) idList.add(ids.getLong(j))
            list.add(Playlist(o.getLong("id"), o.getString("name"), idList))
        }
        return list
    }

    fun save(ctx: Context, playlists: List<Playlist>) {
        val arr = JSONArray()
        for (p in playlists) {
            val o = JSONObject()
            o.put("id", p.id)
            o.put("name", p.name)
            val ids = JSONArray()
            p.songIds.forEach { ids.put(it) }
            o.put("ids", ids)
            arr.put(o)
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun create(ctx: Context, name: String): Playlist {
        val list = load(ctx)
        val id = System.currentTimeMillis()
        val p = Playlist(id, name)
        list.add(p)
        save(ctx, list)
        return p
    }

    fun addSong(ctx: Context, playlistId: Long, songId: Long) {
        val list = load(ctx)
        val idx = list.indexOfFirst { it.id == playlistId }
        if (idx >= 0) {
            val p = list[idx]
            if (songId !in p.songIds) {
                list[idx] = p.copy(songIds = p.songIds + songId)
                save(ctx, list)
            }
        }
    }
}