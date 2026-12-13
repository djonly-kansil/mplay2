package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Song
import com.example.ui.components.AlbumArtImage
import com.example.ui.components.SongRow
import com.example.ui.theme.MplayGold
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun HomeScreen(
    libraryState: LibraryUiState,
    currentSongId: Long?,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onShuffleAll: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onNavigateFolders: () -> Unit,
    onNavigateArtists: () -> Unit,
    onNavigateFavorites: () -> Unit,
    onNavigatePlaylists: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenAlbum: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = MplayGold
                    )
                    Text(
                        text = stringResource(R.string.songs_count_format, libraryState.songs.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = onRefreshLibrary,
                        modifier = Modifier.testTag("home_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_library)
                        )
                    }
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    }
                }
            }
        }

        if (libraryState.isScanning) {
            item {
                LinearProgressIndicator(
                    color = MplayGold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        }

        if (libraryState.songs.isEmpty() && !libraryState.isScanning) {
            item {
                EmptyLibraryCard(onRefreshLibrary = onRefreshLibrary)
            }
            return@LazyColumn
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onShuffleAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MplayGold,
                        contentColor = Color(0xFF141106)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_shuffle_all")
                ) {
                    Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_shuffle_all))
                }
            }
        }

        // Quick Collection Grid
        item {
            Text(
                text = stringResource(R.string.home_quick_picks),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavCard(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        title = stringResource(R.string.home_favorites_shortcut),
                        subtitle = stringResource(R.string.songs_count_format, libraryState.favoriteSongs.size),
                        onClick = onNavigateFavorites,
                        modifier = Modifier.weight(1f)
                    )
                    QuickNavCard(
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_playlist_play),
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        title = stringResource(R.string.home_playlists_shortcut),
                        subtitle = "${libraryState.playlists.size}",
                        onClick = onNavigatePlaylists,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavCard(
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder),
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        title = stringResource(R.string.nav_folders),
                        subtitle = stringResource(R.string.folders_count_format, libraryState.folders.size),
                        onClick = onNavigateFolders,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_folders_card")
                    )
                    QuickNavCard(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MplayGold,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        title = stringResource(R.string.nav_artists),
                        subtitle = stringResource(R.string.artists_count_format, libraryState.artists.size),
                        onClick = onNavigateArtists,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Albums Carousel
        if (libraryState.albums.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.nav_albums),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(libraryState.albums.take(10), key = { it.id }) { album ->
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { onOpenAlbum(album.id) }
                        ) {
                            AlbumArtImage(
                                artUri = album.artUri,
                                targetSizePx = 360,
                                modifier = Modifier.size(136.dp),
                                cornerRadius = 16.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = album.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = album.artist,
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

        // Recently Added Songs
        if (libraryState.recentSongs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.home_recently_added),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
            items(libraryState.recentSongs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    isPlaying = song.id == currentSongId,
                    isFavorite = song.id in libraryState.favoriteIds,
                    onClick = { onSongClick(song, libraryState.recentSongs) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }
}

@Composable
private fun QuickNavCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EmptyLibraryCard(
    onRefreshLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music_note),
            contentDescription = null,
            tint = MplayGold,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.library_empty_title),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.library_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onRefreshLibrary) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_refresh_library))
        }
    }
}
