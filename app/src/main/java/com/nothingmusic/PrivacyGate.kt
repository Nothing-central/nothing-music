package com.nothingmusic

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler

private const val POLICY_URL = "https://nothing-movies-website.pages.dev/privacy.html"

@Composable
fun PrivacyGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val prefs = remember { context.getSharedPreferences("privacy", Context.MODE_PRIVATE) }
    var agreed by remember { mutableStateOf(prefs.getBoolean("agreed", false)) }

    if (agreed) {
        content()
        return
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Privacy Policy / 隐私政策") },
        text = {
            Column {
                Text("Please read our Privacy Policy before using the app.\n使用本应用前，请阅读隐私政策。")
                TextButton(onClick = { links.openUri(POLICY_URL) }) {
                    Text("Read policy / 查看政策")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit().putBoolean("agreed", true).apply()
                agreed = true
            }) { Text("Agree / 同意") }
        },
        dismissButton = {
            TextButton(onClick = { (context as? Activity)?.finish() }) {
                Text("Disagree / 不同意")
            }
        }
    )
}
