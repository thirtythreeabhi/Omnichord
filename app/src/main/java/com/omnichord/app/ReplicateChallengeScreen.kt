package com.omnichord.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReplicateChallengeScreen(
    challenge: ChallengeState,
    onBackToOmnichord: () -> Unit,
    onSelectTopic: (ChallengeTopic) -> Unit,
    onSelectPhrase: (AuditionPhrase) -> Unit,
    onPlaySound: (Boolean) -> Unit,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onCheckMatch: () -> Unit,
    onReveal: () -> Unit,
    onNewChallenge: () -> Unit,
    onSendToOmnichord: () -> Unit
) {
    var lcdText by remember(challenge.targetParams) {
        mutableStateOf("TOPIC: ${challenge.topic.label.uppercase()}")
    }
    val params = challenge.userParams
    val showResultOverlay = challenge.matchScore != null || challenge.revealed
    val isBlind = challenge.topic == ChallengeTopic.FULL_MIX && !showResultOverlay

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14161B))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Navigation & Streak Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF262B34))
                    .border(1.dp, Color(0xFF3E4451), RoundedCornerShape(6.dp))
                    .clickable(onClick = onBackToOmnichord)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "← OMNICHORD",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "STREAK ${challenge.streak}",
                        color = LedAmber,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (showResultOverlay) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF123026))
                            .border(1.dp, LedGreen, RoundedCornerShape(6.dp))
                            .clickable(onClick = onSendToOmnichord)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "USE IN OMNI →",
                            color = LedGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Topic Pack Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChallengeTopic.entries.forEach { topic ->
                val active = challenge.topic == topic
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) BerryTop else Color(0xFF232730))
                        .border(
                            1.dp,
                            if (active) LedPink else Color(0xFF383E4A),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onSelectTopic(topic) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = topic.label.uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Main Sakura-style Challenge Rack
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(1.5.dp, Color(0xFF474E5D), RoundedCornerShape(10.dp))
                .background(MetalDark)
        ) {
            // Crimson Header + A/B Audition + Phrase Switcher
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(BerryTop, BerryBottom)))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "EARLAB",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = if (isBlind) "BLIND SCOPE" else challenge.topic.label.uppercase(),
                            color = Color(0xFFFBCFE8),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF14171D))
                            .border(1.dp, Color(0xFF2D3340), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                }

                // A/B Compare + Phrase Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HardwareLedButton(
                            label = if (challenge.playbackMode == "TARGET") "TARGET..." else "▶ TARGET",
                            active = challenge.playbackMode == "TARGET",
                            ledColor = LedPink,
                            onClick = {
                                onPlaySound(true)
                                lcdText = "PLAYING TARGET (${challenge.phrase.label.uppercase()})"
                            }
                        )
                        HardwareLedButton(
                            label = if (challenge.playbackMode == "YOURS") "YOURS..." else "▶ YOURS",
                            active = challenge.playbackMode == "YOURS",
                            ledColor = LedCyan,
                            onClick = {
                                onPlaySound(false)
                                lcdText = "PLAYING YOURS (${challenge.phrase.label.uppercase()})"
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AuditionPhrase.entries.forEach { ph ->
                            val active = challenge.phrase == ph
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) Color(0xFF1E222B) else Color(0x44000000))
                                    .border(
                                        1.dp,
                                        if (active) LedAmber else Color(0x33FFFFFF),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .clickable { onSelectPhrase(ph) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = ph.label.uppercase(),
                                    color = if (active) LedAmber else Color(0xFFE5E7EB),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Brushed Aluminum Control Surface
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(MetalLight, MetalDark)))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Scope Display (Blind on Full Mix until checked, Dual-Trace Overlay after!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ModuleDark)
                        .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ModuleHeader(
                            when {
                                isBlind -> "SCOPE LOCKED (BLIND MODE)"
                                showResultOverlay -> "OVERLAY: PINK = TARGET | CYAN = YOURS"
                                else -> "LIVE WAVEFORM SCOPE"
                            }
                        )
                    }
                    ToneScopeDisplay(
                        waveform = params.waveform,
                        warmth = params.warmth,
                        shimmer = params.shimmer,
                        blind = isBlind,
                        overlayTarget = if (showResultOverlay) challenge.targetParams else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                }

                // Topic-Specific Controls
                when (challenge.topic) {
                    ChallengeTopic.OSC_WAVE -> OscWaveChallengePanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                    ChallengeTopic.FILTER_ENV -> FilterEnvChallengePanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                    ChallengeTopic.MOD_SPACE -> ModSpaceChallengePanel(
                        params = params,
                        onUpdateParams = onUpdateParams,
                        onLcd = { lcdText = it }
                    )
                    ChallengeTopic.FULL_MIX -> {
                        OscWaveChallengePanel(params, onUpdateParams, onLcd = { lcdText = it })
                        FilterEnvChallengePanel(params, onUpdateParams, onLcd = { lcdText = it })
                        ModSpaceChallengePanel(params, onUpdateParams, onLcd = { lcdText = it })
                    }
                }
            }

            // Bottom Action & Score Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(BerryTop, BerryBottom)))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0284C7))
                            .border(1.dp, LedCyan, RoundedCornerShape(6.dp))
                            .clickable {
                                onCheckMatch()
                                lcdText = "MATCH SCORED!"
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CHECK MATCH",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.8f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1A1D24))
                            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(6.dp))
                            .clickable {
                                onReveal()
                                lcdText = "TARGET REVEALED"
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "REVEAL",
                            color = Color(0xFFFBCFE8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1A1D24))
                            .border(1.dp, LedGreen, RoundedCornerShape(6.dp))
                            .clickable {
                                onNewChallenge()
                                lcdText = "NEW TARGET READY"
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "NEXT SOUND",
                            color = LedGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (challenge.matchScore != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF14171D))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (challenge.matchScore >= 80) "GREAT EAR!" else "KEEP TWEAKING",
                                color = if (challenge.matchScore >= 80) LedGreen else LedAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${challenge.matchScore}% MATCH",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            challenge.breakdown.forEach { item ->
                                val good = item.accuracyPct >= 85
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (good) Color(0xFF123026) else Color(0xFF2B1D24))
                                        .border(
                                            1.dp,
                                            if (good) LedGreen else LedPink,
                                            RoundedCornerShape(4.dp)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${item.name}: ${item.accuracyPct}% (${item.hint})",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OscWaveChallengePanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ModuleDark)
            .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModuleHeader("OSCILLATOR 1 & 2")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SynthWaveform.entries.forEach { wave ->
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
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = wave.label.uppercase(),
                        color = if (active) Color.White else Color(0xFF8A94A6),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("OSC2 INT", color = Color(0xFF9CA3AF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Osc2Interval.entries.forEach { iv ->
                        val active = params.osc2Interval == iv
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                                .border(1.dp, if (active) LedPink else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                                .clickable {
                                    onUpdateParams { it.copy(osc2Interval = iv) }
                                    onLcd("OSC2 INT: ${iv.label}")
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = iv.label,
                                color = if (active) Color.White else Color(0xFF8A94A6),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            RotaryKnob(
                label = "OSC2 MIX",
                value = params.osc2Mix,
                accentColor = LedPink,
                size = 48.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(osc2Mix = norm) }
                    onLcd("OSC2 MIX: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "ATTACK",
                value = ((params.attackMs - 4f) / (120f - 4f)).coerceIn(0f, 1f),
                accentColor = LedAmber,
                size = 48.dp,
                onValueChange = { norm ->
                    val ms = 4f + norm * (120f - 4f)
                    onUpdateParams { it.copy(attackMs = ms) }
                    onLcd("ATTACK: ${ms.roundToInt()} MS")
                }
            )
        }
    }
}

@Composable
private fun FilterEnvChallengePanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ModuleDark)
            .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModuleHeader("SVF FILTER & ENVELOPE")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterMode.entries.forEach { mode ->
                val active = params.filterMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                        .border(1.dp, if (active) LedAmber else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                        .clickable {
                            onUpdateParams { it.copy(filterMode = mode) }
                            onLcd("FILTER MODE: ${mode.label}")
                        }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (active) Color.White else Color(0xFF8A94A6),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "WARMTH",
                value = params.warmth,
                accentColor = LedPink,
                size = 46.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(warmth = norm) }
                    onLcd("WARMTH: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "RESO",
                value = (params.resonance / 0.85f).coerceIn(0f, 1f),
                accentColor = LedAmber,
                size = 46.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(resonance = norm * 0.85f) }
                    onLcd("RESONANCE: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "F.ENV",
                value = params.filterEnvAmt,
                accentColor = LedGreen,
                size = 46.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(filterEnvAmt = norm) }
                    onLcd("FILTER ENV: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "DECAY",
                value = ((params.decaySec - 0.3f) / (3.5f - 0.3f)).coerceIn(0f, 1f),
                accentColor = LedCyan,
                size = 46.dp,
                onValueChange = { norm ->
                    val sec = 0.3f + norm * (3.5f - 0.3f)
                    onUpdateParams { it.copy(decaySec = sec) }
                    onLcd("DECAY: ${String.format("%.1f", sec)} S")
                }
            )
        }
    }
}

@Composable
private fun ModSpaceChallengePanel(
    params: SynthParams,
    onUpdateParams: ((SynthParams) -> SynthParams) -> Unit,
    onLcd: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ModuleDark)
            .border(1.dp, ModuleBorder, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModuleHeader("LFO ROUTING & SPACE")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LfoTarget.entries.forEach { tgt ->
                val active = params.lfoTarget == tgt
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) Color(0xFF2B3240) else Color(0xFF12151B))
                        .border(1.dp, if (active) LedCyan else Color(0xFF2D3340), RoundedCornerShape(4.dp))
                        .clickable {
                            onUpdateParams { it.copy(lfoTarget = tgt) }
                            onLcd("LFO TARGET: ${tgt.label.uppercase()}")
                        }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "LFO → ${tgt.label.uppercase()}",
                        color = if (active) Color.White else Color(0xFF8A94A6),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "LFO DEPTH",
                value = params.vibratoDepth,
                accentColor = LedCyan,
                size = 48.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(vibratoDepth = norm) }
                    onLcd("LFO DEPTH: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "SHIMMER",
                value = params.shimmer,
                accentColor = LedPink,
                size = 48.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(shimmer = norm) }
                    onLcd("SHIMMER: ${(norm * 100).roundToInt()}%")
                }
            )
            RotaryKnob(
                label = "SPACE",
                value = params.space,
                accentColor = LedGreen,
                size = 48.dp,
                onValueChange = { norm ->
                    onUpdateParams { it.copy(space = norm) }
                    onLcd("SPACE: ${(norm * 100).roundToInt()}%")
                }
            )
        }
    }
}
