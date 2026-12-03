package com.nothingmusic.data

import android.content.Context
import android.content.SharedPreferences

object SettingsStore {
    private const val PREFS = "nothing_settings"

    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun eqEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean("eq_enabled", true)

    fun setEqEnabled(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean("eq_enabled", v).apply()

    fun crossfadeEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean("crossfade_enabled", true)

    fun setCrossfadeEnabled(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean("crossfade_enabled", v).apply()

    fun sleepDefaultMinutes(ctx: Context): Int =
        prefs(ctx).getInt("sleep_default_min", 30)

    fun setSleepDefaultMinutes(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt("sleep_default_min", v).apply()

    fun onboarded(ctx: Context): Boolean =
        prefs(ctx).getBoolean("onboarded", false)

    fun setOnboarded(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean("onboarded", v).apply()

    fun githubRepo(ctx: Context): String =
        prefs(ctx).getString("github_repo", "ErnestTechHouse/NothingMusic") ?: "ErnestTechHouse/NothingMusic"

    fun setGithubRepo(ctx: Context, v: String) =
        prefs(ctx).edit().putString("github_repo", v).apply()
}