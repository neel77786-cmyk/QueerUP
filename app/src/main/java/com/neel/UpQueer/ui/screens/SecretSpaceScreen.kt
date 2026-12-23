package com.neel.UpQueer.ui.screens

import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.R
import com.neel.UpQueer.auth.findActivity
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.SecretPhoto
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.EmptyStateCard
import com.neel.UpQueer.ui.components.ProfileAvatar
import com.neel.UpQueer.ui.theme.VerifiedEmerald
import com.neel.UpQueer.util.ImageUtils
import kotlinx.coroutines.launch

@Composable
fun SecretSpaceScreen(
    isUnlocked: Boolean,
    secondsLeft: Int,
    hasPinConfigured: Boolean,
    photosState: UiState<List<SecretPhoto>>,
    onUnlockAttempt: (String) -> String?,
    onLockVault: () -> Unit,
    onUploadPhotoBase64: (String) -> Unit,
    onDeletePhoto: (String) -> Unit,
    myProfile: DiscoveryProfile? = null,
    onEditProfile: () -> Unit = {},
    blockedProfiles: List<DiscoveryProfile> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Enable FLAG_SECURE while Secret Space is open to block screenshots/screen recording
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    if (false) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }

        val submitPin = {
            val err = onUnlockAttempt(pinInput)
            if (err != null) {
                pinError = err
            } else {
                pinError = null
                pinInput = ""
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            BeetrootCard(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.secret_space_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.secret_space_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (hasPinConfigured) {
                            "Enter your 4-digit PIN to unlock"
                        } else {
                            "First time? Set your 4-digit PIN"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        textAlign = TextAlign.Center
                    )

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { input ->
                            pinInput = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitPin() }),
                        singleLine = true,
                        modifier = Modifier
                            .width(180.dp)
                            .testTag("secret_pin_input")
                    )

                    if (pinError != null) {
                        Text(
                            text = pinError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = submitPin,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("secret_unlock_button")
                    ) {
                        Text(if (hasPinConfigured) "Unlock Vault" else "Set PIN & Unlock")
                    }
                }
            }
        }
    } else {
        val rawPhotos = (photosState as? UiState.Success)?.data ?: emptyList()
        val parsedPhotos = remember(rawPhotos) {
            rawPhotos.map { photo ->
                val raw = photo.imageData
                if (raw.startsWith("ALBUM:") && raw.contains("|")) {
                    val album = raw.removePrefix("ALBUM:").substringBefore("|").ifBlank { "My Album" }
                    val b64 = raw.substringAfter("|")
                    Triple(photo.id, album, b64)
                } else {
                    Triple(photo.id, "My Album", raw)
                }
            }
        }
        val customAlbums = remember { androidx.compose.runtime.mutableStateListOf<String>() }
        val allAlbums = remember(parsedPhotos, customAlbums.toList()) {
            (listOf("My Album") + parsedPhotos.map { it.second } + customAlbums).distinct()
        }
        var selectedAlbum by remember { mutableStateOf("My Album") }
        var showCreateAlbumDialog by remember { mutableStateOf(false) }
        var newAlbumName by remember { mutableStateOf("") }
        var uploadError by remember { mutableStateOf<String?>(null) }

        val albumPhotos = remember(parsedPhotos, selectedAlbum) {
            parsedPhotos.filter { it.second == selectedAlbum }
        }

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
        ) { uris ->
            if (uris.isNotEmpty()) {
                scope.launch {
                    uris.forEach { uri ->
                        val encoded = ImageUtils.encodeUriToBase64Jpeg(
                            context = context,
                            uri = uri,
                            maxDimension = 480,
                            quality = 60
                        )
                        if (encoded != null) {
                            onUploadPhotoBase64("ALBUM:$selectedAlbum|$encoded")
                            uploadError = null
                        } else {
                            uploadError = "One or more photos could not be processed."
                        }
                    }
                }
            }
        }

        if (showCreateAlbumDialog) {
            AlertDialog(
                onDismissRequest = { showCreateAlbumDialog = false },
                title = { Text("Create New Album") },
                text = {
                    OutlinedTextField(
                        value = newAlbumName,
                        onValueChange = { if (it.length <= 24) newAlbumName = it },
                        label = { Text("Album Name") },
                        singleLine = true,
                        modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val clean = newAlbumName.trim()
                            if (clean.isNotEmpty()) {
                                if (clean !in customAlbums) customAlbums.add(clean)
                                selectedAlbum = clean
                                newAlbumName = ""
                                showCreateAlbumDialog = false
                            }
                        }
                    ) {
                        Text("Create")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateAlbumDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        Column(modifier = modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
            if (myProfile != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BeetrootCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ProfileAvatar(
                                    initials = myProfile.initials.ifBlank { "QU" },
                                    gradientIndex = myProfile.gradientIndex.toInt(),
                                    avatarBase64 = myProfile.avatarBase64,
                                    online = myProfile.online,
                                    size = 68.dp,
                                    cornerRadius = 18.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${myProfile.displayName}, ${myProfile.age}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "ID: ${myProfile.userIdTag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        text = listOf(
                                            myProfile.lookingFor,
                                            myProfile.playRole,
                                            myProfile.height,
                                            myProfile.bodyType,
                                            myProfile.gender,
                                            myProfile.relationshipStatus
                                        ).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            if (myProfile.bio.isNotBlank()) {
                                Text(
                                    text = myProfile.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Button(
                                onClick = onEditProfile,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Edit Profile")
                            }

                            var showBlockedDialog by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { showBlockedDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Blocked Users (${blockedProfiles.size})")
                            }

                            if (showBlockedDialog) {
                                AlertDialog(
                                    onDismissRequest = { showBlockedDialog = false },
                                    title = { Text("Blocked Users (${blockedProfiles.size})") },
                                    text = {
                                        if (blockedProfiles.isEmpty()) {
                                            Text("No blocked users yet.")
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                blockedProfiles.forEach { blocked ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            ProfileAvatar(
                                                                initials = blocked.initials.ifBlank { "QU" },
                                                                gradientIndex = blocked.gradientIndex.toInt(),
                                                                avatarBase64 = blocked.avatarBase64,
                                                                online = null,
                                                                size = 38.dp
                                                            )
                                                            Spacer(modifier = Modifier.width(10.dp))
                                                            Column {
                                                                Text(
                                                                    text = blocked.displayName.ifBlank { "Member" },
                                                                    style = MaterialTheme.typography.bodyMedium
                                                                )
                                                                if (blocked.userIdTag.isNotBlank()) {
                                                                    Text(
                                                                        text = blocked.userIdTag,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        TextButton(onClick = { onUnblockUser(blocked.userId) }) {
                                                            Text("Unblock")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { showBlockedDialog = false }) {
                                            Text("Close")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                BeetrootCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Column {
                                    Text(
                                        text = selectedAlbum,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Only you see the album name • ${albumPhotos.size} items",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Private",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            allAlbums.forEach { album ->
                                FilterChip(
                                    selected = selectedAlbum == album,
                                    onClick = { selectedAlbum = album },
                                    label = { Text(album) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = { showCreateAlbumDialog = true },
                                label = { Text("+ New Album") }
                            )
                        }

                        if (uploadError != null) {
                            Text(
                                text = uploadError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            items(albumPhotos, key = { it.first }) { (photoId, _, base64) ->
                val bitmap = remember(base64) {
                    ImageUtils.decodeBase64ToImageBitmap(base64)
                }
                BeetrootCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Private vault photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        IconButton(
                            onClick = { onDeletePhoto(photoId) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(32.dp)
                                .testTag("delete_secret_photo_$photoId")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Delete private photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // + Add Photo Box inside the album grid
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("secret_upload_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Photo to Album",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }

            // AdMob Banner Ad (Test ID in Debug, Production ID in Release)
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    com.google.android.gms.ads.AdView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setAdSize(com.google.android.gms.ads.AdSize.BANNER)
                        adUnitId = if (com.neel.UpQueer.BuildConfig.DEBUG) {
                            "ca-app-pub-3940256099942544/6300978111"
                        } else {
                            "ca-app-pub-3724761765386923/6579353074"
                        }
                        loadAd(com.google.android.gms.ads.AdRequest.Builder().build())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
    }
}
