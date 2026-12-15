package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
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
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.LocationCoords
import com.example.data.QueerUpRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UnitSystem
import com.example.ui.QueerUpViewModel
import com.example.ui.components.MyProfileEditorDialog
import com.example.ui.components.NotificationBanner
import com.example.ui.components.ProfileDetailDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.EmailOtpScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.ProfileOnboardingScreen
import com.example.ui.screens.SecretSpaceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TapsScreen
import com.example.ui.theme.QueerUpTheme
import com.example.ui.theme.StatusOfflineMuted
import com.example.ui.theme.StatusOnlineGreen
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_NEARBY = "nearby"
const val ROUTE_TAPS = "taps"
const val ROUTE_CHATS = "chats"
const val ROUTE_SECRET = "secret"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_EMAIL_OTP = "email_otp"
const val ROUTE_CHAT_PREFIX = "chat"
const val ROUTE_CHAT = "$ROUTE_CHAT_PREFIX/{peerUid}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appRepo = remember(context) { QueerUpRepository(context.applicationContext) }
            val cachedTheme by appRepo.observeCachedThemeMode()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)

            var activeTheme by remember { mutableStateOf<ThemeMode?>(null) }
            val darkTheme = (activeTheme ?: cachedTheme) == ThemeMode.DARK

            QueerUpTheme(darkTheme = darkTheme) {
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

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        onThemeResolved(ThemeMode.DARK)
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: QueerUpViewModel = viewModel(
                key = uid,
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
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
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
    val emailVerificationState by viewModel.emailVerificationState.collectAsStateWithLifecycle()

    val settings = (userSettingsState as? UiState.Success)?.data
    val unitSystem = UnitSystem.fromWire(settings?.unitSystem)
    val themeMode = ThemeMode.fromWire(settings?.themeMode)
    val hiddenIds = remember(settings?.hiddenUserIds) { settings?.hiddenUserIds?.toSet() ?: emptySet() }

    LaunchedEffect(themeMode) {
        onThemeResolved(themeMode)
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

    val fetchDeviceLocation = remember(context) {
        {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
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
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setOnlinePresence(true)
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.setOnlinePresence(false)
                    viewModel.lockSecretSpace()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                        onSaveProfile = { name, age, bio, lookingFor, playRole, avatar, userIdTag, onDone ->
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
                                onComplete = onDone
                            )
                        },
                        onSignOutClick = onSignOut
                    )
                }
                return
            }

            // Authenticated & Onboarded Main App Shell
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_NEARBY
            var showMyProfileEditor by remember { mutableStateOf(false) }

            val allProfilesList = (allProfilesState as? UiState.Success)?.data ?: emptyList()
            val profilesByUid = remember(allProfilesList) {
                allProfilesList.associateBy { it.userId }
            }
            val sentTapUids = remember(sentTapsState) {
                (sentTapsState as? UiState.Success)?.data?.map { it.toUid }?.toSet() ?: emptySet()
            }
            val incomingTapCount = remember(incomingTapsState, hiddenIds) {
                (incomingTapsState as? UiState.Success)?.data
                    ?.count { it.fromUid !in hiddenIds } ?: 0
            }
            val chatsCount = remember(chatRoomsState, hiddenIds) {
                (chatRoomsState as? UiState.Success)?.data?.count { room ->
                    val peer = room.participants.firstOrNull { it != viewModel.currentUserId }
                    peer != null && peer !in hiddenIds
                } ?: 0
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
                val gridColumns = if (maxWidth >= 840.dp) 4 else if (isWideLayout) 3 else 2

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
                                onlineOnly = onlineOnly,
                                onToggleOnlineOnly = viewModel::toggleOnlineOnly,
                                onOpenMyProfile = { showMyProfileEditor = true },
                                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                    },
                    bottomBar = {
                        if (isMainTabRoute && !isWideLayout) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 4.dp
                            ) {
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_NEARBY,
                                    onClick = { navigateToTab(ROUTE_NEARBY) },
                                    icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_nearby)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_nearby_tab")
                                )
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_TAPS,
                                    onClick = { navigateToTab(ROUTE_TAPS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (incomingTapCount > 0) {
                                                    Badge { Text(incomingTapCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Favorite, contentDescription = null)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_taps)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_taps_tab")
                                )
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_CHATS,
                                    onClick = { navigateToTab(ROUTE_CHATS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (chatsCount > 0) {
                                                    Badge { Text(chatsCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_chats)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_chats_tab")
                                )
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_SECRET,
                                    onClick = { navigateToTab(ROUTE_SECRET) },
                                    icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_secret)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_secret_tab")
                                )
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
                                    icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_taps)) }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_CHATS,
                                    onClick = { navigateToTab(ROUTE_CHATS) },
                                    icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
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
                                        onResetFilters = viewModel::resetFilters,
                                        onRequestLocation = {
                                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        },
                                        onProfileClick = { item ->
                                            viewModel.selectProfile(item.profile.userId)
                                        },
                                        columns = gridColumns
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
                                        onOpenChat = { peerUid ->
                                            viewModel.openChatWith(peerUid)
                                            navController.navigate("$ROUTE_CHAT_PREFIX/$peerUid")
                                        }
                                    )
                                }

                                composable(ROUTE_SECRET) {
                                    SecretSpaceScreen(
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
                                    SettingsScreen(
                                        userIdTag = myProfile.userIdTag,
                                        currentAvatarBase64 = myProfile.avatarBase64,
                                        currentInitials = myProfile.initials,
                                        unitSystem = unitSystem,
                                        themeMode = themeMode,
                                        discoverable = myProfile.discoverable,
                                        isEmailVerified = settings?.emailVerified == true || myProfile.emailVerified,
                                        verifiedEmail = settings?.verifiedEmail,
                                        onUpdateAvatar = viewModel::updateProfileAvatar,
                                        onOpenEmailOtp = {
                                            viewModel.prepareEmailVerification(defaultEmail)
                                            navController.navigate(ROUTE_EMAIL_OTP)
                                        },
                                        onUnitChange = viewModel::updateUnitSystem,
                                        onThemeChange = viewModel::updateThemeMode,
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
                                    LaunchedEffect(peerUid) {
                                        viewModel.openChatWith(peerUid)
                                    }
                                    val peerProfile = profilesByUid[peerUid]
                                    ChatScreen(
                                        peerProfile = peerProfile,
                                        peerUid = peerUid,
                                        currentUserId = viewModel.currentUserId,
                                        messagesState = activeChatMessages,
                                        myLocation = myLocation,
                                        unitSystem = unitSystem,
                                        onBack = {
                                            viewModel.openChatWith(null)
                                            navController.popBackStack()
                                        },
                                        onViewProfile = {
                                            if (peerProfile != null) {
                                                viewModel.selectProfile(peerProfile.userId)
                                            }
                                        },
                                        onSendText = { text -> viewModel.sendTextMessage(peerUid, text) },
                                        onSendPhotoBase64 = { b64 -> viewModel.sendPhotoMessage(peerUid, b64) },
                                        onSendLocation = { distLabel -> viewModel.sendLocationMessage(peerUid, distLabel) }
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
                    onHideProfile = { viewModel.hideProfile(selectedProfile.userId) },
                    onQuickSendMessage = { txt -> viewModel.sendTextMessage(selectedProfile.userId, txt) }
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
                    onSave = { name, age, bio, lookingFor, playRole, online, avatarBase64 ->
                        viewModel.saveProfile(
                            displayName = name,
                            age = age,
                            bio = bio,
                            lookingFor = lookingFor,
                            playRole = playRole,
                            online = online,
                            discoverable = myProfile.discoverable,
                            avatarBase64 = avatarBase64,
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

@Composable
private fun QueerUpTopBar(
    nearbyCount: Int,
    myName: String,
    myOnline: Boolean,
    onlineOnly: Boolean,
    onToggleOnlineOnly: () -> Unit,
    onOpenMyProfile: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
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
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_queerup_emblem_clean),
                    contentDescription = "QueerUp icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = onlineOnly,
                    onClick = onToggleOnlineOnly,
                    label = {
                        Text(
                            text = if (onlineOnly) "Online" else "All",
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("online_only_chip")
                )

                Surface(
                    onClick = onOpenMyProfile,
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("my_profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (myOnline) StatusOnlineGreen else StatusOfflineMuted)
                        )
                        Text(
                            text = myName.take(10),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_settings_button")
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
