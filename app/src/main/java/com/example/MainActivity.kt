package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.sos.SosHelper
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.VipScreen
import com.example.ui.screens.ZonesScreen
import com.example.ui.theme.LokasikuTheme
import com.example.viewmodel.LokasikuViewModel
import com.example.viewmodel.UiEvent

private data class NavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: LokasikuViewModel = viewModel()
            LokasikuRoot(viewModel = vm)
        }
    }
}

@Composable
private fun LokasikuRoot(viewModel: LokasikuViewModel) {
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
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    viewModel: LokasikuViewModel,
    snackbarHostState: SnackbarHostState
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = LocalAppStrings.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showVipScreen by rememberSaveable { mutableStateOf(false) }
    var prefillZoneCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    // Close VIP modal first, otherwise return to Map tab on back press
    BackHandler(enabled = showVipScreen || selectedTab != 0) {
        if (showVipScreen) {
            showVipScreen = false
        } else {
            selectedTab = 0
        }
    }

    if (showVipScreen) {
        VipScreen(
            settings = state.settings,
            onSelectTier = { tier, cycle ->
                viewModel.activateVipTier(tier, cycle)
                showVipScreen = false
            },
            onBack = { showVipScreen = false }
        )
        return
    }

    val tabs = listOf(
        NavTab(0, s.navMap, Icons.Rounded.Map, Icons.Outlined.Map, "nav_map"),
        NavTab(1, s.navFriends, Icons.Rounded.People, Icons.Outlined.People, "nav_friends"),
        NavTab(2, s.navActivity, Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_activity"),
        NavTab(3, s.navZones, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_zones"),
        NavTab(4, s.navProfile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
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
                if (useRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> MapScreen(
                            settings = state.settings,
                            telemetry = state.telemetry,
                            members = state.members,
                            zones = state.zones,
                            activeSos = state.activeSos,
                            onPermissionResult = { viewModel.onLocationPermissionResult(it) },
                            onToggleSharing = { viewModel.setSharingEnabled(it) },
                            onCheckIn = { viewModel.performCheckIn() },
                            onTriggerSos = { viewModel.triggerSos() },
                            onMarkSafe = { viewModel.markSafe() },
                            onQuickAddZoneAt = { lat, lng ->
                                prefillZoneCoords = lat to lng
                                selectedTab = 3
                            },
                            onOpenVip = { showVipScreen = true }
                        )
                        1 -> FriendsScreen(
                            members = state.members,
                            telemetry = state.telemetry,
                            languageCode = state.settings.languageCode,
                            vipTier = state.settings.vipTier,
                            onOpenVip = { showVipScreen = true },
                            onSaveMember = { viewModel.saveMember(it) },
                            onDeleteMember = { viewModel.deleteMember(it) }
                        )
                        2 -> ActivityScreen(
                            logs = state.logs,
                            languageCode = state.settings.languageCode,
                            vipTier = state.settings.vipTier,
                            onExportReport = { viewModel.buildExportReport() },
                            onOpenVip = { showVipScreen = true },
                            onMarkSafe = { viewModel.markSafe() },
                            onClearLogs = { viewModel.clearLogs() }
                        )
                        3 -> ZonesScreen(
                            zones = state.zones,
                            telemetry = state.telemetry,
                            languageCode = state.settings.languageCode,
                            vipTier = state.settings.vipTier,
                            onOpenVip = { showVipScreen = true },
                            prefillCoords = prefillZoneCoords,
                            onPrefillConsumed = { prefillZoneCoords = null },
                            onSaveZone = { viewModel.saveZone(it) },
                            onToggleActive = { zone, active -> viewModel.toggleZoneActive(zone, active) },
                            onDeleteZone = { viewModel.deleteZone(it) }
                        )
                        4 -> ProfileScreen(
                            settings = state.settings,
                            telemetry = state.telemetry,
                            familyCount = state.members.size,
                            zonesCount = state.zones.size,
                            emergencyCount = state.members.count { it.emergencyContact },
                            onUpdateProfile = { name, phone, status ->
                                viewModel.updateProfile(name, phone, status)
                            },
                            onSetAvatarEmoji = { viewModel.setAvatarEmoji(it) },
                            onSetAvatarUri = { viewModel.setAvatarUri(it) },
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onToggleSharing = { viewModel.setSharingEnabled(it) },
                            onSetUpdateInterval = { viewModel.setUpdateInterval(it) },
                            onSetOfflineSmsFallback = { viewModel.setOfflineSmsFallback(it) },
                            onSetSosTemplate = { viewModel.setSosTemplate(it) },
                            onSetLowBatteryAlert = { viewModel.setLowBatteryAlert(it) },
                            onSetSpeedAlertKmh = { viewModel.setSpeedAlertKmh(it) },
                            onOpenVip = { showVipScreen = true },
                            onResetData = {
                                viewModel.clearAllLocalData()
                                selectedTab = 0
                            }
                        )
                    }
                }
            }
        }
    }
}
