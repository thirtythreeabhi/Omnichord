package com.omnichord.app

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

enum class ChordBank(val label: String) {
    CORE("Core"),
    SUS_SIX_ADD("Sus/6/Add"),
    EXTENDED("Ext"),
    ALT_DIM("Alt/Dim")
}

enum class OmnichordQuality(
    val suffix: String,
    val intervals: IntArray,
    val bank: ChordBank
) {
    // Core (classic 7)
    MAJOR("", intArrayOf(0, 4, 7), ChordBank.CORE),
    MINOR("m", intArrayOf(0, 3, 7), ChordBank.CORE),
    MAJ7("M7", intArrayOf(0, 4, 7, 11), ChordBank.CORE),
    MIN7("m7", intArrayOf(0, 3, 7, 10), ChordBank.CORE),
    DOM7("7", intArrayOf(0, 4, 7, 10), ChordBank.CORE),
    AUG("+", intArrayOf(0, 4, 8), ChordBank.CORE),
    DIM("°", intArrayOf(0, 3, 6), ChordBank.CORE),

    // Suspended, Sixth, Sixth/Ninth, Added-note
    SUS2("sus2", intArrayOf(0, 2, 7), ChordBank.SUS_SIX_ADD),
    SUS4("sus4", intArrayOf(0, 5, 7), ChordBank.SUS_SIX_ADD),
    DOM7_SUS4("7sus4", intArrayOf(0, 5, 7, 10), ChordBank.SUS_SIX_ADD),
    DOM9_SUS4("9sus4", intArrayOf(0, 5, 7, 10, 14), ChordBank.SUS_SIX_ADD),
    SIXTH("6", intArrayOf(0, 4, 7, 9), ChordBank.SUS_SIX_ADD),
    MIN6("m6", intArrayOf(0, 3, 7, 9), ChordBank.SUS_SIX_ADD),
    SIX_NINE("6/9", intArrayOf(0, 4, 7, 9, 14), ChordBank.SUS_SIX_ADD),
    ADD9("add9", intArrayOf(0, 4, 7, 14), ChordBank.SUS_SIX_ADD),
    MIN_ADD9("madd9", intArrayOf(0, 3, 7, 14), ChordBank.SUS_SIX_ADD),

    // Extended & Minor Major 7th
    DOM9("9", intArrayOf(0, 4, 7, 10, 14), ChordBank.EXTENDED),
    MIN9("m9", intArrayOf(0, 3, 7, 10, 14), ChordBank.EXTENDED),
    MAJ9("maj9", intArrayOf(0, 4, 7, 11, 14), ChordBank.EXTENDED),
    DOM11("11", intArrayOf(0, 4, 7, 10, 14, 17), ChordBank.EXTENDED),
    MIN11("m11", intArrayOf(0, 3, 7, 10, 14, 17), ChordBank.EXTENDED),
    DOM13("13", intArrayOf(0, 4, 7, 10, 14, 21), ChordBank.EXTENDED),
    MIN_MAJ7("m(maj7)", intArrayOf(0, 3, 7, 11), ChordBank.EXTENDED),

    // Half-diminished, Diminished 7th & Altered Dominant
    HALF_DIM("m7♭5", intArrayOf(0, 3, 6, 10), ChordBank.ALT_DIM),
    DIM7("°7", intArrayOf(0, 3, 6, 9), ChordBank.ALT_DIM),
    DOM7_FLAT5("7♭5", intArrayOf(0, 4, 6, 10), ChordBank.ALT_DIM),
    DOM7_SHARP5("7♯5", intArrayOf(0, 4, 8, 10), ChordBank.ALT_DIM),
    DOM7_FLAT9("7♭9", intArrayOf(0, 4, 7, 10, 13), ChordBank.ALT_DIM),
    DOM7_SHARP9("7♯9", intArrayOf(0, 4, 7, 10, 15), ChordBank.ALT_DIM),
    DOM7_SHARP11("7♯11", intArrayOf(0, 4, 7, 10, 18), ChordBank.ALT_DIM),
    DOM7_FLAT13("7♭13", intArrayOf(0, 4, 7, 10, 20), ChordBank.ALT_DIM);

    companion object {
        fun forBank(bank: ChordBank): List<OmnichordQuality> = entries.filter { it.bank == bank }
    }
}

data class OmnichordChord(
    val rootIndex: Int,
    val quality: OmnichordQuality
) {
    val label: String
        get() = "${OmnichordTheory.ROOT_NAMES[rootIndex]}${quality.suffix}"

    fun transposed(semitones: Int): OmnichordChord {
        val shiftedRoot = Math.floorMod(rootIndex + semitones, 12)
        return OmnichordChord(shiftedRoot, quality)
    }

    fun octaveShiftForTranspose(semitones: Int): Int =
        Math.floorDiv(rootIndex + semitones, 12) * 12

    fun serialize(): String = "$rootIndex:${quality.name}"

    companion object {
        fun deserialize(raw: String): OmnichordChord? {
            val parts = raw.split(':', limit = 2)
            if (parts.size != 2) return null
            val root = parts[0].toIntOrNull()?.takeIf { it in 0..11 } ?: return null
            val quality = OmnichordQuality.entries.firstOrNull { it.name == parts[1] } ?: return null
            return OmnichordChord(root, quality)
        }
    }

    fun padMidiNotes(): IntArray {
        val bass = 48 + rootIndex // C3..B3
        val root4 = 60 + rootIndex
        return intArrayOf(bass) + quality.intervals.map { root4 + it }.toIntArray()
    }

    fun strumMidiNotes(stringCount: Int = 16): IntArray {
        val baseMidi = 48 + rootIndex
        val intervals = quality.intervals
        return IntArray(stringCount) { idx ->
            val octaveOffset = (idx / intervals.size) * 12
            val interval = intervals[idx % intervals.size]
            baseMidi + octaveOffset + interval
        }
    }
}

object OmnichordTheory {
    val ROOT_NAMES = arrayOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )

    // Matches the 12-column rainbow spectrum in the reference UI
    val COLUMN_COLORS = arrayOf(
        Color(0xFF561515), // C  - Crimson
        Color(0xFF563215), // C# - Amber
        Color(0xFF525015), // D  - Olive
        Color(0xFF335215), // D# - Moss
        Color(0xFF155220), // E  - Forest
        Color(0xFF15523C), // F  - Emerald
        Color(0xFF154E56), // F# - Teal
        Color(0xFF153656), // G  - Steel Blue
        Color(0xFF151C56), // G# - Navy
        Color(0xFF361556), // A  - Purple
        Color(0xFF521550), // A# - Magenta
        Color(0xFF561534)  // B  - Wine
    )

    fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
}
