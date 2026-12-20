package com.omnichord.app

enum class SynthWaveform(val label: String) {
    SINE("Sine"),
    TRIANGLE("Triangle"),
    WARM_FM("Warm FM"),
    ORGAN("Organ")
}

enum class FilterMode(val label: String) {
    LP("LP"),
    BP("BP"),
    HP("HP")
}

enum class LfoTarget(val label: String) {
    PITCH("Pitch"),
    FILTER("Filter"),
    AMP("Amp")
}

enum class Osc2Interval(val label: String, val semitones: Int) {
    UNISON("0", 0),
    FIFTH("+7", 7),
    OCTAVE("+12", 12)
}

enum class RhythmPattern(val label: String) {
    OFF("Off"),
    EIGHT_BEAT("8-Beat"),
    WALTZ("Waltz"),
    BOSSA("Bossa")
}

data class SynthParams(
    val waveform: SynthWaveform = SynthWaveform.SINE,
    val osc2Mix: Float = 0.0f,          // 0..1
    val osc2Interval: Osc2Interval = Osc2Interval.OCTAVE,
    val attackMs: Float = 26f,          // 4..120 ms
    val decaySec: Float = 1.8f,         // 0.3..3.5 s
    val warmth: Float = 0.76f,          // 0..1 (higher = warmer / lower cutoff)
    val resonance: Float = 0.15f,       // 0..0.85
    val filterMode: FilterMode = FilterMode.LP,
    val filterEnvAmt: Float = 0.0f,     // 0..1
    val brightness: Float = 0.45f,      // 0..1 (harmonic sustain)
    val pluckClick: Float = 0.12f,      // 0..1 (exciter transient)
    val shimmer: Float = 0.32f,         // 0..1 (detune chorus)
    val space: Float = 0.42f,           // 0..1 (stereo ping-pong delay)
    val stereoWidth: Float = 0.65f,     // 0..1 (string pan + delay spread)
    val padBlend: Float = 0.55f,        // 0..1
    val padRelease: Float = 0.50f,      // 0..1 (slow release tail)
    val subBass: Float = 0.25f,         // 0..1 (octave-below pad root)
    val vibratoRateHz: Float = 4.2f,    // 0.5..8.0 Hz
    val vibratoDepth: Float = 0.15f,    // 0..1
    val lfoTarget: LfoTarget = LfoTarget.PITCH,
    val harpOctave: Int = 0,            // -1, 0, +1
    val fineTuneCents: Float = 0f,      // -50..+50 cents
    val rhythmPattern: RhythmPattern = RhythmPattern.OFF,
    val bpm: Int = 104,                 // 60..160
    val chordGlissando: Boolean = true, // smooth glide between chords
    val closeVoicing: Boolean = true    // fold chord tones into a consistent octave
)

enum class SynthPreset(val label: String, val params: SynthParams) {
    SOFT_FELT(
        "Soft Felt",
        SynthParams(
            waveform = SynthWaveform.SINE,
            attackMs = 28f,
            decaySec = 1.9f,
            warmth = 0.78f,
            resonance = 0.12f,
            brightness = 0.35f,
            pluckClick = 0.08f,
            shimmer = 0.32f,
            space = 0.44f,
            stereoWidth = 0.65f,
            padBlend = 0.55f,
            padRelease = 0.55f,
            subBass = 0.28f,
            vibratoRateHz = 4.0f,
            vibratoDepth = 0.14f
        )
    ),
    CLASSIC_OMNI(
        "Classic",
        SynthParams(
            waveform = SynthWaveform.WARM_FM,
            attackMs = 16f,
            decaySec = 1.6f,
            warmth = 0.60f,
            resonance = 0.22f,
            brightness = 0.55f,
            pluckClick = 0.22f,
            shimmer = 0.35f,
            space = 0.32f,
            stereoWidth = 0.60f,
            padBlend = 0.55f,
            padRelease = 0.42f,
            subBass = 0.20f,
            vibratoRateHz = 4.8f,
            vibratoDepth = 0.20f
        )
    ),
    MUSIC_BOX(
        "Music Box",
        SynthParams(
            waveform = SynthWaveform.TRIANGLE,
            osc2Mix = 0.25f,
            osc2Interval = Osc2Interval.OCTAVE,
            attackMs = 7f,
            decaySec = 1.15f,
            warmth = 0.38f,
            resonance = 0.28f,
            brightness = 0.72f,
            pluckClick = 0.45f,
            shimmer = 0.22f,
            space = 0.42f,
            stereoWidth = 0.75f,
            padBlend = 0.32f,
            padRelease = 0.30f,
            subBass = 0.0f,
            vibratoRateHz = 3.5f,
            vibratoDepth = 0.08f,
            harpOctave = 1
        )
    ),
    DREAM_PAD(
        "Dream",
        SynthParams(
            waveform = SynthWaveform.SINE,
            osc2Mix = 0.30f,
            osc2Interval = Osc2Interval.FIFTH,
            attackMs = 56f,
            decaySec = 2.8f,
            warmth = 0.84f,
            resonance = 0.18f,
            filterEnvAmt = 0.25f,
            brightness = 0.48f,
            pluckClick = 0.0f,
            shimmer = 0.68f,
            space = 0.70f,
            stereoWidth = 0.90f,
            padBlend = 0.78f,
            padRelease = 0.85f,
            subBass = 0.45f,
            vibratoRateHz = 3.2f,
            vibratoDepth = 0.32f
        )
    ),
    RETRO_ORGAN(
        "Organ",
        SynthParams(
            waveform = SynthWaveform.ORGAN,
            osc2Mix = 0.35f,
            osc2Interval = Osc2Interval.OCTAVE,
            attackMs = 14f,
            decaySec = 1.25f,
            warmth = 0.54f,
            resonance = 0.24f,
            brightness = 0.60f,
            pluckClick = 0.20f,
            shimmer = 0.42f,
            space = 0.25f,
            stereoWidth = 0.50f,
            padBlend = 0.68f,
            padRelease = 0.35f,
            subBass = 0.35f,
            vibratoRateHz = 5.4f,
            vibratoDepth = 0.28f
        )
    ),
    CUSTOM("Custom", SynthParams())
}
