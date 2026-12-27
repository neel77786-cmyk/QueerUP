package com.neel.UpQueer.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.QueerUpConstants
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.computeDistanceMeters
import com.neel.UpQueer.data.formatDistance
import com.neel.UpQueer.ui.theme.StatusOfflineMuted
import com.neel.UpQueer.ui.theme.StatusOnlineGreen
import com.neel.UpQueer.util.ImageUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDetailDialog(
    profile: DiscoveryProfile,
    tapped: Boolean,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onDismiss: () -> Unit,
    onToggleTap: () -> Unit,
    onOpenChat: () -> Unit,
    onHideProfile: () -> Unit,
    onReportProfile: () -> Unit = {},
    onQuickSendMessage: (String) -> Unit
) {
    val distanceMeters = computeDistanceMeters(myLocation, profile.latitude, profile.longitude)
    val distanceLabel = if (profile.showDistance) {
        formatDistance(distanceMeters, unitSystem)
    } else {
        "Distance hidden"
    }
    var quickMessage by remember { mutableStateOf("") }
    var sentToast by remember { mutableStateOf(false) }
    val isBwHero = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("profile_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Top Hero Photo
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .background(
                                if (isBwHero) {
                                    com.neel.UpQueer.ui.theme.monochromeAvatarBrush(profile.gradientIndex.toInt())
                                } else {
                                    com.neel.UpQueer.ui.theme.avatarGradientBrush(profile.gradientIndex.toInt())
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val heroBitmap = ImageUtils.rememberDecodedImageBitmap(
                            raw = profile.avatarBase64,
                            maxDimension = 512
                        )
                        if (heroBitmap != null) {
                            Image(
                                bitmap = heroBitmap,
                                contentDescription = "${profile.displayName} photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = profile.initials.ifBlank { "QU" },
                                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }

                        // Top overlay controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("close_profile_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = onToggleTap,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .testTag("modal_tap_button")
                                ) {
                                    Icon(
                                        imageVector = if (tapped) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Tap",
                                        tint = if (tapped) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                }
                                var showMoreMenu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(
                                        onClick = { showMoreMenu = true },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .testTag("modal_hide_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "More options",
                                            tint = Color.White
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showMoreMenu,
                                        onDismissRequest = { showMoreMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Block User",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Block,
                                                    contentDescription = "Block User",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onHideProfile()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Report User") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Flag,
                                                    contentDescription = "Report User",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onReportProfile()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Profile Details Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${profile.displayName}, ${profile.age}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (profile.emailVerified) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Email verified",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (profile.online) StatusOnlineGreen else StatusOfflineMuted)
                            )
                            Text(
                                text = if (profile.online) "Online now" else "Offline",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = distanceLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (profile.playRole.isNotBlank() || profile.lookingFor.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (profile.playRole.isNotBlank()) {
                                    Text(
                                        text = "↑ ${profile.playRole}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Text(
                                    text = profile.lookingFor,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "STATS",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )

                        if (profile.height.isNotBlank() || profile.bodyType.isNotBlank()) {
                            Text(
                                text = listOf(profile.height, profile.bodyType).filter { it.isNotBlank() }.joinToString(" | "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (profile.gender.isNotBlank()) {
                            Text(
                                text = "Gender: ${profile.gender}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (profile.relationshipStatus.isNotBlank()) {
                            Text(
                                text = "Status: ${profile.relationshipStatus}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Looking for: ${profile.lookingFor}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (profile.playRole.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = profile.playRole,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Text(
                            text = "ID: ${profile.userIdTag}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (sentToast) {
                            Text(
                                text = "Message sent!",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }

                // Bottom "Say something..." + Flame Tap + Chat bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickMessage,
                            onValueChange = { if (it.length <= 500) quickMessage = it },
                            placeholder = { Text("Say something...") },
                            singleLine = true,
                            shape = RoundedCornerShape(99.dp),
                            trailingIcon = {
                                if (quickMessage.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val txt = quickMessage.trim()
                                            if (txt.isNotEmpty()) {
                                                quickMessage = ""
                                                sentToast = true
                                                onQuickSendMessage(txt)
                                            }
                                        },
                                        modifier = Modifier.testTag("modal_quick_chat_send")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("modal_quick_chat_input")
                        )

                        IconButton(
                            onClick = onToggleTap,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = "Hot Tap",
                                tint = if (tapped) {
                                    if (isBwHero) MaterialTheme.colorScheme.primary else Color(0xFFFFB300)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenChat,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("modal_open_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Open Chat",
                                tint = if (isBwHero) MaterialTheme.colorScheme.primary else Color(0xFFFFB300),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyProfileEditorDialog(
    profile: DiscoveryProfile,
    verifiedEmail: String? = null,
    onOpenEmailOtp: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        age: Int,
        bio: String,
        lookingFor: String,
        playRole: String,
        online: Boolean,
        avatarBase64: String?,
        height: String,
        bodyType: String,
        gender: String,
        relationshipStatus: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var displayName by remember(profile.userId) { mutableStateOf(profile.displayName) }
    var ageText by remember(profile.userId) { mutableStateOf(profile.age.toString()) }
    var online by remember(profile.userId) { mutableStateOf(profile.online) }
    var lookingFor by remember(profile.userId) { mutableStateOf(profile.lookingFor) }
    var playRole by remember(profile.userId) { mutableStateOf(profile.playRole) }
    var height by remember(profile.userId) { mutableStateOf(profile.height) }
    var bodyType by remember(profile.userId) { mutableStateOf(profile.bodyType) }
    var gender by remember(profile.userId) { mutableStateOf(profile.gender) }
    var relationshipStatus by remember(profile.userId) { mutableStateOf(profile.relationshipStatus) }
    var bio by remember(profile.userId) { mutableStateOf(profile.bio) }
    var avatarBase64 by remember(profile.userId) { mutableStateOf(profile.avatarBase64) }
    var copied by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var avatarWarning by remember { mutableStateOf<String?>(null) }
    var isCheckingAvatar by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                avatarWarning = null
                isCheckingAvatar = true
                val encoded = ImageUtils.encodeUriToBase64Jpeg(context, uri, maxDimension = 512, quality = 75)
                if (encoded != null) {
                    val (isSafe, reason) = com.neel.UpQueer.auth.VercelOtpService.checkProfileAvatar(encoded)
                    if (isSafe) {
                        avatarBase64 = encoded
                    } else {
                        avatarWarning = reason ?: "⚠ Nude or explicit photos are not allowed. Please upload another photo."
                    }
                } else {
                    errorMsg = "Could not load selected photo."
                }
                isCheckingAvatar = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        BeetrootCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("my_profile_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "My Profile",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_my_profile_button")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Unique User ID Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "YOUR UNIQUE USER ID",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = profile.userIdTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(profile.userIdTag))
                                copied = true
                            },
                            modifier = Modifier.testTag("copy_my_user_id_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (copied) "Copied!" else "Copy ID")
                        }
                    }
                }

                // Email Verification Status Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        if (profile.emailVerified) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (profile.emailVerified) Icons.Default.Verified else Icons.Default.MarkEmailRead,
                                contentDescription = null,
                                tint = if (profile.emailVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (profile.emailVerified) "Email Verified" else "Verify Email",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (profile.emailVerified && !verifiedEmail.isNullOrBlank()) {
                                        verifiedEmail
                                    } else {
                                        "Add a verified badge to your profile"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenEmailOtp,
                            modifier = Modifier.testTag("my_profile_verify_email_button")
                        ) {
                            Text(if (profile.emailVerified) "Manage" else "Verify")
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(60.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        ProfileAvatar(
                            initials = profile.initials,
                            gradientIndex = profile.gradientIndex.toInt(),
                            avatarBase64 = avatarBase64,
                            online = if (avatarWarning == null) online else null,
                            size = 60.dp
                        )
                        if (avatarWarning != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red.copy(alpha = 0.55f))
                                    .border(2.dp, Color(0xFFFF5252), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Photo banned",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("edit_avatar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isCheckingAvatar) "Checking..." else "Update Photo")
                    }
                }
                if (avatarWarning != null) {
                    Text(
                        text = avatarWarning!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 24) displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { input -> ageText = input.filter { it.isDigit() }.take(2) },
                        label = { Text("Age") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_age_input")
                    )

                    FilterChip(
                        selected = online,
                        onClick = { online = !online },
                        label = { Text(if (online) "Online" else "Invisible") },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("edit_status_chip")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Looking For", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QueerUpConstants.LOOKING_FOR_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = lookingFor == option,
                                onClick = { lookingFor = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Play Role", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QueerUpConstants.PLAY_ROLE_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = playRole == option,
                                onClick = { playRole = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = height,
                    onValueChange = { if (it.length <= 20) height = it },
                    label = { Text("Height (e.g. 167 cm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Body Type",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QueerUpConstants.BODY_TYPE_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = bodyType == option,
                                onClick = { bodyType = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Gender",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QueerUpConstants.GENDER_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Relationship Status",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QueerUpConstants.RELATIONSHIP_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = relationshipStatus == option,
                                onClick = { relationshipStatus = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    label = { Text("About Me") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_bio_input")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        val trimmed = displayName.trim()
                        val age = ageText.toIntOrNull() ?: 0
                        when {
                            trimmed.isEmpty() -> errorMsg = "Display name required."
                            age !in 18..99 -> errorMsg = "Age must be 18–99."
                            else -> {
                                onSave(trimmed, age, bio.trim(), lookingFor, playRole, online, avatarBase64, height.trim(), bodyType, gender, relationshipStatus)
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_my_profile_button")
                ) {
                    Text("Save Profile")
                }
            }
        }
    }
}
