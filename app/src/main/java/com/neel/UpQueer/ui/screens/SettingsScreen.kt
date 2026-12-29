package com.neel.UpQueer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.google.android.gms.ads.rewarded.RewardedAd
import com.neel.UpQueer.R
import com.neel.UpQueer.ads.RewardedAdHelper
import com.neel.UpQueer.ads.findActivity
import com.neel.UpQueer.data.AgeFilter
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.DistanceFilter
import com.neel.UpQueer.data.ThemeMode
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.PolicyTab
import com.neel.UpQueer.ui.components.ProfileAvatar
import com.neel.UpQueer.ui.components.TermsAndPolicyDialog
import com.neel.UpQueer.util.ImageUtils
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userIdTag: String,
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
    bwUnlockedUntilMs: Long = 0L,
    onUnlockBwTheme: () -> Unit = {},
    onDiscoverableChange: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    blockedProfiles: List<DiscoveryProfile> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    isAdmin: Boolean = false,
    pendingReportCount: Int = 0,
    currentUserId: String = "",
    onOpenAdminModeration: () -> Unit = {},
    onOpenAboutLegal: () -> Unit = {},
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
    var localAvatarPreview by remember(currentAvatarBase64) { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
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
                        localAvatarPreview = encoded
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
                            avatarBase64 = localAvatarPreview ?: currentAvatarBase64,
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
            val nowMs = System.currentTimeMillis()
            val isBwUnlocked = bwUnlockedUntilMs > nowMs
            val bwDaysLeft = if (isBwUnlocked) {
                (((bwUnlockedUntilMs - nowMs) / (24L * 60L * 60L * 1000L)) + 1L).coerceIn(1L, 7L)
            } else {
                0L
            }
            var preloadedRewardedAd by remember { mutableStateOf<RewardedAd?>(null) }
            var showBwUnlockDialog by remember { mutableStateOf(false) }
            var isLoadingRewardedAd by remember { mutableStateOf(false) }
            var rewardedAdError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(isBwUnlocked) {
                if (!isBwUnlocked && preloadedRewardedAd == null) {
                    RewardedAdHelper.loadRewardedAd(
                        context = context,
                        onLoaded = { ad -> preloadedRewardedAd = ad },
                        onFailed = { /* Will retry on tap */ }
                    )
                }
            }

            if (showBwUnlockDialog) {
                AlertDialog(
                    onDismissRequest = {
                        if (!isLoadingRewardedAd) {
                            showBwUnlockDialog = false
                        }
                    },
                    icon = {
                        PremiumCrownIcon(
                            color = androidx.compose.ui.graphics.Color(0xFFFFD700),
                            modifier = Modifier.size(30.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Unlock B&W Premium",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Watch 1 short rewarded ad to unlock the Monochrome B&W theme for up to 7 days. Switching to another theme locks it again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!rewardedAdError.isNullOrBlank()) {
                                Text(
                                    text = rewardedAdError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !isLoadingRewardedAd,
                            onClick = {
                                val activity = context.findActivity()
                                if (activity == null) {
                                    rewardedAdError = "Unable to open ad from this screen."
                                    return@Button
                                }
                                rewardedAdError = null
                                val readyAd = preloadedRewardedAd
                                if (readyAd != null) {
                                    preloadedRewardedAd = null
                                    RewardedAdHelper.showRewardedAd(
                                        activity = activity,
                                        rewardedAd = readyAd,
                                        onRewardEarned = {
                                            showBwUnlockDialog = false
                                            onUnlockBwTheme()
                                        },
                                        onDismissedWithoutReward = {
                                            rewardedAdError = "Please watch the full ad to unlock B&W for 7 days."
                                            RewardedAdHelper.loadRewardedAd(
                                                context = context,
                                                onLoaded = { ad -> preloadedRewardedAd = ad },
                                                onFailed = {}
                                            )
                                        },
                                        onFailedToShow = { msg ->
                                            rewardedAdError = msg
                                        }
                                    )
                                } else {
                                    isLoadingRewardedAd = true
                                    RewardedAdHelper.loadRewardedAd(
                                        context = context,
                                        onLoaded = { loadedAd ->
                                            isLoadingRewardedAd = false
                                            RewardedAdHelper.showRewardedAd(
                                                activity = activity,
                                                rewardedAd = loadedAd,
                                                onRewardEarned = {
                                                    showBwUnlockDialog = false
                                                    onUnlockBwTheme()
                                                },
                                                onDismissedWithoutReward = {
                                                    rewardedAdError = "Please watch the full ad to unlock B&W for 7 days."
                                                },
                                                onFailedToShow = { msg ->
                                                    rewardedAdError = msg
                                                }
                                            )
                                        },
                                        onFailed = { msg ->
                                            isLoadingRewardedAd = false
                                            rewardedAdError = "Ad unavailable right now ($msg). Please try again."
                                        }
                                    )
                                }
                            }
                        ) {
                            if (isLoadingRewardedAd) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading Ad...")
                            } else {
                                Text("Watch 1 Ad & Unlock")
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !isLoadingRewardedAd,
                            onClick = { showBwUnlockDialog = false }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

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
                        text = "Switch between Dark Beetroot, Light Rose, and Monochrome B&W",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isBwUnlocked) {
                            "B&W Premium active • $bwDaysLeft day${if (bwDaysLeft == 1L) "" else "s"} left"
                        } else {
                            "B&W Premium • Watch 1 short ad to unlock for 7 days"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBwUnlocked) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color(0xFFFFD700)
                    )
                    val isBwTheme = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
                    val chipColors = if (isBwTheme) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = androidx.compose.ui.graphics.Color.White,
                            selectedLabelColor = androidx.compose.ui.graphics.Color.Black,
                            selectedLeadingIconColor = androidx.compose.ui.graphics.Color.Black,
                            containerColor = androidx.compose.ui.graphics.Color.Black,
                            labelColor = androidx.compose.ui.graphics.Color(0xFFB3B3B3),
                            iconColor = androidx.compose.ui.graphics.Color(0xFFB3B3B3)
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            colors = chipColors,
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
                            colors = chipColors,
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
                        Box(
                            modifier = Modifier.weight(1f)
                        ) {
                            FilterChip(
                                selected = themeMode == ThemeMode.BW,
                                onClick = {
                                    if (isBwUnlocked) {
                                        onThemeChange(ThemeMode.BW)
                                    } else {
                                        rewardedAdError = null
                                        showBwUnlockDialog = true
                                    }
                                },
                                colors = chipColors,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Contrast,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("B&W") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("theme_bw_button")
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-4).dp, y = (-7).dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(androidx.compose.ui.graphics.Color(0xFF1A1A1A))
                                    .border(1.dp, androidx.compose.ui.graphics.Color(0xFFFFD700), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                PremiumCrownIcon(
                                    color = androidx.compose.ui.graphics.Color(0xFFFFD700),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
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
                    val isBwSwitch1 = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
                    Switch(
                        checked = discoverable,
                        onCheckedChange = onDiscoverableChange,
                        colors = if (isBwSwitch1) {
                            SwitchDefaults.colors(
                                checkedThumbColor = androidx.compose.ui.graphics.Color.Black,
                                checkedTrackColor = androidx.compose.ui.graphics.Color.White,
                                checkedBorderColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedThumbColor = androidx.compose.ui.graphics.Color(0xFFB3B3B3),
                                uncheckedTrackColor = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
                                uncheckedBorderColor = androidx.compose.ui.graphics.Color(0xFF444444)
                            )
                        } else {
                            SwitchDefaults.colors()
                        },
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
                    val isBwSwitch2 = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
                    Switch(
                        checked = showDistance,
                        onCheckedChange = onShowDistanceChange,
                        colors = if (isBwSwitch2) {
                            SwitchDefaults.colors(
                                checkedThumbColor = androidx.compose.ui.graphics.Color.Black,
                                checkedTrackColor = androidx.compose.ui.graphics.Color.White,
                                checkedBorderColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedThumbColor = androidx.compose.ui.graphics.Color(0xFFB3B3B3),
                                uncheckedTrackColor = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
                                uncheckedBorderColor = androidx.compose.ui.graphics.Color(0xFF444444)
                            )
                        } else {
                            SwitchDefaults.colors()
                        }
                    )
                }
            }

            // Notifications Customization
            NotificationSettingsCard(
                context = context,
                currentUserId = currentUserId,
                isBw = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
            )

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

            // About & Legal
            BeetrootCard(
                onClick = onOpenAboutLegal,
                modifier = Modifier.testTag("settings_about_legal_card")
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
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "About & Legal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Terms, Privacy (18+), Permissions, Ads & Account Deletion",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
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

@Composable
private fun PremiumCrownIcon(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.68f, h * 0.52f)
            lineTo(w * 0.92f, h * 0.30f)
            lineTo(w * 0.90f, h * 0.80f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun NotificationSettingsCard(
    context: android.content.Context,
    currentUserId: String,
    isBw: Boolean
) {
    var notifPrefs by remember(currentUserId) {
        mutableStateOf(
            com.neel.UpQueer.notifications.NotificationHelper.loadPreferences(context, currentUserId)
        )
    }
    var hasPermission by remember {
        mutableStateOf(com.neel.UpQueer.notifications.NotificationHelper.hasNotificationPermission(context))
    }
    var isExpanded by remember { mutableStateOf(false) }

    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    val switchColors = if (isBw) {
        SwitchDefaults.colors(
            checkedThumbColor = androidx.compose.ui.graphics.Color.Black,
            checkedTrackColor = androidx.compose.ui.graphics.Color.White,
            checkedBorderColor = androidx.compose.ui.graphics.Color.White,
            uncheckedThumbColor = androidx.compose.ui.graphics.Color(0xFFB3B3B3),
            uncheckedTrackColor = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
            uncheckedBorderColor = androidx.compose.ui.graphics.Color(0xFF444444)
        )
    } else {
        SwitchDefaults.colors()
    }

    val updatePrefs: (com.neel.UpQueer.notifications.NotificationPreferences) -> Unit = { updated ->
        notifPrefs = updated
        com.neel.UpQueer.notifications.NotificationHelper.savePreferences(context, currentUserId, updated)
    }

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
                    .clickable { isExpanded = !isExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (notifPrefs.masterEnabled) {
                            if (isExpanded) "Tap to collapse" else "Tap to customize alerts & push"
                        } else {
                            "All notifications muted"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) {
                        androidx.compose.material.icons.Icons.Default.ExpandLess
                    } else {
                        androidx.compose.material.icons.Icons.Default.ExpandMore
                    },
                    contentDescription = if (isExpanded) "Collapse notifications" else "Expand notifications",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = notifPrefs.masterEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasPermission && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        updatePrefs(notifPrefs.copy(masterEnabled = enabled))
                    },
                    colors = switchColors,
                    modifier = Modifier.testTag("notifications_master_switch")
                )
            }

            androidx.compose.animation.AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasPermission && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "System notification permission is off",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                            ) {
                                Text("Allow")
                            }
                        }
                    }

                    if (notifPrefs.masterEnabled) {
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        NotifToggleRow(
                            label = "Messages",
                            subtitle = "New chat alerts",
                            checked = notifPrefs.messagesEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(messagesEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Video Calls",
                            subtitle = "Incoming call alerts",
                            checked = notifPrefs.callsEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(callsEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Taps & Likes",
                            subtitle = "When someone sends a tap",
                            checked = notifPrefs.tapsEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(tapsEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Profile Views",
                            subtitle = "When someone views your profile",
                            checked = notifPrefs.viewsEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(viewsEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Pop-up Banner",
                            subtitle = "Heads-up & in-app popup",
                            checked = notifPrefs.popupEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(popupEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Sound",
                            subtitle = "Play notification tone",
                            checked = notifPrefs.soundEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(soundEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Vibration",
                            subtitle = "Vibrate on alerts",
                            checked = notifPrefs.vibrationEnabled,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(vibrationEnabled = it)) },
                            switchColors = switchColors
                        )
                        NotifToggleRow(
                            label = "Show Message Preview",
                            subtitle = "Display text in notifications",
                            checked = notifPrefs.showPreviewText,
                            onCheckedChange = { updatePrefs(notifPrefs.copy(showPreviewText = it)) },
                            switchColors = switchColors
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchColors: androidx.compose.material3.SwitchColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = switchColors
        )
    }
}
