package com.omnichord.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun SongsDialog(
    songs: List<Song>,
    activeSongId: String?,
    onPlaySong: (Song) -> Unit,
    onNewSong: () -> Unit,
    onEditSong: (Song) -> Unit,
    onDeleteSong: (String) -> Unit,
    onOpenImport: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredSongs = remember(songs, searchQuery) {
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            songs
        } else {
            songs.filter { it.name.contains(query, ignoreCase = true) }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF1E222A),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            "Songs (${songs.size})"
                        } else {
                            "Songs (${filteredSongs.size}/${songs.size})"
                        },
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SongActionChip(label = "+ New", active = true, onClick = onNewSong)
                        SongActionChip(label = "Import", active = false, onClick = onOpenImport)
                        SongActionChip(label = "Close", active = false, onClick = onDismiss)
                    }
                }

                if (songs.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search songs...", fontSize = 12.sp) },
                        singleLine = true,
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                Text(
                                    text = "×",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 18.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { searchQuery = "" }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else null,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color(0xFF475569),
                            focusedPlaceholderColor = Color(0xFF64748B),
                            unfocusedPlaceholderColor = Color(0xFF94A3B8),
                            cursorColor = Color(0xFF38BDF8)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (songs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF262B35))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved songs yet. Tap + New to pick chords from the board, or Import to paste AI-generated JSON.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                } else if (filteredSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF262B35))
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
                        items(items = filteredSongs, key = { it.id }) { song ->
                            val isActive = song.id == activeSongId
                            val chordSummary = remember(song.chords) {
                                song.chords.joinToString(" · ") { it.label }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) Color(0xFF1E3A5F) else Color(0xFF262B35))
                                    .border(
                                        1.dp,
                                        if (isActive) Color(0xFF38BDF8) else Color(0xFF374151),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onPlaySong(song) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = song.name,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = chordSummary,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SongActionChip(
                                        label = "Edit",
                                        active = false,
                                        onClick = { onEditSong(song) }
                                    )
                                    SongActionChip(
                                        label = "Del",
                                        active = false,
                                        accentColor = Color(0xFF7F1D1D),
                                        onClick = { onDeleteSong(song.id) }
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
