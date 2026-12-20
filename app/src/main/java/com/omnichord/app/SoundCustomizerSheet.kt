package com.omnichord.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val BerryTop = Color(0xFFA02252)
internal val BerryBottom = Color(0xFF631232)
internal val MetalLight = Color(0xFFC2C6CE)
internal val MetalDark = Color(0xFF969BA4)
internal val ModuleDark = Color(0xFF1A1D24)
internal val ModuleBorder = Color(0xFF3E4451)
internal val LedPink = Color(0xFFFF5C93)
internal val LedCyan = Color(0xFF38BDF8)
internal val LedAmber = Color(0xFFFBBF24)
internal val LedGreen = Color(0xFF34D399)

private enum class RackTab(val label: String) {
    TONE("TONE & FILTER"),
    MOD_FX("MOD & SPACE"),
    VOICING("VOICING & GROOVE")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundCustomizerSheet(
    selectedPreset: SynthPreset,
    params: SynthParams,
    transposeSemitones: Int,
    activeChord: OmnichordChord,
    padPlaying: Boolean,
    onSelectPreset: (SynthPreset) -> Unit,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onSetTranspose: (Int) -> Unit,
    onAuditionChord: (OmnichordChord) -> Unit,
    onMute: () -> Unit,
    onAuditionString: (Int, Float, Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var lcdText by remember(selectedPreset) {
        mutableStateOf("PATCH: ${selectedPreset.label.uppercase()}")
    }
    var activeTab by remember { mutableStateOf(RackTab.TONE) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14161B),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.5.dp, Color(0xFF474E5D), RoundedCornerShape(10.dp))
                .background(MetalDark)
        ) {
            // 1. TOP CRIMSON HEADER BAR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(BerryTop, BerryBottom)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "OMNI-SYNTH",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = "STEREO SVF ENGINE",
                            color = Color(0xFFFBCFE8),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp
                        )
                    }

                    // Recessed LCD Display
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF14171D))
                            .border(1.dp, Color(0xFF2D3340), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lcdText,
                            color = Color(0xFFE2E8F0),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RotaryKnob(
                            label = if (transposeSemitones >= 0) "TR +$transposeSemitones" else "TR $transposeSemitones",
                            value = (transposeSemitones + 12) / 24f,
                            accentColor = LedCyan,
                            size = 36.dp,
                            onValueChange = { norm ->
                                val st = (norm * 24f - 12f).roundToInt().coerceIn(-12, 12)
                                onSetTranspose(st)
                                val sign = if (st > 0) "+" else ""
                                lcdText = "TRANSPOSE: $sign$st ST"
                            }
                        )
                        AnalogVuMeter(
                            level = ((1f - params.warmth * 0.35f) * 0.55f + params.padBlend * 0.35f)
                                .coerceIn(0.15f, 0.92f)
                        )
                    }
                }

                // Preset Hardware Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SynthPreset.entries.forEach { preset ->
                        HardwareLedButton(
                            label = preset.label.uppercase(),
                            active = selectedPreset == preset,
                            ledColor = LedPink,
                            onClick = {
                                onSelectPreset(preset)
                                lcdText = "PATCH: ${preset.label.uppercase()}"
                            }
                        )
                    }
                }
            }

            // 2. BRUSHED ALUMINUM RACK WITH 3 SECTION TABS
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(MetalLight, MetalDark)))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RackTab.entries.forEach { tab ->
                        val active = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) ModuleDark else Color(0xFF7D838E))
                                .border(
                                    1.dp,
                                    if (active) LedCyan else Color(0xFF5D636E),
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { activeTab = tab }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) Color.White else Color(0xFF1F2937),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                }

                when (activeTab) {
                    RackTab.TONE -> ToneRackPanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                    RackTab.MOD_FX -> ModFxRackPanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                    RackTab.VOICING -> VoicingGrooveRackPanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                }
            }

            // 3. BOTTOM CRIMSON CHORD & STRUM AUDITION RACK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(BerryTop, BerryBottom)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val auditionChords = remember {
                    listOf(
                        OmnichordChord(0, OmnichordQuality.MAJOR),
                        OmnichordChord(9, OmnichordQuality.MINOR),
                        OmnichordChord(5, OmnichordQuality.MAJOR),
                        OmnichordChord(7, OmnichordQuality.DOM7)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    auditionChords.forEach { chord ->
                        val isActive = padPlaying && activeChord == chord
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isActive) OmnichordTheory.COLUMN_COLORS[chord.rootIndex]
                                    else Color(0xFF1A1D24)
                                )
                                .border(
                                    1.dp,
                                    if (isActive) Color.White else Color(0x55FFFFFF),
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable {
                                    onAuditionChord(chord)
                                    lcdText = "CHORD: ${chord.label}"
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chord.label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF2B1820))
                            .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(4.dp))
                            .clickable {
                                onMute()
                                lcdText = "PAD MUTED"
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "MUTE",
                            color = Color(0xFFFBCFE8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                MiniStrumBar(
                    chord = activeChord,
                    closeVoicing = params.closeVoicing,
                    onTriggerString = onAuditionString,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                )
            }
        }
    }
}

