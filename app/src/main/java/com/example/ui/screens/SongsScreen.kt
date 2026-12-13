package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.ui.components.SongRow
import com.example.ui.theme.MplayGold
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.MarkScope

@Composable
fun SongsScreen(
    libraryState: LibraryUiState,
    currentSongId: Long?,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onRefreshLibrary: () -> Unit,
    onToggleMarkMode: () -> Unit,
    onToggleSongMark: (Long) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSongMoreClick: (Song) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }
    val isMarkActive = libraryState.markState.isMarkMode &&
        libraryState.markState.scope == MarkScope.SONGS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.nav_songs),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.songs_count_format, libraryState.songs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("songs_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.sort_by),
                            tint = MplayGold
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOption.entries.forEach { option ->
                            val label = when (option) {
                                SortOption.TITLE -> stringResource(R.string.sort_title)
                                SortOption.ARTIST -> stringResource(R.string.sort_artist)
                                SortOption.ALBUM -> stringResource(R.string.sort_album)
                                SortOption.DURATION -> stringResource(R.string.sort_duration)
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (option == libraryState.sortOption) MplayGold else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSortChange(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRefreshLibrary,
                    modifier = Modifier.testTag("songs_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh_library)
                    )
                }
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

        if (libraryState.isScanning) {
            LinearProgressIndicator(
                color = MplayGold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        if (libraryState.songs.isEmpty() && !libraryState.isScanning) {
            EmptyLibraryCard(onRefreshLibrary = onRefreshLibrary)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(libraryState.songs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = song.id == currentSongId,
                        isFavorite = song.id in libraryState.favoriteIds,
                        isMarkMode = isMarkActive,
                        isMarked = song.id in libraryState.markState.markedSongIds,
                        onClick = {
                            if (isMarkActive) {
                                onToggleSongMark(song.id)
                            } else {
                                onSongClick(song, libraryState.songs)
                            }
                        },
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onMoreClick = { onSongMoreClick(song) }
                    )
                }
            }
        }
    }
}

@Composable
fun SearchWithMarkBar(
    query: String,
    onQueryChange: (String) -> Unit,
    isMarkMode: Boolean,
    onToggleMarkMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LibrarySearchBar(
            query = query,
            onQueryChange = onQueryChange,
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = isMarkMode,
            onClick = onToggleMarkMode,
            leadingIcon = {
                Icon(
                    imageVector = if (isMarkMode) Icons.Rounded.CheckCircle else Icons.Rounded.Checklist,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(if (isMarkMode) R.string.action_cancel_mark else R.string.action_mark),
                    maxLines = 1
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MplayGold.copy(alpha = 0.22f),
                selectedLabelColor = MplayGold,
                selectedLeadingIconColor = MplayGold
            ),
            modifier = Modifier
                .height(52.dp)
                .testTag("tandai_button")
        )
    }
}

@Composable
fun LibrarySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search"
                    )
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MplayGold,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_search_input")
    )
}
