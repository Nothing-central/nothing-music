package com.nothingmusic.data

import android.content.Context

object EqSettings {
    private const val PREFS = "nothing_eq"
    fun save(ctx: Context, preamp: Float, bands: FloatArray, preset: Int) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        p.putFloat("preamp", preamp)
        bands.forEachIndexed { i, v -> p.putFloat("band_$i", v) }
        p.putInt("count", bands.size)
        p.putInt("preset", preset)
        p.apply()
    }
    fun loadPreset(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("preset", 0)
    fun loadPreamp(ctx: Context): Float =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("preamp", 0f)
    fun loadBand(ctx: Context, i: Int): Float =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("band_$i", 0f)
}