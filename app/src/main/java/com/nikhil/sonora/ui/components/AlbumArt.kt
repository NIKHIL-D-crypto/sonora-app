package com.nikhil.sonora.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.data.art.ArtKey
import com.nikhil.sonora.data.art.ArtLoader
import com.nikhil.sonora.domain.artBucketPx
import com.nikhil.sonora.domain.vibrantColorOf

/**
 * The cover picture of a song as a bitmap, or null while it loads or if there is none.
 * [requestPx] is roughly how many pixels wide the picture is shown.
 */
@Composable
fun rememberAlbumArtBitmap(albumId: Long, songId: Long, requestPx: Int): Bitmap? {
    val context = LocalContext.current
    val key = remember(albumId, songId) { ArtKey(albumId, songId) }
    val px = remember(requestPx) { artBucketPx(requestPx) }

    val bitmap: Bitmap? by produceState(initialValue = ArtLoader.peek(key, px), key, px) {
        value = ArtLoader.load(context, key, px)
    }
    return bitmap
}

/** The most vivid colour of a cover, or null for a missing or grey picture. */
@Composable
fun rememberGlowColor(bitmap: Bitmap?): Color? =
    remember(bitmap) {
        if (bitmap == null) {
            null
        } else {
            try {
                val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    bitmap
                }
                if (software == null) {
                    null
                } else {
                    val small = Bitmap.createScaledBitmap(software, GLOW_SAMPLE, GLOW_SAMPLE, true)
                    val pixels = IntArray(GLOW_SAMPLE * GLOW_SAMPLE)
                    small.getPixels(pixels, 0, GLOW_SAMPLE, 0, 0, GLOW_SAMPLE, GLOW_SAMPLE)
                    vibrantColorOf(pixels)?.let { Color(it) }
                }
            } catch (e: Exception) {
                null
            }
        }
    }

private const val GLOW_SAMPLE = 24

/**
 * The cover picture of a song's album, or a music-note placeholder when there is none.
 * Give it a size through [modifier]. [requestPx] is roughly how many pixels wide the
 * picture is shown, so small pictures stay cheap.
 */
@Composable
fun AlbumArt(
    albumId: Long,
    songId: Long,
    modifier: Modifier = Modifier,
    requestPx: Int = 192,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val picture = rememberAlbumArtBitmap(albumId, songId, requestPx)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(0.5f),
            )
        }
    }
}
