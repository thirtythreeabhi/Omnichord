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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private enum class SongSortOrder(val label: String) {
    MOST_PLAYED("Most played"),
    LEAST_PLAYED("Least played"),
    RECENT("Recent"),
    AZ("A–Z");

    fun next(): SongSortOrder {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

@Composable
fun SongsDialog(
    songs: List<Song>,
    playCounts: Map<String, Int> = emptyMap(),
    activeSongId: String?,
    onPlaySong: (Song) -> Unit,
    onNewSong: () -> Unit,
    onEditSong: (Song) -> Unit,
    onDeleteSong: (String) -> Unit,
    onOpenImport: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(SongSortOrder.MOST_PLAYED) }

    val displayedSongs = remember(songs, playCounts, searchQuery, sortOrder) {
        val query = searchQuery.trim()
        val filtered = if (query.isEmpty()) {
            songs
        } else {
            songs.filter { it.name.contains(query, ignoreCase = true) }
        }
        when (sortOrder) {
            SongSortOrder.MOST_PLAYED -> filtered.sortedByDescending { playCounts[it.id] ?: 0 }
            SongSortOrder.LEAST_PLAYED -> filtered.sortedBy { playCounts[it.id] ?: 0 }
            SongSortOrder.RECENT -> filtered
            SongSortOrder.AZ -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF131720),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .border(1.dp, Color(0xFF283244), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF334155))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Songs",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "${songs.size} saved"
                            } else {
                                "${displayedSongs.size} of ${songs.size} saved"
                            },
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF0284C7),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable(onClick = onNewSong)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "New",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            color = Color(0xFF1E2533),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenImport)
                        ) {
                            Icon(
                                Icons.Rounded.UploadFile,
                                contentDescription = "Import",
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.padding(6.dp).size(16.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF1E2533),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                                .clickable(onClick = onDismiss)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.padding(6.dp).size(16.dp)
                            )
                        }
                    }
                }

                if (songs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0B0E14))
                                .border(1.dp, Color(0xFF283244), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search ${songs.size} songs...",
                                        color = Color(0xFF64748B),
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                    cursorBrush = SolidColor(Color(0xFF38BDF8)),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E2533))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                                .clickable { sortOrder = sortOrder.next() }
                                .padding(horizontal = 9.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort songs",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = sortOrder.label,
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (songs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1B212E))
                            .border(1.dp, Color(0xFF2A3447), RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved songs yet. Tap + New to pick chords from the board, or Import to paste AI-generated JSON.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                } else if (displayedSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1B212E))
                            .border(1.dp, Color(0xFF2A3447), RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No songs match \"${searchQuery.trim()}\".",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = displayedSongs, key = { it.id }) { song ->
                            val isActive = song.id == activeSongId
                            val brightAccent = remember(song.chords) {
                                val firstRoot = song.chords.firstOrNull()?.rootIndex ?: 0
                                lerp(OmnichordTheory.COLUMN_COLORS[firstRoot], Color.White, 0.30f)
                            }
                            val cardBg = remember(isActive) {
                                if (isActive) {
                                    Brush.horizontalGradient(listOf(Color(0xFF1A2B42), Color(0xFF172233)))
                                } else {
                                    Brush.horizontalGradient(listOf(Color(0xFF1B212E), Color(0xFF1B212E)))
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) Color(0xFF38BDF8) else Color(0xFF2A3447),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onPlaySong(song) }
                                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (isActive) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Playing",
                                                tint = brightAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = song.name,
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        song.chords.forEach { chord ->
                                            val cColor = OmnichordTheory.COLUMN_COLORS[chord.rootIndex]
                                            Text(
                                                text = chord.label,
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(cColor.copy(alpha = 0.85f))
                                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onEditSong(song) }
                                            .padding(7.dp)
                                            .size(16.dp)
                                    )
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFEF4444).copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onDeleteSong(song.id) }
                                            .padding(7.dp)
                                            .size(16.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongEditorDialog(
    isEditing: Boolean,
    name: String,
    chords: List<OmnichordChord>,
    onNameChange: (String) -> Unit,
    onPickFromBoard: () -> Unit,
    onRemoveChordAt: (Int) -> Unit,
    onClearChords: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val canSave = name.trim().isNotEmpty() && chords.isNotEmpty()

    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = Color(0xFF1E222A),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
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
                        text = if (isEditing) "Edit Song" else "New Song",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    SongActionChip(label = "Cancel", active = false, onClick = onCancel)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Song name", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color(0xFF475569),
                        focusedLabelColor = Color(0xFF38BDF8),
                        unfocusedLabelColor = Color(0xFF94A3B8),
                        cursorColor = Color(0xFF38BDF8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chords (${chords.size})",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (chords.isNotEmpty()) {
                            SongActionChip(label = "Clear", active = false, onClick = onClearChords)
                        }
                        SongActionChip(
                            label = "Pick from Board",
                            active = true,
                            onClick = onPickFromBoard
                        )
                    }
                }

                if (chords.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF262B35))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap \"Pick from Board\" to add chords in song order.",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.5.sp
                        )
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chords.forEachIndexed { index, chord ->
                            Surface(
                                color = OmnichordTheory.COLUMN_COLORS[chord.rootIndex],
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { onRemoveChordAt(index) }
                            ) {
                                Text(
                                    text = "${chord.label} ×",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (canSave) Color(0xFF0284C7) else Color(0xFF334155),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clickable(enabled = canSave, onClick = onSave)
                    ) {
                        Text(
                            text = "Save Song",
                            color = if (canSave) Color.White else Color(0xFF64748B),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImportSongsDialog(
    onImport: (List<Song>) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var jsonText by remember { mutableStateOf("") }
    var copiedSchema by remember { mutableStateOf(false) }
    val validation = remember(jsonText) {
        if (jsonText.isBlank()) null else SongJson.validateImport(jsonText)
    }

    val canSave = validation != null &&
        validation.recognizedSongs.isNotEmpty() &&
        validation.errors.isEmpty()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF1E222A),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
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
                        text = "Import Songs (JSON)",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SongActionChip(
                            label = if (copiedSchema) "Schema Copied" else "Copy Schema",
                            active = copiedSchema,
                            onClick = {
                                clipboard.setText(AnnotatedString(SongJson.IMPORT_SCHEMA))
                                copiedSchema = true
                            }
                        )
                        SongActionChip(label = "Close", active = false, onClick = onDismiss)
                    }
                }

                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    label = { Text("Paste AI-generated JSON", fontSize = 12.sp) },
                    minLines = 5,
                    maxLines = 8,
                    textStyle = TextStyle(
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color(0xFF475569),
                        focusedLabelColor = Color(0xFF38BDF8),
                        unfocusedLabelColor = Color(0xFF94A3B8),
                        cursorColor = Color(0xFF38BDF8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (validation != null) {
                    if (validation.errors.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF3B181E))
                                .border(1.dp, Color(0xFF991B1B), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Errors (${validation.errors.size})",
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            validation.errors.forEach { err ->
                                Text(
                                    text = "• $err",
                                    color = Color(0xFFFECACA),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    if (validation.recognizedSongs.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF162C25))
                                .border(1.dp, Color(0xFF065F46), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Recognized Songs (${validation.recognizedSongs.size})",
                                color = Color(0xFF6EE7B7),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            validation.recognizedSongs.forEach { song ->
                                Text(
                                    text = "• ${song.name}: ${song.chords.joinToString(", ") { it.label }}",
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val count = validation?.recognizedSongs?.size ?: 0
                    Surface(
                        color = if (canSave) Color(0xFF0284C7) else Color(0xFF334155),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable(enabled = canSave) {
                            validation?.let { onImport(it.recognizedSongs) }
                        }
                    ) {
                        Text(
                            text = if (count > 0) "Save $count Song${if (count == 1) "" else "s"}" else "Save Songs",
                            color = if (canSave) Color.White else Color(0xFF64748B),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongActionChip(
    label: String,
    active: Boolean,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val bg = accentColor ?: if (active) Color(0xFF0284C7) else Color(0xFF2B303B)
    val border = if (accentColor != null) Color(0xFFEF4444) else if (active) Color(0xFF38BDF8) else Color(0xFF475569)
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
