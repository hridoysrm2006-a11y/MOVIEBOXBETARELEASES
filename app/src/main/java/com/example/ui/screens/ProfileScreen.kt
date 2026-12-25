package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.ui.viewmodel.CineBoxUiState

private val ProfileRed = Color(0xFFFF1738)
private val ProfileCard = Color(0xFF121014)
private val ProfileMuted = Color(0xFF9A969D)

@Composable
fun ProfileScreen(
    uiState: CineBoxUiState,
    onUpdateName: (String) -> Unit,
    onUpdatePhotoUri: (String?) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSaved: () -> Unit,
    onCheckUpdate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showEditNameDialog by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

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
            onUpdatePhotoUri(uri.toString())
        }
    }

    val release = uiState.remoteAdminData.activeRelease
    val updateAvailable = release != null &&
        release.versionCode > BuildConfig.VERSION_CODE &&
        release.downloadUrl.startsWith("https://")
    val version = BuildConfig.VERSION_NAME
    val savedCount = uiState.watchlistedItems.size
    val downloadCount = uiState.completedDownloadCount

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).testTag("profile_screen"),
        ) {
            item(key = "profile_identity") {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)),
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_banner_action),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().alpha(0.42f),
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                listOf(Color(0xAA26000A), Color(0xEE080709), Color(0xFF080709)),
                            ),
                        ),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_cinebox_logo),
                            contentDescription = "MovieBox logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(42.dp).widthIn(max = 190.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier.size(112.dp).clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(104.dp).clip(CircleShape)
                                    .background(Color(0xFF21161B))
                                    .border(3.dp, ProfileRed, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!uiState.profilePhotoUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(uiState.profilePhotoUri),
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    )
                                } else {
                                    Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(58.dp))
                                }
                            }
                            Box(
                                Modifier.align(Alignment.BottomEnd).offset(x = (-1).dp, y = (-1).dp)
                                    .size(32.dp).clip(CircleShape).background(Color(0xFF171318))
                                    .border(1.dp, ProfileRed, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.CameraAlt, "Change photo", tint = ProfileRed, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            uiState.profileName,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("MovieBox Profile", color = ProfileMuted, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(30.dp))
                                .border(1.5.dp, ProfileRed, RoundedCornerShape(30.dp))
                                .clickable { showEditNameDialog = true }
                                .padding(horizontal = 26.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Edit Profile", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item(key = "profile_stats") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                        .background(ProfileCard).border(1.dp, Color(0xFF302A31), RoundedCornerShape(17.dp))
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileStat(Icons.Rounded.Download, downloadCount.toString(), "Downloads", onOpenDownloads, Modifier.weight(1f))
                    Box(Modifier.widthIn(min = 1.dp).height(62.dp).background(Color(0xFF38323A)).size(width = 1.dp, height = 62.dp))
                    ProfileStat(Icons.Rounded.Bookmark, savedCount.toString(), "Watchlist", onOpenSaved, Modifier.weight(1f))
                    Box(Modifier.widthIn(min = 1.dp).height(62.dp).background(Color(0xFF38323A)).size(width = 1.dp, height = 62.dp))
                    ProfileStat(Icons.Rounded.Person, "—", "Watched", {
                        infoDialog = "Watched" to "Watched statistics are not tracked by the current app yet."
                    }, Modifier.weight(1f))
                }
            }

            item(key = "profile_activity") {
                ProfileGroup {
                    ProfileOptionRow(Icons.Rounded.SystemUpdate, "Continue Watching", "Resume your recent content") {
                        infoDialog = "Continue Watching" to "Continue Watching is not connected to a dedicated history screen yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Watch History", "Your recently watched videos") {
                        infoDialog = "Watch History" to "Watch History is not available in the current app yet."
                    }
                }
            }

            item(key = "profile_general") {
                ProfileGroup {
                    ProfileOptionRow(Icons.Rounded.Person, "Account & Security", "Manage app privacy and device access") {
                        infoDialog = "Account & Security" to "This app currently uses a local profile and has no login system."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Personal Information", "View and update your profile") {
                        showEditNameDialog = true
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Language", "Choose your preferred language", badge = "English") {
                        infoDialog = "Language" to "Language selection is not configured yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Theme Settings", "Change app theme", badge = "Dark") {
                        infoDialog = "Theme Settings" to "Theme selection is controlled by the app's current appearance settings."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Notification Settings", "Manage your notifications") {
                        infoDialog = "Notification Settings" to "Notification preferences are not configured yet."
                    }
                }
            }

            item(key = "profile_playback") {
                ProfileGroup {
                    ProfileOptionRow(Icons.Rounded.Person, "Playback Settings", "Control video playback") {
                        infoDialog = "Playback Settings" to "Playback settings are not available in this profile screen yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.SystemUpdate, "Video Quality & Subtitle", "Set quality and subtitle options") {
                        infoDialog = "Video Quality & Subtitle" to "Video quality and subtitle preferences are managed by the player."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Download, "Storage, Cache & Data Saver", "Manage storage and data usage") {
                        infoDialog = "Storage, Cache & Data Saver" to "Storage controls are not available here yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Download, "Download Settings", "Manage download options") {
                        infoDialog = "Download Settings" to "Download options are currently managed by the Downloads screen."
                        onOpenDownloads()
                    }
                }
            }

            item(key = "profile_support") {
                ProfileGroup {
                    val updateSubtitle = when {
                        updateAvailable -> "Version ${release!!.versionName} available"
                        uiState.updateStatusMessage != null -> uiState.updateStatusMessage
                        else -> "Version $version • Check for new version"
                    }
                    ProfileOptionRow(
                        Icons.Rounded.SystemUpdate,
                        if (updateAvailable && release?.updateType == "MANDATORY") "Required Update" else "App Update",
                        updateSubtitle,
                        isLoading = uiState.isCheckingUpdate,
                    ) {
                        if (updateAvailable) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release!!.downloadUrl))) }
                        } else onCheckUpdate(version)
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Help & Support", "Get help or contact us") {
                        infoDialog = "Help & Support" to "Support contact details have not been configured yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Privacy Policy & Terms", "Read app policies") {
                        infoDialog = "Privacy Policy & Terms" to "Policy links have not been configured yet."
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Person, "Share App", "Share MovieBox with your friends") {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Check out MovieBox!")
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share MovieBox")) }
                    }
                    ProfileDivider()
                    ProfileOptionRow(Icons.Rounded.Bookmark, "Rate App", "Rate the app") {
                        infoDialog = "Rate App" to "A store listing is not configured for this app."
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember(uiState.profileName) { mutableStateOf(uiState.profileName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = Color(0xFF171318),
            title = { Text("Edit Profile", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(30) },
                        label = { Text("Your Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input"),
                    )
                    if (!uiState.profilePhotoUri.isNullOrBlank()) {
                        TextButton(onClick = {
                            onUpdatePhotoUri(null)
                            showEditNameDialog = false
                        }) { Text("Remove profile photo", color = ProfileRed) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateName(nameInput)
                    showEditNameDialog = false
                }, modifier = Modifier.testTag("save_profile_name_button")) {
                    Text("Save", color = ProfileRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel", color = Color.White) }
            },
        )
    }

    infoDialog?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            containerColor = Color(0xFF171318),
            title = { Text(title, color = Color.White) },
            text = { Text(message, color = Color(0xFFD0CBD1)) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) { Text("OK", color = ProfileRed) }
            },
        )
    }
}

@Composable
private fun ProfileStat(
    icon: ImageVector,
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, tint = ProfileRed, modifier = Modifier.size(25.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ProfileGroup(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(ProfileCard)
            .border(1.dp, Color(0xFF302A31), RoundedCornerShape(17.dp))
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) { content() }
}

@Composable
private fun ProfileDivider() {
    Spacer(Modifier.fillMaxWidth().padding(start = 48.dp).height(1.dp).background(Color(0xFF302A31)))
}

@Composable
private fun ProfileOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    isLoading: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Icon(icon, contentDescription = title, tint = ProfileRed, modifier = Modifier.size(27.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = ProfileMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = ProfileRed, strokeWidth = 2.dp)
        } else {
            if (badge != null) {
                Text(
                    badge,
                    color = ProfileRed,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(Color(0x442A0010)).border(1.dp, Color(0xAA8D1028), RoundedCornerShape(20.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
