package com.omnichord.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

class MainActivity : ComponentActivity() {

    private val viewModel: OmnichordViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsState()

            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF222222),
                    surface = Color(0xFF2B2B2B)
                )
            ) {
                when (state.currentScreen) {
                    AppScreen.OMNICHORD -> OmnichordScreen(state = state, viewModel = viewModel)
                    AppScreen.CHALLENGE -> ReplicateChallengeScreen(
                        challenge = state.challenge,
                        onBackToOmnichord = { viewModel.onNavigate(AppScreen.OMNICHORD) },
                        onSelectTopic = viewModel::onChallengeTopic,
                        onSelectPhrase = viewModel::onChallengePhrase,
                        onPlaySound = viewModel::onPlayChallengeSound,
                        onUpdateParams = viewModel::onUpdateChallengeParams,
                        onCheckMatch = viewModel::onCheckChallengeMatch,
                        onReveal = viewModel::onRevealChallenge,
                        onNewChallenge = viewModel::onNewChallenge,
                        onSendToOmnichord = viewModel::onSendChallengeToOmnichord
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onPauseApp()
    }
}

@Composable
private fun OmnichordScreen(
    state: OmnichordUiState,
    viewModel: OmnichordViewModel
) {
    val haptic = LocalHapticFeedback.current
    val stringCount = 16
    val stringHitTimes = remember { mutableStateListOf(*Array(stringCount) { 0L }) }
    var hitSerial by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }

    val hostView = LocalView.current
    DisposableEffect(hostView, state.handsfreeActive) {
        hostView.keepScreenOn = state.handsfreeActive
        onDispose { hostView.keepScreenOn = false }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14161B))
    ) {
        AmbientBottomUnderglow(
            chord = state.activeChord,
            padPlaying = state.padPlaying,
            strumSerial = hitSerial,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Minimal centered "menu" button (omnichord.amplib.app style)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = OmnichordTheory.COLUMN_COLORS[state.activeChord.rootIndex],
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = state.activeChord.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (menuExpanded) Color(0xFF444444) else Color(0xFF333333))
                        .clickable { menuExpanded = !menuExpanded }
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (menuExpanded) "close" else "menu",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (state.transposeSemitones != 0) {
                    val sign = if (state.transposeSemitones > 0) "+" else ""
                    Surface(
                        color = Color(0xFF334155),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.clickable(onClick = viewModel::onOpenSoundSheet)
                    ) {
                        Text(
                            text = "${sign}${state.transposeSemitones}st",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                if (state.isSelectingChords) {
                    Surface(
                        color = Color(0xFF0284C7),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.clickable(onClick = viewModel::onToggleChordSelectionMode)
                    ) {
                        Text(
                            text = "Done (${state.selectedChords.size})",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else if (state.activeSong != null && !state.isPickingSongChords) {
                    Surface(
                        color = Color(0xFF1E3A5F),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                            .clickable(onClick = viewModel::onOpenSongsSheet)
                    ) {
                        Text(
                            text = "♪ ${state.activeSong.name}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (!state.showSongFullBoard) {
                        var showArrangeMenu by remember { mutableStateOf(false) }
                        val isRearranged = state.songPadArrangement != SongPadArrangement.ORIGINAL
                        Box {
                            Surface(
                                color = if (isRearranged) Color(0xFF0C4A6E) else Color(0xFF334155),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .then(
                                        if (isRearranged) {
                                            Modifier.border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { showArrangeMenu = true }
                            ) {
                                Text(
                                    text = if (isRearranged) state.songPadArrangement.label else "Order",
                                    color = if (isRearranged) Color(0xFFE0F2FE) else Color(0xFFE2E8F0),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showArrangeMenu,
                                onDismissRequest = { showArrangeMenu = false },
                                modifier = Modifier.background(Color(0xFF1E293B))
                            ) {
                                SongPadArrangement.entries.forEach { option ->
                                    val selected = option == state.songPadArrangement
                                    val label = when {
                                        option == SongPadArrangement.RANDOM && selected -> "Random (Reshuffle)"
                                        option == SongPadArrangement.HARMONIC_NEIGHBORS && selected && state.songPadNeighborAnchor != null ->
                                            "Neighbours (${state.songPadNeighborAnchor.label})"
                                        else -> option.label
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (selected) "✓ $label" else label,
                                                color = if (selected) Color(0xFF38BDF8) else Color(0xFFE2E8F0),
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            viewModel.onSelectSongPadArrangement(option)
                                            showArrangeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        color = if (state.showSongFullBoard) Color(0xFF78350F) else Color(0xFF334155),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .then(
                                if (state.showSongFullBoard) {
                                    Modifier.border(1.dp, Color(0xFFFBBF24), RoundedCornerShape(4.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(onClick = viewModel::onToggleSongFullBoard)
                    ) {
                        Text(
                            text = if (state.showSongFullBoard) "Song Pads" else "All Chords",
                            color = if (state.showSongFullBoard) Color(0xFFFEF3C7) else Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF334155),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.clickable(onClick = viewModel::onExitSongBoard)
                    ) {
                        Text(
                            text = "Exit",
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = state.handsfreeActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControlChip(
                    label = state.handsfreeMode.label,
                    active = true,
                    onClick = viewModel::onCycleHandsfreeMode
                )
                ControlChip(
                    label = state.handsfreePace.label,
                    active = false,
                    onClick = viewModel::onCycleHandsfreePace
                )
                ControlChip(
                    label = if (state.handsfreeStrum) "Strum On" else "Pad Only",
                    active = state.handsfreeStrum,
                    onClick = viewModel::onToggleHandsfreeStrum
                )
                val timerLabel = state.handsfreeRemainingSec?.let { rem ->
                    val mins = rem / 60
                    val secs = rem % 60
                    "$mins:${secs.toString().padStart(2, '0')}"
                } ?: state.handsfreeTimer.label
                ControlChip(
                    label = timerLabel,
                    active = state.handsfreeTimer != HandsfreeTimer.OFF,
                    onClick = viewModel::onCycleHandsfreeTimer
                )
                ControlChip(
                    label = "Stop",
                    active = false,
                    onClick = viewModel::onToggleHandsfree
                )
            }
        }

        AnimatedVisibility(visible = menuExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    ControlChip(
                        label = "EarLab",
                        active = false,
                        onClick = {
                            menuExpanded = false
                            viewModel.onNavigate(AppScreen.CHALLENGE)
                        }
                    )
                    ControlChip(
                        label = "Sound",
                        active = state.showSoundSheet || state.selectedPreset == SynthPreset.CUSTOM,
                        onClick = {
                            menuExpanded = false
                            viewModel.onOpenSoundSheet()
                        }
                    )
                    ControlChip(
                        label = if (state.latchMode) "Latch" else "Hold",
                        active = state.latchMode,
                        onClick = viewModel::onToggleLatch
                    )
                    ControlChip(
                        label = if (state.padEnabled) "Pad" else "Harp",
                        active = state.padEnabled,
                        onClick = viewModel::onTogglePad
                    )
                    ControlChip(
                        label = "Flip",
                        active = state.harpFirst,
                        onClick = viewModel::onToggleFlip
                    )
                    ControlChip(
                        label = "Strum",
                        active = state.showStrum,
                        onClick = viewModel::onToggleStrum
                    )
                    ControlChip(
                        label = "Neighbors",
                        active = state.showHarmonicNeighbors,
                        onClick = viewModel::onToggleHarmonicNeighbors
                    )
                    if (state.showHarmonicNeighbors) {
                        ControlChip(
                            label = state.lockedNeighborAnchor?.let { "Lock ${it.label}" } ?: "Lock",
                            active = state.lockedNeighborAnchor != null,
                            onClick = viewModel::onToggleNeighborLock
                        )
                    }
                    Box {
                        var showRootOrderMenu by remember { mutableStateOf(false) }
                        val isCustomRootOrder = state.boardRootOrder != BoardRootOrder.CHROMATIC
                        val rootChipLabel = when (state.boardRootOrder) {
                            BoardRootOrder.CHROMATIC -> "Roots"
                            BoardRootOrder.CIRCLE_OF_FIFTHS -> "Fifths"
                            BoardRootOrder.CIRCLE_OF_FOURTHS -> "Fourths"
                            BoardRootOrder.RELATIVE_TO_TONIC -> "Tonic ${OmnichordTheory.ROOT_NAMES[state.boardTonicRoot]}"
                            BoardRootOrder.HARMONIC_NEIGHBORS -> state.boardNeighborAnchor?.let { "Near ${it.label}" } ?: "Neighbours"
                            BoardRootOrder.RANDOM -> "Roots Rand"
                        }
                        ControlChip(
                            label = rootChipLabel,
                            active = isCustomRootOrder,
                            onClick = { showRootOrderMenu = true }
                        )
                        DropdownMenu(
                            expanded = showRootOrderMenu,
                            onDismissRequest = { showRootOrderMenu = false },
                            modifier = Modifier.background(Color(0xFF1E293B))
                        ) {
                            BoardRootOrder.entries.forEach { option ->
                                val selected = option == state.boardRootOrder
                                val itemLabel = when {
                                    option == BoardRootOrder.RELATIVE_TO_TONIC && selected ->
                                        "Tonic (${OmnichordTheory.ROOT_NAMES[state.boardTonicRoot]})"
                                    option == BoardRootOrder.RELATIVE_TO_TONIC ->
                                        "Tonic (${OmnichordTheory.ROOT_NAMES[state.activeChord.rootIndex]})"
                                    option == BoardRootOrder.HARMONIC_NEIGHBORS && selected && state.boardNeighborAnchor != null ->
                                        "Neighbours (${state.boardNeighborAnchor.label})"
                                    option == BoardRootOrder.HARMONIC_NEIGHBORS ->
                                        "Neighbours (${state.activeChord.label})"
                                    option == BoardRootOrder.RANDOM && selected ->
                                        "Random (Reshuffle)"
                                    else -> option.label
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (selected) "✓ $itemLabel" else itemLabel,
                                            color = if (selected) Color(0xFF38BDF8) else Color(0xFFE2E8F0),
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        viewModel.onSelectBoardRootOrder(option)
                                        showRootOrderMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        var showQualityOrderMenu by remember { mutableStateOf(false) }
                        val isCustomQualityOrder = state.boardQualityOrder != BoardQualityOrder.DEFAULT
                        val qualityChipLabel = when (state.boardQualityOrder) {
                            BoardQualityOrder.DEFAULT -> "Qualities"
                            BoardQualityOrder.TENSION -> "Tension"
                            BoardQualityOrder.RANDOM -> "Qual Rand"
                        }
                        ControlChip(
                            label = qualityChipLabel,
                            active = isCustomQualityOrder,
                            onClick = { showQualityOrderMenu = true }
                        )
                        DropdownMenu(
                            expanded = showQualityOrderMenu,
                            onDismissRequest = { showQualityOrderMenu = false },
                            modifier = Modifier.background(Color(0xFF1E293B))
                        ) {
                            BoardQualityOrder.entries.forEach { option ->
                                val selected = option == state.boardQualityOrder
                                val itemLabel = if (option == BoardQualityOrder.RANDOM && selected) {
                                    "Random (Reshuffle)"
                                } else {
                                    option.label
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (selected) "✓ $itemLabel" else itemLabel,
                                            color = if (selected) Color(0xFF38BDF8) else Color(0xFFE2E8F0),
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        viewModel.onSelectBoardQualityOrder(option)
                                        showQualityOrderMenu = false
                                    }
                                )
                            }
                        }
                    }
                    ControlChip(
                        label = if (state.handsfreeActive) "Auto ●" else "Auto",
                        active = state.handsfreeActive,
                        onClick = viewModel::onToggleHandsfree
                    )
                    ControlChip(
                        label = "Mute",
                        active = false,
                        onClick = viewModel::onMute
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlChip(
                        label = if (state.songs.isEmpty()) "Songs" else "Songs (${state.songs.size})",
                        active = state.activeSong != null || state.showSongsSheet,
                        onClick = {
                            menuExpanded = false
                            viewModel.onOpenSongsSheet()
                        }
                    )
                    ControlChip(
                        label = "Types (${state.visibleQualities.size})",
                        active = state.showChordTypesSheet,
                        onClick = viewModel::onOpenChordTypesSheet
                    )
                    ControlChip(
                        label = if (state.selectedChords.isEmpty()) "Selected" else "Sel (${state.selectedChords.size})",
                        active = state.showSelectedOnly,
                        onClick = viewModel::onToggleShowSelectedOnly
                    )
                    ControlChip(
                        label = "Pick",
                        active = state.isSelectingChords,
                        onClick = viewModel::onToggleChordSelectionMode
                    )
                    ControlChip(
                        label = "TR −",
                        active = false,
                        onClick = { viewModel.onSetTranspose(state.transposeSemitones - 1) }
                    )
                    val trSign = if (state.transposeSemitones > 0) "+" else ""
                    ControlChip(
                        label = "TR $trSign${state.transposeSemitones}",
                        active = state.transposeSemitones != 0,
                        onClick = { viewModel.onSetTranspose(0) }
                    )
                    ControlChip(
                        label = "TR +",
                        active = false,
                        onClick = { viewModel.onSetTranspose(state.transposeSemitones + 1) }
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.isSelectingChords) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tap chords to select (${state.selectedChords.size})",
                    color = Color(0xFFE2E8F0),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.selectedChords.isNotEmpty()) {
                        ControlChip(
                            label = "Clear",
                            active = false,
                            onClick = viewModel::onClearSelectedChords
                        )
                    }
                    ControlChip(
                        label = "Done",
                        active = true,
                        onClick = viewModel::onToggleChordSelectionMode
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.isPickingSongChords) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tap board to add chords (${state.draftSongChords.size})",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.draftSongChords.isNotEmpty()) {
                            ControlChip(
                                label = "Clear",
                                active = false,
                                onClick = viewModel::onClearDraftSongChords
                            )
                        }
                        ControlChip(
                            label = "Done",
                            active = true,
                            onClick = viewModel::onFinishPickingSongChords
                        )
                    }
                }
                if (state.draftSongChords.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        state.draftSongChords.forEachIndexed { idx, chord ->
                            Surface(
                                color = OmnichordTheory.COLUMN_COLORS[chord.rootIndex],
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.clickable { viewModel.onRemoveDraftSongChordAt(idx) }
                            ) {
                                Text(
                                    text = "${chord.label} ×",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Responsive Instrument Area: Side-by-side in Landscape, Stacked in Portrait
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isPortrait = maxHeight > maxWidth

            val onStrumTrigger: (Int, Int, Float) -> Unit = { idx, midi, velocity ->
                stringHitTimes[idx] = System.currentTimeMillis()
                hitSerial++
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val pan = (idx.toFloat() / (stringCount - 1)) * 2f - 1f
                viewModel.onTriggerString(midi, velocity, pan)
            }

            @Composable
            fun ChordArea(modifier: Modifier) {
                val activeSong = state.activeSong
                if (activeSong != null && !state.showSongFullBoard && !state.isPickingSongChords && !state.isSelectingChords) {
                    val arrangedChords = remember(
                        activeSong.chords,
                        state.songPadArrangement,
                        state.songPadShuffleSeed,
                        state.songPadNeighborAnchor
                    ) {
                        arrangeSongChords(
                            chords = activeSong.chords,
                            arrangement = state.songPadArrangement,
                            activeChord = state.songPadNeighborAnchor,
                            shuffleSeed = state.songPadShuffleSeed
                        )
                    }
                    SongChordGrid(
                        chords = arrangedChords,
                        activePadIndex = state.activeSongPadIndex,
                        pressedPadIndex = state.pressedSongPadIndex,
                        padPlaying = state.padPlaying,
                        isPortraitGrid = isPortrait,
                        onSelectPad = { padIndex, chord, isInitial ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onSelectSongPad(padIndex, chord, isInitial)
                        },
                        onReleasePad = viewModel::onReleaseChord,
                        modifier = modifier
                    )
                } else if (activeSong == null && state.showSelectedOnly && !state.isSelectingChords && !state.isPickingSongChords && state.selectedChords.isNotEmpty()) {
                    SelectedChordGrid(
                        selectedChords = state.selectedChords.toList(),
                        activeChord = state.activeChord,
                        pressedChord = state.pressedChord,
                        padPlaying = state.padPlaying,
                        isPortraitGrid = isPortrait,
                        onSelectChord = { chord, isInitial ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onSelectChord(chord, isInitial)
                        },
                        onReleaseChord = viewModel::onReleaseChord,
                        modifier = modifier
                    )
                } else {
                    val qualities = remember(
                        state.visibleQualities,
                        state.boardQualityOrder,
                        state.boardQualityShuffleSeed
                    ) {
                        arrangeQualities(
                            qualities = state.visibleQualities,
                            order = state.boardQualityOrder,
                            shuffleSeed = state.boardQualityShuffleSeed
                        )
                    }
                    val gridFontSize = when {
                        isPortrait && qualities.size >= 8 -> 10.sp
                        isPortrait -> 12.sp
                        qualities.size >= 8 -> 11.sp
                        else -> 13.sp
                    }
                    val songHighlights = remember(activeSong, state.showSongFullBoard, state.isPickingSongChords, state.isSelectingChords) {
                        if (activeSong != null && state.showSongFullBoard && !state.isPickingSongChords && !state.isSelectingChords) {
                            activeSong.chords.toSet()
                        } else {
                            emptySet()
                        }
                    }
                    val rootOrder = remember(
                        state.boardRootOrder,
                        state.boardTonicRoot,
                        state.boardNeighborAnchor,
                        state.boardRootShuffleSeed
                    ) {
                        rootOrderIndices(
                            order = state.boardRootOrder,
                            tonicRoot = state.boardTonicRoot,
                            neighborAnchor = state.boardNeighborAnchor,
                            shuffleSeed = state.boardRootShuffleSeed
                        )
                    }
                    ChordMatrix(
                        qualities = qualities,
                        rootOrder = rootOrder,
                        activeChord = state.activeChord,
                        pressedChord = state.pressedChord,
                        padPlaying = state.padPlaying,
                        showHarmonicNeighbors = state.showHarmonicNeighbors,
                        lockedNeighborAnchor = state.lockedNeighborAnchor,
                        isPortraitGrid = isPortrait,
                        isSelectingChords = state.isSelectingChords,
                        isPickingSongChords = state.isPickingSongChords,
                        selectedChords = state.selectedChords,
                        pickedSongChords = state.draftSongChords,
                        highlightedSongChords = songHighlights,
                        fontSize = gridFontSize,
                        onSelectChord = { chord, isInitial ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onSelectChord(chord, isInitial)
                        },
                        onToggleChordInSelection = { baseChord ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onToggleChordInSelection(baseChord)
                        },
                        onPickChordForSong = { baseChord ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onPickChordForSong(baseChord)
                        },
                        onReleaseChord = viewModel::onReleaseChord,
                        modifier = modifier
                    )
                }
            }

            if (isPortrait) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.showStrum && state.harpFirst) {
                        Strumplate(
                            chord = state.activeChord,
                            closeVoicing = state.synthParams.closeVoicing,
                            stringHitTimes = stringHitTimes,
                            hitSerial = hitSerial,
                            horizontal = true,
                            onTriggerString = onStrumTrigger,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.24f)
                        )
                    }

                    ChordArea(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (state.showStrum) 0.76f else 1f)
                    )

                    if (state.showStrum && !state.harpFirst) {
                        Strumplate(
                            chord = state.activeChord,
                            closeVoicing = state.synthParams.closeVoicing,
                            stringHitTimes = stringHitTimes,
                            hitSerial = hitSerial,
                            horizontal = true,
                            onTriggerString = onStrumTrigger,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.24f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.showStrum && state.harpFirst) {
                        Strumplate(
                            chord = state.activeChord,
                            closeVoicing = state.synthParams.closeVoicing,
                            stringHitTimes = stringHitTimes,
                            hitSerial = hitSerial,
                            horizontal = false,
                            onTriggerString = onStrumTrigger,
                            modifier = Modifier
                                .weight(0.20f)
                                .fillMaxHeight()
                        )
                    }

                    ChordArea(
                        modifier = Modifier
                            .weight(if (state.showStrum) 0.80f else 1f)
                            .fillMaxHeight()
                    )

                    if (state.showStrum && !state.harpFirst) {
                        Strumplate(
                            chord = state.activeChord,
                            closeVoicing = state.synthParams.closeVoicing,
                            stringHitTimes = stringHitTimes,
                            hitSerial = hitSerial,
                            horizontal = false,
                            onTriggerString = onStrumTrigger,
                            modifier = Modifier
                                .weight(0.20f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }

    if (state.showChordTypesSheet) {
        ChordTypesDialog(
            visibleQualities = state.visibleQualities.toSet(),
            onToggleQuality = viewModel::onToggleQualityVisibility,
            onSetQualities = viewModel::onSetVisibleQualities,
            onDismiss = viewModel::onDismissChordTypesSheet
        )
    }

    if (state.showSongsSheet) {
        SongsDialog(
            songs = state.songs,
            playCounts = state.songPlayCounts,
            activeSongId = state.activeSong?.id,
            onPlaySong = viewModel::onSelectSongToPlay,
            onNewSong = viewModel::onStartNewSong,
            onEditSong = viewModel::onStartEditSong,
            onDeleteSong = viewModel::onDeleteSong,
            onOpenImport = viewModel::onOpenImportSongsSheet,
            onDismiss = viewModel::onDismissSongsSheet
        )
    }

    if (state.showSongEditor) {
        SongEditorDialog(
            isEditing = state.editingSongId != null,
            name = state.draftSongName,
            chords = state.draftSongChords,
            onNameChange = viewModel::onUpdateDraftSongName,
            onPickFromBoard = viewModel::onStartPickingSongChords,
            onRemoveChordAt = viewModel::onRemoveDraftSongChordAt,
            onClearChords = viewModel::onClearDraftSongChords,
            onSave = viewModel::onSaveDraftSong,
            onCancel = viewModel::onCancelSongEditor
        )
    }

    if (state.showImportSongsSheet) {
        ImportSongsDialog(
            onImport = viewModel::onImportSongs,
            onDismiss = viewModel::onDismissImportSongsSheet
        )
    }

    if (state.showSoundSheet) {
        SoundCustomizerSheet(
            selectedPreset = state.selectedPreset,
            params = state.synthParams,
            transposeSemitones = state.transposeSemitones,
            activeChord = state.activeChord,
            padPlaying = state.padPlaying,
            onSelectPreset = viewModel::onSelectPreset,
            onUpdateParams = viewModel::onUpdateSynthParams,
            onSetTranspose = viewModel::onSetTranspose,
            onAuditionChord = { chord ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onAuditionChord(chord)
            },
            onMute = viewModel::onMute,
            onAuditionString = { midi, vel, pan ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onTriggerString(midi, vel, pan)
            },
            onDismiss = viewModel::onDismissSoundSheet
        )
    }
    }
}

@Composable
private fun ChordMatrix(
    qualities: List<OmnichordQuality>,
    rootOrder: List<Int> = remember { List(12) { it } },
    activeChord: OmnichordChord,
    pressedChord: OmnichordChord?,
    padPlaying: Boolean,
    showHarmonicNeighbors: Boolean,
    lockedNeighborAnchor: OmnichordChord?,
    isPortraitGrid: Boolean,
    isSelectingChords: Boolean,
    isPickingSongChords: Boolean,
    selectedChords: Set<OmnichordChord>,
    pickedSongChords: List<OmnichordChord>,
    highlightedSongChords: Set<OmnichordChord> = emptySet(),
    fontSize: TextUnit,
    onSelectChord: (OmnichordChord, Boolean) -> Unit,
    onToggleChordInSelection: (OmnichordChord) -> Unit,
    onPickChordForSong: (OmnichordChord) -> Unit,
    onReleaseChord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnSelect by rememberUpdatedState(onSelectChord)
    val currentOnToggleSelection by rememberUpdatedState(onToggleChordInSelection)
    val currentOnPickForSong by rememberUpdatedState(onPickChordForSong)
    val currentOnRelease by rememberUpdatedState(onReleaseChord)
    val currentPortrait by rememberUpdatedState(isPortraitGrid)
    val currentSelecting by rememberUpdatedState(isSelectingChords)
    val currentPickingSong by rememberUpdatedState(isPickingSongChords)
    val currentQualities by rememberUpdatedState(qualities)
    val currentRootOrder by rememberUpdatedState(rootOrder)

    val isScrollable = qualities.size > 9
    val scrollState = rememberScrollState()
    val pickedCounts = remember(pickedSongChords) {
        pickedSongChords.groupingBy { it }.eachCount()
    }

    val gridContent: @Composable ColumnScope.() -> Unit = {
        val rowCount = if (isPortraitGrid) 12 else qualities.size
        val colCount = if (isPortraitGrid) qualities.size else 12

        for (r in 0 until rowCount) {
            Row(
                modifier = Modifier
                    .then(
                        if (isScrollable && isPortraitGrid) {
                            Modifier.width((colCount * 56).dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    )
                    .then(
                        if (isScrollable && !isPortraitGrid) {
                            Modifier.height(38.dp)
                        } else {
                            Modifier.weight(1f)
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (c in 0 until colCount) {
                    val rootIdx = if (isPortraitGrid) rootOrder[r] else rootOrder[c]
                    val quality = if (isPortraitGrid) qualities[c] else qualities[r]
                    val baseChord = OmnichordChord(rootIdx, quality)
                    val isPicked = selectedChords.contains(baseChord)
                    val songPickCount = pickedCounts[baseChord] ?: 0
                    val isPickMode = isSelectingChords || isPickingSongChords
                    val isHighlightedInPick = (isSelectingChords && isPicked) || (isPickingSongChords && songPickCount > 0)
                    val isInSongHighlight = !isPickMode && highlightedSongChords.contains(baseChord)
                    val hasSongHighlights = !isPickMode && highlightedSongChords.isNotEmpty()
                    val isSelected = !isPickMode && activeChord == baseChord
                    val isPressed = !isPickMode && pressedChord == baseChord
                    val baseColor = OmnichordTheory.COLUMN_COLORS[baseChord.rootIndex]
                    val useNeighbors = showHarmonicNeighbors && !isPickMode
                    val neighborAnchor = lockedNeighborAnchor ?: activeChord
                    val neighborTier = if (useNeighbors) {
                        harmonicNeighborTier(neighborAnchor, baseChord)
                    } else {
                        NeighborTier.ACTIVE
                    }
                    val hasSecondaryOverlay = useNeighbors && lockedNeighborAnchor != null && activeChord != lockedNeighborAnchor
                    val secondaryTier = if (hasSecondaryOverlay) {
                        harmonicNeighborTier(activeChord, baseChord)
                    } else {
                        NeighborTier.OUTSIDE
                    }
                    val isDiatonicBridge = hasSecondaryOverlay &&
                        neighborTier != NeighborTier.OUTSIDE &&
                        secondaryTier == NeighborTier.DIATONIC
                    val isColorBridge = hasSecondaryOverlay &&
                        neighborTier != NeighborTier.OUTSIDE &&
                        secondaryTier == NeighborTier.COLOR
                    val isOutsidePull = hasSecondaryOverlay &&
                        neighborTier == NeighborTier.OUTSIDE &&
                        secondaryTier == NeighborTier.DIATONIC
                    val vividColor = if (useNeighbors) boostVivid(baseColor) else baseColor
                    val fillColor = when {
                        isPickMode && isHighlightedInPick -> baseColor.copy(alpha = 0.80f)
                        isPickMode -> baseColor.copy(alpha = 0.28f)
                        useNeighbors -> when (neighborTier) {
                            NeighborTier.ACTIVE -> baseColor.copy(alpha = 0.76f)
                            NeighborTier.DIATONIC -> Color(0xFF1A1E26).copy(alpha = 0.58f)
                            NeighborTier.COLOR -> Color(0xFF181B22).copy(alpha = 0.48f)
                            NeighborTier.OUTSIDE -> Color(0xFF161920).copy(alpha = 0.38f)
                        }
                        isPressed -> baseColor.copy(alpha = 0.88f)
                        isSelected -> baseColor.copy(alpha = 0.78f)
                        hasSongHighlights && isInSongHighlight -> baseColor.copy(alpha = 0.68f)
                        hasSongHighlights -> baseColor.copy(alpha = 0.24f)
                        else -> baseColor.copy(alpha = 0.48f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(fillColor)
                            .then(
                                if (isScrollable) {
                                    Modifier.pointerInput(baseChord, isSelectingChords, isPickingSongChords) {
                                        detectTapGestures(
                                            onPress = {
                                                when {
                                                    currentSelecting -> currentOnToggleSelection(baseChord)
                                                    currentPickingSong -> currentOnPickForSong(baseChord)
                                                    else -> {
                                                        currentOnSelect(baseChord, true)
                                                        tryAwaitRelease()
                                                        currentOnRelease()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .then(
                                when {
                                    isPickMode && isHighlightedInPick -> Modifier.border(
                                        width = 2.dp,
                                        color = Color(0xFF38BDF8),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    isPressed -> Modifier.border(
                                        width = 2.dp,
                                        color = Color(0xFF38BDF8),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    isSelected -> Modifier.border(
                                        width = if (padPlaying) 2.dp else 1.5.dp,
                                        color = if (padPlaying) Color.White else Color(0x99FFFFFF),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    isInSongHighlight -> Modifier.border(
                                        width = 1.75.dp,
                                        color = Color(0xFFFBBF24),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    useNeighbors -> Modifier.border(
                                        width = when {
                                            isDiatonicBridge -> 1.25.dp
                                            isOutsidePull -> 0.85.dp
                                            else -> 0.75.dp
                                        },
                                        color = when {
                                            isDiatonicBridge -> Color.White.copy(alpha = 0.72f)
                                            isColorBridge -> Color.White.copy(alpha = 0.36f)
                                            isOutsidePull -> vividColor.copy(alpha = 0.30f)
                                            neighborTier == NeighborTier.DIATONIC -> vividColor.copy(alpha = 0.30f)
                                            neighborTier == NeighborTier.COLOR -> vividColor.copy(alpha = 0.14f)
                                            neighborTier == NeighborTier.OUTSIDE -> Color(0xFF232833)
                                            else -> Color.White.copy(alpha = 0.9f)
                                        },
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    else -> Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (useNeighbors && neighborTier != NeighborTier.OUTSIDE) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width * 0.5f, size.height * 0.55f)
                                val radius = size.width * when (neighborTier) {
                                    NeighborTier.ACTIVE -> 0.95f
                                    NeighborTier.DIATONIC -> 0.85f
                                    else -> 0.65f
                                }
                                val alpha = when (neighborTier) {
                                    NeighborTier.ACTIVE -> 0.68f
                                    NeighborTier.DIATONIC -> 0.56f
                                    else -> 0.28f
                                }
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            vividColor.copy(alpha = alpha),
                                            baseColor.copy(alpha = alpha * 0.35f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = radius
                                    ),
                                    center = center,
                                    radius = radius
                                )
                            }
                        }
                        if (isInSongHighlight) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFBBF24))
                            )
                        }
                        if (isDiatonicBridge) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.88f))
                            )
                        }
                        val displayLabel = when {
                            isSelectingChords && isPicked -> "✓${baseChord.label}"
                            isPickingSongChords && songPickCount > 1 -> "${baseChord.label}×$songPickCount"
                            isPickingSongChords && songPickCount == 1 -> "✓${baseChord.label}"
                            else -> baseChord.label
                        }
                        val labelColor = when {
                            isPickMode && !isHighlightedInPick -> Color(0xCCF1F5F9)
                            hasSongHighlights && isInSongHighlight -> Color.White
                            hasSongHighlights && !useNeighbors -> Color(0xA6F1F5F9)
                            useNeighbors && neighborTier == NeighborTier.OUTSIDE -> Color(0xB894A3B8)
                            useNeighbors && neighborTier == NeighborTier.COLOR -> Color(0xFFF1F5F9)
                            else -> Color.White
                        }
                        Text(
                            text = displayLabel,
                            color = labelColor,
                            fontSize = fontSize,
                            fontWeight = if (useNeighbors && (neighborTier == NeighborTier.ACTIVE || neighborTier == NeighborTier.DIATONIC)) {
                                FontWeight.Bold
                            } else {
                                FontWeight.SemiBold
                            },
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.85f),
                                    offset = Offset(0f, 1f),
                                    blurRadius = 6f
                                )
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    if (isScrollable) {
        Column(
            modifier = modifier.then(
                if (isPortraitGrid) Modifier.horizontalScroll(scrollState)
                else Modifier.verticalScroll(scrollState)
            ),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            gridContent()
        }
    } else {
        Column(
            modifier = modifier.pointerInput(qualities, rootOrder) {
                awaitPointerEventScope {
                    val activePointers = mutableMapOf<PointerId, OmnichordChord>()

                    fun baseChordAt(pos: Offset): OmnichordChord {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val qList = currentQualities
                        val rOrder = currentRootOrder
                        return if (currentPortrait) {
                            val row = ((pos.y / h) * rOrder.size).toInt().coerceIn(0, rOrder.size - 1)
                            val col = ((pos.x / w) * qList.size).toInt().coerceIn(0, qList.size - 1)
                            OmnichordChord(rOrder[row], qList[col])
                        } else {
                            val col = ((pos.x / w) * rOrder.size).toInt().coerceIn(0, rOrder.size - 1)
                            val row = ((pos.y / h) * qList.size).toInt().coerceIn(0, qList.size - 1)
                            OmnichordChord(rOrder[col], qList[row])
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        var anyChanged = false
                        for (change in event.changes) {
                            if (change.pressed) {
                                val baseChord = baseChordAt(change.position)
                                if (currentSelecting || currentPickingSong) {
                                    if (!activePointers.containsKey(change.id)) {
                                        activePointers[change.id] = baseChord
                                        if (currentSelecting) {
                                            currentOnToggleSelection(baseChord)
                                        } else {
                                            currentOnPickForSong(baseChord)
                                        }
                                    }
                                } else {
                                    val prev = activePointers[change.id]
                                    if (prev == null) {
                                        activePointers[change.id] = baseChord
                                        currentOnSelect(baseChord, true)
                                        anyChanged = true
                                    } else if (prev != baseChord) {
                                        activePointers[change.id] = baseChord
                                        currentOnSelect(baseChord, false)
                                        anyChanged = true
                                    }
                                }
                                change.consume()
                            } else if (activePointers.remove(change.id) != null) {
                                change.consume()
                                anyChanged = true
                            }
                        }
                        if (!currentSelecting && !currentPickingSong && anyChanged && activePointers.isEmpty()) {
                            currentOnRelease()
                        }
                    }
                }
            },
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            gridContent()
        }
    }
}

@Composable
private fun SongChordGrid(
    chords: List<OmnichordChord>,
    activePadIndex: Int?,
    pressedPadIndex: Int?,
    padPlaying: Boolean,
    isPortraitGrid: Boolean,
    onSelectPad: (Int, OmnichordChord, Boolean) -> Unit,
    onReleasePad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val count = chords.size
    val cols = if (isPortraitGrid) {
        when {
            count <= 2 -> 1
            count <= 6 -> 2
            count <= 12 -> 3
            else -> 4
        }
    } else {
        when {
            count <= 3 -> count.coerceAtLeast(1)
            count <= 8 -> 4
            count <= 15 -> 5
            else -> 6
        }
    }
    val rows = ((count + cols - 1) / cols).coerceAtLeast(1)

    val currentList by rememberUpdatedState(chords)
    val currentOnSelect by rememberUpdatedState(onSelectPad)
    val currentOnRelease by rememberUpdatedState(onReleasePad)

    Column(
        modifier = modifier.pointerInput(chords, cols, rows) {
            awaitPointerEventScope {
                val activePointers = mutableMapOf<PointerId, Int>()

                fun padIndexAt(pos: Offset): Int? {
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val c = ((pos.x / w) * cols).toInt().coerceIn(0, cols - 1)
                    val r = ((pos.y / h) * rows).toInt().coerceIn(0, rows - 1)
                    val idx = r * cols + c
                    return idx.takeIf { it in currentList.indices }
                }

                while (true) {
                    val event = awaitPointerEvent()
                    var anyChanged = false
                    for (change in event.changes) {
                        if (change.pressed) {
                            val padIdx = padIndexAt(change.position)
                            if (padIdx != null) {
                                val chord = currentList[padIdx]
                                val prev = activePointers[change.id]
                                if (prev == null) {
                                    activePointers[change.id] = padIdx
                                    currentOnSelect(padIdx, chord, true)
                                    anyChanged = true
                                } else if (prev != padIdx) {
                                    activePointers[change.id] = padIdx
                                    currentOnSelect(padIdx, chord, false)
                                    anyChanged = true
                                }
                            }
                            change.consume()
                        } else if (activePointers.remove(change.id) != null) {
                            change.consume()
                            anyChanged = true
                        }
                    }
                    if (anyChanged && activePointers.isEmpty()) {
                        currentOnRelease()
                    }
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val padFontSize = when {
            count <= 4 -> 22.sp
            count <= 9 -> 18.sp
            else -> 15.sp
        }
        for (r in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    if (idx < chords.size) {
                        val chord = chords[idx]
                        val isSelected = activePadIndex == idx
                        val isPressed = pressedPadIndex == idx
                        val baseColor = OmnichordTheory.COLUMN_COLORS[chord.rootIndex]
                        val fillColor = when {
                            isPressed -> baseColor.copy(alpha = 0.88f)
                            isSelected -> baseColor.copy(alpha = 0.78f)
                            else -> baseColor.copy(alpha = 0.48f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(fillColor)
                                .then(
                                    when {
                                        isPressed -> Modifier.border(
                                            width = 2.5.dp,
                                            color = Color(0xFF38BDF8),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        isSelected -> Modifier.border(
                                            width = if (padPlaying) 2.5.dp else 1.5.dp,
                                            color = if (padPlaying) Color.White else Color(0x99FFFFFF),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        else -> Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chord.label,
                                color = Color(0xFFF1F5F9),
                                fontSize = padFontSize,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedChordGrid(
    selectedChords: List<OmnichordChord>,
    activeChord: OmnichordChord,
    pressedChord: OmnichordChord?,
    padPlaying: Boolean,
    isPortraitGrid: Boolean,
    onSelectChord: (OmnichordChord, Boolean) -> Unit,
    onReleaseChord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val count = selectedChords.size
    val cols = if (isPortraitGrid) {
        when {
            count <= 2 -> 1
            count <= 6 -> 2
            count <= 12 -> 3
            else -> 4
        }
    } else {
        when {
            count <= 3 -> count.coerceAtLeast(1)
            count <= 8 -> 4
            count <= 15 -> 5
            else -> 6
        }
    }
    val rows = ((count + cols - 1) / cols).coerceAtLeast(1)

    val currentList by rememberUpdatedState(selectedChords)
    val currentOnSelect by rememberUpdatedState(onSelectChord)
    val currentOnRelease by rememberUpdatedState(onReleaseChord)

    Column(
        modifier = modifier.pointerInput(selectedChords, cols, rows) {
            awaitPointerEventScope {
                val activePointers = mutableMapOf<PointerId, OmnichordChord>()

                fun baseChordAt(pos: Offset): OmnichordChord? {
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val c = ((pos.x / w) * cols).toInt().coerceIn(0, cols - 1)
                    val r = ((pos.y / h) * rows).toInt().coerceIn(0, rows - 1)
                    val idx = r * cols + c
                    return currentList.getOrNull(idx)
                }

                while (true) {
                    val event = awaitPointerEvent()
                    var anyChanged = false
                    for (change in event.changes) {
                        if (change.pressed) {
                            val baseChord = baseChordAt(change.position)
                            if (baseChord != null) {
                                val prev = activePointers[change.id]
                                if (prev == null) {
                                    activePointers[change.id] = baseChord
                                    currentOnSelect(baseChord, true)
                                    anyChanged = true
                                } else if (prev != baseChord) {
                                    activePointers[change.id] = baseChord
                                    currentOnSelect(baseChord, false)
                                    anyChanged = true
                                }
                            }
                            change.consume()
                        } else if (activePointers.remove(change.id) != null) {
                            change.consume()
                            anyChanged = true
                        }
                    }
                    if (anyChanged && activePointers.isEmpty()) {
                        currentOnRelease()
                    }
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val padFontSize = when {
            count <= 4 -> 22.sp
            count <= 9 -> 18.sp
            else -> 15.sp
        }
        for (r in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    if (idx < selectedChords.size) {
                        val baseChord = selectedChords[idx]
                        val isSelected = activeChord == baseChord
                        val isPressed = pressedChord == baseChord
                        val baseColor = OmnichordTheory.COLUMN_COLORS[baseChord.rootIndex]
                        val fillColor = when {
                            isPressed -> baseColor.copy(alpha = 1f)
                            isSelected -> baseColor.copy(alpha = 0.98f)
                            else -> baseColor.copy(alpha = 0.85f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(fillColor)
                                .then(
                                    when {
                                        isPressed -> Modifier.border(
                                            width = 2.5.dp,
                                            color = Color(0xFF38BDF8),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        isSelected -> Modifier.border(
                                            width = if (padPlaying) 2.5.dp else 1.5.dp,
                                            color = if (padPlaying) Color.White else Color(0x99FFFFFF),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        else -> Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = baseChord.label,
                                color = Color(0xFFF1F5F9),
                                fontSize = padFontSize,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Strumplate(
    chord: OmnichordChord,
    closeVoicing: Boolean,
    stringHitTimes: List<Long>,
    hitSerial: Int,
    horizontal: Boolean,
    onTriggerString: (Int, Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stringCount = stringHitTimes.size
    val notes = remember(chord, stringCount, closeVoicing) { chord.strumMidiNotes(stringCount, closeVoicing) }
    val currentNotes by rememberUpdatedState(notes)
    val currentOnTrigger by rememberUpdatedState(onTriggerString)
    val currentHorizontal by rememberUpdatedState(horizontal)

    var nowMs by remember { mutableLongStateOf(0L) }
    val glowDurationMs = 300L

    LaunchedEffect(hitSerial) {
        if (hitSerial == 0) return@LaunchedEffect
        while (true) {
            val t = System.currentTimeMillis()
            nowMs = t
            val anyAlive = stringHitTimes.any { it > 0L && (t - it) < glowDurationMs }
            if (!anyAlive) break
            withFrameMillis { }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A1D24).copy(alpha = 0.52f))
            .border(1.dp, Color(0xFF4B5563).copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .pointerInput(stringCount) {
                awaitPointerEventScope {
                    val pointerStringMap = mutableMapOf<PointerId, Int>()
                    val pointerPosMap = mutableMapOf<PointerId, Offset>()

                    fun indexAt(pos: Offset): Int {
                        val norm = if (currentHorizontal) {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            (pos.x / w).coerceIn(0f, 0.9999f)
                        } else {
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            (1f - (pos.y / h)).coerceIn(0f, 0.9999f)
                        }
                        return (norm * stringCount).toInt().coerceIn(0, stringCount - 1)
                    }

                    fun velocityFor(prev: Offset?, curr: Offset): Float {
                        if (prev == null) return 0.70f
                        val dist = hypot((curr.x - prev.x).toDouble(), (curr.y - prev.y).toDouble()).toFloat()
                        return (0.50f + (dist / 90f) * 0.50f).coerceIn(0.45f, 1.0f)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            if (change.pressed) {
                                val idx = indexAt(change.position)
                                val prevIdx = pointerStringMap[change.id]
                                val vel = velocityFor(pointerPosMap[change.id], change.position)
                                pointerPosMap[change.id] = change.position

                                if (prevIdx == null) {
                                    pointerStringMap[change.id] = idx
                                    currentOnTrigger(idx, currentNotes[idx], vel)
                                } else if (idx != prevIdx) {
                                    val step = if (idx > prevIdx) 1 else -1
                                    var i = prevIdx + step
                                    while (true) {
                                        currentOnTrigger(i, currentNotes[i], vel)
                                        if (i == idx) break
                                        i += step
                                    }
                                    pointerStringMap[change.id] = idx
                                }
                                change.consume()
                            } else {
                                pointerStringMap.remove(change.id)
                                pointerPosMap.remove(change.id)
                            }
                        }
                    }
                }
            }
    ) {
        val intervalSize = chord.quality.intervals.size.coerceAtLeast(1)

        if (horizontal) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (idx in 0 until stringCount) {
                    val age = nowMs - stringHitTimes[idx]
                    val glow = if (stringHitTimes[idx] > 0L && age in 0 until glowDurationMs) {
                        1f - (age.toFloat() / glowDurationMs)
                    } else {
                        0f
                    }
                    val isRoot = idx % intervalSize == 0
                    val baseColor = if (isRoot) Color(0xFF7A7A7A) else Color(0xFF555555)
                    val color = if (glow > 0f) {
                        Color(
                            red = baseColor.red + (0.22f - baseColor.red) * glow,
                            green = baseColor.green + (0.74f - baseColor.green) * glow,
                            blue = baseColor.blue + (0.97f - baseColor.blue) * glow,
                            alpha = 1f
                        )
                    } else {
                        baseColor
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width((1f + 2.5f * glow + if (isRoot) 0.5f else 0f).dp)
                            .background(color)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (displayIdx in (stringCount - 1) downTo 0) {
                    val age = nowMs - stringHitTimes[displayIdx]
                    val glow = if (stringHitTimes[displayIdx] > 0L && age in 0 until glowDurationMs) {
                        1f - (age.toFloat() / glowDurationMs)
                    } else {
                        0f
                    }
                    val isRoot = displayIdx % intervalSize == 0
                    val baseColor = if (isRoot) Color(0xFF7A7A7A) else Color(0xFF555555)
                    val color = if (glow > 0f) {
                        Color(
                            red = baseColor.red + (0.22f - baseColor.red) * glow,
                            green = baseColor.green + (0.74f - baseColor.green) * glow,
                            blue = baseColor.blue + (0.97f - baseColor.blue) * glow,
                            alpha = 1f
                        )
                    } else {
                        baseColor
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((1f + 2.5f * glow + if (isRoot) 0.5f else 0f).dp)
                            .background(color)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordTypesDialog(
    visibleQualities: Set<OmnichordQuality>,
    onToggleQuality: (OmnichordQuality) -> Unit,
    onSetQualities: (List<OmnichordQuality>) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF1E222A),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chord Types (${visibleQualities.size}/${OmnichordQuality.entries.size})",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ControlChip(
                            label = "Core",
                            active = false,
                            onClick = { onSetQualities(OmnichordQuality.forBank(ChordBank.CORE)) }
                        )
                        ControlChip(
                            label = "All",
                            active = false,
                            onClick = { onSetQualities(OmnichordQuality.entries) }
                        )
                        ControlChip(
                            label = "Done",
                            active = true,
                            onClick = onDismiss
                        )
                    }
                }

                ChordBank.entries.forEach { bank ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bank.label,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OmnichordQuality.forBank(bank).forEach { quality ->
                                val active = quality in visibleQualities
                                val label = if (quality.suffix.isEmpty()) "Maj" else quality.suffix
                                Surface(
                                    color = if (active) Color(0xFF0284C7) else Color(0xFF2B303B),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .border(
                                            width = 1.dp,
                                            color = if (active) Color(0xFF38BDF8) else Color(0xFF3F4756),
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onToggleQuality(quality) }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) Color.White else Color(0xFFCBD5E1),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
private fun ControlChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color(0xFF334155) else Color(0xFF2B2B2B),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (active) Color(0xFF64748B) else Color(0xFF404040),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

private fun boostVivid(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            255,
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        ),
        hsv
    )
    hsv[1] = (hsv[1] * 1.15f).coerceIn(0.65f, 1f)
    hsv[2] = (hsv[2] * 1.35f).coerceIn(0.75f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun shiftHue(color: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            255,
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        ),
        hsv
    )
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
private fun AmbientBottomUnderglow(
    chord: OmnichordChord,
    padPlaying: Boolean,
    strumSerial: Int,
    modifier: Modifier = Modifier
) {
    // Press / strum energy surge that blooms on chord press or strum and decays smoothly
    val surge = remember { Animatable(0f) }
    LaunchedEffect(chord, strumSerial) {
        if (padPlaying || strumSerial > 0) {
            surge.snapTo(1f)
            surge.animateTo(0f, animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing))
        }
    }

    val baseIntensity by animateFloatAsState(
        targetValue = if (padPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = if (padPlaying) 240 else 900, easing = FastOutSlowInEasing),
        label = "glowIntensity"
    )
    val intensity = (baseIntensity * 0.85f + surge.value * 0.55f).coerceIn(0f, 1.15f)

    // Chord-quality-aware color harmony
    val targetPrimary = remember(chord) {
        boostVivid(OmnichordTheory.COLUMN_COLORS[chord.rootIndex])
    }
    val targetSecondary = remember(chord) {
        val intervals = chord.quality.intervals
        if (intervals.size >= 4) {
            val topNoteRoot = (chord.rootIndex + intervals.last()) % 12
            boostVivid(OmnichordTheory.COLUMN_COLORS[topNoteRoot])
        } else if (intervals.getOrNull(1) == 3) {
            shiftHue(targetPrimary, -28f)
        } else {
            shiftHue(targetPrimary, 24f)
        }
    }
    val targetTertiary = remember(chord) {
        shiftHue(targetPrimary, if (chord.quality.intervals.getOrNull(1) == 3) 34f else -32f)
    }

    val primary by animateColorAsState(targetPrimary, tween(420), label = "glowPrimary")
    val secondary by animateColorAsState(targetSecondary, tween(420), label = "glowSecondary")
    val tertiary by animateColorAsState(targetTertiary, tween(420), label = "glowTertiary")

    // Zero battery drain when idle: only run infinite drift while visible
    if (intensity <= 0.01f) return

    val infiniteTransition = rememberInfiniteTransition(label = "underglowDrift")
    val drift1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift1"
    )
    val drift2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift2"
    )
    val drift3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift3"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val alphaScale = intensity.coerceIn(0f, 1f)
        val radiusBoost = 1f + surge.value * 0.16f

        // Lobe 1: wide primary pool anchored low-left, drifting asymmetrically
        val c1 = Offset(w * (0.18f + drift1 * 0.24f), h * 0.98f)
        val r1 = w * 0.88f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.72f * alphaScale),
                    primary.copy(alpha = 0.28f * alphaScale),
                    Color.Transparent
                ),
                center = c1,
                radius = r1
            ),
            center = c1,
            radius = r1
        )

        // Lobe 2: quality-tinted secondary bloom drifting along right side
        val c2 = Offset(w * (0.82f - drift2 * 0.26f), h * 0.94f)
        val r2 = w * 0.72f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = 0.64f * alphaScale),
                    secondary.copy(alpha = 0.22f * alphaScale),
                    Color.Transparent
                ),
                center = c2,
                radius = r2
            ),
            center = c2,
            radius = r2
        )

        // Lobe 3: smaller tertiary accent crawling independently across bottom edge
        val c3 = Offset(w * (0.38f + drift3 * 0.36f), h * 1.00f)
        val r3 = w * 0.52f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = 0.56f * alphaScale),
                    Color.Transparent
                ),
                center = c3,
                radius = r3
            ),
            center = c3,
            radius = r3
        )

        // Uneven luminous bottom rim highlight
        val rimStart = w * (0.04f + drift1 * 0.22f)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    primary.copy(alpha = 0.95f * alphaScale),
                    secondary.copy(alpha = 0.85f * alphaScale),
                    Color.Transparent
                ),
                startX = rimStart,
                endX = rimStart + w * 0.70f
            ),
            topLeft = Offset(0f, h - 8f),
            size = Size(w, 8f)
        )
    }
}