@Composable
private fun ToneRackPanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // EXCITER / WAVEFORM
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModuleHeader("EXCITER")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SynthWaveform.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pair.forEach { wave ->
                            val active = params.waveform == wave
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                                    .border(1.dp, if (active) LedCyan else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateParams { it.copy(waveform = wave) }
                                        onLcd("WAVE: ${wave.label.uppercase()}")
                                    }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = wave.label.uppercase(),
                                    color = if (active) Color.White else Color(0xFF8A94A6),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "ATTACK",
                    value = ((params.attackMs - 4f) / (120f - 4f)).coerceIn(0f, 1f),
                    accentColor = LedAmber,
                    size = 46.dp,
                    onValueChange = { norm ->
                        val ms = 4f + norm * (120f - 4f)
                        onUpdateParams { it.copy(attackMs = ms) }
                        onLcd("ATTACK: ${ms.roundToInt()} MS")
                    }
                )
                RotaryKnob(
                    label = "PLUCK",
                    value = params.pluckClick,
                    accentColor = LedPink,
                    size = 46.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(pluckClick = norm) }
                        onLcd("PLUCK: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
        }

        // SVF FILTER & ENVELOPE
        Column(
            modifier = Modifier
                .weight(1.25f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModuleHeader("SVF FILTER & TONE")
            ToneScopeDisplay(
                waveform = params.waveform,
                warmth = params.warmth,
                shimmer = params.shimmer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "WARMTH",
                    value = params.warmth,
                    accentColor = LedPink,
                    size = 44.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(warmth = norm) }
                        onLcd("WARMTH: ${(norm * 100).roundToInt()}%")
                    }
                )
                RotaryKnob(
                    label = "RESO",
                    value = (params.resonance / 0.85f).coerceIn(0f, 1f),
                    accentColor = LedAmber,
                    size = 44.dp,
                    onValueChange = { norm ->
                        val r = norm * 0.85f
                        onUpdateParams { it.copy(resonance = r) }
                        onLcd("RESONANCE: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "DECAY",
                    value = ((params.decaySec - 0.3f) / (3.5f - 0.3f)).coerceIn(0f, 1f),
                    accentColor = LedCyan,
                    size = 44.dp,
                    onValueChange = { norm ->
                        val sec = 0.3f + norm * (3.5f - 0.3f)
                        onUpdateParams { it.copy(decaySec = sec) }
                        onLcd("DECAY: ${String.format("%.1f", sec)} S")
                    }
                )
                RotaryKnob(
                    label = "BRIGHT",
                    value = params.brightness,
                    accentColor = LedGreen,
                    size = 44.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(brightness = norm) }
                        onLcd("BRIGHTNESS: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
        }

        // PAD MIX FADER
        Column(
            modifier = Modifier
                .width(62.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModuleHeader("PAD")
            HardwareVerticalFader(
                value = params.padBlend,
                onValueChange = { v ->
                    onUpdateParams { it.copy(padBlend = v) }
                    onLcd("PAD BLEND: ${(v * 100).roundToInt()}%")
                },
                modifier = Modifier
                    .width(38.dp)
                    .height(114.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (params.chordGlissando) Color(0xFF0284C7) else Color(0xFF1F2633))
                    .border(
                        1.dp,
                        if (params.chordGlissando) Color(0xFF38BDF8) else ModuleBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable {
                        val next = !params.chordGlissando
                        onUpdateParams { it.copy(chordGlissando = next) }
                        onLcd("GLISSANDO: ${if (next) "ON" else "OFF"}")
                    }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "GLISS",
                    color = if (params.chordGlissando) Color.White else Color(0xFF94A3B8),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ModFxRackPanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModuleHeader("VIBRATO LFO & RELEASE")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "VIB RATE",
                    value = ((params.vibratoRateHz - 0.5f) / 7.5f).coerceIn(0f, 1f),
                    accentColor = LedCyan,
                    size = 52.dp,
                    onValueChange = { norm ->
                        val hz = 0.5f + norm * 7.5f
                        onUpdateParams { it.copy(vibratoRateHz = hz) }
                        onLcd("VIB RATE: ${String.format("%.1f", hz)} HZ")
                    }
                )
                RotaryKnob(
                    label = "VIB DEPTH",
                    value = params.vibratoDepth,
                    accentColor = LedPink,
                    size = 52.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(vibratoDepth = norm) }
                        onLcd("VIB DEPTH: ${(norm * 100).roundToInt()}%")
                    }
                )
                RotaryKnob(
                    label = "PAD REL",
                    value = params.padRelease,
                    accentColor = LedAmber,
                    size = 52.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(padRelease = norm) }
                        onLcd("PAD RELEASE: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModuleHeader("CHORUS & STEREO SPACE")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "SHIMMER",
                    value = params.shimmer,
                    accentColor = LedPink,
                    size = 52.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(shimmer = norm) }
                        onLcd("SHIMMER: ${(norm * 100).roundToInt()}%")
                    }
                )
                RotaryKnob(
                    label = "SPACE",
                    value = params.space,
                    accentColor = LedAmber,
                    size = 52.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(space = norm) }
                        onLcd("SPACE: ${(norm * 100).roundToInt()}%")
                    }
                )
                RotaryKnob(
                    label = "STEREO",
                    value = params.stereoWidth,
                    accentColor = LedGreen,
                    size = 52.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(stereoWidth = norm) }
                        onLcd("STEREO WIDTH: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
        }
    }
}

