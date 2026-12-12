package com.nothingmusic.ui

import android.content.Context
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.nothingmusic.BuildConfig

private const val UPDATE_URL = "https://updatersystem.onrender.com/music/checkupdates"

data class UpdateInfo(val title: String, val notes: String, val url: String)
data class UpdateResult(val status: String, val info: UpdateInfo? = null)

fun checkForUpdate(context: Context): UpdateResult {
    if (BuildConfig.HUAWEI) {
        return UpdateResult(
            "Updates come from AppGallery",
            UpdateInfo(
                "Updates on AppGallery",
                "Please wait for the next version to be approved on AppGallery, then update there.",
                "market://details?id=${context.packageName}"
            )
        )
    }
    return try {
        val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        val url = java.net.URL("$UPDATE_URL?version=${android.net.Uri.encode(current)}")
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 90000
        connection.readTimeout = 90000
        try {
            if (connection.responseCode != 200) return UpdateResult("Update check failed. Try again.")
            val json = org.json.JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (!json.getBoolean("update")) return UpdateResult("Up to date ($current)")
            val version = json.getString("versionName")
            val size = json.optLong("size") / (1024 * 1024)
            UpdateResult(
                "Version $version available",
                UpdateInfo("Version $version ($size MB)", json.optString("notes"), json.getString("url"))
            )
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        UpdateResult("Update check failed. Check your connection.")
    }
}

@Composable
fun UpdateDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val links = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(info.title) },
        text = { Text(info.notes, Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = {
                runCatching { links.openUri(info.url) }
                onDismiss()
            }) { Text(if (BuildConfig.HUAWEI) "Open AppGallery" else "Download now") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Later") } }
    )
}
