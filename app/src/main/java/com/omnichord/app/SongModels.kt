package com.omnichord.app

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.random.Random

enum class SongPadArrangement(val label: String) {
    ORIGINAL("Original"),
    RANDOM("Random"),
    CHROMATIC("Chromatic"),
    RELATIVE_TO_TONIC("Tonic"),
    BY_QUALITY("Quality"),
    HARMONIC_TENSION("Tension"),
    HARMONIC_NEIGHBORS("Neighbours"),
    BY_COLOUR("Colour")
}

fun arrangeSongChords(
    chords: List<OmnichordChord>,
    arrangement: SongPadArrangement,
    activeChord: OmnichordChord? = null,
    shuffleSeed: Int = 0
): List<OmnichordChord> {
    if (chords.size <= 1) return chords
    return when (arrangement) {
        SongPadArrangement.ORIGINAL -> chords
        SongPadArrangement.RANDOM -> chords.shuffled(Random(shuffleSeed))
        SongPadArrangement.CHROMATIC -> chords.sortedWith(
            compareBy({ it.rootIndex }, { it.quality.ordinal })
        )
        SongPadArrangement.RELATIVE_TO_TONIC -> {
            val tonicRoot = chords.first().rootIndex
            chords.sortedWith(
                compareBy(
                    { Math.floorMod(it.rootIndex - tonicRoot, 12) },
                    { it.quality.ordinal }
                )
            )
        }
        SongPadArrangement.BY_QUALITY -> chords.sortedWith(
            compareBy({ it.quality.bank.ordinal }, { it.quality.ordinal }, { it.rootIndex })
        )
        SongPadArrangement.HARMONIC_TENSION -> chords.sortedWith(
            compareBy({ chordTensionScore(it.quality) }, { it.quality.intervals.size }, { it.rootIndex })
        )
        SongPadArrangement.HARMONIC_NEIGHBORS -> {
            val anchor = activeChord ?: chords.first()
            chords.sortedWith(
                compareBy(
                    { harmonicNeighborTier(anchor, it).ordinal },
                    { Math.floorMod(it.rootIndex - anchor.rootIndex, 12) },
                    { it.quality.ordinal }
                )
            )
        }
        SongPadArrangement.BY_COLOUR -> chords.sortedWith(
            compareBy(
                { colorHue(OmnichordTheory.COLUMN_COLORS[it.rootIndex]) },
                { it.rootIndex },
                { it.quality.ordinal }
            )
        )
    }
}

private fun chordTensionScore(quality: OmnichordQuality): Int = when (quality) {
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

private fun colorHue(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta == 0f) return 0f
    val rawHue = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    }
    return ((rawHue * 60f) + 360f) % 360f
}

data class Song(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val chords: List<OmnichordChord>
)

data class SongImportResult(
    val recognizedSongs: List<Song>,
    val errors: List<String>
)

object SongJson {
    val IMPORT_SCHEMA: String = """
{
  "${"$"}schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "array",
  "items": {
    "type": "object",
    "required": ["name", "chords"],
    "additionalProperties": false,
    "properties": {
      "name": {
        "type": "string",
        "minLength": 1
      },
      "chords": {
        "type": "array",
        "minItems": 1,
        "items": {
          "type": "string",
          "pattern": "^[A-G](#|b)?(|m|M7|maj7|m7|7|\\+|°|dim|aug|sus2|sus4|7sus4|9sus4|6|m6|6/9|add9|madd9|9|m9|maj9|11|m11|13|m\\(maj7\\)|m7b5|m7♭5|°7|dim7|7b5|7♭5|7#5|7♯5|7b9|7♭9|7#9|7♯9|7#11|7♯11|7b13|7♭13)$"
        }
      }
    }
  }
}
""".trimIndent()

    fun serializeSongs(songs: List<Song>): String {
        val arr = JSONArray()
        for (song in songs) {
            val obj = JSONObject()
            obj.put("id", song.id)
            obj.put("name", song.name)
            val chordsArr = JSONArray()
            for (chord in song.chords) {
                chordsArr.put(chord.serialize())
            }
            obj.put("chords", chordsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeSongs(raw: String): List<Song> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val chordsArr = obj.optJSONArray("chords") ?: continue
                    val chords = buildList {
                        for (j in 0 until chordsArr.length()) {
                            OmnichordChord.deserialize(chordsArr.optString(j, ""))?.let { add(it) }
                        }
                    }
                    if (chords.isNotEmpty()) {
                        val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                        add(Song(id = id, name = name, chords = chords))
                    }
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun validateImport(raw: String): SongImportResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return SongImportResult(
                recognizedSongs = emptyList(),
                errors = listOf("Paste JSON containing one or more songs to validate.")
            )
        }

        val parsed = try {
            JSONTokener(trimmed).nextValue()
        } catch (e: JSONException) {
            return SongImportResult(
                recognizedSongs = emptyList(),
                errors = listOf("Invalid JSON syntax: ${e.message ?: "could not parse JSON"}")
            )
        }

        val songsArray: JSONArray = when (parsed) {
            is JSONArray -> parsed
            is JSONObject -> {
                val inner = parsed.opt("songs")
                if (inner is JSONArray) {
                    inner
                } else {
                    return SongImportResult(
                        recognizedSongs = emptyList(),
                        errors = listOf("Expected a JSON array of songs, or an object with a \"songs\" array.")
                    )
                }
            }
            else -> {
                return SongImportResult(
                    recognizedSongs = emptyList(),
                    errors = listOf("Root JSON value must be an array of song objects.")
                )
            }
        }

        if (songsArray.length() == 0) {
            return SongImportResult(
                recognizedSongs = emptyList(),
                errors = listOf("The songs array is empty.")
            )
        }

        val recognized = mutableListOf<Song>()
        val errors = mutableListOf<String>()

        for (i in 0 until songsArray.length()) {
            val item = songsArray.opt(i)
            val label = "Song #${i + 1}"
            if (item !is JSONObject) {
                errors.add("$label: expected a JSON object with \"name\" and \"chords\".")
                continue
            }

            val rawName = item.opt("name")
            val name = (rawName as? String)?.trim() ?: ""
            if (name.isEmpty()) {
                errors.add("$label: missing or empty \"name\" string.")
            }

            val songRef = if (name.isNotEmpty()) "Song \"$name\"" else label

            val rawChords = item.opt("chords")
            if (rawChords !is JSONArray) {
                errors.add("$songRef: missing or invalid \"chords\" array.")
                continue
            }
            if (rawChords.length() == 0) {
                errors.add("$songRef: \"chords\" array cannot be empty.")
                continue
            }

            val parsedChords = mutableListOf<OmnichordChord>()
            var songHasChordError = false
            for (j in 0 until rawChords.length()) {
                val chordVal = rawChords.opt(j)
                if (chordVal !is String) {
                    errors.add("$songRef: chord #${j + 1} must be a string.")
                    songHasChordError = true
                    continue
                }
                val chord = OmnichordTheory.parseChord(chordVal)
                if (chord == null) {
                    errors.add("$songRef: unrecognized chord \"${chordVal}\" at position ${j + 1}.")
                    songHasChordError = true
                } else {
                    parsedChords.add(chord)
                }
            }

            if (name.isNotEmpty() && !songHasChordError && parsedChords.isNotEmpty()) {
                recognized.add(Song(name = name, chords = parsedChords))
            }
        }

        return SongImportResult(recognizedSongs = recognized, errors = errors)
    }
}
