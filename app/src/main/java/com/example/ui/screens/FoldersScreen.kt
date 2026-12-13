package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MusicFolder
import com.example.data.model.Song
import com.example.ui.components.SongRow
import com.example.ui.theme.MplayGold
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.MarkScope

@Composable
fun FoldersScreen(
    libraryState: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onBack: () -> Unit,
    onToggleMarkMode: () -> Unit,
    onToggleFolderMark: (MusicFolder) -> Unit,
    onFolderClick: (MusicFolder) -> Unit
) {
    val isMarkActive = libraryState.markState.isMarkMode &&
        libraryState.markState.scope == MarkScope.FOLDERS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("folders_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = stringResource(R.string.nav_folders),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.folders_count_format, libraryState.folders.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onRefreshLibrary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("folders_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_refresh_library)
                )
            }
        }

        SearchWithMarkBar(
            query = libraryState.searchQuery,
            onQueryChange = onSearchChange,
            isMarkMode = isMarkActive,
            onToggleMarkMode = onToggleMarkMode,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (libraryState.folders.isEmpty() && !libraryState.isScanning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = MplayGold,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.folders_empty_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(libraryState.folders, key = { it.path }) { folder ->
                    val isMarked = folder.path in libraryState.markState.markedFolderPaths
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isMarkActive && isMarked) MplayGold.copy(alpha = 0.12f) else Color.Transparent
                            )
                            .clickable {
                                if (isMarkActive) {
                                    onToggleFolderMark(folder)
                                } else {
                                    onFolderClick(folder)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("folder_row_${folder.name}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder),
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isMarkActive && isMarked) MplayGold else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${folder.path.ifBlank { "/" }} • ${stringResource(R.string.songs_count_format, folder.songCount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isMarkActive) {
                            if (isMarked) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.action_mark),
                                    tint = MplayGold
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_radio_button_unchecked),
                                    contentDescription = stringResource(R.string.action_mark),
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

@Composable
fun FolderDetailScreen(
    folder: MusicFolder?,
    folderPathFallback: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    isMarkMode: Boolean,
    markedSongIds: Set<Long>,
    onBack: () -> Unit,
    onToggleMarkMode: () -> Unit,
    onToggleSongMark: (Long) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSongMoreClick: (Song) -> Unit
) {
    val songs = folder?.songs.orEmpty()
    val folderTitle = folder?.name ?: folderPathFallback.substringAfterLast('/').ifBlank { stringResource(R.string.nav_folders) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("folder_detail_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folderTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folderPathFallback.ifBlank { "/" }} • ${stringResource(R.string.songs_count_format, songs.size)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SearchWithMarkBar(
            query = searchQuery,
            onQueryChange = onSearchChange,
            isMarkMode = isMarkMode,
            onToggleMarkMode = onToggleMarkMode,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (songs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onPlayAll(songs) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MplayGold,
                        contentColor = Color(0xFF141106)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_play_all))
                }
                OutlinedButton(
                    onClick = { onShuffleAll(songs) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_shuffle_all))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(songs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    isPlaying = song.id == currentSongId,
                    isFavorite = song.id in favoriteIds,
                    isMarkMode = isMarkMode,
                    isMarked = song.id in markedSongIds,
                    onClick = {
                        if (isMarkMode) onToggleSongMark(song.id) else onSongClick(song, songs)
                    },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }
}