@Composable
private fun VoicingGrooveRackPanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // VOICING & PITCH
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModuleHeader("HARP OCTAVE & TUNING")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(-1 to "-1 OCT", 0 to "0 OCT", 1 to "+1 OCT").forEach { (oct, lbl) ->
                    val active = params.harpOctave == oct
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                            .border(1.dp, if (active) LedCyan else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                            .clickable {
                                onUpdateParams { it.copy(harpOctave = oct) }
                                onLcd("HARP OCTAVE: $lbl")
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) Color.White else Color(0xFF94A3B8),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (params.closeVoicing) Color(0xFF0284C7) else Color(0xFF12151B))
                    .border(
                        1.dp,
                        if (params.closeVoicing) LedCyan else Color(0xFF2D3340),
                        RoundedCornerShape(4.dp)
                    )
                    .clickable {
                        val next = !params.closeVoicing
                        onUpdateParams { it.copy(closeVoicing = next) }
                        onLcd("CLOSE VOICING: ${if (next) "ON" else "OFF"}")
                    }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (params.closeVoicing) "CLOSE VOICING: ON" else "CLOSE VOICING: OFF",
                    color = if (params.closeVoicing) Color.White else Color(0xFF94A3B8),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "FINE TUNE",
                    value = ((params.fineTuneCents + 50f) / 100f).coerceIn(0f, 1f),
                    accentColor = LedCyan,
                    size = 48.dp,
                    onValueChange = { norm ->
                        val cents = (norm * 100f - 50f).roundToInt().toFloat()
                        onUpdateParams { it.copy(fineTuneCents = cents) }
                        val sign = if (cents > 0) "+" else ""
                        onLcd("TUNE: $sign${cents.roundToInt()} CENTS")
                    }
                )
                RotaryKnob(
                    label = "SUB BASS",
                    value = params.subBass,
                    accentColor = LedPink,
                    size = 48.dp,
                    onValueChange = { norm ->
                        onUpdateParams { it.copy(subBass = norm) }
                        onLcd("SUB BASS: ${(norm * 100).roundToInt()}%")
                    }
                )
            }
        }

        // AUTO-PULSE RHYTHM
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(ModuleDark)
                .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModuleHeader("AUTO-PULSE RHYTHM")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RhythmPattern.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pair.forEach { pat ->
                            val active = params.rhythmPattern == pat
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                                    .border(1.dp, if (active) LedGreen else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateParams { it.copy(rhythmPattern = pat) }
                                        onLcd("RHYTHM: ${pat.label.uppercase()}")
                                    }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = pat.label.uppercase(),
                                    color = if (active) Color.White else Color(0xFF94A3B8),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            RotaryKnob(
                label = "BPM ${params.bpm}",
                value = ((params.bpm - 60f) / 100f).coerceIn(0f, 1f),
                accentColor = LedGreen,
                size = 48.dp,
                onValueChange = { norm ->
                    val bpm = (60f + norm * 100f).roundToInt().coerceIn(60, 160)
                    onUpdateParams { it.copy(bpm = bpm) }
                    onLcd("TEMPO: $bpm BPM")
                }
            )
        }
    }
}

