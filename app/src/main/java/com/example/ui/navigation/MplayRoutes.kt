package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object RouteHome

@Serializable
object RouteSongs

@Serializable
object RouteAlbums

@Serializable
data class RouteAlbumDetail(val albumId: Long)

@Serializable
object RouteArtists

@Serializable
data class RouteArtistDetail(val artistName: String)

@Serializable
object RouteFolders

@Serializable
data class RouteFolderDetail(val folderPath: String)

@Serializable
object RoutePlaylists

@Serializable
data class RoutePlaylistDetail(val playlistId: Long)

@Serializable
object RouteFavorites

@Serializable
object RouteEqualiser

@Serializable
object RouteSettings

@Serializable
object RouteNowPlaying

@Serializable
object RouteFullscreenLyrics
