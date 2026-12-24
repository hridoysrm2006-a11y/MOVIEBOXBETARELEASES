package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BannerEntity
import com.example.data.ContentType
import com.example.ui.components.CinematicArtwork
import com.example.ui.theme.LocalCineBoxTokens

private val presetKeys = listOf("cyber" to "Cyber", "action" to "Action", "fantasy" to "Fantasy", "anime" to "Anime")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminStudioSheet(
    initialTab: Int,
    banners: List<BannerEntity>,
    onAddBanner: (
        title: String,
        subtitle: String,
        badge: String,
        mediaType: ContentType,
        artPreset: String,
        customImageUri: String?,
        rating: Float,
    ) -> Unit,
    onDeleteBanner: (Int) -> Unit,
    onAddMediaContent: (
        title: String,
        type: ContentType,
        year: Int,
        rating: Float,
        genre: String,
        duration: String,
        quality: String,
        description: String,
        artPreset: String,
        customImageUri: String?,
        alsoAddToBanner: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalCineBoxTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(initialTab) }

    // Shared form state
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var badge by remember { mutableStateOf("NEW") }
    var genre by remember { mutableStateOf("Action") }
    var duration by remember { mutableStateOf("2h 10m") }
    var quality by remember { mutableStateOf("4K HDR") }
    var yearText by remember { mutableStateOf("2026") }
    var ratingText by remember { mutableStateOf("9.0") }
    var selectedType by remember { mutableStateOf(ContentType.MOVIE) }
    var selectedPreset by remember { mutableStateOf("cyber") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var alsoPinBanner by remember { mutableStateOf(true) }

    // Zero-permission Android Photo Picker (Google Play compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            pickedUri = uri
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("admin_studio_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Admin Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Manage Home banners & publish new content",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                    )
                }
            }

            // Segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.pillRadius))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Banners (${banners.size})", "Upload Title").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(tokens.pillRadius - 4.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { activeTab = idx },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Artwork Preview + Photo Picker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .border(1.dp, tokens.glassBorder, RoundedCornerShape(tokens.cardRadius)),
            ) {
                CinematicArtwork(
                    artPreset = selectedPreset,
                    customImageUri = pickedUri?.toString(),
                    contentDescription = "Artwork preview",
                    scrimBottom = true,
                    modifier = Modifier.fillMaxSize(),
                )
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    shape = RoundedCornerShape(tokens.pillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xCC000000),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Image")
                }
            }

            // Art Preset Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presetKeys.forEach { (key, label) ->
                    val selected = pickedUri == null && selectedPreset == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .clickable {
                                pickedUri = null
                                selectedPreset = key
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Category selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ContentType.entries.forEach { type ->
                    val selected = selectedType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { selectedType = type }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (activeTab == 0) "Banner Title" else "Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_title_input"),
            )

            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text(if (activeTab == 0) "Banner Subtitle" else "Short Synopsis") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (activeTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = badge,
                        onValueChange = { badge = it.take(10) },
                        label = { Text("Badge") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = ratingText,
                        onValueChange = { ratingText = it.take(4) },
                        label = { Text("Rating (1-10)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Button(
                    onClick = {
                        onAddBanner(
                            title,
                            subtitle,
                            badge,
                            selectedType,
                            selectedPreset,
                            pickedUri?.toString(),
                            ratingText.toFloatOrNull() ?: 9.0f,
                        )
                        title = ""
                        subtitle = ""
                        pickedUri = null
                    },
                    shape = RoundedCornerShape(tokens.pillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_submit_banner_button"),
                ) {
                    Text("Publish Banner to Home Slider", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Active Slides (${banners.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                banners.forEach { b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            CinematicArtwork(
                                artPreset = b.artPreset,
                                customImageUri = b.customImageUri,
                                contentDescription = b.title,
                                tintIndex = b.tintIndex,
                                scrimBottom = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = b.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${b.badge} • ${b.mediaType}${if (b.isAdminAdded) " • Admin" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteBanner(b.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_banner),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Genre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.take(4) },
                        label = { Text("Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it },
                        label = { Text("Duration/Eps") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = quality,
                        onValueChange = { quality = it },
                        label = { Text("Quality") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { alsoPinBanner = !alsoPinBanner },
                ) {
                    Checkbox(
                        checked = alsoPinBanner,
                        onCheckedChange = { alsoPinBanner = it },
                    )
                    Text(
                        text = "Also add to Home Slidable Banner",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Button(
                    onClick = {
                        onAddMediaContent(
                            title,
                            selectedType,
                            yearText.toIntOrNull() ?: 2026,
                            ratingText.toFloatOrNull() ?: 8.9f,
                            genre,
                            duration,
                            quality,
                            subtitle,
                            selectedPreset,
                            pickedUri?.toString(),
                            alsoPinBanner,
                        )
                        title = ""
                        subtitle = ""
                        pickedUri = null
                    },
                    shape = RoundedCornerShape(tokens.pillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_submit_media_button"),
                ) {
                    Text(
                        text = "Publish ${selectedType.label}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
