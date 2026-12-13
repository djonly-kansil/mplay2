package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.PlaylistSummary
import com.example.data.library.EditableSongTags
import com.example.data.model.AudioMetadataEdit
import com.example.data.model.Song
import com.example.player.PlaybackState
import com.example.ui.theme.MplayGold

@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("playlist_confirm_button")
            ) {
                Text(text = confirmLabel, color = MplayGold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun EditMetadataDialog(
    song: Song,
    initialTags: EditableSongTags?,
    onDismiss: () -> Unit,
    onSave: (AudioMetadataEdit) -> Unit
) {
    var title by remember(song.id, initialTags) { mutableStateOf(initialTags?.title ?: song.title) }
    var artist by remember(song.id, initialTags) { mutableStateOf(initialTags?.artist ?: song.artist) }
    var album by remember(song.id, initialTags) { mutableStateOf(initialTags?.album ?: song.album) }
    var track by remember(song.id, initialTags) {
        mutableStateOf(initialTags?.trackNumber ?: song.trackNumber.takeIf { it > 0 }?.toString().orEmpty())
    }
    var year by remember(song.id, initialTags) {
        mutableStateOf(initialTags?.year ?: song.year.takeIf { it > 0 }?.toString().orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.metadata_edit_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.metadata_field_title)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_meta_title")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.metadata_field_artist)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_meta_artist")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.metadata_field_album)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_meta_album")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = track,
                        onValueChange = { input ->
                            track = input.filter { it.isDigit() || it == '/' }.take(6)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.metadata_field_track)) },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_meta_track")
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { input ->
                            year = input.filter { it.isDigit() }.take(4)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.metadata_field_year)) },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_meta_year")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            AudioMetadataEdit(
                                title = title.trim(),
                                artist = artist.trim(),
                                album = album.trim(),
                                trackNumber = track.trim(),
                                year = year.trim()
                            )
                        )
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MplayGold,
                    contentColor = Color(0xFF141106)
                ),
                modifier = Modifier.testTag("edit_meta_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun EditLyricsDialog(
    initialLyrics: String,
    currentPositionMs: Long,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var lyricsText by remember(initialLyrics) { mutableStateOf(initialLyrics) }
    val currentTag = remember(currentPositionMs) {
        val mins = currentPositionMs / 60_000L
        val secs = (currentPositionMs % 60_000L) / 1000L
        val cs = (currentPositionMs % 1000L) / 10L
        String.format(java.util.Locale.US, "[%02d:%02d.%02d]", mins, secs, cs)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.lyrics_edit_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val prefix = if (lyricsText.isEmpty() || lyricsText.endsWith("\n")) "" else "\n"
                        lyricsText = "$lyricsText$prefix$currentTag"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MplayGold)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.lyrics_insert_timestamp, currentTag),
                        color = MplayGold
                    )
                }

                OutlinedTextField(
                    value = lyricsText,
                    onValueChange = { lyricsText = it },
                    placeholder = { Text(stringResource(R.string.lyrics_edit_hint)) },
                    minLines = 8,
                    maxLines = 14,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MplayGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .testTag("edit_lyrics_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(lyricsText)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MplayGold,
                    contentColor = Color(0xFF141106)
                ),
                modifier = Modifier.testTag("edit_lyrics_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongOptionsSheet(
    song: Song,
    isFavorite: Boolean,
    playlists: List<PlaylistSummary>,
    extraRemovePlaylistLabel: String? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
    onEditMetadata: () -> Unit,
    onDeleteFromSystem: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onCreatePlaylistAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreatePlaylist by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtImage(
                    artUri = song.albumArtUri,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            SheetActionRow(
                icon = {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = MplayGold
                    )
                },
                label = stringResource(R.string.cd_favorite),
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                }
            )

            SheetActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                },
                label = stringResource(R.string.action_add_to_queue),
                onClick = {
                    onAddToQueue()
                    onDismiss()
                }
            )

            SheetActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MplayGold
                    )
                },
                label = stringResource(R.string.action_edit_metadata),
                onClick = {
                    onDismiss()
                    onEditMetadata()
                },
                modifier = Modifier.testTag("song_option_edit_metadata")
            )

            if (extraRemovePlaylistLabel != null && onRemoveFromPlaylist != null) {
                SheetActionRow(
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    label = extraRemovePlaylistLabel,
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    }
                )
            }

            SheetActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                label = stringResource(R.string.action_delete_song_system),
                onClick = {
                    onDismiss()
                    onDeleteFromSystem()
                },
                modifier = Modifier.testTag("song_option_delete_system")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.action_add_to_playlist),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            SheetActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MplayGold
                    )
                },
                label = stringResource(R.string.playlist_create),
                onClick = { showCreatePlaylist = true }
            )

            playlists.forEach { playlist ->
                SheetActionRow(
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    label = "${playlist.name} (${playlist.songCount})",
                    onClick = {
                        onAddToPlaylist(playlist.id)
                        onDismiss()
                    }
                )
            }
        }
    }

    if (showCreatePlaylist) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_create),
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreatePlaylist = false },
            onConfirm = { newName ->
                onCreatePlaylistAndAdd(newName)
                onDismiss()
            }
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    playbackState: PlaybackState,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.title_queue),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            if (playbackState.queue.isEmpty()) {
                Text(
                    text = stringResource(R.string.queue_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    items(playbackState.queue.size, key = { idx -> "${playbackState.queue[idx].id}_$idx" }) { index ->
                        val song = playbackState.queue[index]
                        val isCurrent = index == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectIndex(index) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isCurrent) MplayGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) MplayGold else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (index > 0) {
                                IconButton(onClick = { onMoveItem(index, index - 1) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (index < playbackState.queue.lastIndex) {
                                IconButton(onClick = { onMoveItem(index, index + 1) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (playbackState.queue.size > 1) {
                                IconButton(onClick = { onRemoveItem(index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