@Composable
internal fun ModuleHeader(title: String) {
    Text(
        text = title,
        color = Color(0xFF9CA3AF),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun HardwareLedButton(
    label: String,
    active: Boolean,
    ledColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) Color(0xFF1E222B) else Color(0x6612141A))
            .border(
                width = 1.dp,
                color = if (active) ledColor else Color(0x44FFFFFF),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) ledColor else Color(0xFF4B5563))
        )
        Text(
            text = label,
            color = if (active) Color.White else Color(0xFFE5E7EB),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun RotaryKnob(
    label: String,
    value: Float,
    accentColor: Color,
    size: Dp,
    onValueChange: (Float) -> Unit
) {
    val currentValue by rememberUpdatedState(value.coerceIn(0f, 1f))
    val currentOnChange by rememberUpdatedState(onValueChange)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragValue = currentValue
                        var lastY = down.position.y
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dy = lastY - change.position.y
                            lastY = change.position.y
                            if (dy != 0f) {
                                dragValue = (dragValue + dy / 190f).coerceIn(0f, 1f)
                                currentOnChange(dragValue)
                            }
                            change.consume()
                        }
                    }
                }
        ) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcRadius = radius - 3.dp.toPx()

            drawArc(
                color = Color(0xFF2B303B),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            drawArc(
                color = accentColor,
                startAngle = 135f,
                sweepAngle = 270f * currentValue,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            val capRadius = radius - 7.dp.toPx()
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFD1D5DB), Color(0xFF6B7280)),
                    startY = center.y - capRadius,
                    endY = center.y + capRadius
                ),
                radius = capRadius,
                center = center
            )
            drawCircle(
                color = Color(0xFF1F242D),
                radius = capRadius * 0.78f,
                center = center
            )

            val angleDeg = 135f + 270f * currentValue
            val angleRad = (angleDeg * PI / 180.0).toFloat()
            val innerR = capRadius * 0.25f
            val outerR = capRadius * 0.72f
            drawLine(
                color = Color.White,
                start = Offset(center.x + cos(angleRad) * innerR, center.y + sin(angleRad) * innerR),
                end = Offset(center.x + cos(angleRad) * outerR, center.y + sin(angleRad) * outerR),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            color = Color(0xFFCBD5E1),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun HardwareVerticalFader(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentValue by rememberUpdatedState(value.coerceIn(0f, 1f))
    val currentOnChange by rememberUpdatedState(onValueChange)

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF101318))
            .border(1.dp, Color(0xFF2D3340), RoundedCornerShape(4.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun updateFromY(y: Float) {
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        currentOnChange((1f - y / h).coerceIn(0f, 1f))
                    }
                    updateFromY(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        updateFromY(change.position.y)
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val padY = 10.dp.toPx()
        val usableH = (h - padY * 2).coerceAtLeast(1f)

        for (i in 0..8) {
            val y = padY + usableH * (i / 8f)
            drawLine(
                color = Color(0xFF475569),
                start = Offset(4.dp.toPx(), y),
                end = Offset(w - 4.dp.toPx(), y),
                strokeWidth = 1.dp.toPx()
            )
        }

        drawLine(
            color = Color(0xFF05070A),
            start = Offset(w / 2f, padY),
            end = Offset(w / 2f, h - padY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )

        val thumbY = padY + usableH * (1f - currentValue)
        val thumbH = 14.dp.toPx()
        val thumbW = w - 8.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFE5E7EB), Color(0xFF9CA3AF)),
                startY = thumbY - thumbH / 2f,
                endY = thumbY + thumbH / 2f
            ),
            topLeft = Offset(4.dp.toPx(), thumbY - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawLine(
            color = Color(0xFF111827),
            start = Offset(6.dp.toPx(), thumbY),
            end = Offset(w - 6.dp.toPx(), thumbY),
            strokeWidth = 1.5.dp.toPx()
        )
    }
}

