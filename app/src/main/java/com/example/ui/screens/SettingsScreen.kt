package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgeFilter
import com.example.data.DiscoveryProfile
import com.example.data.DistanceFilter
import com.example.data.ThemeMode
import com.example.data.UnitSystem
import com.example.ui.components.BeetrootCard
import com.example.ui.components.PolicyTab
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.TermsAndPolicyDialog
import com.example.util.ImageUtils
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userIdTag: String,
    authUid: String = "",
    displayName: String = "",
    bio: String = "",
    lookingFor: String = "",
    currentAvatarBase64: String?,
    currentInitials: String,
    unitSystem: UnitSystem,
    themeMode: ThemeMode,
    discoverable: Boolean,
    showDistance: Boolean = true,
    isEmailVerified: Boolean,
    verifiedEmail: String?,
    onUpdateAvatar: (String) -> Unit,
    onShowDistanceChange: (Boolean) -> Unit = {},
    onOpenEmailOtp: () -> Unit,
    ageFilter: AgeFilter = AgeFilter.ALL,
    distanceFilter: DistanceFilter = DistanceFilter.ALL,
    onAgeFilterChange: (AgeFilter) -> Unit = {},
    onDistanceFilterChange: (DistanceFilter) -> Unit = {},
    onResetFilters: () -> Unit = {},
    onUnitChange: (UnitSystem) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDiscoverableChange: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    blockedProfiles: List<DiscoveryProfile> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    isAdmin: Boolean = false,
    pendingReportCount: Int = 0,
    onOpenAdminModeration: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    var showAgeMenu by remember { mutableStateOf(false) }
    var showDistanceMenu by remember { mutableStateOf(false) }
    var showProfileInfoDialog by remember { mutableStateOf(false) }
    var avatarWarning by remember { mutableStateOf<String?>(null) }
    var isCheckingAvatar by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                avatarWarning = null
                isCheckingAvatar = true
                val encoded = ImageUtils.encodeUriToBase64Jpeg(context, uri, maxDimension = 512, quality = 75)
                if (encoded != null) {
                    val (isSafe, reason) = com.example.auth.VercelOtpService.checkProfileAvatar(encoded)
                    if (isSafe) {
                        onUpdateAvatar(encoded)
                    } else {
                        avatarWarning = reason ?: "⚠ Nude or explicit photos are not allowed. Please upload another photo."
                    }
                }
                isCheckingAvatar = false
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Profile Card (click to view profile info & User ID)
            BeetrootCard(
                onClick = { showProfileInfoDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(56.dp)
                    ) {
                        ProfileAvatar(
                            initials = currentInitials,
                            gradientIndex = 0,
                            avatarBase64 = currentAvatarBase64,
                            online = null,
                            size = 56.dp,
                            cornerRadius = 16.dp
                        )
                        if (avatarWarning != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(androidx.compose.ui.graphics.Color.Red.copy(alpha = 0.55f))
                                    .border(2.dp, androidx.compose.ui.graphics.Color(0xFFFF5252), RoundedCornerShape(16.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Photo banned",
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName.ifBlank { "My Profile" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = "ID: $userIdTag",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                ),
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isCheckingAvatar
                    ) {
                        if (isCheckingAvatar) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Checking...")
                        } else {
                            Text(if (currentAvatarBase64.isNullOrBlank()) "Upload" else "Change")
                        }
                    }
                }
            }

            if (avatarWarning != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = avatarWarning!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Unit System
            BeetrootCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Unit System",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose how nearby distances are displayed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = unitSystem == UnitSystem.KM,
                            onClick = { onUnitChange(UnitSystem.KM) },
                            label = { Text(UnitSystem.KM.label) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("unit_km_button")
                        )
                        FilterChip(
                            selected = unitSystem == UnitSystem.M,
                            onClick = { onUnitChange(UnitSystem.M) },
                            label = { Text(UnitSystem.M.label) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("unit_m_button")
                        )
                    }
                }
            }

            // Theme Mode
            BeetrootCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Theme Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Switch between Dark Beetroot and Light Rose",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Dark") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("theme_dark_button")
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.LightMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Light") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("theme_light_button")
                        )
                    }
                }
            }

            // Discovery Visibility
            BeetrootCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Me in Nearby",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Turn off to pause discovery while keeping existing chats",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = discoverable,
                        onCheckedChange = onDiscoverableChange,
                        modifier = Modifier.testTag("discoverable_switch")
                    )
                }
            }

            // Email OTP Verification
            // Nearby Filters
            BeetrootCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Nearby Filters",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            FilterChip(
                                selected = ageFilter != AgeFilter.ALL,
                                onClick = { showAgeMenu = true },
                                label = { Text("Age: ${ageFilter.label}") }
                            )
                            DropdownMenu(
                                expanded = showAgeMenu,
                                onDismissRequest = { showAgeMenu = false }
                            ) {
                                AgeFilter.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            onAgeFilterChange(option)
                                            showAgeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Box {
                            FilterChip(
                                selected = distanceFilter != DistanceFilter.ALL,
                                onClick = { showDistanceMenu = true },
                                label = { Text(distanceFilter.label) }
                            )
                            DropdownMenu(
                                expanded = showDistanceMenu,
                                onDismissRequest = { showDistanceMenu = false }
                            ) {
                                DistanceFilter.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            onDistanceFilterChange(option)
                                            showDistanceMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        OutlinedButton(onClick = onResetFilters) {
                            Text("Reset")
                        }
                    }
                }
            }

            // Distance Visibility (Show / Hide KM)
            BeetrootCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Distance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (showDistance) "Distance (KM) is visible on your profile" else "Distance (KM) is hidden",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showDistance,
                        onCheckedChange = onShowDistanceChange
                    )
                }
            }

            // Account Handle & Session
            BeetrootCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Unique QueerUp ID",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = userIdTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            if (authUid.isNotBlank()) {
                                Text(
                                    text = "Auth UID: $authUid",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(userIdTag))
                                copied = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("copy_settings_id_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy ID"
                            )
                        }
                    }

                    if (copied) {
                        Text(
                            text = "Copied $userIdTag to clipboard",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Button(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }

            // Blocked Users Management
            var showBlockedUsersDialog by remember { mutableStateOf(false) }
            BeetrootCard(
                onClick = { showBlockedUsersDialog = true },
                modifier = Modifier.testTag("settings_blocked_users_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column {
                            Text(
                                text = "Blocked Users (${blockedProfiles.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "View and unblock users you have blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (showBlockedUsersDialog) {
                AlertDialog(
                    onDismissRequest = { showBlockedUsersDialog = false },
                    title = { Text("Blocked Users (${blockedProfiles.size})") },
                    text = {
                        if (blockedProfiles.isEmpty()) {
                            Text("You have not blocked any users.")
                        } else {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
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
                        TextButton(onClick = { showBlockedUsersDialog = false }) {
                            Text("Close")
                        }
                    }
                )
            }

            if (isAdmin) {
                BeetrootCard(
                    onClick = onOpenAdminModeration,
                    modifier = Modifier.testTag("settings_admin_moderation_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Column {
                                Text(
                                    text = if (pendingReportCount > 0) {
                                        "Admin Report Moderation ($pendingReportCount Pending)"
                                    } else {
                                        "Admin Report Moderation"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Review user reports, suspend or ban accounts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // Terms & Conditions and Privacy Policy
        }
    }

    if (showProfileInfoDialog) {
        AlertDialog(
            onDismissRequest = { showProfileInfoDialog = false },
            title = { Text(displayName.ifBlank { "Profile Info" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "User ID: $userIdTag",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (lookingFor.isNotBlank()) {
                        Text(
                            text = "Looking for: $lookingFor",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (bio.isNotBlank()) {
                        Text(
                            text = "Bio: $bio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { showProfileInfoDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
