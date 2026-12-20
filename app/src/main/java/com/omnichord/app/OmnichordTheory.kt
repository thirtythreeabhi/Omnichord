package com.omnichord.app

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.random.Random

enum class ChordBank(val label: String) {
    CORE("Core"),
    SUS_SIX_ADD("Sus/6/Add"),
    EXTENDED("Ext"),
    ALT_DIM("Alt/Dim")
}

enum class BoardRootOrder(val label: String) {
    CHROMATIC("Chromatic"),
    CIRCLE_OF_FIFTHS("Fifths"),
    CIRCLE_OF_FOURTHS("Fourths"),
    RELATIVE_TO_TONIC("Tonic"),
    HARMONIC_NEIGHBORS("Neighbours"),
    RANDOM("Random")
}

enum class BoardQualityOrder(val label: String) {
    DEFAULT("Default"),
    TENSION("Tension"),
    RANDOM("Random")
}

fun rootOrderIndices(
    order: BoardRootOrder,
    tonicRoot: Int = 0,
    neighborAnchor: OmnichordChord? = null,
    shuffleSeed: Int = 0
): List<Int> = when (order) {
    BoardRootOrder.CHROMATIC -> List(12) { it }
    BoardRootOrder.CIRCLE_OF_FIFTHS -> List(12) { Math.floorMod(it * 7, 12) }
    BoardRootOrder.CIRCLE_OF_FOURTHS -> List(12) { Math.floorMod(it * 5, 12) }
    BoardRootOrder.RELATIVE_TO_TONIC -> List(12) { Math.floorMod(tonicRoot + it, 12) }
    BoardRootOrder.HARMONIC_NEIGHBORS -> {
        val anchor = neighborAnchor ?: OmnichordChord(tonicRoot, OmnichordQuality.MAJOR)
        val anchorIntervals = anchor.quality.intervals
        val isMinorKey = anchorIntervals.contains(3) && !anchorIntervals.contains(4)
        val diatonicOrder = if (isMinorKey) {
            listOf(0, 5, 7, 3, 8, 10)
        } else {
            listOf(0, 5, 7, 9, 2, 4)
        }
        val diatonicRank = buildMap {
            diatonicOrder.forEachIndexed { idx, interval -> put(interval, idx) }
        }
        (0..11).sortedWith(
            compareBy(
                { root ->
                    val interval = Math.floorMod(root - anchor.rootIndex, 12)
                    diatonicRank[interval] ?: (100 + interval)
                },
                { root -> Math.floorMod(root - anchor.rootIndex, 12) }
            )
        )
    }
    BoardRootOrder.RANDOM -> (0..11).toList().shuffled(Random(shuffleSeed))
}

fun arrangeQualities(
    qualities: List<OmnichordQuality>,
    order: BoardQualityOrder,
    shuffleSeed: Int = 0
): List<OmnichordQuality> {
    if (qualities.size <= 1) return qualities
    return when (order) {
        BoardQualityOrder.DEFAULT -> qualities
        BoardQualityOrder.TENSION -> qualities.sortedWith(
            compareBy({ chordTensionScore(it) }, { it.intervals.size }, { it.ordinal })
        )
        BoardQualityOrder.RANDOM -> qualities.shuffled(Random(shuffleSeed))
    }
}

