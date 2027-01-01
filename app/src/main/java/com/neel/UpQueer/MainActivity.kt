package com.neel.UpQueer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.neel.UpQueer.auth.attemptAutoSignIn
import com.neel.UpQueer.auth.authStateFlow
import com.neel.UpQueer.auth.signOut
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.QueerUpRepository
import com.neel.UpQueer.data.observeBwUnlockedUntilMsFromPrefs
import com.neel.UpQueer.data.observeCachedThemeModeFromPrefs
import com.neel.UpQueer.data.ThemeMode
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.ui.QueerUpViewModel
import com.neel.UpQueer.ui.components.MyProfileEditorDialog
import com.neel.UpQueer.ui.components.NotificationBanner
import com.neel.UpQueer.ui.components.ProfileDetailDialog
import com.neel.UpQueer.ui.screens.AuthScreen
import com.neel.UpQueer.ui.screens.ChatScreen
import com.neel.UpQueer.ui.screens.ChatsScreen
import com.neel.UpQueer.ui.screens.EmailOtpScreen
import com.neel.UpQueer.ui.screens.NearbyScreen
import com.neel.UpQueer.ui.screens.ProfileOnboardingScreen
import com.neel.UpQueer.ui.screens.SecretSpaceScreen
import com.neel.UpQueer.ui.screens.SettingsScreen
import com.neel.UpQueer.ui.screens.TapsScreen
import com.neel.UpQueer.ui.theme.QueerUpTheme
import com.neel.UpQueer.ui.theme.StatusOfflineMuted
import com.neel.UpQueer.ui.theme.StatusOnlineGreen
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val ROUTE_NEARBY = "nearby"
const val ROUTE_TAPS = "taps"
const val ROUTE_CHATS = "chats"
const val ROUTE_SECRET = "secret"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_EMAIL_OTP = "email_otp"
const val ROUTE_ADMIN_REPORTS = "admin_reports"
const val ROUTE_ABOUT_LEGAL = "about_legal"
const val ROUTE_VIDEO_CALL = "video_call/{peerUid}/{callId}/{isOutgoing}"

fun videoCallRoute(peerUid: String, callId: String, isOutgoing: Boolean) =
    "video_call/$peerUid/$callId/$isOutgoing"
const val ROUTE_CHAT_PREFIX = "chat"
const val ROUTE_CHAT = "$ROUTE_CHAT_PREFIX/{peerUid}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.neel.UpQueer.notifications.NotificationHelper.createChannels(this)
        // Initialize MobileAds off the main thread so cold startup / first frame is not delayed
        lifecycleScope.launch(Dispatchers.IO) {
            com.google.android.gms.ads.MobileAds.initialize(this@MainActivity) {}
        }
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val cachedTheme by remember(context) { observeCachedThemeModeFromPrefs(context) }
                .collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            val cachedBwUnlockedUntil by remember(context) { observeBwUnlockedUntilMsFromPrefs(context) }
                .collectAsStateWithLifecycle(initialValue = -1L)

            var activeTheme by remember { mutableStateOf<ThemeMode?>(null) }
            val rawTheme = activeTheme ?: cachedTheme
            val resolvedTheme = if (
                rawTheme == ThemeMode.BW &&
                cachedBwUnlockedUntil >= 0L &&
                System.currentTimeMillis() > cachedBwUnlockedUntil
            ) {
                ThemeMode.DARK
            } else {
                rawTheme
            }

            QueerUpTheme(themeMode = resolvedTheme) {
                AppContent(
                    onThemeResolved = { activeTheme = it }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    onThemeResolved: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = Firebase.auth

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var showWelcome by remember { mutableStateOf(true) }
    var sessionNonce by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(5200L)
        showWelcome = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            androidx.compose.runtime.SideEffect {
                onThemeResolved(ThemeMode.DARK)
            }
            AuthScreen(onAuthSuccess = {})
        } else {
            val uid = user.uid
            val vmKey = "${uid}_$sessionNonce"
            key(vmKey) {
                val viewModel: QueerUpViewModel = viewModel(
                    key = vmKey,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId).apply {
                                try {
                                    val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                                        .setLocalCacheSettings(com.google.firebase.firestore.PersistentCacheSettings.newBuilder().build())
                                        .build()
                                    firestoreSettings = settings
                                } catch (_: Exception) {}
                            }
                            QueerUpViewModel(
                                repository = QueerUpRepository(db = db, appContext = app),
                                currentUserId = uid
                            )
                        }
                    }
                )

                AuthenticatedQueerUpApp(
                    viewModel = viewModel,
                    defaultDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Member",
                    defaultEmail = user.email.orEmpty(),
                    onThemeResolved = onThemeResolved,
                    onSignOut = {
                        viewModel.setOnlinePresence(false)
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                (context as? androidx.activity.ComponentActivity)?.viewModelStore?.clear()
                                sessionNonce++
                            }
                        )
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showWelcome,
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            QueerUpWelcomeScreen(onFinished = { showWelcome = false })
        }
    }
}

