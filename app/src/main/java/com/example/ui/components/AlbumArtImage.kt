package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R

@Composable
fun AlbumArtImage(
    artUri: Uri?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    targetSizePx: Int = 192,
    enableCrossfade: Boolean = false,
    contentDescription: String? = stringResource(R.string.cd_album_art)
) {
    val context = LocalContext.current
    val fallbackPainter = painterResource(id = R.drawable.img_default_album_art)
    val request = remember(context, artUri, targetSizePx, enableCrossfade) {
        ImageRequest.Builder(context)
            .data(artUri)
            .size(targetSizePx, targetSizePx)
            .scale(Scale.FILL)
            .allowRgb565(true)
            .crossfade(enableCrossfade)
            .build()
    }
    AsyncImage(
        model = request,
        placeholder = fallbackPainter,
        error = fallbackPainter,
        fallback = fallbackPainter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}
