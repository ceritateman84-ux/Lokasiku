package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserSettings
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ThemeMode
import com.example.util.LokasikuIdUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    settings: UserSettings,
    userEmail: String,
    telemetry: DeviceTelemetry,
    hasBackgroundPermission: Boolean,
    familyCount: Int,
    zonesCount: Int,
    emergencyCount: Int,
    onUpdateProfile: (name: String, phone: String, status: String) -> Unit,
    onSetAvatarEmoji: (String) -> Unit,
    onSetAvatarUri: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onEnable24hSharing: () -> Unit,
    onDisableSharing: () -> Unit,
    onRevokeBgConsent: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onSetUpdateInterval: (Int) -> Unit,
    onSetOfflineSmsFallback: (Boolean) -> Unit,
    onSetSosTemplate: (String) -> Unit,
    onSetLowBatteryAlert: (Boolean) -> Unit,
    onSetSpeedAlertKmh: (Int) -> Unit,
    onSignOut: () -> Unit,
    onResetData: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val currentLanguage = AppLanguage.fromCode(settings.languageCode)
    val vs = remember(currentLanguage) { vipStringsFor(currentLanguage) }

    var showAvatarSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var showBgConsentDialog by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // Play-Policy compliant zero-permission Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Non-persistable URI still works for current session
            }
            onSetAvatarUri(uri.toString())
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    val bgPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
        onEnable24hSharing()
    }

    val fgLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onRefreshPermissions()
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
            bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else if (granted) {
            onEnable24hSharing()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(s.profileTitle, style = MaterialTheme.typography.headlineMedium) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Vibrant Gradient Profile Hero Card
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.22f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(DeepNavy, AccentIndigo, AccentCyan, AccentEmerald)
                                )
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Semua Fitur Aktif",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 44.dp, bottom = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AvatarCircle(
                                    emoji = settings.userAvatarEmoji,
                                    photoUri = settings.userAvatarUri,
                                    initials = settings.userName,
                                    size = 88.dp
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = AccentIndigo,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clickable { showAvatarSheet = true }
                                    .testTag("edit_avatar_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddAPhoto,
                                        contentDescription = s.chooseAvatarTitle,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = settings.userName.ifBlank { s.youLabel },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.userPhone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val myLokasikuId = remember(settings.userPhone) {
                            LokasikuIdUtils.encodeFromPhone(settings.userPhone)
                        }
                        if (myLokasikuId.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AccentIndigo.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, AccentIndigo.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cb?.setPrimaryClip(ClipData.newPlainText("ID Lokasiku", myLokasikuId))
                                        Toast.makeText(context, "ID Lokasiku disalin: $myLokasikuId", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("profile_lokasiku_id_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "ID: $myLokasikuId",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentIndigo
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin ID Lokasiku",
                                        tint = AccentIndigo,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        if (settings.userStatus.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = settings.userStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentIndigo
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        BatteryBadge(percent = telemetry.batteryPercent, charging = telemetry.charging)

                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MetricPill(count = familyCount, label = s.metricFamily, accentColor = AccentIndigo)
                            MetricPill(count = zonesCount, label = s.metricZones, accentColor = AccentEmerald)
                            MetricPill(count = emergencyCount, label = s.metricSosContacts, accentColor = AccentCoral)
                        }
                    }
                }
            }

            // Colorful Settings List Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingRow(
                        icon = Icons.Rounded.Edit,
                        iconTint = AccentIndigo,
                        title = s.editProfile,
                        subtitle = settings.userName.ifBlank { s.youLabel },
                        onClick = { showEditProfileDialog = true },
                        testTag = "setting_edit_profile"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingRow(
                        icon = Icons.Rounded.LocationOn,
                        iconTint = AccentCyan,
                        title = "Berbagi Peta 24 Jam (Latar Belakang)",
                        subtitle = when {
                            settings.sharingEnabled && settings.bgConsent24h && hasBackgroundPermission ->
                                "Aktif 24 jam • interval ${settings.updateIntervalSeconds}${s.secondsShort}"
                            settings.sharingEnabled && settings.bgConsent24h ->
                                "Persetujuan aktif • ketuk untuk izinkan latar belakang"
                            else -> "Nonaktif • wajib centang ketentuan sebelum aktif"
                        },
                        onClick = { showLocationSheet = true },
                        testTag = "setting_location_sharing"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingRow(
                        icon = Icons.Rounded.DarkMode,
                        iconTint = AccentViolet,
                        title = s.appearanceSetting,
                        subtitle = when (settings.themeMode) {
                            ThemeMode.LIGHT -> s.themeLight
                            ThemeMode.DARK -> s.themeDark
                            ThemeMode.SYSTEM -> s.themeSystem
                        },
                        onClick = { showThemeSheet = true },
                        testTag = "setting_theme"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingRow(
                        icon = Icons.Rounded.Language,
                        iconTint = AccentEmerald,
                        title = s.languageSetting,
                        subtitle = "${currentLanguage.badge} • ${currentLanguage.nativeName}",
                        onClick = { showLanguageSheet = true },
                        testTag = "setting_language"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingRow(
                        icon = Icons.Rounded.Security,
                        iconTint = AccentCoral,
                        title = s.privacySosSetting,
                        subtitle = s.privacySosSub,
                        onClick = { showPrivacySheet = true },
                        testTag = "setting_privacy_sos"
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingRow(
                            icon = Icons.Rounded.NotificationsActive,
                            iconTint = AccentAmber,
                            title = s.notificationPermissionLabel,
                            subtitle = s.notificationChannelDesc,
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            testTag = "setting_notifications"
                        )
                    }
                }
            }

            // Connected Google Account card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AccentIndigo.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, AccentIndigo.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = AccentIndigo,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun Google Tersambung",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = userEmail.ifBlank { "Sinkronisasi real-time aktif" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentCoral)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Keluar", color = AccentCoral, fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedButton(
                onClick = { showResetConfirm = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("reset_data_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.resetDataAction)
            }
        }
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            currentMode = settings.themeMode,
            onSelect = onSelectTheme,
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentLanguage = currentLanguage,
            onSelect = onSelectLanguage,
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showAvatarSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAvatarSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.chooseAvatarTitle, style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        showAvatarSheet = false
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.pickFromGallery)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.EmojiEmotions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(s.pickEmojiAvatar, style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvatarEmojis.forEach { emoji ->
                        val selected = settings.userAvatarUri == null && settings.userAvatarEmoji == emoji
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onSetAvatarEmoji(emoji)
                                    showAvatarSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 26.sp)
                        }
                    }
                }
            }
        }
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(settings.userName) }
        var phone by remember { mutableStateOf(settings.userPhone) }
        var status by remember { mutableStateOf(settings.userStatus) }
        var nameError by remember { mutableStateOf<String?>(null) }
        var phoneError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text(s.editProfile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = null
                        },
                        label = { Text(s.fullNameLabel) },
                        isError = nameError != null,
                        supportingText = nameError?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            phoneError = null
                        },
                        label = { Text(s.phoneLabel) },
                        isError = phoneError != null,
                        supportingText = phoneError?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = status,
                        onValueChange = { status = it },
                        label = { Text(s.statusNoteLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text(s.cancel) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedPhone = phone.trim()
                        if (trimmedName.isEmpty()) {
                            nameError = s.nameRequiredError
                        }
                        if (trimmedPhone.isNotEmpty() && trimmedPhone.filter { it.isDigit() }.length < 6) {
                            phoneError = s.phoneRequiredError
                        }
                        if (nameError == null && phoneError == null) {
                            onUpdateProfile(trimmedName, trimmedPhone, status.trim())
                            showEditProfileDialog = false
                        }
                    }
                ) {
                    Text(s.save)
                }
            }
        )
    }

    if (showLocationSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLocationSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Berbagi Peta 24 Jam", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.sharingEnabled && settings.bgConsent24h) "Aktif 24 Jam (Latar Belakang)"
                            else "Nonaktif",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (settings.bgConsent24h) "Persetujuan ketentuan sudah dicentang"
                            else "Perlu mencentang ketentuan terlebih dahulu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.sharingEnabled && settings.bgConsent24h,
                        onCheckedChange = { wantOn ->
                            if (wantOn) {
                                if (!settings.bgConsent24h) {
                                    showBgConsentDialog = true
                                } else {
                                    onEnable24hSharing()
                                }
                            } else {
                                onDisableSharing()
                            }
                        }
                    )
                }
                if (settings.bgConsent24h) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
                            Button(
                                onClick = {
                                    bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Izinkan Latar Belakang", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onRevokeBgConsent,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cabut Izin", color = AccentCoral)
                        }
                    }
                }
                Text(s.intervalLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10, 30, 60, 120).forEach { sec ->
                        FilterChip(
                            selected = settings.updateIntervalSeconds == sec,
                            onClick = { onSetUpdateInterval(sec) },
                            label = { Text("$sec ${s.secondsShort}") }
                        )
                    }
                }
                HorizontalDivider()
                // Low-Battery Auto Alert (Unlocked for everyone)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vs.batteryAlertTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            vs.batteryAlertSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.lowBatteryAlertEnabled,
                        onCheckedChange = onSetLowBatteryAlert
                    )
                }
                // Speed Safety Alert (Unlocked for everyone)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp), tint = AccentAmber)
                        Text(vs.speedAlertTitle, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        vs.speedAlertSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Off", 60 to "60", 80 to "80", 100 to "100").forEach { (kmh, label) ->
                            FilterChip(
                                selected = settings.speedAlertKmh == kmh,
                                onClick = { onSetSpeedAlertKmh(kmh) },
                                label = { Text(if (kmh == 0) label else "$label km/h") }
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${s.coordinatesLabel}: ${LocationTracker.formatCoord(telemetry.latitude)}, ${LocationTracker.formatCoord(telemetry.longitude)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "${s.accuracyLabel}: ${telemetry.accuracyMeters?.let { "±${it.toInt()} m" } ?: "--"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    if (showPrivacySheet) {
        var template by remember(settings.sosMessageTemplate) {
            mutableStateOf(settings.sosMessageTemplate.ifBlank { s.sosDefaultMessage })
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(s.privacySosSetting, style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.offlineSmsFallbackLabel, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.offlineSmsFallbackSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.offlineSmsFallback,
                        onCheckedChange = onSetOfflineSmsFallback
                    )
                }
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text(s.sosTemplateLabel) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSetSosTemplate(template)
                        showPrivacySheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(s.save)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(s.resetDataTitle) },
            text = { Text(s.resetDataBody) },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text(s.cancel) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.resetDataAction)
                }
            }
        )
    }

    if (showBgConsentDialog) {
        BackgroundConsentDialog(
            onDismiss = { showBgConsentDialog = false },
            onAgreeAndEnable = {
                showBgConsentDialog = false
                if (!telemetry.hasPermission) {
                    fgLocationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
                    bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    onEnable24hSharing()
                }
            }
        )
    }
}

@Composable
private fun MetricPill(count: Int, label: String, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