@Composable
internal fun ToneScopeDisplay(
    waveform: SynthWaveform,
    warmth: Float,
    shimmer: Float,
    modifier: Modifier = Modifier,
    blind: Boolean = false,
    overlayTarget: SynthParams? = null
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF0F1218))
            .border(1.dp, Color(0xFF2D3340), RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        drawLine(
            color = Color(0xFF1E293B),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        if (blind) {
            for (xStep in 1..7) {
                val x = w * (xStep / 8f)
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(x, 4.dp.toPx()),
                    end = Offset(x, h - 4.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            return@Canvas
        }

        fun buildWavePath(wForm: SynthWaveform, wWarmth: Float, wShimmer: Float): Path {
            val bright = (1.1f - wWarmth * 0.85f).coerceIn(0.15f, 1.0f)
            val path = Path()
            val steps = 64
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val phase = t * 4f * PI.toFloat()
                val sample = when (wForm) {
                    SynthWaveform.SINE -> 0.86f * sin(phase) + 0.14f * sin(2f * phase) * bright
                    SynthWaveform.TRIANGLE -> 0.78f * sin(phase) - 0.14f * sin(3f * phase) * bright
                    SynthWaveform.WARM_FM -> sin(phase + 0.65f * bright * sin(2f * phase))
                    SynthWaveform.ORGAN -> 0.58f * sin(phase) + 0.26f * sin(2f * phase) + 0.11f * sin(3f * phase) * bright
                }
                val shimmerOffset = if (wShimmer > 0.05f) sin(phase * 1.04f) * wShimmer * 0.22f else 0f
                val y = midY - (sample * 0.82f + shimmerOffset) * (h * 0.42f)
                val x = t * w
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }

        if (overlayTarget != null) {
            drawPath(
                path = buildWavePath(overlayTarget.waveform, overlayTarget.warmth, overlayTarget.shimmer),
                color = LedPink.copy(alpha = 0.75f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        drawPath(
            path = buildWavePath(waveform, warmth, shimmer),
            color = LedCyan,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
internal fun AnalogVuMeter(level: Float) {
    Canvas(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF14171D))
            .border(1.dp, Color(0xFF334155), RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h * 0.92f)
        val r = h * 0.72f

        drawArc(
            color = Color(0xFF475569),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawArc(
            color = LedPink,
            startAngle = 295f,
            sweepAngle = 35f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = 2.dp.toPx())
        )

        val angleDeg = 210f + 120f * level.coerceIn(0f, 1f)
        val angleRad = (angleDeg * PI / 180.0).toFloat()
        drawLine(
            color = Color.White,
            start = center,
            end = Offset(center.x + cos(angleRad) * r, center.y + sin(angleRad) * r),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun MiniStrumBar(
    chord: OmnichordChord,
    closeVoicing: Boolean,
    onTriggerString: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stringCount = 12
    val notes = remember(chord, closeVoicing) { chord.strumMidiNotes(stringCount, closeVoicing) }
    val currentNotes by rememberUpdatedState(notes)
    val currentOnTrigger by rememberUpdatedState(onTriggerString)
    var activeIdx by remember { mutableIntStateOf(-1) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF14171D))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(5.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastIdx = -1
                    fun handleX(x: Float) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val idx = ((x / w).coerceIn(0f, 0.9999f) * stringCount).toInt().coerceIn(0, stringCount - 1)
                        val pan = (idx.toFloat() / (stringCount - 1)) * 2f - 1f
                        if (lastIdx == -1) {
                            lastIdx = idx
                            activeIdx = idx
                            currentOnTrigger(currentNotes[idx], 0.78f, pan)
                        } else if (idx != lastIdx) {
                            val step = if (idx > lastIdx) 1 else -1
                            var i = lastIdx + step
                            while (true) {
                                val p = (i.toFloat() / (stringCount - 1)) * 2f - 1f
                                currentOnTrigger(currentNotes[i], 0.85f, p)
                                if (i == idx) break
                                i += step
                            }
                            lastIdx = idx
                            activeIdx = idx
                        }
                    }
                    handleX(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        handleX(change.position.x)
                        change.consume()
                    }
                    activeIdx = -1
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (idx in 0 until stringCount) {
                val lit = idx == activeIdx
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(if (lit) 3.dp else 1.dp)
                        .background(if (lit) LedCyan else Color(0xFF475569))
                )
            }
        }
        Text(
            text = "STRUM ${chord.label}",
            color = Color(0x66FFFFFF),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
