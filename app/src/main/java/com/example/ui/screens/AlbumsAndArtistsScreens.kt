package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Song
import com.example.ui.components.AlbumArtImage
import com.example.ui.components.SongRow
import com.example.ui.theme.MplayGold
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.MarkScope

@Composable
fun AlbumsScreen(
    libraryState: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onToggleMarkMode: () -> Unit,
    onToggleAlbumMark: (Album) -> Unit,
    onAlbumClick: (Album) -> Unit
) {
    val isMarkActive = libraryState.markState.isMarkMode &&
        libraryState.markState.scope == MarkScope.ALBUMS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("albums_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.nav_albums),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.albums_count_format, libraryState.albums.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SearchWithMarkBar(
            query = libraryState.searchQuery,
            onQueryChange = onSearchChange,
            isMarkMode = isMarkActive,
            onToggleMarkMode = onToggleMarkMode,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (libraryState.albums.isEmpty() && !libraryState.isScanning) {
            EmptyLibraryCard(onRefreshLibrary = onRefreshLibrary)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(libraryState.albums, key = { "${it.id}_${it.title}" }) { album ->
                    val isMarked = LibraryUiState.albumKey(album) in libraryState.markState.markedAlbumKeys
                    Card(
                        onClick = {
                            if (isMarkActive) onToggleAlbumMark(album) else onAlbumClick(album)
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = if (isMarkActive && isMarked) BorderStroke(1.5.dp, MplayGold) else null,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMarkActive && isMarked) {
                                MplayGold.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box {
                                AlbumArtImage(
                                    artUri = album.artUri,
                                    targetSizePx = 360,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                    cornerRadius = 12.dp
                                )
                                if (isMarkActive) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xAA121214),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(28.dp)
                                    ) {
                                        if (isMarked) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = stringResource(R.string.action_mark),
                                                tint = MplayGold,
                                                modifier = Modifier.padding(2.dp)
                                            )
                                        } else {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_radio_button_unchecked),
                                                contentDescription = stringResource(R.string.action_mark),
                                                tint = Color.White,
                                                modifier = Modifier.padding(2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = album.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isMarkActive && isMarked) MplayGold else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.artist} • ${album.songCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    libraryState: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onArtistClick: (Artist) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("artists_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.nav_artists),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.artists_count_format, libraryState.artists.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LibrarySearchBar(
            query = libraryState.searchQuery,
            onQueryChange = onSearchChange,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (libraryState.artists.isEmpty() && !libraryState.isScanning) {
            EmptyLibraryCard(onRefreshLibrary = onRefreshLibrary)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(libraryState.artists, key = { it.name }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtistClick(artist) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${artist.albumCount} albums • ${artist.songCount} songs",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionSongsDetailScreen(
    title: String,
    subtitle: String,
    artUri: android.net.Uri?,
    songs: List<Song>,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSongMoreClick: (Song) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (artUri != null) {
                        AlbumArtImage(
                            artUri = artUri,
                            targetSizePx = 420,
                            enableCrossfade = true,
                            modifier = Modifier.size(168.dp),
                            cornerRadius = 18.dp
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    if (songs.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                }
            }

            items(songs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    isPlaying = song.id == currentSongId,
                    isFavorite = song.id in favoriteIds,
                    onClick = { onSongClick(song, songs) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }
}
