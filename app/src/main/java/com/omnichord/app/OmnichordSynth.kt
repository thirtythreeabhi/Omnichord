package com.omnichord.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class OmnichordSynth {
    private val sampleRate = 44100
    private val chunkFrames = 512

    // Precomputed sine lookup table for low-CPU oscillator rendering
    private val sineTableSize = 2048
    private val sineTableMask = sineTableSize - 1
    private val invTwoPiToIdx = sineTableSize / (2.0 * PI)
    private val sineTable = DoubleArray(sineTableSize) { i ->
        sin(2.0 * PI * i / sineTableSize)
    }

    private fun fastSin(phase: Double): Double {
        val pos = phase * invTwoPiToIdx
        val idx = pos.toInt()
        val frac = pos - idx
        val i0 = idx and sineTableMask
        val i1 = (i0 + 1) and sineTableMask
        val s0 = sineTable[i0]
        return s0 + (sineTable[i1] - s0) * frac
    }

    private fun fastTanh(x: Double): Double {
        val clamped = x.coerceIn(-3.0, 3.0)
        val x2 = clamped * clamped
        return clamped * (27.0 + x2) / (27.0 + 9.0 * x2)
    }

    private class HarpVoice(
        var active: Boolean = false,
        var phase: Double = 0.0,
        var phase2: Double = 0.0,
        var phaseOsc2: Double = 0.0,
        var phaseInc: Double = 0.0,
        var ageSec: Double = 0.0,
        var decayEnv: Double = 1.0,
        var brightEnv: Double = 1.0,
        var gain: Double = 1.0,
        var brightness: Double = 1.0,
        var pan: Double = 0.0
    )

    private class PadVoice(
        var active: Boolean = false,
        var targetGain: Double = 0.0,
        var currentGain: Double = 0.0,
        var phase: Double = 0.0,
        var phase2: Double = 0.0,
        var phaseOsc2: Double = 0.0,
        var phaseInc: Double = 0.0,
        var glidePhaseInc: Double = 0.0,
        var targetPhaseInc: Double = 0.0
    )

    private sealed interface SynthCmd {
        data class TriggerHarp(val midiNote: Int, val velocity: Float, val pan: Float) : SynthCmd
        data class SetPad(val midiNotes: IntArray) : SynthCmd
        data object ClearPad : SynthCmd
        data class UpdateParams(val params: SynthParams) : SynthCmd
    }

    private val commands = ConcurrentLinkedQueue<SynthCmd>()
    private val harpVoices = Array(20) { HarpVoice() }
    private val padVoices = Array(8) { PadVoice() }
    private val padVoiceUsed = BooleanArray(padVoices.size)
    private val padNoteAssigned = BooleanArray(padVoices.size)
    private val padTargetIncs = DoubleArray(padVoices.size)
    private var nextHarpIdx = 0
    private var activeParams = SynthParams()
    private var padActive = false

    // Stereo 300ms ping-pong delay
    private val delaySamples = (sampleRate * 0.30).toInt()
    private val delayBufL = DoubleArray(delaySamples)
    private val delayBufR = DoubleArray(delaySamples)
    private var delayIdx = 0
    private var delayLpL = 0.0
    private var delayLpR = 0.0

    // 2-pole State-Variable Filter states (L & R)
    private var svfLpL = 0.0
    private var svfBpL = 0.0
    private var svfLpR = 0.0
    private var svfBpR = 0.0
    private var filterEnv = 0.0

    // LFO + Rhythm DSP state
    private var lfoPhase = 0.0
    private var subPhase = 0.0
    private var rhythmSamples = 0
    private var rhythmStep = 0
    private var kickAge = 1.0
    private var hatAge = 1.0
    private var noiseState = 123456789

    @Volatile
    private var running = false
    private var renderThread: Thread? = null

    fun start() {
        if (running) return
        running = true
        renderThread = thread(start = true, name = "OmnichordAudio", priority = Thread.MAX_PRIORITY) {
            runAudioLoop()
        }
    }

    fun triggerString(midiNote: Int, velocity: Float = 0.75f, pan: Float = 0f) {
        commands.add(SynthCmd.TriggerHarp(midiNote, velocity.coerceIn(0.3f, 1.0f), pan.coerceIn(-1f, 1f)))
    }

    fun setPad(midiNotes: IntArray) {
        commands.add(SynthCmd.SetPad(midiNotes))
    }

    fun clearPad() {
        commands.add(SynthCmd.ClearPad)
    }

    fun setParams(params: SynthParams) {
        commands.add(SynthCmd.UpdateParams(params))
    }

    fun stop() {
        running = false
        renderThread?.join(500)
        renderThread = null
    }

    private fun nextNoise(): Double {
        noiseState = noiseState * 1664525 + 1013904223
        return ((noiseState shr 16) and 0xFFFF) / 32768.0 - 1.0
    }

    private fun sampleOsc(phase: Double, waveform: SynthWaveform, bright: Double): Double {
        return when (waveform) {
            SynthWaveform.SINE -> 0.86 * fastSin(phase) + 0.14 * fastSin(2.0 * phase) * bright
            SynthWaveform.TRIANGLE -> 0.78 * fastSin(phase) - 0.14 * fastSin(3.0 * phase) * bright + 0.04 * fastSin(5.0 * phase) * bright
            SynthWaveform.WARM_FM -> fastSin(phase + (0.65 * bright) * fastSin(2.0 * phase))
            SynthWaveform.ORGAN -> 0.58 * fastSin(phase) + 0.26 * fastSin(2.0 * phase) + 0.11 * fastSin(3.0 * phase) * bright + 0.05 * fastSin(4.0 * phase) * bright
        }
    }

    private fun runAudioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufBytes = (minBufBytes * 2).coerceAtLeast(chunkFrames * 16)

        val track = createTrack(bufBytes)
        val pcm = ShortArray(chunkFrames * 2)
        val dt = 1.0 / sampleRate
        val twoPi = 2.0 * PI

        try {
            track.play()
            while (running) {
                processCommands()

                val params = activeParams
                val osc2Mix = params.osc2Mix.toDouble().coerceIn(0.0, 1.0)
                val osc2Ratio = 2.0.pow(params.osc2Interval.semitones / 12.0)
                val attackSec = (params.attackMs / 1000.0).coerceIn(0.004, 0.15)
                val decayRate = 3.6 / params.decaySec.toDouble().coerceIn(0.25, 4.0)
                val brightDecay = 10.0 - 8.0 * params.brightness.toDouble().coerceIn(0.0, 1.0)
                val pluckAmt = params.pluckClick.toDouble().coerceIn(0.0, 1.0)
                val shimmer = params.shimmer.toDouble().coerceIn(0.0, 1.0)
                val detuneRatio = 1.0 + 0.0028 * shimmer
                val shimmerMix = 0.38 * shimmer
                val width = params.stereoWidth.toDouble().coerceIn(0.0, 1.0)
                val padBlend = params.padBlend.toDouble().coerceIn(0.0, 1.0)
                val padRelRate = 0.00012 + (1.0 - params.padRelease.toDouble().coerceIn(0.0, 1.0)) * 0.00075
                val subAmt = params.subBass.toDouble().coerceIn(0.0, 1.0)
                val space = params.space.toDouble().coerceIn(0.0, 1.0)
                val fineRatio = 2.0.pow(params.fineTuneCents.toDouble() / 1200.0)
                val harpOctRatio = 2.0.pow(params.harpOctave.toDouble())
                val vibInc = twoPi * params.vibratoRateHz.toDouble().coerceIn(0.5, 8.0) / sampleRate
                val vibDepth = params.vibratoDepth.toDouble().coerceIn(0.0, 1.0)
                val fEnvAmt = params.filterEnvAmt.toDouble().coerceIn(0.0, 1.0)

                val baseCutoffHz = 7200.0 * 0.095.pow(params.warmth.toDouble().coerceIn(0.0, 1.0))
                val svfQ = (1.0 - params.resonance.toDouble().coerceIn(0.0, 0.85) * 0.85).coerceIn(0.15, 1.0)
                val glissandoEnabled = params.chordGlissando
                val glissRate = 1.0 - exp(-1.0 / (sampleRate * 0.070))
                val decayMult = exp(-decayRate * dt)
                val brightMult = exp(-brightDecay * dt)
                var activePadCount = 0
                for (p in padVoices) {
                    if (p.active || p.currentGain >= 0.0005) activePadCount++
                }
                val padGainScale = 0.085 * sqrt(3.0 / max(3, activePadCount).toDouble()) * padBlend
                var svfF = 0.15

                val feedback = 0.22 + 0.34 * space
                val wetMix = 0.44 * space
                val eighthSamples = ((60.0 / params.bpm.coerceIn(60, 160)) * 0.5 * sampleRate).toInt().coerceAtLeast(2000)

                for (i in 0 until chunkFrames) {
                    val lfo = fastSin(lfoPhase)
                    lfoPhase = (lfoPhase + vibInc) % twoPi

                    val pitchMod = if (params.lfoTarget == LfoTarget.PITCH) 1.0 + lfo * vibDepth * 0.0085 else 1.0
                    val ampMod = if (params.lfoTarget == LfoTarget.AMP) (1.0 - vibDepth * 0.42 * (0.5 + 0.5 * lfo)) else 1.0

                    // Filter envelope decays smoothly between triggers
                    filterEnv *= 0.99945

                    // Control-rate filter coefficient update (every 16 samples)
                    if ((i and 15) == 0) {
                        val filterLfoMod = if (params.lfoTarget == LfoTarget.FILTER) 2.0.pow(lfo * vibDepth * 1.1) else 1.0
                        val envBoost = 1.0 + fEnvAmt * filterEnv * 4.5
                        val dynCutoff = (baseCutoffHz * envBoost * filterLfoMod).coerceIn(120.0, 11000.0)
                        svfF = (2.0 * sin(PI * (dynCutoff / sampleRate).coerceIn(0.005, 0.24))).coerceIn(0.02, 0.95)
                    }

                    var mixL = 0.0
                    var mixR = 0.0

                    // 1. Harp voices
                    for (v in harpVoices) {
                        if (!v.active) continue
                        val a = (v.ageSec / attackSec).coerceIn(0.0, 1.0)
                        val attackEnv = a * a * (3.0 - 2.0 * a)
                        val decayEnv = v.decayEnv
                        v.decayEnv *= decayMult
                        val env = attackEnv * decayEnv
                        if (decayEnv < 0.0005 && v.ageSec > 0.08) {
                            v.active = false
                            continue
                        }
                        val bright = v.brightEnv * v.brightness
                        v.brightEnv *= brightMult
                        var wave = sampleOsc(v.phase, params.waveform, bright)
                        if (shimmer > 0.02) {
                            wave = wave * (1.0 - shimmerMix * 0.5) +
                                sampleOsc(v.phase2, params.waveform, bright * 0.7) * shimmerMix
                        }
                        if (osc2Mix > 0.01) {
                            val osc2 = sampleOsc(v.phaseOsc2, params.waveform, bright * 0.8)
                            wave = wave * (1.0 - osc2Mix * 0.45) + osc2 * (osc2Mix * 0.65)
                        }
                        if (pluckAmt > 0.01 && v.ageSec < 0.025) {
                            wave += nextNoise() * exp(-180.0 * v.ageSec) * pluckAmt * 0.45
                        }

                        val sample = wave * env * 0.125 * v.gain
                        val pan = v.pan * width
                        val gL = 0.707 * (1.0 - pan * 0.5)
                        val gR = 0.707 * (1.0 + pan * 0.5)
                        mixL += sample * gL
                        mixR += sample * gR

                        val inc = v.phaseInc * fineRatio * harpOctRatio * pitchMod
                        v.phase = (v.phase + inc) % twoPi
                        v.phase2 = (v.phase2 + inc * detuneRatio) % twoPi
                        v.phaseOsc2 = (v.phaseOsc2 + inc * osc2Ratio) % twoPi
                        v.ageSec += dt
                    }

                    // 2. Pad voices + Sub-bass
                    var padSum = 0.0
                    var rootGain = 0.0
                    var rootInc = 0.0
                    for (idx in padVoices.indices) {
                        val p = padVoices[idx]
                        if (!p.active && p.currentGain < 0.0005) continue
                        val rate = if (p.targetGain > p.currentGain) 0.0012 else padRelRate
                        p.currentGain += (p.targetGain - p.currentGain) * rate
                        if (p.targetGain == 0.0 && p.currentGain < 0.0005) {
                            p.active = false
                            p.currentGain = 0.0
                            continue
                        }
                        var wave = sampleOsc(p.phase, params.waveform, 0.45)
                        if (shimmer > 0.02) {
                            wave = wave * (1.0 - shimmerMix * 0.5) +
                                sampleOsc(p.phase2, params.waveform, 0.35) * shimmerMix
                        }
                        if (osc2Mix > 0.01) {
                            val osc2 = sampleOsc(p.phaseOsc2, params.waveform, 0.4)
                            wave = wave * (1.0 - osc2Mix * 0.45) + osc2 * (osc2Mix * 0.6)
                        }
                        padSum += wave * p.currentGain * padGainScale
                        if (idx == 0) {
                            rootGain = p.currentGain
                            rootInc = p.phaseInc
                        }
                        if (glissandoEnabled && p.targetPhaseInc > 0.0) {
                            p.glidePhaseInc += (p.targetPhaseInc - p.glidePhaseInc) * glissRate
                            p.phaseInc += (p.glidePhaseInc - p.phaseInc) * glissRate
                        } else if (p.targetPhaseInc > 0.0) {
                            p.glidePhaseInc = p.targetPhaseInc
                            p.phaseInc = p.targetPhaseInc
                        }
                        val inc = p.phaseInc * fineRatio * pitchMod
                        p.phase = (p.phase + inc) % twoPi
                        p.phase2 = (p.phase2 + inc * detuneRatio) % twoPi
                        p.phaseOsc2 = (p.phaseOsc2 + inc * osc2Ratio) % twoPi
                    }

                    if (subAmt > 0.01 && rootGain > 0.001) {
                        padSum += fastSin(subPhase) * rootGain * 0.095 * padBlend * subAmt
                        subPhase = (subPhase + rootInc * fineRatio * pitchMod * 0.5) % twoPi
                    }

                    // 3. Auto-pulse rhythm
                    var drum = 0.0
                    if (params.rhythmPattern != RhythmPattern.OFF && padActive) {
                        rhythmSamples++
                        if (rhythmSamples >= eighthSamples) {
                            rhythmSamples = 0
                            val stepsPerBar = if (params.rhythmPattern == RhythmPattern.WALTZ) 6 else 8
                            rhythmStep = (rhythmStep + 1) % stepsPerBar
                            when (params.rhythmPattern) {
                                RhythmPattern.EIGHT_BEAT -> {
                                    if (rhythmStep == 0 || rhythmStep == 4) kickAge = 0.0
                                    if (rhythmStep % 2 == 1) hatAge = 0.0
                                }
                                RhythmPattern.WALTZ -> {
                                    if (rhythmStep == 0) kickAge = 0.0
                                    if (rhythmStep == 2 || rhythmStep == 4) hatAge = 0.0
                                }
                                RhythmPattern.BOSSA -> {
                                    if (rhythmStep == 0 || rhythmStep == 3 || rhythmStep == 6) kickAge = 0.0
                                    if (rhythmStep == 2 || rhythmStep == 5 || rhythmStep == 7) hatAge = 0.0
                                }
                                RhythmPattern.OFF -> {}
                            }
                        }
                        if (kickAge < 0.14) {
                            val freq = 48.0 + 75.0 * exp(-38.0 * kickAge)
                            drum += fastSin(twoPi * freq * kickAge) * exp(-22.0 * kickAge) * 0.14
                            kickAge += dt
                        }
                        if (hatAge < 0.045) {
                            drum += nextNoise() * exp(-95.0 * hatAge) * 0.045
                            hatAge += dt
                        }
                    }

                    mixL = (mixL + padSum) * ampMod
                    mixR = (mixR + padSum) * ampMod

                    // 4. 2-pole SVF (svfF updated at control rate)
                    val hpL = mixL - svfLpL - svfQ * svfBpL
                    svfBpL = (svfBpL + svfF * hpL).coerceIn(-2.0, 2.0)
                    svfLpL = (svfLpL + svfF * svfBpL).coerceIn(-2.0, 2.0)

                    val hpR = mixR - svfLpR - svfQ * svfBpR
                    svfBpR = (svfBpR + svfF * hpR).coerceIn(-2.0, 2.0)
                    svfLpR = (svfLpR + svfF * svfBpR).coerceIn(-2.0, 2.0)

                    val filteredL = when (params.filterMode) {
                        FilterMode.LP -> svfLpL
                        FilterMode.BP -> svfBpL * 1.15
                        FilterMode.HP -> hpL
                    }
                    val filteredR = when (params.filterMode) {
                        FilterMode.LP -> svfLpR
                        FilterMode.BP -> svfBpR * 1.15
                        FilterMode.HP -> hpR
                    }

                    val dryL = filteredL + drum
                    val dryR = filteredR + drum

                    // 5. Stereo Ping-Pong Delay
                    val dL = delayBufL[delayIdx]
                    val dR = delayBufR[delayIdx]
                    delayLpL += 0.20 * (dL - delayLpL)
                    delayLpR += 0.20 * (dR - delayLpR)

                    val outL: Double
                    val outR: Double
                    if (space > 0.01) {
                        val fbL = dryL + delayLpR * feedback * width + delayLpL * feedback * (1.0 - width)
                        val fbR = dryR + delayLpL * feedback * width + delayLpR * feedback * (1.0 - width)
                        delayBufL[delayIdx] = fbL
                        delayBufR[delayIdx] = fbR
                        outL = dryL + delayLpL * wetMix
                        outR = dryR + delayLpR * wetMix
                    } else {
                        delayBufL[delayIdx] = 0.0
                        delayBufR[delayIdx] = 0.0
                        outL = dryL
                        outR = dryR
                    }
                    delayIdx = (delayIdx + 1) % delaySamples

                    val limL = fastTanh(outL * 0.78)
                    val limR = fastTanh(outR * 0.78)
                    pcm[i * 2] = (limL * Short.MAX_VALUE).roundToInt().toShort()
                    pcm[i * 2 + 1] = (limR * Short.MAX_VALUE).roundToInt().toShort()
                }

                track.write(pcm, 0, chunkFrames * 2)
            }
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            } catch (_: IllegalStateException) {
            }
        }
    }

    private fun processCommands() {
        val twoPi = 2.0 * PI
        while (true) {
            val cmd = commands.poll() ?: break
            when (cmd) {
                is SynthCmd.TriggerHarp -> {
                    val v = harpVoices[nextHarpIdx]
                    nextHarpIdx = (nextHarpIdx + 1) % harpVoices.size
                    v.active = true
                    v.phase = 0.0
                    v.phase2 = 0.0
                    v.phaseOsc2 = 0.0
                    v.phaseInc = twoPi * OmnichordTheory.midiToHz(cmd.midiNote) / sampleRate
                    v.ageSec = 0.0
                    v.decayEnv = 1.0
                    v.brightEnv = 1.0
                    val vel = cmd.velocity.toDouble()
                    v.gain = 0.55 + 0.45 * vel
                    v.brightness = 0.35 + 0.65 * vel
                    v.pan = cmd.pan.toDouble()
                    filterEnv = max(filterEnv, 0.75 + 0.25 * vel)
                }
                is SynthCmd.SetPad -> {
                    val wasPadActive = padActive
                    val useGliss = activeParams.chordGlissando && wasPadActive && cmd.midiNotes.isNotEmpty()
                    padActive = true
                    if (!useGliss) {
                        filterEnv = max(filterEnv, 0.85)
                    }
                    val noteCount = min(cmd.midiNotes.size, padVoices.size)
                    for (idx in 0 until noteCount) {
                        padTargetIncs[idx] = twoPi * OmnichordTheory.midiToHz(cmd.midiNotes[idx]) / sampleRate
                    }

                    if (!useGliss) {
                        for (idx in padVoices.indices) {
                            val p = padVoices[idx]
                            if (idx < noteCount) {
                                val newInc = padTargetIncs[idx]
                                p.active = true
                                p.targetGain = if (idx == 0) 0.9 else 0.75
                                p.targetPhaseInc = newInc
                                p.glidePhaseInc = newInc
                                p.phaseInc = newInc
                            } else {
                                p.targetGain = 0.0
                            }
                        }
                    } else {
                        for (idx in padVoices.indices) {
                            padVoiceUsed[idx] = false
                            padNoteAssigned[idx] = false
                        }

                        // 1. Bass voice glides directly to the new bass note
                        val bass = padVoices[0]
                        val bassInc = padTargetIncs[0]
                        val bassCanGlide = bass.active && bass.currentGain > 0.01 && bass.phaseInc > 0.0
                        bass.active = true
                        bass.targetGain = 0.9
                        bass.targetPhaseInc = bassInc
                        if (!bassCanGlide) {
                            bass.glidePhaseInc = bassInc
                            bass.phaseInc = bassInc
                        }
                        padVoiceUsed[0] = true
                        padNoteAssigned[0] = true

                        // 2. Greedy nearest-pitch voice leading for upper voices (handles inversions & octave folding)
                        while (true) {
                            var bestVoice = -1
                            var bestNote = -1
                            var bestDist = Double.MAX_VALUE
                            for (vIdx in 1 until padVoices.size) {
                                if (padVoiceUsed[vIdx]) continue
                                val p = padVoices[vIdx]
                                if (!p.active || p.currentGain <= 0.01 || p.phaseInc <= 0.0) continue
                                for (nIdx in 1 until noteCount) {
                                    if (padNoteAssigned[nIdx]) continue
                                    val dist = abs(ln(padTargetIncs[nIdx] / p.phaseInc))
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestVoice = vIdx
                                        bestNote = nIdx
                                    }
                                }
                            }
                            if (bestVoice < 0 || bestNote < 0) break
                            val p = padVoices[bestVoice]
                            p.active = true
                            p.targetGain = 0.75
                            p.targetPhaseInc = padTargetIncs[bestNote]
                            padVoiceUsed[bestVoice] = true
                            padNoteAssigned[bestNote] = true
                        }

                        // 3. New upper chord tones split/glide out from the nearest active voice
                        for (nIdx in 1 until noteCount) {
                            if (padNoteAssigned[nIdx]) continue
                            var freeVoice = -1
                            for (vIdx in 1 until padVoices.size) {
                                if (!padVoiceUsed[vIdx]) {
                                    freeVoice = vIdx
                                    break
                                }
                            }
                            if (freeVoice < 0) break
                            val targetInc = padTargetIncs[nIdx]
                            var startInc = targetInc
                            var nearestDist = Double.MAX_VALUE
                            for (vIdx in 1 until padVoices.size) {
                                val other = padVoices[vIdx]
                                if (vIdx == freeVoice || !other.active || other.currentGain <= 0.01 || other.phaseInc <= 0.0) continue
                                val dist = abs(ln(targetInc / other.phaseInc))
                                if (dist < nearestDist) {
                                    nearestDist = dist
                                    startInc = other.phaseInc
                                }
                            }
                            val p = padVoices[freeVoice]
                            p.active = true
                            p.targetGain = 0.75
                            p.phaseInc = startInc
                            p.glidePhaseInc = startInc
                            p.targetPhaseInc = targetInc
                            padVoiceUsed[freeVoice] = true
                            padNoteAssigned[nIdx] = true
                        }

                        // 4. Dropped upper voices merge/glide toward the nearest target tone while fading out
                        for (vIdx in 1 until padVoices.size) {
                            if (padVoiceUsed[vIdx]) continue
                            val p = padVoices[vIdx]
                            p.targetGain = 0.0
                            if (noteCount > 1 && p.active && p.currentGain > 0.01 && p.phaseInc > 0.0) {
                                var nearestTarget = padTargetIncs[1]
                                var nearestDist = Double.MAX_VALUE
                                for (nIdx in 1 until noteCount) {
                                    val dist = abs(ln(padTargetIncs[nIdx] / p.phaseInc))
                                    if (dist < nearestDist) {
                                        nearestDist = dist
                                        nearestTarget = padTargetIncs[nIdx]
                                    }
                                }
                                p.targetPhaseInc = nearestTarget
                            }
                        }
                    }
                }
                SynthCmd.ClearPad -> {
                    padActive = false
                    for (p in padVoices) {
                        p.targetGain = 0.0
                    }
                }
                is SynthCmd.UpdateParams -> {
                    activeParams = cmd.params
                }
            }
        }
    }

    private fun createTrack(bufferBytes: Int): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val builder = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferBytes)
            .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return builder.build()
    }
}
