package com.nothingmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothingmusic.VlcMusicPlayer
import com.nothingmusic.data.EqSettings
import com.nothingmusic.data.SettingsStore
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingDivider
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary
import kotlin.math.roundToInt

@Composable
fun eqSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = NothingBlack,
    checkedTrackColor = NothingGold,
    uncheckedThumbColor = NothingTextSecondary,
    uncheckedTrackColor = NothingSurface2,
    uncheckedBorderColor = NothingDivider
)

@Composable
fun EqualizerScreen() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SettingsStore.eqEnabled(context)) }

    Column(Modifier.fillMaxSize().background(NothingBlack)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Equalizer", color = NothingTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(
                if (enabled) "On" else "Off",
                color = if (enabled) NothingGold else NothingTextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { value ->
                    enabled = value
                    SettingsStore.setEqEnabled(context, value)
                    VlcMusicPlayer.refreshEq(context)
                },
                colors = eqSwitchColors()
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
        EqualizerContent()
    }
}

/** Presets, preamp and one vertical slider per band, laid out like VLC's equalizer. */
@Composable
fun EqualizerContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val presets = remember { VlcMusicPlayer.eqPresets() }
    val bandCount = remember { VlcMusicPlayer.eqBandCount() }
    val frequencies = remember { List(bandCount) { VlcMusicPlayer.eqBandFrequency(it) } }
    var selectedPreset by remember { mutableStateOf(EqSettings.loadPreset(context)) }
    var preamp by remember { mutableStateOf(VlcMusicPlayer.getPreAmp()) }
    var bands by remember { mutableStateOf(FloatArray(bandCount) { VlcMusicPlayer.getBandAmp(it) }) }

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(
            "Presets",
            color = NothingTextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEachIndexed { index, name ->
                VlcChip(name, selected = selectedPreset == index) {
                    selectedPreset = index
                    VlcMusicPlayer.applyPreset(index)
                    preamp = VlcMusicPlayer.getPreAmp()
                    bands = FloatArray(bandCount) { VlcMusicPlayer.getBandAmp(it) }
                    saveEqState(context, index)
                }
            }
        }

        Text(
            "Preamp",
            color = NothingTextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                formatGain(preamp),
                color = NothingTextPrimary,
                fontSize = 11.sp,
                modifier = Modifier.width(56.dp)
            )
            VlcSeekBar(
                progress = (preamp + 20f) / 40f,
                onSeek = { fraction ->
                    preamp = -20f + fraction * 40f
                    VlcMusicPlayer.setPreAmp(preamp)
                },
                modifier = Modifier.weight(1f),
                onFinished = { saveEqState(context, selectedPreset) }
            )
        }

        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
        Spacer(Modifier.height(20.dp))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            for (band in 0 until bandCount) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatGain(bands[band]),
                        color = if (bands[band] == 0f) NothingTextSecondary else NothingGold,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(6.dp))
                    VlcBandSlider(
                        value = bands[band],
                        min = -20f,
                        max = 20f,
                        onValueChange = { value ->
                            bands = bands.copyOf().also { it[band] = value }
                            VlcMusicPlayer.setBandAmp(band, value)
                        },
                        onFinished = { saveEqState(context, selectedPreset) }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        formatFrequency(frequencies[band]),
                        color = NothingTextSecondary,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun formatGain(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    val sign = if (rounded > 0f) "+" else ""
    return "$sign${rounded}dB"
}

private fun formatFrequency(hz: Float): String {
    if (hz >= 1000f) {
        val khz = hz / 1000f
        val text = if (khz == khz.toInt().toFloat()) khz.toInt().toString() else "%.1f".format(khz)
        return "${text}kHz"
    }
    return "${hz.toInt()}Hz"
}

fun saveEqState(context: android.content.Context, preset: Int) {
    val count = VlcMusicPlayer.eqBandCount()
    val bands = FloatArray(count) { VlcMusicPlayer.getBandAmp(it) }
    EqSettings.save(context, VlcMusicPlayer.getPreAmp(), bands, preset)
}
