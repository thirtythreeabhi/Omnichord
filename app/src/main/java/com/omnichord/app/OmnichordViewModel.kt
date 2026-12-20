package com.omnichord.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class AppScreen {
    OMNICHORD,
    CHALLENGE
}

enum class HandsfreeMode(val label: String) {
    IN_KEY("In Key"),
    DRIFT("Drift"),
    SONG("Song");

    fun next(): HandsfreeMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class HandsfreePace(val label: String, val holdMs: Long) {
    SLOW("Slow", 6000L),
    MEDIUM("Med", 3800L),
    FAST("Fast", 2200L);

    fun next(): HandsfreePace {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class HandsfreeTimer(val label: String, val durationMs: Long?) {
    OFF("Timer Off", null),
    FIVE_MIN("5m", 5 * 60_000L),
    TEN_MIN("10m", 10 * 60_000L),
    FIFTEEN_MIN("15m", 15 * 60_000L),
    THIRTY_MIN("30m", 30 * 60_000L);

    fun next(): HandsfreeTimer {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class ChallengeTopic(val label: String) {
    OSC_WAVE("Osc & Wave"),
    FILTER_ENV("Filter & Sweep"),
    MOD_SPACE("Mod & Space"),
    FULL_MIX("Full Blind")
}

enum class AuditionPhrase(val label: String) {
    CHORD("Chord"),
    LEAD("Lead"),
    BASS("Bass")
}

data class ParamMatchItem(
    val name: String,
    val accuracyPct: Int,
    val hint: String
)

data class ChallengeState(
    val topic: ChallengeTopic = ChallengeTopic.OSC_WAVE,
    val phrase: AuditionPhrase = AuditionPhrase.CHORD,
    val targetParams: SynthParams = SynthParams(),
    val userParams: SynthParams = SynthParams(),
    val playbackMode: String? = null, // "TARGET", "YOURS", or null
    val matchScore: Int? = null,
    val breakdown: List<ParamMatchItem> = emptyList(),
    val revealed: Boolean = false,
    val streak: Int = 0
)

data class OmnichordUiState(
    val currentScreen: AppScreen = AppScreen.OMNICHORD,
    val activeChord: OmnichordChord = OmnichordChord(0, OmnichordQuality.MAJOR),
    val pressedChord: OmnichordChord? = null,
    val padPlaying: Boolean = false,
    val latchMode: Boolean = true,
    val padEnabled: Boolean = true,
    val harpFirst: Boolean = false,
    val showStrum: Boolean = true,
    val showHarmonicNeighbors: Boolean = false,
    val lockedNeighborAnchor: OmnichordChord? = null,
    val boardRootOrder: BoardRootOrder = BoardRootOrder.CHROMATIC,
    val boardTonicRoot: Int = 0,
    val boardNeighborAnchor: OmnichordChord? = null,
    val boardRootShuffleSeed: Int = 0,
    val boardQualityOrder: BoardQualityOrder = BoardQualityOrder.DEFAULT,
    val boardQualityShuffleSeed: Int = 0,
    val visibleQualities: List<OmnichordQuality> = OmnichordQuality.forBank(ChordBank.CORE),
    val showChordTypesSheet: Boolean = false,
    val selectedChords: Set<OmnichordChord> = emptySet(),
    val showSelectedOnly: Boolean = false,
    val isSelectingChords: Boolean = false,
    val songs: List<Song> = emptyList(),
    val songPlayCounts: Map<String, Int> = emptyMap(),
    val activeSong: Song? = null,
    val showSongFullBoard: Boolean = false,
    val songPadArrangement: SongPadArrangement = SongPadArrangement.ORIGINAL,
    val songPadShuffleSeed: Int = 0,
    val songPadNeighborAnchor: OmnichordChord? = null,
    val activeSongPadIndex: Int? = null,
    val pressedSongPadIndex: Int? = null,
    val showSongsSheet: Boolean = false,
    val showSongEditor: Boolean = false,
    val editingSongId: String? = null,
    val draftSongName: String = "",
    val draftSongChords: List<OmnichordChord> = emptyList(),
    val isPickingSongChords: Boolean = false,
    val showImportSongsSheet: Boolean = false,
    val selectedPreset: SynthPreset = SynthPreset.SOFT_FELT,
    val synthParams: SynthParams = SynthPreset.SOFT_FELT.params,
    val transposeSemitones: Int = 0,
    val showSoundSheet: Boolean = false,
    val challenge: ChallengeState = ChallengeState(),
    val handsfreeActive: Boolean = false,
    val handsfreeMode: HandsfreeMode = HandsfreeMode.IN_KEY,
    val handsfreePace: HandsfreePace = HandsfreePace.MEDIUM,
    val handsfreeStrum: Boolean = true,
    val handsfreeAnchorChord: OmnichordChord? = null,
    val handsfreeTimer: HandsfreeTimer = HandsfreeTimer.OFF,
    val handsfreeRemainingSec: Int? = null
)

class OmnichordViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("omnichord_prefs", Context.MODE_PRIVATE)
    private val synth = OmnichordSynth()
    private var auditionJob: Job? = null
    private var handsfreeJob: Job? = null
    private var handsfreeTimerJob: Job? = null

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<OmnichordUiState> = _uiState.asStateFlow()

    init {
        synth.start()
        synth.setParams(_uiState.value.synthParams)
        generateNewChallenge(ChallengeTopic.OSC_WAVE, keepStreak = true)
    }

    override fun onCleared() {
        super.onCleared()
        auditionJob?.cancel()
        handsfreeJob?.cancel()
        handsfreeTimerJob?.cancel()
        synth.stop()
    }

    fun onPauseApp() {
        auditionJob?.cancel()
        _uiState.update {
            it.copy(
                padPlaying = false,
                pressedChord = null,
                challenge = it.challenge.copy(playbackMode = null)
            )
        }
        synth.clearPad()
    }

    // --- Navigation ---
    fun onNavigate(screen: AppScreen) {
        if (_uiState.value.currentScreen == screen) return
        auditionJob?.cancel()
        synth.clearPad()
        if (screen == AppScreen.CHALLENGE) {
            _uiState.update {
                it.copy(
                    currentScreen = screen,
                    padPlaying = false,
                    pressedChord = null,
                    showSoundSheet = false,
                    challenge = it.challenge.copy(playbackMode = null)
                )
            }
            synth.setParams(_uiState.value.challenge.userParams)
        } else {
            _uiState.update {
                it.copy(
                    currentScreen = screen,
                    challenge = it.challenge.copy(playbackMode = null)
                )
            }
            synth.setParams(_uiState.value.synthParams)
        }
    }

    // --- Omnichord Play Controls ---
    fun onSelectChord(chord: OmnichordChord, isInitialTap: Boolean) {
        if (_uiState.value.handsfreeActive) {
            stopHandsfree()
        }
        val current = _uiState.value
        if (isInitialTap && current.latchMode && current.padPlaying &&
            current.activeChord == chord && current.activeSongPadIndex == null
        ) {
            _uiState.update { it.copy(pressedChord = chord, padPlaying = false, pressedSongPadIndex = null) }
            synth.clearPad()
        } else {
            val shouldPlayPad = current.padEnabled
            _uiState.update {
                it.copy(
                    activeChord = chord,
                    pressedChord = chord,
                    activeSongPadIndex = null,
                    pressedSongPadIndex = null,
                    padPlaying = shouldPlayPad
                )
            }
            if (shouldPlayPad) {
                synth.setPad(shiftedPadNotes(chord, current.transposeSemitones))
            }
        }
    }

    fun onReleaseChord() {
        val current = _uiState.value
        if (!current.latchMode) {
            _uiState.update { it.copy(pressedChord = null, pressedSongPadIndex = null, padPlaying = false) }
            synth.clearPad()
        } else {
            _uiState.update { it.copy(pressedChord = null, pressedSongPadIndex = null) }
        }
    }

    fun onTriggerString(midiNote: Int, velocity: Float, pan: Float = 0f) {
        val shifted = (midiNote + _uiState.value.transposeSemitones).coerceIn(24, 108)
        synth.triggerString(shifted, velocity, pan)
    }

    fun onAuditionChord(chord: OmnichordChord) {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                activeChord = chord,
                activeSongPadIndex = null,
                padPlaying = current.padEnabled
            )
        }
        if (current.padEnabled) {
            synth.setPad(shiftedPadNotes(chord, current.transposeSemitones))
        }
    }

    fun onSetTranspose(semitones: Int) {
        val clamped = semitones.coerceIn(-12, 12)
        val current = _uiState.value
        if (clamped == current.transposeSemitones) return
        _uiState.update { it.copy(transposeSemitones = clamped) }
        if (current.padPlaying && current.padEnabled) {
            synth.setPad(shiftedPadNotes(current.activeChord, clamped))
        }
        prefs.edit().putInt(KEY_TRANSPOSE, clamped).apply()
    }

    fun onToggleLatch() {
        val nextLatch = !_uiState.value.latchMode
        val stopPad = !nextLatch && _uiState.value.padPlaying
        _uiState.update {
            it.copy(
                latchMode = nextLatch,
                padPlaying = if (stopPad) false else it.padPlaying
            )
        }
        if (stopPad) synth.clearPad()
        prefs.edit().putBoolean(KEY_LATCH, nextLatch).apply()
    }

    fun onTogglePad() {
        val current = _uiState.value
        val nextPad = !current.padEnabled
        if (!nextPad) {
            _uiState.update { it.copy(padEnabled = false, padPlaying = false) }
            synth.clearPad()
        } else {
            val shouldStart = current.latchMode
            _uiState.update { it.copy(padEnabled = true, padPlaying = shouldStart) }
            if (shouldStart) {
                synth.setPad(shiftedPadNotes(current.activeChord, current.transposeSemitones))
            }
        }
        prefs.edit().putBoolean(KEY_PAD, nextPad).apply()
    }

    fun onToggleFlip() {
        val nextFlip = !_uiState.value.harpFirst
        _uiState.update { it.copy(harpFirst = nextFlip) }
        prefs.edit().putBoolean(KEY_FLIP, nextFlip).apply()
    }

    fun onToggleStrum() {
        val nextStrum = !_uiState.value.showStrum
        _uiState.update { it.copy(showStrum = nextStrum) }
        prefs.edit().putBoolean(KEY_SHOW_STRUM, nextStrum).apply()
    }

    fun onToggleHarmonicNeighbors() {
        val next = !_uiState.value.showHarmonicNeighbors
        _uiState.update {
            it.copy(
                showHarmonicNeighbors = next,
                lockedNeighborAnchor = if (next) it.lockedNeighborAnchor else null
            )
        }
        prefs.edit().putBoolean(KEY_SHOW_NEIGHBORS, next).apply()
    }

    fun onToggleNeighborLock() {
        _uiState.update { state ->
            val nextAnchor = if (state.lockedNeighborAnchor == null) state.activeChord else null
            state.copy(lockedNeighborAnchor = nextAnchor)
        }
    }

    fun onSelectBoardRootOrder(order: BoardRootOrder) {
        _uiState.update { state ->
            val nextTonic = if (order == BoardRootOrder.RELATIVE_TO_TONIC) {
                state.activeChord.rootIndex
            } else {
                state.boardTonicRoot
            }
            val nextAnchor = if (order == BoardRootOrder.HARMONIC_NEIGHBORS) {
                state.activeChord
            } else {
                state.boardNeighborAnchor
            }
            val nextSeed = if (order == BoardRootOrder.RANDOM) {
                state.boardRootShuffleSeed + 1
            } else {
                state.boardRootShuffleSeed
            }
            state.copy(
                boardRootOrder = order,
                boardTonicRoot = nextTonic,
                boardNeighborAnchor = nextAnchor,
                boardRootShuffleSeed = nextSeed
            )
        }
    }

    fun onSelectBoardQualityOrder(order: BoardQualityOrder) {
        _uiState.update { state ->
            val nextSeed = if (order == BoardQualityOrder.RANDOM) {
                state.boardQualityShuffleSeed + 1
            } else {
                state.boardQualityShuffleSeed
            }
            state.copy(
                boardQualityOrder = order,
                boardQualityShuffleSeed = nextSeed
            )
        }
    }

    fun onOpenChordTypesSheet() {
        _uiState.update { it.copy(showChordTypesSheet = true) }
    }

    fun onDismissChordTypesSheet() {
        _uiState.update { it.copy(showChordTypesSheet = false) }
    }

    fun onToggleQualityVisibility(quality: OmnichordQuality) {
        val current = _uiState.value.visibleQualities.toMutableSet()
        if (current.contains(quality)) {
            if (current.size <= 1) return // Keep at least 1 chord type visible
            current.remove(quality)
        } else {
            current.add(quality)
        }
        val ordered = OmnichordQuality.entries.filter { it in current }
        _uiState.update { it.copy(visibleQualities = ordered, showSelectedOnly = false) }
        saveVisibleQualities(ordered)
        prefs.edit().putBoolean(KEY_SHOW_SELECTED_ONLY, false).apply()
    }

    fun onSetVisibleQualities(qualities: List<OmnichordQuality>) {
        if (qualities.isEmpty()) return
        val ordered = OmnichordQuality.entries.filter { it in qualities }
        _uiState.update { it.copy(visibleQualities = ordered, showSelectedOnly = false) }
        saveVisibleQualities(ordered)
        prefs.edit().putBoolean(KEY_SHOW_SELECTED_ONLY, false).apply()
    }

    fun onToggleChordSelectionMode() {
        val current = _uiState.value
        val nextSelecting = !current.isSelectingChords
        val nextShowSelected = if (!nextSelecting && current.selectedChords.isEmpty()) false else current.showSelectedOnly
        _uiState.update {
            it.copy(
                isSelectingChords = nextSelecting,
                showSelectedOnly = nextShowSelected
            )
        }
        if (nextShowSelected != current.showSelectedOnly) {
            prefs.edit().putBoolean(KEY_SHOW_SELECTED_ONLY, nextShowSelected).apply()
        }
    }

    fun onToggleChordInSelection(baseChord: OmnichordChord) {
        val current = _uiState.value.selectedChords
        val updated = LinkedHashSet(current)
        if (!updated.add(baseChord)) {
            updated.remove(baseChord)
        }
        _uiState.update { it.copy(selectedChords = updated) }
        saveSelectedChords(updated)
    }

    fun onClearSelectedChords() {
        _uiState.update {
            it.copy(
                selectedChords = emptySet(),
                showSelectedOnly = false
            )
        }
        prefs.edit()
            .putString(KEY_SELECTED_CHORDS, "")
            .putBoolean(KEY_SHOW_SELECTED_ONLY, false)
            .apply()
    }

    fun onToggleShowSelectedOnly() {
        val current = _uiState.value
        if (!current.showSelectedOnly && current.selectedChords.isEmpty()) {
            _uiState.update { it.copy(isSelectingChords = true) }
            return
        }
        val nextShow = !current.showSelectedOnly
        _uiState.update {
            it.copy(
                showSelectedOnly = nextShow,
                isSelectingChords = if (nextShow) false else it.isSelectingChords
            )
        }
        prefs.edit().putBoolean(KEY_SHOW_SELECTED_ONLY, nextShow).apply()
    }

    fun onMute() {
        stopHandsfree()
        _uiState.update { it.copy(padPlaying = false) }
        synth.clearPad()
    }

    // --- Handsfree Auto-Jam ---
    fun onToggleHandsfree() {
        if (_uiState.value.handsfreeActive) {
            stopHandsfree()
            _uiState.update { it.copy(padPlaying = false) }
            synth.clearPad()
        } else {
            val anchor = _uiState.value.activeChord
            val defaultMode = if (_uiState.value.activeSong != null) {
                HandsfreeMode.SONG
            } else {
                _uiState.value.handsfreeMode
            }
            _uiState.update {
                it.copy(
                    handsfreeActive = true,
                    handsfreeMode = defaultMode,
                    handsfreeAnchorChord = anchor
                )
            }
            startHandsfreeLoop()
            startHandsfreeTimer()
        }
    }

    fun onCycleHandsfreeMode() {
        _uiState.update { state ->
            var next = state.handsfreeMode.next()
            if (next == HandsfreeMode.SONG && state.activeSong == null) {
                next = next.next()
            }
            val anchor = if (next == HandsfreeMode.IN_KEY) state.activeChord else state.handsfreeAnchorChord
            state.copy(handsfreeMode = next, handsfreeAnchorChord = anchor)
        }
    }

    fun onCycleHandsfreePace() {
        _uiState.update { it.copy(handsfreePace = it.handsfreePace.next()) }
    }

    fun onToggleHandsfreeStrum() {
        _uiState.update { it.copy(handsfreeStrum = !it.handsfreeStrum) }
    }

    fun onCycleHandsfreeTimer() {
        _uiState.update { it.copy(handsfreeTimer = it.handsfreeTimer.next()) }
        if (_uiState.value.handsfreeActive) {
            startHandsfreeTimer()
        }
    }

    private fun startHandsfreeTimer() {
        handsfreeTimerJob?.cancel()
        handsfreeTimerJob = null
        val durationMs = _uiState.value.handsfreeTimer.durationMs
        if (durationMs == null) {
            _uiState.update { it.copy(handsfreeRemainingSec = null) }
            return
        }
        val endElapsedMs = SystemClock.elapsedRealtime() + durationMs
        handsfreeTimerJob = viewModelScope.launch {
            while (_uiState.value.handsfreeActive) {
                val remainingMs = endElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    stopHandsfree()
                    _uiState.update { it.copy(padPlaying = false) }
                    synth.clearPad()
                    break
                }
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                _uiState.update { it.copy(handsfreeRemainingSec = remainingSec) }
                delay(1000L.coerceAtMost(remainingMs))
            }
        }
    }

    private fun stopHandsfree() {
        handsfreeJob?.cancel()
        handsfreeJob = null
        handsfreeTimerJob?.cancel()
        handsfreeTimerJob = null
        _uiState.update { it.copy(handsfreeActive = false, handsfreeRemainingSec = null) }
    }

    private fun startHandsfreeLoop() {
        handsfreeJob?.cancel()
        handsfreeJob = viewModelScope.launch {
            while (_uiState.value.handsfreeActive) {
                val state = _uiState.value
                val chord = pickNextHandsfreeChord(state)
                _uiState.update {
                    it.copy(
                        activeChord = chord,
                        pressedChord = null,
                        activeSongPadIndex = null,
                        pressedSongPadIndex = null,
                        padPlaying = it.padEnabled
                    )
                }
                if (state.padEnabled) {
                    synth.setPad(shiftedPadNotes(chord, state.transposeSemitones))
                }
                if (state.handsfreeStrum) {
                    launch {
                        val notes = chord.strumMidiNotes(
                            stringCount = 12,
                            closeVoicing = state.synthParams.closeVoicing
                        )
                        val count = 6
                        val startIdx = 2
                        for (i in 0 until count) {
                            if (!_uiState.value.handsfreeActive) break
                            val midi = (notes[(startIdx + i).coerceIn(0, notes.lastIndex)] +
                                state.transposeSemitones).coerceIn(24, 108)
                            val pan = ((i.toFloat() / (count - 1)) * 2f - 1f) * 0.6f
                            synth.triggerString(midi, velocity = 0.34f + i * 0.03f, pan = pan)
                            delay(95L)
                        }
                    }
                }
                delay(_uiState.value.handsfreePace.holdMs)
            }
        }
    }

    private fun pickNextHandsfreeChord(state: OmnichordUiState): OmnichordChord {
        val current = state.activeChord
        val activeSong = state.activeSong
        if (state.handsfreeMode == HandsfreeMode.SONG && activeSong != null && activeSong.chords.isNotEmpty()) {
            val pool = activeSong.chords.distinct()
            if (pool.size <= 1) return pool.first()
            val candidates = pool.filterNot { it == current }
            return candidates[Random.nextInt(candidates.size)]
        }

        val anchor = if (state.handsfreeMode == HandsfreeMode.IN_KEY) {
            state.handsfreeAnchorChord ?: current
        } else {
            current
        }
        val qualities = state.visibleQualities.ifEmpty { OmnichordQuality.forBank(ChordBank.CORE) }
        val diatonic = mutableListOf<OmnichordChord>()
        val color = mutableListOf<OmnichordChord>()
        val outside = mutableListOf<OmnichordChord>()
        for (root in 0..11) {
            for (q in qualities) {
                val candidate = OmnichordChord(root, q)
                if (candidate == current) continue
                when (harmonicNeighborTier(anchor, candidate)) {
                    NeighborTier.DIATONIC -> diatonic.add(candidate)
                    NeighborTier.COLOR -> color.add(candidate)
                    NeighborTier.OUTSIDE -> outside.add(candidate)
                    NeighborTier.ACTIVE -> Unit
                }
            }
        }

        val roll = Random.nextFloat()
        val chosenPool = when {
            state.handsfreeMode == HandsfreeMode.IN_KEY -> when {
                roll < 0.70f && diatonic.isNotEmpty() -> diatonic
                color.isNotEmpty() -> color
                diatonic.isNotEmpty() -> diatonic
                else -> outside
            }
            else -> when {
                roll < 0.58f && diatonic.isNotEmpty() -> diatonic
                roll < 0.96f && color.isNotEmpty() -> color
                outside.isNotEmpty() -> outside
                color.isNotEmpty() -> color
                else -> diatonic
            }
        }
        return if (chosenPool.isNotEmpty()) {
            chosenPool[Random.nextInt(chosenPool.size)]
        } else {
            current
        }
    }

    // --- Songs ---
    fun onOpenSongsSheet() {
        _uiState.update { it.copy(showSongsSheet = true) }
    }

    fun onDismissSongsSheet() {
        _uiState.update { it.copy(showSongsSheet = false) }
    }

    fun onSelectSongToPlay(song: Song) {
        val updatedCounts = _uiState.value.songPlayCounts.toMutableMap().apply {
            this[song.id] = (this[song.id] ?: 0) + 1
        }
        _uiState.update {
            it.copy(
                activeSong = song,
                songPadArrangement = SongPadArrangement.ORIGINAL,
                songPadShuffleSeed = 0,
                songPadNeighborAnchor = null,
                activeSongPadIndex = null,
                pressedSongPadIndex = null,
                showSongsSheet = false,
                isSelectingChords = false,
                showSelectedOnly = false,
                songPlayCounts = updatedCounts
            )
        }
        saveSongPlayCounts(updatedCounts)
    }

    fun onToggleSongFullBoard() {
        val next = !_uiState.value.showSongFullBoard
        _uiState.update {
            it.copy(
                showSongFullBoard = next,
                activeSongPadIndex = null,
                pressedSongPadIndex = null
            )
        }
        prefs.edit().putBoolean(KEY_SHOW_SONG_FULL_BOARD, next).apply()
    }

    fun onSelectSongPadArrangement(arrangement: SongPadArrangement) {
        _uiState.update {
            val nextSeed = if (arrangement == SongPadArrangement.RANDOM) {
                it.songPadShuffleSeed + 1
            } else {
                it.songPadShuffleSeed
            }
            val nextAnchor = if (arrangement == SongPadArrangement.HARMONIC_NEIGHBORS) {
                it.activeChord
            } else {
                null
            }
            it.copy(
                songPadArrangement = arrangement,
                songPadShuffleSeed = nextSeed,
                songPadNeighborAnchor = nextAnchor,
                activeSongPadIndex = null,
                pressedSongPadIndex = null
            )
        }
    }

    fun onExitSongBoard() {
        _uiState.update {
            it.copy(
                activeSong = null,
                songPadArrangement = SongPadArrangement.ORIGINAL,
                songPadShuffleSeed = 0,
                songPadNeighborAnchor = null,
                activeSongPadIndex = null,
                pressedSongPadIndex = null
            )
        }
    }

    fun onSelectSongPad(padIndex: Int, chord: OmnichordChord, isInitialTap: Boolean) {
        if (_uiState.value.handsfreeActive) {
            stopHandsfree()
        }
        val current = _uiState.value
        if (isInitialTap && current.latchMode && current.padPlaying &&
            current.activeSongPadIndex == padIndex && current.activeChord == chord
        ) {
            _uiState.update {
                it.copy(
                    pressedChord = chord,
                    pressedSongPadIndex = padIndex,
                    padPlaying = false
                )
            }
            synth.clearPad()
        } else {
            val shouldPlayPad = current.padEnabled
            _uiState.update {
                it.copy(
                    activeChord = chord,
                    pressedChord = chord,
                    activeSongPadIndex = padIndex,
                    pressedSongPadIndex = padIndex,
                    padPlaying = shouldPlayPad
                )
            }
            if (shouldPlayPad) {
                synth.setPad(shiftedPadNotes(chord, current.transposeSemitones))
            }
        }
    }

    fun onStartNewSong() {
        _uiState.update {
            it.copy(
                showSongsSheet = false,
                showSongEditor = true,
                editingSongId = null,
                draftSongName = "",
                draftSongChords = emptyList(),
                isPickingSongChords = false
            )
        }
    }

    fun onStartEditSong(song: Song) {
        _uiState.update {
            it.copy(
                showSongsSheet = false,
                showSongEditor = true,
                editingSongId = song.id,
                draftSongName = song.name,
                draftSongChords = song.chords,
                isPickingSongChords = false
            )
        }
    }

    fun onUpdateDraftSongName(name: String) {
        _uiState.update { it.copy(draftSongName = name) }
    }

    fun onStartPickingSongChords() {
        _uiState.update {
            it.copy(
                showSongEditor = false,
                isPickingSongChords = true,
                isSelectingChords = false
            )
        }
    }

    fun onPickChordForSong(chord: OmnichordChord) {
        _uiState.update {
            it.copy(draftSongChords = it.draftSongChords + chord)
        }
    }

    fun onRemoveDraftSongChordAt(index: Int) {
        _uiState.update { state ->
            if (index !in state.draftSongChords.indices) return@update state
            val updated = state.draftSongChords.toMutableList().apply { removeAt(index) }
            state.copy(draftSongChords = updated)
        }
    }

    fun onClearDraftSongChords() {
        _uiState.update { it.copy(draftSongChords = emptyList()) }
    }

    fun onFinishPickingSongChords() {
        _uiState.update {
            it.copy(
                isPickingSongChords = false,
                showSongEditor = true
            )
        }
    }

    fun onSaveDraftSong() {
        val current = _uiState.value
        val trimmedName = current.draftSongName.trim()
        if (trimmedName.isEmpty() || current.draftSongChords.isEmpty()) return

        val savedSong = if (current.editingSongId != null) {
            Song(id = current.editingSongId, name = trimmedName, chords = current.draftSongChords)
        } else {
            Song(name = trimmedName, chords = current.draftSongChords)
        }

        val updatedSongs = if (current.editingSongId != null) {
            current.songs.map { if (it.id == savedSong.id) savedSong else it }
        } else {
            current.songs + savedSong
        }

        val updatedActiveSong = if (current.activeSong?.id == savedSong.id) savedSong else current.activeSong
        _uiState.update {
            it.copy(
                songs = updatedSongs,
                activeSong = updatedActiveSong,
                activeSongPadIndex = if (current.activeSong?.id == savedSong.id) null else it.activeSongPadIndex,
                showSongEditor = false,
                editingSongId = null,
                draftSongName = "",
                draftSongChords = emptyList(),
                isPickingSongChords = false
            )
        }
        saveSongs(updatedSongs)
    }

    fun onCancelSongEditor() {
        _uiState.update {
            it.copy(
                showSongEditor = false,
                editingSongId = null,
                draftSongName = "",
                draftSongChords = emptyList(),
                isPickingSongChords = false
            )
        }
    }

    fun onDeleteSong(songId: String) {
        val current = _uiState.value
        val updatedSongs = current.songs.filterNot { it.id == songId }
        val updatedCounts = if (current.songPlayCounts.containsKey(songId)) {
            current.songPlayCounts - songId
        } else {
            current.songPlayCounts
        }
        val clearedActive = current.activeSong?.id == songId
        _uiState.update {
            it.copy(
                songs = updatedSongs,
                songPlayCounts = updatedCounts,
                activeSong = if (clearedActive) null else it.activeSong,
                activeSongPadIndex = if (clearedActive) null else it.activeSongPadIndex,
                pressedSongPadIndex = if (clearedActive) null else it.pressedSongPadIndex
            )
        }
        saveSongs(updatedSongs)
        if (updatedCounts !== current.songPlayCounts) {
            saveSongPlayCounts(updatedCounts)
        }
    }

    fun onOpenImportSongsSheet() {
        _uiState.update { it.copy(showSongsSheet = false, showImportSongsSheet = true) }
    }

    fun onDismissImportSongsSheet() {
        _uiState.update { it.copy(showImportSongsSheet = false) }
    }

    fun onImportSongs(imported: List<Song>) {
        if (imported.isEmpty()) return
        val updatedSongs = _uiState.value.songs + imported
        _uiState.update {
            it.copy(
                songs = updatedSongs,
                showImportSongsSheet = false
            )
        }
        saveSongs(updatedSongs)
    }

    fun onOpenSoundSheet() {
        _uiState.update { it.copy(showSoundSheet = true) }
    }

    fun onDismissSoundSheet() {
        _uiState.update { it.copy(showSoundSheet = false) }
    }

    fun onSelectPreset(preset: SynthPreset) {
        val prev = _uiState.value
        val params = if (preset == SynthPreset.CUSTOM) prev.synthParams else preset.params
        _uiState.update { it.copy(selectedPreset = preset, synthParams = params) }
        synth.setParams(params)
        if (prev.padPlaying && prev.synthParams.closeVoicing != params.closeVoicing) {
            synth.setPad(shiftedPadNotes(prev.activeChord, prev.transposeSemitones, params.closeVoicing))
        }
        saveSynthState(preset, params)
    }

    fun onUpdateSynthParams(transform: (SynthParams) -> SynthParams) {
        val prev = _uiState.value
        val updated = transform(prev.synthParams)
        _uiState.update { it.copy(selectedPreset = SynthPreset.CUSTOM, synthParams = updated) }
        synth.setParams(updated)
        if (prev.padPlaying && prev.synthParams.closeVoicing != updated.closeVoicing) {
            synth.setPad(shiftedPadNotes(prev.activeChord, prev.transposeSemitones, updated.closeVoicing))
        }
        saveSynthState(SynthPreset.CUSTOM, updated)
    }

    // --- Replicate Challenge ---
    fun onChallengeTopic(topic: ChallengeTopic) {
        generateNewChallenge(topic, keepStreak = false)
    }

    fun onChallengePhrase(phrase: AuditionPhrase) {
        _uiState.update { it.copy(challenge = it.challenge.copy(phrase = phrase)) }
    }

    fun onNewChallenge() {
        generateNewChallenge(_uiState.value.challenge.topic, keepStreak = true)
    }

    fun onUpdateChallengeParams(transform: (SynthParams) -> SynthParams) {
        val updated = transform(_uiState.value.challenge.userParams)
        _uiState.update {
            it.copy(challenge = it.challenge.copy(userParams = updated))
        }
        synth.setParams(updated)
    }

    fun onPlayChallengeSound(playTarget: Boolean) {
        auditionJob?.cancel()
        val ch = _uiState.value.challenge
        val paramsToUse = if (playTarget) ch.targetParams else ch.userParams
        val label = if (playTarget) "TARGET" else "YOURS"

        auditionJob = viewModelScope.launch {
            _uiState.update { it.copy(challenge = it.challenge.copy(playbackMode = label)) }
            synth.setParams(paramsToUse)

            when (ch.phrase) {
                AuditionPhrase.CHORD -> {
                    val testChord = OmnichordChord(0, OmnichordQuality.MAJ7)
                    synth.setPad(testChord.padMidiNotes(_uiState.value.synthParams.closeVoicing))
                    val notes = intArrayOf(60, 64, 67, 71, 72, 76)
                    for (idx in notes.indices) {
                        val pan = (idx.toFloat() / (notes.size - 1)) * 2f - 1f
                        synth.triggerString(notes[idx], 0.80f, pan)
                        delay(140)
                    }
                    delay(900)
                }
                AuditionPhrase.LEAD -> {
                    val melody = intArrayOf(60, 64, 67, 71, 69, 67)
                    for (note in melody) {
                        synth.triggerString(note, 0.88f, 0f)
                        delay(250)
                    }
                    delay(650)
                }
                AuditionPhrase.BASS -> {
                    val bass = intArrayOf(36, 36, 43, 41, 39, 36)
                    for (note in bass) {
                        synth.triggerString(note, 0.92f, 0f)
                        delay(240)
                    }
                    delay(550)
                }
            }

            synth.clearPad()
            _uiState.update { it.copy(challenge = it.challenge.copy(playbackMode = null)) }
        }
    }

    fun onCheckChallengeMatch() {
        val ch = _uiState.value.challenge
        val target = ch.targetParams
        val user = ch.userParams
        val items = mutableListOf<ParamMatchItem>()

        fun addEnumItem(name: String, same: Boolean, targetLabel: String) {
            items += ParamMatchItem(name, if (same) 100 else 0, if (same) "OK" else targetLabel)
        }

        fun addFloatItem(name: String, t: Float, u: Float, min: Float, max: Float) {
            val normDiff = abs(t - u) / (max - min)
            val acc = ((1f - normDiff) * 100f).roundToInt().coerceIn(0, 100)
            val hint = when {
                acc >= 88 -> "OK"
                t > u -> "Higher ↑"
                else -> "Lower ↓"
            }
            items += ParamMatchItem(name, acc, hint)
        }

        when (ch.topic) {
            ChallengeTopic.OSC_WAVE -> {
                addEnumItem("Wave", target.waveform == user.waveform, target.waveform.label)
                addEnumItem("Osc2 Int", target.osc2Interval == user.osc2Interval, target.osc2Interval.label)
                addFloatItem("Osc2 Mix", target.osc2Mix, user.osc2Mix, 0f, 1f)
                addFloatItem("Attack", target.attackMs, user.attackMs, 4f, 120f)
            }
            ChallengeTopic.FILTER_ENV -> {
                addEnumItem("Filter", target.filterMode == user.filterMode, target.filterMode.label)
                addFloatItem("Warmth", target.warmth, user.warmth, 0f, 1f)
                addFloatItem("Reso", target.resonance, user.resonance, 0f, 0.85f)
                addFloatItem("F.Env", target.filterEnvAmt, user.filterEnvAmt, 0f, 1f)
                addFloatItem("Decay", target.decaySec, user.decaySec, 0.3f, 3.5f)
            }
            ChallengeTopic.MOD_SPACE -> {
                addEnumItem("LFO Tgt", target.lfoTarget == user.lfoTarget, target.lfoTarget.label)
                addFloatItem("Vib Depth", target.vibratoDepth, user.vibratoDepth, 0f, 1f)
                addFloatItem("Shimmer", target.shimmer, user.shimmer, 0f, 1f)
                addFloatItem("Space", target.space, user.space, 0f, 1f)
            }
            ChallengeTopic.FULL_MIX -> {
                addEnumItem("Wave", target.waveform == user.waveform, target.waveform.label)
                addFloatItem("Osc2 Mix", target.osc2Mix, user.osc2Mix, 0f, 1f)
                addEnumItem("Filter", target.filterMode == user.filterMode, target.filterMode.label)
                addFloatItem("Warmth", target.warmth, user.warmth, 0f, 1f)
                addFloatItem("Reso", target.resonance, user.resonance, 0f, 0.85f)
                addFloatItem("F.Env", target.filterEnvAmt, user.filterEnvAmt, 0f, 1f)
                addFloatItem("Attack", target.attackMs, user.attackMs, 4f, 120f)
                addFloatItem("Decay", target.decaySec, user.decaySec, 0.3f, 3.5f)
                addEnumItem("LFO Tgt", target.lfoTarget == user.lfoTarget, target.lfoTarget.label)
                addFloatItem("Space", target.space, user.space, 0f, 1f)
            }
        }

        val score = items.map { it.accuracyPct }.average().roundToInt()
        val passed = score >= 80
        val newStreak = if (passed && ch.matchScore == null) ch.streak + 1 else if (!passed) 0 else ch.streak

        _uiState.update {
            it.copy(
                challenge = it.challenge.copy(
                    matchScore = score,
                    breakdown = items,
                    streak = newStreak
                )
            )
        }
    }

    fun onRevealChallenge() {
        val target = _uiState.value.challenge.targetParams
        _uiState.update {
            it.copy(
                challenge = it.challenge.copy(
                    userParams = target,
                    revealed = true
                )
            )
        }
        synth.setParams(target)
    }

    fun onSendChallengeToOmnichord() {
        val patch = _uiState.value.challenge.userParams
        auditionJob?.cancel()
        synth.clearPad()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.OMNICHORD,
                selectedPreset = SynthPreset.CUSTOM,
                synthParams = patch,
                challenge = it.challenge.copy(playbackMode = null)
            )
        }
        synth.setParams(patch)
        saveSynthState(SynthPreset.CUSTOM, patch)
    }

    private fun generateNewChallenge(topic: ChallengeTopic, keepStreak: Boolean) {
        auditionJob?.cancel()
        synth.clearPad()
        val base = SynthParams(
            waveform = SynthWaveform.SINE,
            osc2Mix = 0f,
            osc2Interval = Osc2Interval.OCTAVE,
            attackMs = 24f,
            decaySec = 1.6f,
            warmth = 0.50f,
            resonance = 0.15f,
            filterMode = FilterMode.LP,
            filterEnvAmt = 0f,
            shimmer = 0.20f,
            space = 0.30f,
            pluckClick = 0.10f,
            vibratoRateHz = 4.4f,
            vibratoDepth = 0.15f,
            lfoTarget = LfoTarget.PITCH,
            padBlend = 0.45f
        )

        val target = when (topic) {
            ChallengeTopic.OSC_WAVE -> base.copy(
                waveform = SynthWaveform.entries.random(),
                osc2Mix = listOf(0f, 0.35f, 0.65f, 0.85f).random(),
                osc2Interval = Osc2Interval.entries.random(),
                attackMs = 8f + Random.nextFloat() * 95f
            )
            ChallengeTopic.FILTER_ENV -> base.copy(
                waveform = SynthWaveform.WARM_FM,
                filterMode = FilterMode.entries.random(),
                warmth = 0.12f + Random.nextFloat() * 0.75f,
                resonance = 0.10f + Random.nextFloat() * 0.68f,
                filterEnvAmt = Random.nextFloat() * 0.90f,
                decaySec = 0.4f + Random.nextFloat() * 2.6f
            )
            ChallengeTopic.MOD_SPACE -> base.copy(
                waveform = SynthWaveform.TRIANGLE,
                lfoTarget = LfoTarget.entries.random(),
                vibratoDepth = 0.25f + Random.nextFloat() * 0.70f,
                shimmer = Random.nextFloat(),
                space = Random.nextFloat()
            )
            ChallengeTopic.FULL_MIX -> base.copy(
                waveform = SynthWaveform.entries.random(),
                osc2Mix = Random.nextFloat() * 0.85f,
                osc2Interval = Osc2Interval.entries.random(),
                filterMode = FilterMode.entries.random(),
                warmth = 0.10f + Random.nextFloat() * 0.80f,
                resonance = Random.nextFloat() * 0.72f,
                filterEnvAmt = Random.nextFloat() * 0.85f,
                attackMs = 6f + Random.nextFloat() * 100f,
                decaySec = 0.4f + Random.nextFloat() * 2.8f,
                lfoTarget = LfoTarget.entries.random(),
                vibratoDepth = Random.nextFloat() * 0.75f,
                space = Random.nextFloat()
            )
        }

        val currentStreak = if (keepStreak) _uiState.value.challenge.streak else 0
        _uiState.update {
            it.copy(
                challenge = ChallengeState(
                    topic = topic,
                    phrase = it.challenge.phrase,
                    targetParams = target,
                    userParams = base,
                    streak = currentStreak
                )
            )
        }
    }

    private fun shiftedPadNotes(
        chord: OmnichordChord,
        transposeSemitones: Int,
        closeVoicing: Boolean = _uiState.value.synthParams.closeVoicing
    ): IntArray {
        val base = chord.padMidiNotes(closeVoicing)
        return IntArray(base.size) { i -> (base[i] + transposeSemitones).coerceIn(24, 108) }
    }

    private fun saveSongs(songs: List<Song>) {
        prefs.edit().putString(KEY_SONGS, SongJson.serializeSongs(songs)).apply()
    }

    private fun saveSongPlayCounts(counts: Map<String, Int>) {
        val json = JSONObject()
        counts.forEach { (id, count) ->
            if (count > 0) json.put(id, count)
        }
        prefs.edit().putString(KEY_SONG_PLAY_COUNTS, json.toString()).apply()
    }

    private fun loadSongPlayCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_SONG_PLAY_COUNTS, null) ?: return emptyMap()
        if (raw.isBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optInt(key, 0)
                if (value > 0) result[key] = value
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveVisibleQualities(qualities: List<OmnichordQuality>) {
        val serialized = qualities.joinToString(",") { it.name }
        prefs.edit().putString(KEY_VISIBLE_QUALITIES, serialized).apply()
    }

    private fun saveSelectedChords(chords: Set<OmnichordChord>) {
        val serialized = chords.joinToString(",") { it.serialize() }
        prefs.edit().putString(KEY_SELECTED_CHORDS, serialized).apply()
    }

    private fun loadInitialState(): OmnichordUiState {
        val latch = prefs.getBoolean(KEY_LATCH, true)
        val pad = prefs.getBoolean(KEY_PAD, true)
        val flip = prefs.getBoolean(KEY_FLIP, false)
        val showStrum = prefs.getBoolean(KEY_SHOW_STRUM, true)
        val showNeighbors = prefs.getBoolean(KEY_SHOW_NEIGHBORS, false)
        val transpose = prefs.getInt(KEY_TRANSPOSE, 0).coerceIn(-12, 12)
        val rawQualities = prefs.getString(KEY_VISIBLE_QUALITIES, null)
        val visibleQualities = if (rawQualities != null) {
            val parsed = rawQualities.split(',').mapNotNull { name ->
                OmnichordQuality.entries.firstOrNull { it.name == name }
            }
            if (parsed.isNotEmpty()) OmnichordQuality.entries.filter { it in parsed }
            else OmnichordQuality.forBank(ChordBank.CORE)
        } else {
            OmnichordQuality.forBank(ChordBank.CORE)
        }
        val rawSelected = prefs.getString(KEY_SELECTED_CHORDS, "") ?: ""
        val selectedChords = LinkedHashSet<OmnichordChord>().apply {
            if (rawSelected.isNotBlank()) {
                rawSelected.split(',').forEach { token ->
                    OmnichordChord.deserialize(token)?.let { add(it) }
                }
            }
        }
        val showSelectedOnly = prefs.getBoolean(KEY_SHOW_SELECTED_ONLY, false) && selectedChords.isNotEmpty()
        val showSongFullBoard = prefs.getBoolean(KEY_SHOW_SONG_FULL_BOARD, false)
        val songs = SongJson.deserializeSongs(prefs.getString(KEY_SONGS, "") ?: "")
        val songPlayCounts = loadSongPlayCounts()
        val initialActive = OmnichordChord(0, OmnichordQuality.MAJOR)
        val presetName = prefs.getString(KEY_PRESET, SynthPreset.SOFT_FELT.name)
        val preset = SynthPreset.entries.firstOrNull { it.name == presetName } ?: SynthPreset.SOFT_FELT

        val d = preset.params
        val params = if (preset == SynthPreset.CUSTOM || prefs.contains(KEY_WAVEFORM)) {
            val waveName = prefs.getString(KEY_WAVEFORM, d.waveform.name)
            val waveform = SynthWaveform.entries.firstOrNull { it.name == waveName } ?: d.waveform
            val osc2IntName = prefs.getString(KEY_OSC2_INT, d.osc2Interval.name)
            val osc2Int = Osc2Interval.entries.firstOrNull { it.name == osc2IntName } ?: d.osc2Interval
            val fModeName = prefs.getString(KEY_FILTER_MODE, d.filterMode.name)
            val fMode = FilterMode.entries.firstOrNull { it.name == fModeName } ?: d.filterMode
            val lfoName = prefs.getString(KEY_LFO_TGT, d.lfoTarget.name)
            val lfoTgt = LfoTarget.entries.firstOrNull { it.name == lfoName } ?: d.lfoTarget
            val rhythmName = prefs.getString(KEY_RHYTHM, d.rhythmPattern.name)
            val rhythm = RhythmPattern.entries.firstOrNull { it.name == rhythmName } ?: d.rhythmPattern
            SynthParams(
                waveform = waveform,
                osc2Mix = prefs.getFloat(KEY_OSC2_MIX, d.osc2Mix).coerceIn(0f, 1f),
                osc2Interval = osc2Int,
                attackMs = prefs.getFloat(KEY_ATTACK, d.attackMs).coerceIn(4f, 120f),
                decaySec = prefs.getFloat(KEY_DECAY, d.decaySec).coerceIn(0.3f, 3.5f),
                warmth = prefs.getFloat(KEY_WARMTH, d.warmth).coerceIn(0f, 1f),
                resonance = prefs.getFloat(KEY_RESO, d.resonance).coerceIn(0f, 0.85f),
                filterMode = fMode,
                filterEnvAmt = prefs.getFloat(KEY_F_ENV, d.filterEnvAmt).coerceIn(0f, 1f),
                brightness = prefs.getFloat(KEY_BRIGHT, d.brightness).coerceIn(0f, 1f),
                pluckClick = prefs.getFloat(KEY_PLUCK, d.pluckClick).coerceIn(0f, 1f),
                shimmer = prefs.getFloat(KEY_SHIMMER, d.shimmer).coerceIn(0f, 1f),
                space = prefs.getFloat(KEY_SPACE, d.space).coerceIn(0f, 1f),
                stereoWidth = prefs.getFloat(KEY_STEREO, d.stereoWidth).coerceIn(0f, 1f),
                padBlend = prefs.getFloat(KEY_PAD_BLEND, d.padBlend).coerceIn(0f, 1f),
                padRelease = prefs.getFloat(KEY_PAD_REL, d.padRelease).coerceIn(0f, 1f),
                subBass = prefs.getFloat(KEY_SUB, d.subBass).coerceIn(0f, 1f),
                vibratoRateHz = prefs.getFloat(KEY_VIB_RATE, d.vibratoRateHz).coerceIn(0.5f, 8f),
                vibratoDepth = prefs.getFloat(KEY_VIB_DEPTH, d.vibratoDepth).coerceIn(0f, 1f),
                lfoTarget = lfoTgt,
                harpOctave = prefs.getInt(KEY_HARP_OCT, d.harpOctave).coerceIn(-1, 1),
                fineTuneCents = prefs.getFloat(KEY_FINE_TUNE, d.fineTuneCents).coerceIn(-50f, 50f),
                rhythmPattern = rhythm,
                bpm = prefs.getInt(KEY_BPM, d.bpm).coerceIn(60, 160),
                chordGlissando = prefs.getBoolean(KEY_CHORD_GLISSANDO, d.chordGlissando),
                closeVoicing = prefs.getBoolean(KEY_CLOSE_VOICING, d.closeVoicing)
            )
        } else {
            d
        }

        return OmnichordUiState(
            activeChord = initialActive,
            latchMode = latch,
            padEnabled = pad,
            harpFirst = flip,
            showStrum = showStrum,
            showHarmonicNeighbors = showNeighbors,
            visibleQualities = visibleQualities,
            selectedChords = selectedChords,
            showSelectedOnly = showSelectedOnly,
            showSongFullBoard = showSongFullBoard,
            songs = songs,
            songPlayCounts = songPlayCounts,
            selectedPreset = preset,
            synthParams = params,
            transposeSemitones = transpose
        )
    }

    private fun saveSynthState(preset: SynthPreset, params: SynthParams) {
        prefs.edit()
            .putString(KEY_PRESET, preset.name)
            .putString(KEY_WAVEFORM, params.waveform.name)
            .putFloat(KEY_OSC2_MIX, params.osc2Mix)
            .putString(KEY_OSC2_INT, params.osc2Interval.name)
            .putFloat(KEY_ATTACK, params.attackMs)
            .putFloat(KEY_DECAY, params.decaySec)
            .putFloat(KEY_WARMTH, params.warmth)
            .putFloat(KEY_RESO, params.resonance)
            .putString(KEY_FILTER_MODE, params.filterMode.name)
            .putFloat(KEY_F_ENV, params.filterEnvAmt)
            .putFloat(KEY_BRIGHT, params.brightness)
            .putFloat(KEY_PLUCK, params.pluckClick)
            .putFloat(KEY_SHIMMER, params.shimmer)
            .putFloat(KEY_SPACE, params.space)
            .putFloat(KEY_STEREO, params.stereoWidth)
            .putFloat(KEY_PAD_BLEND, params.padBlend)
            .putFloat(KEY_PAD_REL, params.padRelease)
            .putFloat(KEY_SUB, params.subBass)
            .putFloat(KEY_VIB_RATE, params.vibratoRateHz)
            .putFloat(KEY_VIB_DEPTH, params.vibratoDepth)
            .putString(KEY_LFO_TGT, params.lfoTarget.name)
            .putInt(KEY_HARP_OCT, params.harpOctave)
            .putFloat(KEY_FINE_TUNE, params.fineTuneCents)
            .putString(KEY_RHYTHM, params.rhythmPattern.name)
            .putInt(KEY_BPM, params.bpm)
            .putBoolean(KEY_CHORD_GLISSANDO, params.chordGlissando)
            .putBoolean(KEY_CLOSE_VOICING, params.closeVoicing)
            .apply()
    }

    private companion object {
        const val KEY_LATCH = "latch_mode"
        const val KEY_PAD = "pad_enabled"
        const val KEY_FLIP = "harp_first"
        const val KEY_SHOW_STRUM = "show_strum"
        const val KEY_SHOW_NEIGHBORS = "show_harmonic_neighbors"
        const val KEY_VISIBLE_QUALITIES = "visible_qualities"
        const val KEY_SELECTED_CHORDS = "selected_chords"
        const val KEY_SHOW_SELECTED_ONLY = "show_selected_only"
        const val KEY_SHOW_SONG_FULL_BOARD = "show_song_full_board"
        const val KEY_SONGS = "saved_songs_json"
        const val KEY_SONG_PLAY_COUNTS = "song_play_counts_json"
        const val KEY_TRANSPOSE = "transpose_semitones"
        const val KEY_PRESET = "synth_preset"
        const val KEY_WAVEFORM = "synth_waveform"
        const val KEY_OSC2_MIX = "synth_osc2_mix"
        const val KEY_OSC2_INT = "synth_osc2_int"
        const val KEY_ATTACK = "synth_attack_ms"
        const val KEY_DECAY = "synth_decay_sec"
        const val KEY_WARMTH = "synth_warmth"
        const val KEY_RESO = "synth_reso"
        const val KEY_FILTER_MODE = "synth_filter_mode"
        const val KEY_F_ENV = "synth_f_env"
        const val KEY_BRIGHT = "synth_bright"
        const val KEY_PLUCK = "synth_pluck"
        const val KEY_SHIMMER = "synth_shimmer"
        const val KEY_SPACE = "synth_space"
        const val KEY_STEREO = "synth_stereo"
        const val KEY_PAD_BLEND = "synth_pad_blend"
        const val KEY_PAD_REL = "synth_pad_rel"
        const val KEY_SUB = "synth_sub_bass"
        const val KEY_VIB_RATE = "synth_vib_rate"
        const val KEY_VIB_DEPTH = "synth_vib_depth"
        const val KEY_LFO_TGT = "synth_lfo_tgt"
        const val KEY_HARP_OCT = "synth_harp_oct"
        const val KEY_FINE_TUNE = "synth_fine_tune"
        const val KEY_RHYTHM = "synth_rhythm"
        const val KEY_BPM = "synth_bpm"
        const val KEY_CHORD_GLISSANDO = "synth_chord_glissando"
        const val KEY_CLOSE_VOICING = "synth_close_voicing"
    }
}