@Composable
private fun QueerUpWelcomeScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                android.widget.VideoView(ctx).apply {
                    val uri = android.net.Uri.parse("android.resource://${ctx.packageName}/${R.raw.welcome_video}")
                    setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                    setOnCompletionListener {
                        onFinished()
                    }
                    setOnErrorListener { _, _, _ ->
                        onFinished()
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun AuthenticatedQueerUpApp(
    viewModel: QueerUpViewModel,
    defaultDisplayName: String,
    defaultEmail: String,
    onThemeResolved: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val allProfilesState by viewModel.allProfilesState.collectAsStateWithLifecycle()
    val nearbyState by viewModel.filteredNearbyProfiles.collectAsStateWithLifecycle()
    val userSettingsState by viewModel.userSettingsState.collectAsStateWithLifecycle()
    val sentTapsState by viewModel.sentTapsState.collectAsStateWithLifecycle()
    val incomingTapsState by viewModel.incomingTapsState.collectAsStateWithLifecycle()
    val chatRoomsState by viewModel.chatRoomsState.collectAsStateWithLifecycle()
    val secretPhotosState by viewModel.secretPhotosState.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val hasMoreOlderMessages by viewModel.hasMoreOlderMessages.collectAsStateWithLifecycle()
    val isLoadingOlderMessages by viewModel.isLoadingOlderMessages.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val onlineOnly by viewModel.onlineOnly.collectAsStateWithLifecycle()
    val ageFilter by viewModel.ageFilter.collectAsStateWithLifecycle()
    val distanceFilter by viewModel.distanceFilter.collectAsStateWithLifecycle()
    val myLocation by viewModel.myLocation.collectAsStateWithLifecycle()
    val selectedProfileId by viewModel.selectedProfileId.collectAsStateWithLifecycle()
    val notification by viewModel.notification.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val isSecretUnlocked by viewModel.isSecretUnlocked.collectAsStateWithLifecycle()
    val secretSecondsLeft by viewModel.secretSecondsLeft.collectAsStateWithLifecycle()
    val isRefreshingNearby by viewModel.isRefreshingNearby.collectAsStateWithLifecycle()
    val isLoadingMoreNearby by viewModel.isLoadingMoreNearby.collectAsStateWithLifecycle()
    val hasMoreNearbyProfiles by viewModel.hasMoreNearbyProfiles.collectAsStateWithLifecycle()
    val nearbyLoadMoreError by viewModel.nearbyLoadMoreError.collectAsStateWithLifecycle()
    val selectedRoleFilter by viewModel.roleFilter.collectAsStateWithLifecycle()
    val selectedStatusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val emailVerificationState by viewModel.emailVerificationState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()
    val isSubmittingReport by viewModel.isSubmittingReport.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val pendingReportCount = remember(isAdmin, adminReportsState) {
        if (!isAdmin) 0
        else (adminReportsState as? UiState.Success)?.data?.count { it.status == "pending" } ?: 0
    }

    val settings = (userSettingsState as? UiState.Success)?.data
    val unitSystem = UnitSystem.fromWire(settings?.unitSystem)
    val themeMode = ThemeMode.fromWire(settings?.themeMode)
    val bwUnlockedUntilMs by viewModel.bwUnlockedUntilMs.collectAsStateWithLifecycle()
    val hiddenIds by viewModel.allBlockedByMeIds.collectAsStateWithLifecycle()

    LaunchedEffect(themeMode, bwUnlockedUntilMs) {
        if (themeMode == ThemeMode.BW && bwUnlockedUntilMs >= 0L && System.currentTimeMillis() > bwUnlockedUntilMs) {
            viewModel.updateThemeMode(ThemeMode.DARK)
            onThemeResolved(ThemeMode.DARK)
        } else {
            onThemeResolved(themeMode)
        }
    }

    // Location permission + FusedLocationProviderClient
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    val fetchDeviceLocation = remember(context, fusedClient) {
        {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        viewModel.updateDeviceLocation(LocationCoords(loc.latitude, loc.longitude))
                    } else {
                        val cts = CancellationTokenSource()
                        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                            .addOnSuccessListener { fresh ->
                                if (fresh != null) {
                                    viewModel.updateDeviceLocation(LocationCoords(fresh.latitude, fresh.longitude))
                                }
                            }
                    }
                }
            }
        }
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locGranted) {
            hasLocationPermission = true
            fetchDeviceLocation()
        }
    }

    LaunchedEffect(Unit) {
        com.neel.UpQueer.notifications.NotificationHelper.createChannels(context)
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            startupPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) fetchDeviceLocation()
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) fetchDeviceLocation()
    }

    // Online presence lifecycle sync + lock secret vault on background
    DisposableEffect(lifecycleOwner) {
        // Sync FCM token silently so closed-app push notifications can reach this device
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        viewModel.syncFcmToken(token)
                    }
                }
        } catch (_: Exception) {}

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    com.neel.UpQueer.notifications.NotificationHelper.isAppInForeground = true
                    viewModel.setOnlinePresence(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    com.neel.UpQueer.notifications.NotificationHelper.isAppInForeground = false
                    viewModel.setOnlinePresence(false)
                    viewModel.lockSecretSpace()
                }
                else -> {}
            }
        }
        com.neel.UpQueer.notifications.NotificationHelper.isAppInForeground = true
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            com.neel.UpQueer.notifications.NotificationHelper.isAppInForeground = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionError) {
        val err = actionError
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    // Gate until user profile exists (Onboarding if null)
    when (val myProfState = myProfileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = myProfState.message, color = MaterialTheme.colorScheme.error)
            }
            return
        }
        is UiState.Success -> {
            val myProfile = myProfState.data
            if (myProfile == null) {
                LaunchedEffect(defaultEmail) {
                    viewModel.prepareEmailVerification(defaultEmail)
                }
                var showOnboardingOtp by remember { mutableStateOf(false) }
                if (showOnboardingOtp) {
                    EmailOtpScreen(
                        verificationState = emailVerificationState,
                        isAlreadyVerified = settings?.emailVerified == true,
                        verifiedEmail = settings?.verifiedEmail,
                        onVerifyOrSendEmail = {
                            viewModel.sendOrSyncEmailVerification {
                                showOnboardingOtp = false
                            }
                        },
                        onCheckStatus = {
                            viewModel.checkEmailVerificationStatus {
                                showOnboardingOtp = false
                            }
                        },
                        onBack = { showOnboardingOtp = false }
                    )
                } else {
                    ProfileOnboardingScreen(
                        currentUserId = viewModel.currentUserId,
                        defaultDisplayName = defaultDisplayName,
                        verificationState = emailVerificationState,
                        isEmailVerified = settings?.emailVerified == true,
                        verifiedEmail = settings?.verifiedEmail,
                        onVerifyOrSendEmail = { viewModel.sendOrSyncEmailVerification() },
                        onCheckVerificationStatus = { viewModel.checkEmailVerificationStatus() },
                        onOpenEmailOtp = {
                            viewModel.prepareEmailVerification(defaultEmail)
                            showOnboardingOtp = true
                        },
                        onSaveProfile = { name, age, bio, lookingFor, playRole, avatar, userIdTag, height, bodyType, gender, relationshipStatus, onDone ->
                            viewModel.saveProfile(
                                displayName = name,
                                age = age,
                                bio = bio,
                                lookingFor = lookingFor,
                                playRole = playRole,
                                online = true,
                                discoverable = true,
                                avatarBase64 = avatar,
                                userIdTag = userIdTag,
                                height = height,
                                bodyType = bodyType,
                                gender = gender,
                                relationshipStatus = relationshipStatus,
                                onComplete = onDone
                            )
                        },
                        onSignOutClick = onSignOut
                    )
                }
                return
            }

            // Account Moderation Lock (Suspended / Banned)
            if (myProfile.moderationStatus == "suspended" || myProfile.moderationStatus == "banned") {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.neel.UpQueer.ui.components.BeetrootCard(
                        modifier = Modifier
                            .widthIn(max = 400.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (myProfile.moderationStatus == "banned") "Account Banned" else "Account Suspended",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Your QueerUp account has been ${myProfile.moderationStatus} by moderation due to community guideline violations.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            androidx.compose.material3.Button(
                                onClick = onSignOut,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }
                }
                return
            }

            // Authenticated & Onboarded Main App Shell
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_NEARBY
            var showMyProfileEditor by remember { mutableStateOf(false) }
            var postBlockPromptProfile by remember { mutableStateOf<DiscoveryProfile?>(null) }
            var reportTargetProfile by remember { mutableStateOf<DiscoveryProfile?>(null) }
            var reportErrorMsg by remember { mutableStateOf<String?>(null) }

            // Battery-friendly automatic refresh interval (every 2 minutes while viewing Nearby)
            LaunchedEffect(currentRoute) {
                if (currentRoute == ROUTE_NEARBY) {
                    while (true) {
                        kotlinx.coroutines.delay(120_000L)
                        viewModel.refreshNearby(isAutoRefresh = true)
                    }
                }
            }

            val allProfilesList = (allProfilesState as? UiState.Success)?.data ?: emptyList()
            val profilesByUid = remember(allProfilesList) {
                allProfilesList.associateBy { it.userId }
            }
            val sentTapUids = remember(sentTapsState) {
                (sentTapsState as? UiState.Success)?.data
                    ?.filter { !it.fromName.endsWith("|VIEW") }
                    ?.map { it.toUid }
                    ?.toSet() ?: emptySet()
            }
            val readChatsPrefs = remember(viewModel.currentUserId) {
                context.getSharedPreferences("queerup_read_chats_${viewModel.currentUserId}", android.content.Context.MODE_PRIVATE)
            }
            val deletedChatsPrefs = remember(viewModel.currentUserId) {
                context.getSharedPreferences("queerup_deleted_chats_${viewModel.currentUserId}", android.content.Context.MODE_PRIVATE)
            }
            val deletedChatTimestamps = remember(viewModel.currentUserId) {
                androidx.compose.runtime.mutableStateMapOf<String, Long>().apply {
                    deletedChatsPrefs.all.forEach { (k, v) -> if (v is Long) put(k, v) }
                }
            }
            var lastTapsSeenAt by remember(viewModel.currentUserId) {
                androidx.compose.runtime.mutableLongStateOf(readChatsPrefs.getLong("__taps_last_seen__", 0L))
            }
            var seenTapIds by remember(viewModel.currentUserId) {
                mutableStateOf(
                    readChatsPrefs.getStringSet("__seen_tap_ids__", emptySet())?.toSet() ?: emptySet()
                )
            }
            LaunchedEffect(currentRoute, incomingTapsState) {
                if (currentRoute == ROUTE_TAPS) {
                    val taps = (incomingTapsState as? UiState.Success)?.data.orEmpty()
                    val maxTapTs = taps.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
                    val markTs = maxOf(System.currentTimeMillis(), maxTapTs)
                    lastTapsSeenAt = markTs
                    val newIds = taps.map { it.id }.filter { it.isNotBlank() }
                    val updatedSeen = if (newIds.isNotEmpty()) seenTapIds + newIds else seenTapIds
                    seenTapIds = updatedSeen
                    readChatsPrefs.edit()
                        .putLong("__taps_last_seen__", markTs)
                        .putStringSet("__seen_tap_ids__", updatedSeen)
                        .apply()
                    viewModel.syncTapsSeenState(updatedSeen, markTs)
                }
            }
            val incomingTapCount = remember(incomingTapsState, hiddenIds, lastTapsSeenAt, seenTapIds) {
                (incomingTapsState as? UiState.Success)?.data
                    ?.count { tap ->
                        val tapTs = tap.createdAt?.toDate()?.time ?: 0L
                        tap.fromUid !in hiddenIds &&
                            tap.id !in seenTapIds &&
                            tapTs > lastTapsSeenAt
                    } ?: 0
            }
            val readChatTimestamps = remember(viewModel.currentUserId) {
                androidx.compose.runtime.mutableStateMapOf<String, Long>().apply {
                    readChatsPrefs.all.forEach { (k, v) ->
                        if (v is Long && !k.startsWith("__")) put(k, v)
                    }
                }
            }
            val readRoomSignatures = remember(viewModel.currentUserId) {
                androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
                    readChatsPrefs.all.forEach { (k, v) ->
                        if (v is String && k.startsWith("__room_sig__")) {
                            put(k.removePrefix("__room_sig__"), v)
                        }
                    }
                }
            }

            // Hydrate local read/deleted/taps state from Firestore so uninstall+reinstall preserves state
            LaunchedEffect(settings) {
                val s = settings ?: return@LaunchedEffect
                val editor = readChatsPrefs.edit()
                var changed = false

                // 45-day soft-delete recovery / expiry check
                val scheduledMs = s.deletionScheduledFor?.toDate()?.time
                if (scheduledMs != null) {
                    if (System.currentTimeMillis() < scheduledMs) {
                        viewModel.reactivateAccount()
                    } else {
                        viewModel.deleteMyAccount { onSignOut() }
                        return@LaunchedEffect
                    }
                }

                if (s.tapsLastSeenAt > lastTapsSeenAt) {
                    lastTapsSeenAt = s.tapsLastSeenAt
                    editor.putLong("__taps_last_seen__", s.tapsLastSeenAt)
                    changed = true
                }
                if (s.seenTapIds.isNotEmpty()) {
                    val mergedSeen = seenTapIds + s.seenTapIds
                    if (mergedSeen.size != seenTapIds.size) {
                        seenTapIds = mergedSeen
                        editor.putStringSet("__seen_tap_ids__", mergedSeen)
                        changed = true
                    }
                }
                s.readChats.forEach { (peer, ts) ->
                    val current = readChatTimestamps[peer] ?: 0L
                    if (ts > current) {
                        readChatTimestamps[peer] = ts
                        editor.putLong(peer, ts)
                        changed = true
                    }
                }
                s.readRoomSigs.forEach { (roomId, sig) ->
                    if (sig.isNotBlank() && readRoomSignatures[roomId] != sig) {
                        readRoomSignatures[roomId] = sig
                        editor.putString("__room_sig__$roomId", sig)
                        changed = true
                    }
                }
                if (changed) editor.apply()

                if (s.deletedChats.isNotEmpty()) {
                    val delEditor = deletedChatsPrefs.edit()
                    var delChanged = false
                    s.deletedChats.forEach { (roomId, ts) ->
                        val current = deletedChatTimestamps[roomId] ?: 0L
                        if (ts > current) {
                            deletedChatTimestamps[roomId] = ts
                            delEditor.putLong(roomId, ts)
                            delChanged = true
                        }
                    }
                    if (delChanged) delEditor.apply()
                }
            }
            val unreadChatPeerUids = remember(
                chatRoomsState,
                hiddenIds,
                readChatTimestamps.toMap(),
                readRoomSignatures.toMap(),
                deletedChatTimestamps.toMap()
            ) {
                (chatRoomsState as? UiState.Success)?.data?.mapNotNull { room ->
                    val peer = room.participants.firstOrNull { it != viewModel.currentUserId }
                        ?: return@mapNotNull null
                    if (peer in hiddenIds) return@mapNotNull null
                    val lastTs = room.lastUpdated?.toDate()?.time ?: 0L
                    val deletedAt = deletedChatTimestamps[room.id] ?: 0L
                    if (deletedAt > 0L && lastTs <= deletedAt) return@mapNotNull null
                    if (room.lastSenderUid.isBlank() || room.lastSenderUid == viewModel.currentUserId) {
                        return@mapNotNull null
                    }
                    if (room.lastMessage.startsWith("CALL_END|") || room.lastMessage.startsWith("CALL_REJECT|")) {
                        return@mapNotNull null
                    }
                    val roomSig = "$lastTs|${room.lastMessage}|${room.lastSenderUid}"
                    if (readRoomSignatures[room.id] == roomSig) return@mapNotNull null
                    val lastRead = readChatTimestamps[peer] ?: 0L
                    if (lastTs > 0L && lastTs <= lastRead) return@mapNotNull null
                    peer
                }?.toSet() ?: emptySet()
            }
            val chatsCount = unreadChatPeerUids.size

            // Deep-link navigation when user taps a system notification
            LaunchedEffect(Unit) {
                val activity = context as? MainActivity
                val routeExtra = activity?.intent?.getStringExtra(
                    com.neel.UpQueer.notifications.NotificationHelper.EXTRA_OPEN_ROUTE
                )
                if (!routeExtra.isNullOrBlank()) {
                    activity.intent.removeExtra(
                        com.neel.UpQueer.notifications.NotificationHelper.EXTRA_OPEN_ROUTE
                    )
                    activity.intent.removeExtra(
                        com.neel.UpQueer.notifications.NotificationHelper.EXTRA_PEER_UID
                    )
                    if (routeExtra.startsWith("$ROUTE_CHAT_PREFIX/")) {
                        val targetPeer = routeExtra.removePrefix("$ROUTE_CHAT_PREFIX/")
                        if (targetPeer.isNotBlank()) {
                            viewModel.openChatWith(targetPeer)
                            navController.navigate(routeExtra)
                        }
                    } else {
                        navController.navigate(routeExtra) { launchSingleTop = true }
                    }
                }
            }
            val messageCountsByPeer = remember(chatRoomsState) {
                (chatRoomsState as? UiState.Success)?.data?.mapNotNull { room ->
                    val peer = room.participants.firstOrNull { it != viewModel.currentUserId }
                    peer?.let { it to 1 }
                }?.toMap() ?: emptyMap()
            }
            val nearbyCount = (nearbyState as? UiState.Success)?.data?.size ?: 0

            val isMainTabRoute = currentRoute in listOf(ROUTE_NEARBY, ROUTE_TAPS, ROUTE_CHATS, ROUTE_SECRET)

            val navigateToTab = { route: String ->
                if (route != ROUTE_SECRET && isSecretUnlocked) {
                    viewModel.lockSecretSpace()
                }
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val isWideLayout = maxWidth >= 600.dp
                val gridColumns = if (maxWidth >= 840.dp) 4 else 3

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (isMainTabRoute) {
                            QueerUpTopBar(
                                nearbyCount = nearbyCount,
                                myName = myProfile.displayName,
                                myOnline = myProfile.online,
                                myAvatarBase64 = myProfile.avatarBase64,
                                myInitials = myProfile.initials,
                                myGradientIndex = myProfile.gradientIndex.toInt(),
                                showFilter = currentRoute == ROUTE_NEARBY,
                                selectedRoleFilter = selectedRoleFilter,
                                onRoleFilterChange = viewModel::setRoleFilter,
                                selectedStatusFilter = selectedStatusFilter,
                                onStatusFilterChange = viewModel::setStatusFilter,
                                ageFilter = ageFilter,
                                onAgeFilterChange = viewModel::setAgeFilter,
                                distanceFilter = distanceFilter,
                                onDistanceFilterChange = viewModel::setDistanceFilter,
                                onResetFilters = viewModel::resetFilters,
                                onOpenMyProfile = { navigateToTab(ROUTE_SECRET) },
                                pendingReportCount = pendingReportCount,
                                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                    },
                    bottomBar = {
                        if (isMainTabRoute && !isWideLayout) {
                            val isBwNav = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
                            val navItemColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                if (isBwNav) {
                                    androidx.compose.material3.HorizontalDivider(
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = if (isBwNav) 0.dp else 4.dp
                                ) {
                                    NavigationBarItem(
                                        selected = currentRoute == ROUTE_NEARBY,
                                        onClick = { navigateToTab(ROUTE_NEARBY) },
                                        icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_nearby)) },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_nearby_tab")
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == ROUTE_TAPS,
                                        onClick = { navigateToTab(ROUTE_TAPS) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (incomingTapCount > 0) {
                                                        Badge(
                                                            containerColor = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                                            contentColor = Color.White
                                                        ) { Text(incomingTapCount.toString()) }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Favorite, contentDescription = null)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.nav_taps)) },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_taps_tab")
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == ROUTE_CHATS,
                                        onClick = { navigateToTab(ROUTE_CHATS) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (chatsCount > 0) {
                                                        Badge(
                                                            containerColor = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                                            contentColor = Color.White
                                                        ) { Text(chatsCount.toString()) }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.nav_chats)) },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_chats_tab")
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == ROUTE_SECRET,
                                        onClick = { navigateToTab(ROUTE_SECRET) },
                                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                                        label = { Text("Profile") },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_secret_tab")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isMainTabRoute && isWideLayout) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_NEARBY,
                                    onClick = { navigateToTab(ROUTE_NEARBY) },
                                    icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_nearby)) }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_TAPS,
                                    onClick = { navigateToTab(ROUTE_TAPS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (incomingTapCount > 0) {
                                                    Badge(
                                                        containerColor = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                                        contentColor = Color.White
                                                    ) { Text(incomingTapCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Favorite, contentDescription = null)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_taps)) }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_CHATS,
                                    onClick = { navigateToTab(ROUTE_CHATS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (chatsCount > 0) {
                                                    Badge(
                                                        containerColor = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                                        contentColor = Color.White
                                                    ) { Text(chatsCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_chats)) }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_SECRET,
                                    onClick = { navigateToTab(ROUTE_SECRET) },
                                    icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_secret)) }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_NEARBY,
                                modifier = Modifier
                                    .widthIn(max = 900.dp)
                                    .fillMaxSize()
                            ) {
                                composable(ROUTE_NEARBY) {
                                    NearbyScreen(
                                        nearbyState = nearbyState,
                                        searchQuery = searchQuery,
                                        ageFilter = ageFilter,
                                        distanceFilter = distanceFilter,
                                        unitSystem = unitSystem,
                                        hasLocationPermission = hasLocationPermission,
                                        messageCountsByPeer = messageCountsByPeer,
                                        onSearchChange = viewModel::setSearchQuery,
                                        onAgeFilterChange = viewModel::setAgeFilter,
                                        onDistanceFilterChange = viewModel::setDistanceFilter,
                                        onResetFilters = {
                                            viewModel.resetFilters()
                                        },
                                        onRequestLocation = {
                                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        },
                                        onProfileClick = { item ->
                                            viewModel.selectProfile(item.profile.userId)
                                        },
                                        selectedRoleFilter = selectedRoleFilter,
                                        selectedStatusFilter = selectedStatusFilter,
                                        columns = gridColumns,
                                        isRefreshing = isRefreshingNearby,
                                        onRefresh = {
                                            viewModel.refreshNearby()
                                            if (hasLocationPermission) {
                                                try {
                                                    val cts = CancellationTokenSource()
                                                    fusedClient.getCurrentLocation(
                                                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                                                        cts.token
                                                    ).addOnSuccessListener { fresh ->
                                                        if (fresh != null) {
                                                            viewModel.updateDeviceLocation(
                                                                LocationCoords(fresh.latitude, fresh.longitude)
                                                            )
                                                        }
                                                    }
                                                } catch (_: SecurityException) {}
                                            }
                                        },
                                        isLoadingMore = isLoadingMoreNearby,
                                        hasMoreProfiles = hasMoreNearbyProfiles,
                                        loadMoreError = nearbyLoadMoreError,
                                        onLoadMore = viewModel::loadNextNearbyPage
                                    )
                                }

                                composable(ROUTE_TAPS) {
                                    TapsScreen(
                                        sentTapsState = sentTapsState,
                                        incomingTapsState = incomingTapsState,
                                        profilesByUid = profilesByUid,
                                        hiddenUserIds = hiddenIds,
                                        myLocation = myLocation,
                                        unitSystem = unitSystem,
                                        onProfileClick = { profile ->
                                            viewModel.selectProfile(profile.userId)
                                        },
                                        onClearHistory = { isViewTab ->
                                            viewModel.clearTapsHistory(isViewTab)
                                        }
                                    )
                                }

                                composable(ROUTE_CHATS) {
                                    ChatsScreen(
                                        chatRoomsState = chatRoomsState,
                                        currentUserId = viewModel.currentUserId,
                                        profilesByUid = profilesByUid,
                                        hiddenUserIds = hiddenIds,
                                        myLocation = myLocation,
                                        unitSystem = unitSystem,
                                        unreadPeerUids = unreadChatPeerUids,
                                        deletedChatsFromServer = settings?.deletedChats ?: emptyMap(),
                                        onChatDeleted = { roomId, peerUid, deletedTs ->
                                            deletedChatTimestamps[roomId] = deletedTs
                                            readChatTimestamps[peerUid] = maxOf(readChatTimestamps[peerUid] ?: 0L, deletedTs)
                                            readChatsPrefs.edit().putLong(peerUid, deletedTs).apply()
                                            viewModel.deleteChatPermanently(roomId, peerUid, deletedTs)
                                        },
                                        onOpenChat = { peerUid ->
                                            viewModel.openChatWith(peerUid)
                                            navController.navigate("$ROUTE_CHAT_PREFIX/$peerUid")
                                        }
                                    )
                                }

                                composable(ROUTE_SECRET) {
                                    val blockedProfilesList = remember(hiddenIds, profilesByUid) {
                                        hiddenIds.map { uid ->
                                            profilesByUid[uid] ?: DiscoveryProfile(
                                                userId = uid,
                                                userIdTag = uid.take(8),
                                                displayName = "Blocked User"
                                            )
                                        }
                                    }
                                    SecretSpaceScreen(
                                        myProfile = myProfile,
                                        onEditProfile = { showMyProfileEditor = true },
                                        blockedProfiles = blockedProfilesList,
                                        onUnblockUser = viewModel::unblockProfile,
                                        isUnlocked = isSecretUnlocked,
                                        secondsLeft = secretSecondsLeft,
                                        hasPinConfigured = !settings?.secretPin.isNullOrBlank(),
                                        photosState = secretPhotosState,
                                        onUnlockAttempt = viewModel::unlockSecretSpace,
                                        onLockVault = viewModel::lockSecretSpace,
                                        onUploadPhotoBase64 = viewModel::uploadSecretPhoto,
                                        onDeletePhoto = viewModel::deleteSecretPhoto
                                    )
                                }

                                composable(ROUTE_SETTINGS) {
                                    LaunchedEffect(Unit) {
                                        viewModel.refreshAdminStatus()
                                    }
                                    val blockedProfilesList = remember(hiddenIds, profilesByUid) {
                                        hiddenIds.map { uid ->
                                            profilesByUid[uid] ?: DiscoveryProfile(
                                                userId = uid,
                                                userIdTag = uid.take(8),
                                                displayName = "Blocked User"
                                            )
                                        }
                                    }
                                    SettingsScreen(
                                        userIdTag = myProfile.userIdTag,
                                        displayName = myProfile.displayName,
                                        bio = myProfile.bio,
                                        lookingFor = myProfile.lookingFor,
                                        currentAvatarBase64 = myProfile.avatarBase64,
                                        currentInitials = myProfile.initials,
                                        unitSystem = unitSystem,
                                        themeMode = themeMode,
                                        discoverable = myProfile.discoverable,
                                        showDistance = myProfile.showDistance,
                                        isEmailVerified = settings?.emailVerified == true || myProfile.emailVerified,
                                        verifiedEmail = settings?.verifiedEmail,
                                        onUpdateAvatar = viewModel::updateProfileAvatar,
                                        onShowDistanceChange = viewModel::updateShowDistance,
                                        ageFilter = ageFilter,
                                        distanceFilter = distanceFilter,
                                        onAgeFilterChange = viewModel::setAgeFilter,
                                        onDistanceFilterChange = viewModel::setDistanceFilter,
                                        onResetFilters = viewModel::resetFilters,
                                        onOpenEmailOtp = {
                                            viewModel.prepareEmailVerification(defaultEmail)
                                            navController.navigate(ROUTE_EMAIL_OTP)
                                        },
                                        onUnitChange = viewModel::updateUnitSystem,
                                        onThemeChange = viewModel::updateThemeMode,
                                        bwUnlockedUntilMs = bwUnlockedUntilMs,
                                        onUnlockBwTheme = viewModel::unlockBwThemeAndApply,
                                        onDiscoverableChange = { visible ->
                                            viewModel.saveProfile(
                                                displayName = myProfile.displayName,
                                                age = myProfile.age.toInt(),
                                                bio = myProfile.bio,
                                                lookingFor = myProfile.lookingFor,
                                                playRole = myProfile.playRole,
                                                online = myProfile.online,
                                                discoverable = visible
                                            )
                                        },
                                        onSignOut = onSignOut,
                                        onBack = { navController.popBackStack() },
                                        blockedProfiles = blockedProfilesList,
                                        onUnblockUser = viewModel::unblockProfile,
                                        isAdmin = isAdmin,
                                        pendingReportCount = pendingReportCount,
                                        currentUserId = viewModel.currentUserId,
                                        onOpenAdminModeration = {
                                            if (isAdmin) {
                                                viewModel.refreshAdminReports()
                                                navController.navigate(ROUTE_ADMIN_REPORTS)
                                            }
                                        },
                                        onOpenAboutLegal = {
                                            navController.navigate(ROUTE_ABOUT_LEGAL)
                                        }
                                    )
                                }

                                composable(ROUTE_ABOUT_LEGAL) {
                                    com.neel.UpQueer.ui.screens.AboutLegalScreen(
                                        onBack = { navController.popBackStack() },
                                        userAge = myProfile.age.toInt(),
                                        storedBirthYear = settings?.birthYear?.toInt() ?: 0,
                                        isDeletingAccount = isDeletingAccount,
                                        onDeleteAccount = {
                                            viewModel.scheduleAccountDeletion { scheduledDate ->
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Account scheduled for deletion on $scheduledDate. Log back in within 45 days to reactivate.",
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                                onSignOut()
                                            }
                                        }
                                    )
                                }

                                composable(ROUTE_ADMIN_REPORTS) {
                                    com.neel.UpQueer.ui.screens.AdminReportsScreen(
                                        isAdmin = isAdmin,
                                        reportsState = adminReportsState,
                                        onRefresh = viewModel::refreshAdminReports,
                                        onModerateReport = { rId, status, action, notes, reportedUid, onDone ->
                                            viewModel.moderateReport(rId, status, action, notes, reportedUid, onDone)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(ROUTE_EMAIL_OTP) {
                                    LaunchedEffect(Unit) {
                                        viewModel.prepareEmailVerification(defaultEmail)
                                    }
                                    EmailOtpScreen(
                                        verificationState = emailVerificationState,
                                        isAlreadyVerified = settings?.emailVerified == true || myProfile.emailVerified,
                                        verifiedEmail = settings?.verifiedEmail,
                                        onVerifyOrSendEmail = { viewModel.sendOrSyncEmailVerification() },
                                        onCheckStatus = { viewModel.checkEmailVerificationStatus() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = ROUTE_CHAT,
                                    arguments = listOf(navArgument("peerUid") { type = NavType.StringType })
                                ) { backStackEntry ->
                                    val peerUid = backStackEntry.arguments?.getString("peerUid") ?: ""
                                    val markCurrentRoomRead: () -> Unit = {
                                        val room = (chatRoomsState as? UiState.Success)?.data
                                            ?.firstOrNull { peerUid in it.participants }
                                        val roomLastTs = room?.lastUpdated?.toDate()?.time ?: 0L
                                        val markReadTs = maxOf(System.currentTimeMillis(), roomLastTs)
                                        readChatTimestamps[peerUid] = markReadTs
                                        val editor = readChatsPrefs.edit().putLong(peerUid, markReadTs)
                                        var sig: String? = null
                                        if (room != null) {
                                            sig = "$roomLastTs|${room.lastMessage}|${room.lastSenderUid}"
                                            readRoomSignatures[room.id] = sig
                                            editor.putString("__room_sig__${room.id}", sig)
                                            viewModel.syncReadChatState(room.id, peerUid, markReadTs, sig)
                                        }
                                        editor.apply()
                                    }
                                    LaunchedEffect(peerUid, activeChatMessages, chatRoomsState) {
                                        viewModel.openChatWith(peerUid)
                                        markCurrentRoomRead()
                                    }
                                    DisposableEffect(peerUid) {
                                        onDispose {
                                            markCurrentRoomRead()
                                        }
                                    }
                                    val peerProfile = profilesByUid[peerUid]
                                    ChatScreen(
                                        peerProfile = peerProfile,
                                        peerUid = peerUid,
                                        currentUserId = viewModel.currentUserId,
                                        messagesState = activeChatMessages,
                                        hasMoreOlderMessages = hasMoreOlderMessages,
                                        isLoadingOlderMessages = isLoadingOlderMessages,
                                        onLoadOlderMessages = viewModel::loadOlderChatMessages,
                                        serverTimer10sWindowStartMs = settings?.timer10sWindowStartMs ?: 0L,
                                        serverTimer10sFreeUsed = settings?.timer10sFreeUsed ?: 0,
                                        serverTimer10sRewardCredits = settings?.timer10sRewardCredits ?: 0,
                                        onSyncTimer10sQuota = viewModel::syncTimer10sQuota,
                                        myLocation = myLocation,
                                        unitSystem = unitSystem,
                                        onBack = {
                                            viewModel.openChatWith(null)
                                            navController.popBackStack()
                                        },
                                        onViewProfile = {
                                            viewModel.selectProfile(peerUid)
                                        },
                                        onSendText = { text ->
                                            val roomId = com.neel.UpQueer.data.getChatRoomId(viewModel.currentUserId, peerUid)
                                            context.getSharedPreferences(
                                                "queerup_deleted_chats_${viewModel.currentUserId}",
                                                android.content.Context.MODE_PRIVATE
                                            ).edit().remove(roomId).apply()
                                            viewModel.sendTextMessage(peerUid, text)
                                        },
                                        onSendPhotoBase64 = { b64 ->
                                            val roomId = com.neel.UpQueer.data.getChatRoomId(viewModel.currentUserId, peerUid)
                                            context.getSharedPreferences(
                                                "queerup_deleted_chats_${viewModel.currentUserId}",
                                                android.content.Context.MODE_PRIVATE
                                            ).edit().remove(roomId).apply()
                                            viewModel.sendPhotoMessage(peerUid, b64)
                                        },
                                        onSendLocation = { distLabel ->
                                            val roomId = com.neel.UpQueer.data.getChatRoomId(viewModel.currentUserId, peerUid)
                                            context.getSharedPreferences(
                                                "queerup_deleted_chats_${viewModel.currentUserId}",
                                                android.content.Context.MODE_PRIVATE
                                            ).edit().remove(roomId).apply()
                                            viewModel.sendLocationMessage(peerUid, distLabel)
                                        },
                                        quickGalleryImages = settings?.quickGalleryImages?.map {
                                            com.neel.UpQueer.util.ChatCrypto.decrypt("quick_gallery_${viewModel.currentUserId}", it)
                                        } ?: emptyList(),
                                        onSaveQuickGallery = viewModel::saveQuickGallery,
                                        onDeleteMessageForEveryone = { msgId -> viewModel.deleteMessageForEveryone(peerUid, msgId) },
                                        secretPhotos = (secretPhotosState as? UiState.Success)?.data ?: emptyList(),
                                        onStartVideoCall = { cId, outgoing ->
                                            navController.navigate(videoCallRoute(peerUid, cId, outgoing))
                                        },
                                        isBlocked = peerUid in hiddenIds,
                                        onBlockUser = {
                                            val target = peerProfile ?: DiscoveryProfile(
                                                userId = peerUid,
                                                userIdTag = peerUid.take(8),
                                                displayName = "Member"
                                            )
                                            viewModel.hideProfile(peerUid)
                                            viewModel.openChatWith(null)
                                            navController.popBackStack()
                                            postBlockPromptProfile = target
                                        }
                                    )
                                }

                                composable(
                                    route = ROUTE_VIDEO_CALL,
                                    arguments = listOf(
                                        navArgument("peerUid") { type = NavType.StringType },
                                        navArgument("callId") { type = NavType.StringType },
                                        navArgument("isOutgoing") { type = NavType.BoolType }
                                    )
                                ) { backStackEntry ->
                                    val peerUid = backStackEntry.arguments?.getString("peerUid") ?: ""
                                    val callId = backStackEntry.arguments?.getString("callId") ?: ""
                                    val isOutgoing = backStackEntry.arguments?.getBoolean("isOutgoing") ?: false
                                    LaunchedEffect(peerUid) {
                                        viewModel.openChatWith(peerUid)
                                    }
                                    com.neel.UpQueer.ui.screens.VideoCallScreen(
                                        peerProfile = profilesByUid[peerUid],
                                        callId = callId,
                                        isOutgoing = isOutgoing,
                                        currentUserId = viewModel.currentUserId,
                                        messagesState = activeChatMessages,
                                        onSendSignal = { sig -> viewModel.sendPhotoMessage(peerUid, sig) },
                                        onSendCallText = { txt -> viewModel.sendTextMessage(peerUid, txt) },
                                        onExitCall = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }

                // Real-time floating Notification Toast
                NotificationBanner(
                    notification = notification,
                    onDismiss = viewModel::dismissNotification,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                )
            }

            // Global Incoming Video Call Listener (works on any screen)
            var globalIncomingCall by remember { mutableStateOf<Triple<String, String, String>?>(null) } // callId, peerUid, callerName
            val dismissedGlobalCalls = remember { androidx.compose.runtime.mutableStateListOf<String>() }
            LaunchedEffect(chatRoomsState, currentRoute) {
                val rooms = (chatRoomsState as? UiState.Success)?.data ?: emptyList()
                val cur = globalIncomingCall
                if (cur != null) {
                    val stillRinging = rooms.any { r ->
                        r.lastMessage.startsWith("CALL_INVITE|${cur.first}|") && r.lastSenderUid != viewModel.currentUserId
                    }
                    val ended = rooms.any { r ->
                        r.lastMessage.startsWith("CALL_END|${cur.first}") || r.lastMessage.startsWith("CALL_REJECT|${cur.first}")
                    }
                    if (!stillRinging || ended) {
                        globalIncomingCall = null
                    }
                }
                if (globalIncomingCall == null && currentRoute?.startsWith("chat/") != true && currentRoute?.startsWith("video_call/") != true) {
                    val inviteRoom = rooms.firstOrNull { r ->
                        r.lastSenderUid != viewModel.currentUserId &&
                            r.lastMessage.startsWith("CALL_INVITE|") &&
                            kotlin.math.abs(System.currentTimeMillis() - (r.lastUpdated?.toDate()?.time ?: 0L)) <= 120_000L
                    }
                    if (inviteRoom != null) {
                        val parts = inviteRoom.lastMessage.split("|")
                        val cId = parts.getOrNull(1)
                        val cName = parts.getOrNull(2) ?: "Member"
                        val peerUid = inviteRoom.lastSenderUid
                        if (cId != null && cId !in dismissedGlobalCalls && peerUid.isNotBlank() && peerUid !in hiddenIds) {
                            globalIncomingCall = Triple(cId, peerUid, cName)
                        }
                    }
                }
            }

            if (globalIncomingCall != null) {
                val (cId, peerUid, callerName) = globalIncomingCall!!
                val peerProfile = profilesByUid[peerUid]
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = {},
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        color = Color(0xFF0E0B14),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 64.dp)
                            ) {
                                com.neel.UpQueer.ui.components.ProfileAvatar(
                                    initials = peerProfile?.initials ?: "QU",
                                    gradientIndex = peerProfile?.gradientIndex?.toInt() ?: 0,
                                    avatarBase64 = peerProfile?.avatarBase64,
                                    online = peerProfile?.online,
                                    size = 110.dp,
                                    cornerRadius = 99.dp
                                )
                                Text(
                                    text = peerProfile?.displayName ?: callerName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Incoming Video Call...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 40.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    androidx.compose.material3.FilledIconButton(
                                        onClick = {
                                            dismissedGlobalCalls.add(cId)
                                            viewModel.sendTextMessage(peerUid, "CALL_REJECT|$cId")
                                            globalIncomingCall = null
                                        },
                                        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935)),
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Icon(Icons.Default.CallEnd, contentDescription = "Reject", tint = Color.White)
                                    }
                                    Text("Reject", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    androidx.compose.material3.FilledIconButton(
                                        onClick = {
                                            dismissedGlobalCalls.add(cId)
                                            viewModel.sendTextMessage(peerUid, "CALL_ACCEPT|$cId")
                                            globalIncomingCall = null
                                            navController.navigate(videoCallRoute(peerUid, cId, false))
                                        },
                                        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF2E7D32)),
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color.White)
                                    }
                                    Text("Accept", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Post-login Community Growth Welcome Popup (once every 24h, auto-disables once 300+ profiles exist)
            var hasShownCommunityWelcome by remember(viewModel.currentUserId) { mutableStateOf(false) }
            var showCommunityWelcome by remember(viewModel.currentUserId) { mutableStateOf(false) }
            LaunchedEffect(allProfilesState, myProfileState) {
                val myProf = (myProfileState as? UiState.Success)?.data
                val profilesList = (allProfilesState as? UiState.Success)?.data
                if (!hasShownCommunityWelcome && myProf != null && profilesList != null) {
                    hasShownCommunityWelcome = true
                    if (profilesList.size < 300) {
                        val nowMs = System.currentTimeMillis()
                        val lastShownMs = readChatsPrefs.getLong("__community_welcome_last_shown_ms__", 0L)
                        val twentyFourHoursMs = 24L * 60L * 60L * 1000L
                        if (lastShownMs == 0L || (nowMs - lastShownMs) >= twentyFourHoursMs) {
                            readChatsPrefs.edit().putLong("__community_welcome_last_shown_ms__", nowMs).apply()
                            showCommunityWelcome = true
                        }
                    }
                }
            }
            if (showCommunityWelcome) {
                com.neel.UpQueer.ui.components.CommunityWelcomeDialog(
                    onDismiss = { showCommunityWelcome = false }
                )
            }

            // Profile Detail Dialog
            val selectedProfile = selectedProfileId?.let { profilesByUid[it] }
            if (selectedProfile != null) {
                ProfileDetailDialog(
                    profile = selectedProfile,
                    tapped = selectedProfile.userId in sentTapUids,
                    myLocation = myLocation,
                    unitSystem = unitSystem,
                    onDismiss = { viewModel.selectProfile(null) },
                    onToggleTap = {
                        viewModel.toggleTap(
                            targetUid = selectedProfile.userId,
                            currentlyTapped = selectedProfile.userId in sentTapUids
                        )
                    },
                    onOpenChat = {
                        val targetUid = selectedProfile.userId
                        viewModel.selectProfile(null)
                        viewModel.openChatWith(targetUid)
                        navController.navigate("$ROUTE_CHAT_PREFIX/$targetUid")
                    },
                    onHideProfile = {
                        viewModel.hideProfile(selectedProfile.userId)
                        postBlockPromptProfile = selectedProfile
                    },
                    onReportProfile = {
                        viewModel.selectProfile(null)
                        reportErrorMsg = null
                        reportTargetProfile = selectedProfile
                    },
                    onQuickSendMessage = { txt -> viewModel.sendTextMessage(selectedProfile.userId, txt) }
                )
            }

            // Optional Report After Blocking Popup
            val pendingBlockReport = postBlockPromptProfile
            if (pendingBlockReport != null) {
                com.neel.UpQueer.ui.components.PostBlockReportDialog(
                    blockedProfile = pendingBlockReport,
                    onReportUser = {
                        postBlockPromptProfile = null
                        reportErrorMsg = null
                        reportTargetProfile = pendingBlockReport
                    },
                    onSkip = {
                        postBlockPromptProfile = null
                    }
                )
            }

            // Report Reason Selection Dialog
            val activeReportTarget = reportTargetProfile
            if (activeReportTarget != null) {
                com.neel.UpQueer.ui.components.ReportUserDialog(
                    reportedProfile = activeReportTarget,
                    isSubmitting = isSubmittingReport,
                    errorMessage = reportErrorMsg,
                    onSubmit = { reason, desc ->
                        reportErrorMsg = null
                        viewModel.submitUserReport(
                            reportedProfile = activeReportTarget,
                            reason = reason,
                            optionalDescription = desc
                        ) { ok, err ->
                            if (ok) {
                                reportTargetProfile = null
                                reportErrorMsg = null
                            } else {
                                reportErrorMsg = err ?: "Failed to submit report."
                            }
                        }
                    },
                    onCancel = {
                        reportErrorMsg = null
                        reportTargetProfile = null
                    }
                )
            }

            // My Profile Editor Dialog
            if (showMyProfileEditor) {
                MyProfileEditorDialog(
                    profile = myProfile,
                    verifiedEmail = settings?.verifiedEmail,
                    onOpenEmailOtp = {
                        showMyProfileEditor = false
                        viewModel.prepareEmailVerification(defaultEmail)
                        navController.navigate(ROUTE_EMAIL_OTP)
                    },
                    onDismiss = { showMyProfileEditor = false },
                    onSave = { name, age, bio, lookingFor, playRole, online, avatarBase64, height, bodyType, gender, relationshipStatus ->
                        viewModel.saveProfile(
                            displayName = name,
                            age = age,
                            bio = bio,
                            lookingFor = lookingFor,
                            playRole = playRole,
                            online = online,
                            discoverable = myProfile.discoverable,
                            avatarBase64 = avatarBase64,
                            height = height,
                            bodyType = bodyType,
                            gender = gender,
                            relationshipStatus = relationshipStatus,
                            onComplete = { ok ->
                                if (ok) {
                                    showMyProfileEditor = false
                                    viewModel.showNotification("Profile Saved", "Your QueerUp profile is up to date.")
                                }
                            }
                        )
                    }
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun QueerUpTopBar(
    nearbyCount: Int,
    myName: String,
    myOnline: Boolean,
    myAvatarBase64: String? = null,
    myInitials: String = "QU",
    myGradientIndex: Int = 0,
    showFilter: Boolean = false,
    selectedRoleFilter: String = "All",
    onRoleFilterChange: (String) -> Unit = {},
    selectedStatusFilter: String = "All",
    onStatusFilterChange: (String) -> Unit = {},
    ageFilter: com.neel.UpQueer.data.AgeFilter = com.neel.UpQueer.data.AgeFilter.ALL,
    onAgeFilterChange: (com.neel.UpQueer.data.AgeFilter) -> Unit = {},
    distanceFilter: com.neel.UpQueer.data.DistanceFilter = com.neel.UpQueer.data.DistanceFilter.ALL,
    onDistanceFilterChange: (com.neel.UpQueer.data.DistanceFilter) -> Unit = {},
    onResetFilters: () -> Unit = {},
    onOpenMyProfile: () -> Unit,
    pendingReportCount: Int = 0,
    onOpenSettings: () -> Unit
) {
    val isBwTop = com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme.current
    var showFilterDialog by remember { mutableStateOf(false) }

    val activeFilterCount = listOf(
        selectedRoleFilter != "All",
        selectedStatusFilter != "All",
        ageFilter != com.neel.UpQueer.data.AgeFilter.ALL
    ).count { it }

    val filterChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
    )

    if (showFilter && showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = {
                Text(
                    text = "Filter Nearby",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Status",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("All", "Online", "Offline").forEach { option ->
                                FilterChip(
                                    selected = selectedStatusFilter == option,
                                    onClick = { onStatusFilterChange(option) },
                                    label = { Text(option, maxLines = 1) },
                                    colors = filterChipColors
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Role",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("All", "Top", "Bottom", "Vers").forEach { option ->
                                FilterChip(
                                    selected = selectedRoleFilter == option,
                                    onClick = { onRoleFilterChange(option) },
                                    label = { Text(option, maxLines = 1) },
                                    colors = filterChipColors
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Age",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            com.neel.UpQueer.data.AgeFilter.entries.forEach { option ->
                                FilterChip(
                                    selected = ageFilter == option,
                                    onClick = { onAgeFilterChange(option) },
                                    label = { Text(option.label, maxLines = 1) },
                                    colors = filterChipColors
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { onResetFilters() }
                ) {
                    Text("Reset")
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { showFilterDialog = false }
                ) {
                    Text("Done")
                }
            }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = if (isBwTop) 0.dp else 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable(onClick = onOpenMyProfile)
                    .testTag("my_profile_button")
            ) {
                com.neel.UpQueer.ui.components.ProfileAvatar(
                    initials = myInitials,
                    gradientIndex = myGradientIndex,
                    avatarBase64 = myAvatarBase64,
                    online = myOnline,
                    size = 38.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = myName.ifBlank { stringResource(R.string.app_name) },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "$nearbyCount people nearby",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showFilter) {
                    FilterChip(
                        selected = activeFilterCount > 0,
                        onClick = { showFilterDialog = true },
                        label = {
                            Text(
                                text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = filterChipColors,
                        modifier = Modifier.testTag("nearby_filter_button")
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_settings_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (pendingReportCount > 0) {
                                Badge(
                                    containerColor = com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed,
                                    contentColor = Color.White
                                ) { Text(pendingReportCount.toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
