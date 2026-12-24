package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R

fun presetDrawableRes(preset: String): Int = when (preset.lowercase()) {
    "cyber" -> R.drawable.img_banner_cyber
    "action" -> R.drawable.img_banner_action
    "fantasy" -> R.drawable.img_banner_fantasy
    "anime" -> R.drawable.img_banner_anime
    else -> R.drawable.img_banner_cyber
}

private val cropAlignments = listOf(
    Alignment.Center,
    Alignment.CenterStart,
    Alignment.CenterEnd,
    Alignment.TopCenter,
)

private val tintOverlays = listOf(
    Color(0x00000000), // natural cinematic grade
    Color(0x3899040C), // ruby noir wash
    Color(0x380A3248), // electric teal night
    Color(0x383A145A), // eclipse violet
    Color(0x38582606), // amber ember
    Color(0x38123828), // jade shadow
)

@Composable
fun CinematicArtwork(
    artPreset: String,
    customImageUri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tintIndex: Int = 0,
    cropIndex: Int = 0,
    contentScale: ContentScale = ContentScale.Crop,
    scrimBottom: Boolean = true,
) {
    val hasRemoteUrl = !customImageUri.isNullOrBlank()
    val fallbackRes = presetDrawableRes(artPreset)
    val previewPainter = if (!hasRemoteUrl || LocalInspectionMode.current) painterResource(fallbackRes) else null
    val model: Any = if (hasRemoteUrl) {
        Uri.parse(customImageUri)
    } else {
        fallbackRes
    }
    val tint = tintOverlays[(tintIndex.coerceAtLeast(0)) % tintOverlays.size]
    val alignment = cropAlignments[(cropIndex.coerceAtLeast(0)) % cropAlignments.size]

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(Color(0xFF1A1014), Color(0xFF0D0A0C)),
            ),
        ),
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = contentScale,
            alignment = alignment,
            modifier = Modifier.fillMaxSize(),
        )
        if (customImageUri.isNullOrBlank() && tint.alpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint),
            )
        }
        if (scrimBottom) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x28000000),
                                Color.Transparent,
                                Color(0xCC060608),
                            ),
                        ),
                    ),
            )
        }
    }
}
