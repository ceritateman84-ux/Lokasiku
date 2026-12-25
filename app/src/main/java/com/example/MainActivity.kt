package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthResult
import com.example.auth.GoogleAuthHelper
import com.example.data.CloudRepository
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.sos.SosHelper
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ZonesScreen
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.LokasikuTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.LokasikuViewModel
import com.example.viewmodel.UiEvent
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class NavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accent: Color,
    val tag: String,
    val badgeCount: Int = 0,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LokasikuAuthGate()
        }
    }
}

@Composable
private fun LokasikuAuthGate() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.auth
            } else {
                null
            }
        }.getOrNull()
    }

    if (auth == null) {
        LokasikuTheme(themeMode = ThemeMode.SYSTEM) {
            AuthScreen(
                isLoading = false,
                errorMessage = "Konfigurasi Firebase (app/google-services.json) tidak ditemukan di APK ini. Unduh APK langsung dari AI Studio atau sertakan app/google-services.json dan debug.keystore.base64 di GitHub sebelum membangun APK.",
                onGoogleSignInClick = {},
                signInEnabled = false,
                buttonLabel = "Konfigurasi Firebase Diperlukan"
            )
        }
        return
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
    var checkingAutoSignIn by remember { mutableStateOf(auth.currentUser == null) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    // Attempt silent Google auto-sign-in once on startup for returning users
    LaunchedEffect(auth) {
        if (auth.currentUser == null) {
            GoogleAuthHelper.attemptAutoSignIn(context, auth)
            currentUser = auth.currentUser
        }
        checkingAutoSignIn = false
    }

    val user = currentUser
    if (checkingAutoSignIn) {
        LokasikuTheme(themeMode = ThemeMode.SYSTEM) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = AccentIndigo)
            }
        }
    } else if (user == null) {
        LokasikuTheme(themeMode = ThemeMode.SYSTEM) {
            AuthScreen(
                isLoading = authLoading,
                errorMessage = authError,
                onGoogleSignInClick = {
                    scope.launch {
                        authLoading = true
                        authError = null
                        when (val result = GoogleAuthHelper.signInWithGoogle(context, auth)) {
                            is AuthResult.Success -> {
                                currentUser = result.user
                            }
                            AuthResult.Cancelled -> Unit
                            AuthResult.NoCredentials -> {
                                authError = "Tidak ada akun Google ditemukan di perangkat. Tambahkan akun Google di Pengaturan perangkat lalu coba lagi."
                            }
                            is AuthResult.Error -> {
                                authError = result.message
                            }
                        }
                        authLoading = false
                    }
                }
            )
        }
    } else {
        val dbResult = remember(context) { runCatching { CloudRepository.getDatabase(context) } }
        val db = dbResult.getOrNull()
        if (db == null) {
            LokasikuTheme(themeMode = ThemeMode.SYSTEM) {
                AuthScreen(
                    isLoading = false,
                    errorMessage = dbResult.exceptionOrNull()?.localizedMessage
                        ?: "Database cloud gagal dimuat. Coba buka ulang aplikasi.",
                    onGoogleSignInClick = {
                        scope.launch {
                            GoogleAuthHelper.signOut(context, auth)
                            currentUser = null
                        }
                    },
                    buttonLabel = "Keluar & Coba Lagi"
                )
            }
            return
        }
        val uid = user.uid
        key(uid) {
            val vm: LokasikuViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        LokasikuViewModel(
                            appContext = context.applicationContext,
                            db = db,
                            currentUserId = uid,
                        )
                    }
                }
            )
            LokasikuRoot(
                viewModel = vm,
                userEmail = user.email ?: "",
                userDisplayName = user.displayName ?: "",
                onSignOut = {
                    scope.launch {
                        vm.prepareSignOut()
                        GoogleAuthHelper.signOut(context, auth)
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun LokasikuRoot(
    viewModel: LokasikuViewModel,
    userEmail: String,
    userDisplayName: String,
    onSignOut: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = AppLanguage.fromCode(state.settings.languageCode)
    val strings = remember(language) { stringsFor(language) }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, strings) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.OpenSosSms -> {
                    val opened = SosHelper.openSmsComposer(context, event.phones, event.body)
                    if (!opened) {
                        snackbarHostState.showSnackbar(strings.sosSmsUnavailable)
                    }
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        LokasikuTheme(themeMode = state.settings.themeMode) {
            when {
                !state.settingsLoaded -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                !state.settings.onboardingDone -> {
                    OnboardingScreen(
                        currentLanguage = language,
                        currentTheme = state.settings.themeMode,
                        initialName = userDisplayName,
                        onSelectLanguage = { viewModel.setLanguage(it) },
                        onSelectTheme = { viewModel.setThemeMode(it) },
                        onComplete = { name, phone ->
                            viewModel.completeOnboarding(name, phone, language)
                        }
                    )
                }
                else -> {
                    MainScaffold(
                        viewModel = viewModel,
                        userEmail = userEmail,
                        snackbarHostState = snackbarHostState,
                        onSignOut = onSignOut,
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    viewModel: LokasikuViewModel,
    userEmail: String,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = LocalAppStrings.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var prefillZoneCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusMapCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusMapRequestId by remember { mutableIntStateOf(0) }

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val pendingInvitesCount = state.incomingInvites.size
    val activeFriendSosCount = state.cloudFriends.count { it.sosActive }

    val tabs = listOf(
        NavTab(0, s.navMap, Icons.Rounded.Map, Icons.Outlined.Map, AccentCyan, "nav_map"),
        NavTab(
            1, s.navFriends, Icons.Rounded.People, Icons.Outlined.People, AccentIndigo,
            "nav_friends", badgeCount = pendingInvitesCount
        ),
        NavTab(
            2, s.navActivity, Icons.Rounded.Notifications, Icons.Outlined.Notifications, AccentViolet,
            "nav_activity", badgeCount = activeFriendSosCount
        ),
        NavTab(3, s.navZones, Icons.Rounded.Shield, Icons.Outlined.Shield, AccentEmerald, "nav_zones"),
        NavTab(4, s.navProfile, Icons.Rounded.Person, Icons.Outlined.Person, AccentCoral, "nav_profile"),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (useRail) 12.dp else 82.dp)
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab.index },
                                icon = {
                                    Box {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            tint = if (selected) tab.accent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (tab.badgeCount > 0) {
                                            NavBadgeDot(
                                                count = tab.badgeCount,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 8.dp, y = (-5).dp)
                                            )
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val contentTopModifier = if (selectedTab == 0) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    }
                    Box(modifier = contentTopModifier) {
                        when (selectedTab) {
                            0 -> MapScreen(
                                settings = state.settings,
                                telemetry = state.telemetry,
                                members = state.members,
                                cloudFriends = state.cloudFriends,
                                pendingInvitesCount = pendingInvitesCount,
                                hasBackgroundPermission = state.hasBackgroundPermission,
                                zones = state.zones,
                                activeSos = state.activeSos,
                                isFloatingBottomDock = !useRail,
                                externalFocusCoords = focusMapCoords,
                                externalFocusRequestId = focusMapRequestId,
                                onPermissionResult = { viewModel.onLocationPermissionResult(it) },
                                onEnable24hSharing = { viewModel.enable24hBackgroundSharing() },
                                onDisableSharing = { viewModel.disableBackgroundSharing() },
                                onOpenFriends = { selectedTab = 1 },
                                onCheckIn = { viewModel.performCheckIn() },
                                onTriggerSos = { viewModel.triggerSos() },
                                onMarkSafe = { viewModel.markSafe() },
                                onQuickAddZoneAt = { lat, lng ->
                                    prefillZoneCoords = lat to lng
                                    selectedTab = 3
                                }
                            )
                            1 -> FriendsScreen(
                                members = state.members,
                                cloudFriends = state.cloudFriends,
                                incomingInvites = state.incomingInvites,
                                outgoingInvites = state.outgoingInvites,
                                myUserName = state.settings.userName,
                                myUserPhone = state.settings.userPhone,
                                telemetry = state.telemetry,
                                languageCode = state.settings.languageCode,
                                onSendInvite = { nameHint, phone ->
                                    viewModel.sendFriendInviteByPhone(nameHint, phone)
                                },
                                onAcceptInvite = { viewModel.acceptFriendInvite(it) },
                                onDeclineInvite = { viewModel.declineFriendInvite(it) },
                                onCancelInvite = { viewModel.cancelOutgoingInvite(it) },
                                onRemoveCloudFriend = { viewModel.removeCloudFriend(it) },
                                onSaveMember = { viewModel.saveMember(it) },
                                onDeleteMember = { viewModel.deleteMember(it) },
                                onFocusFriendOnMap = { lat, lng ->
                                    focusMapCoords = lat to lng
                                    focusMapRequestId++
                                    selectedTab = 0
                                }
                            )
                            2 -> ActivityScreen(
                                logs = state.logs,
                                sharedEvents = state.sharedActivity,
                                currentUserId = state.currentUserId,
                                languageCode = state.settings.languageCode,
                                onExportReport = { viewModel.buildExportReport() },
                                onMarkSafe = { viewModel.markSafe() },
                                onClearLogs = { viewModel.clearLogs() },
                                onFocusLocationOnMap = { lat, lng ->
                                    focusMapCoords = lat to lng
                                    focusMapRequestId++
                                    selectedTab = 0
                                }
                            )
                            3 -> ZonesScreen(
                                zones = state.zones,
                                telemetry = state.telemetry,
                                languageCode = state.settings.languageCode,
                                prefillCoords = prefillZoneCoords,
                                onPrefillConsumed = { prefillZoneCoords = null },
                                onSaveZone = { viewModel.saveZone(it) },
                                onToggleActive = { zone, active -> viewModel.toggleZoneActive(zone, active) },
                                onDeleteZone = { viewModel.deleteZone(it) }
                            )
                            4 -> ProfileScreen(
                                settings = state.settings,
                                userEmail = userEmail,
                                telemetry = state.telemetry,
                                hasBackgroundPermission = state.hasBackgroundPermission,
                                familyCount = state.cloudFriends.size + state.members.size,
                                zonesCount = state.zones.size,
                                emergencyCount = state.members.count { it.emergencyContact } + state.cloudFriends.size,
                                onUpdateProfile = { name, phone, status ->
                                    viewModel.updateProfile(name, phone, status)
                                },
                                onSetAvatarEmoji = { viewModel.setAvatarEmoji(it) },
                                onSetAvatarUri = { viewModel.setAvatarUri(it) },
                                onSelectTheme = { viewModel.setThemeMode(it) },
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onEnable24hSharing = { viewModel.enable24hBackgroundSharing() },
                                onDisableSharing = { viewModel.disableBackgroundSharing() },
                                onRevokeBgConsent = { viewModel.revokeBgConsent() },
                                onRefreshPermissions = { viewModel.refreshPermissions() },
                                onSetUpdateInterval = { viewModel.setUpdateInterval(it) },
                                onSetOfflineSmsFallback = { viewModel.setOfflineSmsFallback(it) },
                                onSetSosTemplate = { viewModel.setSosTemplate(it) },
                                onSetLowBatteryAlert = { viewModel.setLowBatteryAlert(it) },
                                onSetSpeedAlertKmh = { viewModel.setSpeedAlertKmh(it) },
                                onSignOut = onSignOut,
                                onResetData = {
                                    viewModel.clearAllLocalData()
                                    selectedTab = 0
                                }
                            )
                        }
                    }

                    // Sleek floating aesthetic pill dock (compact, translucent, never covers the screen!)
                    if (!useRail) {
                        FloatingNavDock(
                            tabs = tabs,
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingNavDock(
    tabs: List<NavTab>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    AccentCyan.copy(alpha = 0.35f),
                    AccentIndigo.copy(alpha = 0.25f),
                    AccentViolet.copy(alpha = 0.30f),
                )
            )
        ),
        shadowElevation = 14.dp,
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = selectedTab == tab.index
                val pillColor by animateColorAsState(
                    targetValue = if (selected) tab.accent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "dockPillColor"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) tab.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "dockIconColor"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(54.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab.index) }
                        )
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(if (selected) 23.dp else 21.dp)
                            )
                            if (tab.badgeCount > 0) {
                                NavBadgeDot(
                                    count = tab.badgeCount,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 7.dp, y = (-4).dp)
                                )
                            }
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavBadgeDot(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(AccentCoral),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 9) "9+" else "$count",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 9.sp
        )
    }
}