fun chordTensionScore(quality: OmnichordQuality): Int = when (quality) {
    // Open / consonant triads
    OmnichordQuality.MAJOR -> 0
    OmnichordQuality.MINOR -> 1
    // Suspended & sixth / add9
    OmnichordQuality.SUS2 -> 2
    OmnichordQuality.SUS4 -> 3
    OmnichordQuality.SIXTH -> 4
    OmnichordQuality.MIN6 -> 5
    OmnichordQuality.ADD9 -> 6
    OmnichordQuality.MIN_ADD9 -> 7
    OmnichordQuality.SIX_NINE -> 8
    // Mild sevenths & suspended sevenths
    OmnichordQuality.MAJ7 -> 9
    OmnichordQuality.MIN7 -> 10
    OmnichordQuality.DOM7_SUS4 -> 11
    OmnichordQuality.DOM9_SUS4 -> 12
    // Dominant & extended
    OmnichordQuality.DOM7 -> 13
    OmnichordQuality.MAJ9 -> 14
    OmnichordQuality.MIN9 -> 15
    OmnichordQuality.DOM9 -> 16
    OmnichordQuality.MIN11 -> 17
    OmnichordQuality.DOM11 -> 18
    OmnichordQuality.DOM13 -> 19
    OmnichordQuality.MIN_MAJ7 -> 20
    // Diminished, augmented & altered dominants
    OmnichordQuality.AUG -> 21
    OmnichordQuality.DIM -> 22
    OmnichordQuality.HALF_DIM -> 23
    OmnichordQuality.DIM7 -> 24
    OmnichordQuality.DOM7_FLAT5 -> 25
    OmnichordQuality.DOM7_SHARP5 -> 26
    OmnichordQuality.DOM7_FLAT9 -> 27
    OmnichordQuality.DOM7_SHARP9 -> 28
    OmnichordQuality.DOM7_SHARP11 -> 29
    OmnichordQuality.DOM7_FLAT13 -> 30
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

    fun padMidiNotes(closeVoicing: Boolean = true): IntArray {
        return if (closeVoicing) {
            val bass = 45 + Math.floorMod(rootIndex + 3, 12) // A2..G#3
            val upper = quality.intervals
                .map { 60 + Math.floorMod(rootIndex + it, 12) } // C4..B4
                .distinct()
                .sorted()
                .toIntArray()
            intArrayOf(bass) + upper
        } else {
            val bass = 48 + rootIndex // C3..B3
            val root4 = 60 + rootIndex
            intArrayOf(bass) + quality.intervals.map { root4 + it }.toIntArray()
        }
    }

    fun strumMidiNotes(stringCount: Int = 16, closeVoicing: Boolean = true): IntArray {
        val intervals = if (closeVoicing) {
            quality.intervals
                .map { Math.floorMod(rootIndex + it, 12) }
                .distinct()
                .sorted()
                .toIntArray()
        } else {
            quality.intervals
        }
        val baseMidi = if (closeVoicing) 48 else 48 + rootIndex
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

    fun parseChord(raw: String): OmnichordChord? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val first = trimmed[0].uppercaseChar()
        val baseRoot = when (first) {
            'C' -> 0
            'D' -> 2
            'E' -> 4
            'F' -> 5
            'G' -> 7
            'A' -> 9
            'B' -> 11
            else -> return null
        }

        var idx = 1
        var accidental = 0
        if (idx < trimmed.length) {
            when (trimmed[idx]) {
                '#', '♯' -> {
                    accidental = 1
                    idx++
                }
                'b', '♭' -> {
                    accidental = -1
                    idx++
                }
            }
        }

        val rootIndex = Math.floorMod(baseRoot + accidental, 12)
        val rawSuffix = trimmed.substring(idx).trim()
            .replace('♭', 'b')
            .replace('♯', '#')

        val quality = QUALITY_ALIASES[rawSuffix]
            ?: OmnichordQuality.entries.firstOrNull {
                it.suffix.replace('♭', 'b').replace('♯', '#') == rawSuffix
            }
            ?: return null

        return OmnichordChord(rootIndex, quality)
    }

    private val QUALITY_ALIASES: Map<String, OmnichordQuality> = mapOf(
        "" to OmnichordQuality.MAJOR,
        "maj" to OmnichordQuality.MAJOR,
        "M" to OmnichordQuality.MAJOR,
        "m" to OmnichordQuality.MINOR,
        "min" to OmnichordQuality.MINOR,
        "M7" to OmnichordQuality.MAJ7,
        "maj7" to OmnichordQuality.MAJ7,
        "Δ" to OmnichordQuality.MAJ7,
        "Δ7" to OmnichordQuality.MAJ7,
        "m7" to OmnichordQuality.MIN7,
        "min7" to OmnichordQuality.MIN7,
        "-7" to OmnichordQuality.MIN7,
        "7" to OmnichordQuality.DOM7,
        "+" to OmnichordQuality.AUG,
        "aug" to OmnichordQuality.AUG,
        "°" to OmnichordQuality.DIM,
        "dim" to OmnichordQuality.DIM,
        "o" to OmnichordQuality.DIM,
        "sus2" to OmnichordQuality.SUS2,
        "sus4" to OmnichordQuality.SUS4,
        "7sus4" to OmnichordQuality.DOM7_SUS4,
        "9sus4" to OmnichordQuality.DOM9_SUS4,
        "6" to OmnichordQuality.SIXTH,
        "m6" to OmnichordQuality.MIN6,
        "min6" to OmnichordQuality.MIN6,
        "6/9" to OmnichordQuality.SIX_NINE,
        "add9" to OmnichordQuality.ADD9,
        "madd9" to OmnichordQuality.MIN_ADD9,
        "minadd9" to OmnichordQuality.MIN_ADD9,
        "9" to OmnichordQuality.DOM9,
        "m9" to OmnichordQuality.MIN9,
        "min9" to OmnichordQuality.MIN9,
        "maj9" to OmnichordQuality.MAJ9,
        "M9" to OmnichordQuality.MAJ9,
        "11" to OmnichordQuality.DOM11,
        "m11" to OmnichordQuality.MIN11,
        "min11" to OmnichordQuality.MIN11,
        "13" to OmnichordQuality.DOM13,
        "m(maj7)" to OmnichordQuality.MIN_MAJ7,
        "mMaj7" to OmnichordQuality.MIN_MAJ7,
        "mM7" to OmnichordQuality.MIN_MAJ7,
        "minmaj7" to OmnichordQuality.MIN_MAJ7,
        "m7b5" to OmnichordQuality.HALF_DIM,
        "ø" to OmnichordQuality.HALF_DIM,
        "ø7" to OmnichordQuality.HALF_DIM,
        "°7" to OmnichordQuality.DIM7,
        "dim7" to OmnichordQuality.DIM7,
        "o7" to OmnichordQuality.DIM7,
        "7b5" to OmnichordQuality.DOM7_FLAT5,
        "7#5" to OmnichordQuality.DOM7_SHARP5,
        "7+" to OmnichordQuality.DOM7_SHARP5,
        "7b9" to OmnichordQuality.DOM7_FLAT9,
        "7#9" to OmnichordQuality.DOM7_SHARP9,
        "7#11" to OmnichordQuality.DOM7_SHARP11,
        "7b13" to OmnichordQuality.DOM7_FLAT13
    )
}

