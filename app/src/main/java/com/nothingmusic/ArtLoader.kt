package com.nothingmusic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache

/** Picture stored inside the song file first, album art second. */
object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private val missing = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    fun load(context: Context, key: String, targetPx: Int): Bitmap? {
        val id = "$key|$targetPx"
        cache.get(id)?.let { return it }
        if (id in missing) return null
        val thumb = if (targetPx <= 200) {
            java.io.File(context.cacheDir, "art_" + java.util.UUID.nameUUIDFromBytes(id.toByteArray()) + ".jpg")
        } else null
        if (thumb != null && thumb.exists()) {
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            BitmapFactory.decodeFile(thumb.path, options)?.let { cache.put(id, it); return it }
        }
        val song = key.substringBefore("\n")
        val album = key.substringAfter("\n", "")
        val bitmap = embedded(context, song, targetPx) ?: fromUri(context, album, targetPx)
        if (bitmap == null) {
            missing.add(id)
            return null
        }
        cache.put(id, bitmap)
        if (thumb != null) {
            try {
                val temp = java.io.File.createTempFile("art", ".tmp", context.cacheDir)
                temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                temp.renameTo(thumb)
            } catch (_: Throwable) {}
        }
        return bitmap
    }

    private fun embedded(context: Context, song: String, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (song.startsWith("content://")) retriever.setDataSource(context, Uri.parse(song))
            else retriever.setDataSource(song)
            retriever.embeddedPicture?.let { bytes ->
                decode(targetPx) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
            }
        } catch (_: Throwable) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun fromUri(context: Context, uri: String, targetPx: Int): Bitmap? {
        if (uri.isBlank()) return null
        return try {
            decode(targetPx) { options ->
                if (uri.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                        BitmapFactory.decodeStream(it, null, options)
                    }
                } else {
                    BitmapFactory.decodeFile(uri, options)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decode(targetPx: Int, read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= targetPx) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        if (targetPx <= 200) options.inPreferredConfig = Bitmap.Config.RGB_565
        return read(options)
    }
}