enum class NeighborTier {
    ACTIVE,
    DIATONIC,
    COLOR,
    OUTSIDE
}

/**
 * Classifies how closely [candidate] relates harmonically to [active]:
 * - ACTIVE: the exact same chord
 * - DIATONIC: core diatonic chord in the implied major or minor key
 * - COLOR: same root extension/alteration, diatonic 7th/sus/add, or >= 2 shared pitch classes
 * - OUTSIDE: unrelated chord
 */
fun harmonicNeighborTier(active: OmnichordChord, candidate: OmnichordChord): NeighborTier {
    if (active == candidate) return NeighborTier.ACTIVE

    val intervalFromRoot = Math.floorMod(candidate.rootIndex - active.rootIndex, 12)
    val activeIntervals = active.quality.intervals
    val isMinorKey = activeIntervals.contains(3) && !activeIntervals.contains(4)

    val isDiatonicTriad = if (isMinorKey) {
        when (intervalFromRoot) {
            3, 8, 10 -> candidate.quality == OmnichordQuality.MAJOR
            5, 7 -> candidate.quality == OmnichordQuality.MINOR
            else -> false
        } || (intervalFromRoot == 7 && candidate.quality == OmnichordQuality.MAJOR) // harmonic minor V
    } else {
        when (intervalFromRoot) {
            5, 7 -> candidate.quality == OmnichordQuality.MAJOR
            2, 4, 9 -> candidate.quality == OmnichordQuality.MINOR
            else -> false
        }
    }
    if (isDiatonicTriad) return NeighborTier.DIATONIC

    // Shared root (any extension/quality variation on the same bass)
    if (intervalFromRoot == 0) return NeighborTier.COLOR

    // Diatonic roots with 7th / sus / add / extended qualities
    val diatonicRoots = if (isMinorKey) setOf(0, 3, 5, 7, 8, 10) else setOf(0, 2, 4, 5, 7, 9)
    if (intervalFromRoot in diatonicRoots) {
        val q = candidate.quality
        if (q == OmnichordQuality.MAJ7 ||
            q == OmnichordQuality.MIN7 ||
            q == OmnichordQuality.DOM7 ||
            q == OmnichordQuality.SUS2 ||
            q == OmnichordQuality.SUS4 ||
            q == OmnichordQuality.DOM7_SUS4 ||
            q == OmnichordQuality.ADD9 ||
            q == OmnichordQuality.MIN_ADD9
        ) {
            return NeighborTier.COLOR
        }
    }

    // Shared pitch classes fallback (smooth voice leading)
    val activeNotes = activeIntervals.map { Math.floorMod(active.rootIndex + it, 12) }.toSet()
    val candidateNotes = candidate.quality.intervals.map { Math.floorMod(candidate.rootIndex + it, 12) }
    var shared = 0
    for (n in candidateNotes) {
        if (n in activeNotes) shared++
    }
    if (shared >= 2) return NeighborTier.COLOR

    return NeighborTier.OUTSIDE
}
