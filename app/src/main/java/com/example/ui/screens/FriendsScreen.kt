package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FamilyMember
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.sos.SosHelper
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.DeepNavy

@Composable
fun FriendsScreen(
    members: List<FamilyMember>,
    telemetry: DeviceTelemetry,
    languageCode: String,
    onSaveMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit
) {
    val s = LocalAppStrings.current
    val vs = remember(languageCode) { vipStringsFor(AppLanguage.fromCode(languageCode)) }
    val context = LocalContext.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=SOS, 2=Online
    var searchQuery by remember { mutableStateOf("") }
    var editingMember by remember { mutableStateOf<FamilyMember?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var deletingMember by remember { mutableStateOf<FamilyMember?>(null) }

    val filtered = remember(members, filterIndex, searchQuery) {
        val byTab = when (filterIndex) {
            1 -> members.filter { it.emergencyContact }
            2 -> members.filter { it.online }
            else -> members
        }
        if (searchQuery.isBlank()) byTab
        else byTab.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.phone.contains(searchQuery, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Colorful Hero Banner Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                    .height(146.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_family_banner_1798043353259),
                    contentDescription = s.friendsTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    DeepNavy.copy(alpha = 0.86f),
                                    AccentIndigo.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.friendsTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AccentCyan.copy(alpha = 0.92f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${members.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AccentCoral.copy(alpha = 0.92f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Sos,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${members.count { it.emergencyContact }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_friend_topbar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = s.addFriend,
                            tint = AccentIndigo
                        )
                    }
                }
            }

            // Search bar when contacts exist
            if (members.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(vs.searchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }



            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterIndex == 0,
                    onClick = { filterIndex = 0 },
                    label = { Text("${s.filterAll} (${members.size})") },
                    modifier = Modifier.testTag("friends_filter_all")
                )
                FilterChip(
                    selected = filterIndex == 1,
                    onClick = { filterIndex = 1 },
                    label = { Text("${s.filterEmergency} (${members.count { it.emergencyContact }})") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("friends_filter_sos")
                )
                FilterChip(
                    selected = filterIndex == 2,
                    onClick = { filterIndex = 2 },
                    label = { Text("${s.filterOnline} (${members.count { it.online }})") },
                    modifier = Modifier.testTag("friends_filter_online")
                )
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (members.isNotEmpty() && (searchQuery.isNotBlank() || filterIndex != 0)) {
                        EmptyStateCard(
                            title = vs.searchHint,
                            subtitle = if (searchQuery.isNotBlank()) "\"$searchQuery\"" else s.filterAll,
                            actionLabel = s.filterAll,
                            onAction = {
                                searchQuery = ""
                                filterIndex = 0
                            }
                        )
                    } else {
                        EmptyStateCard(
                            title = s.emptyFriendsTitle,
                            subtitle = s.emptyFriendsSubtitle,
                            actionLabel = s.addFriend,
                            onAction = { showAddDialog = true }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { member ->
                        MemberCard(
                            member = member,
                            telemetry = telemetry,
                            onCall = { SosHelper.openDialer(context, member.phone) },
                            onSms = { SosHelper.openSmsComposer(context, listOf(member.phone), "") },
                            onEdit = { editingMember = member },
                            onDelete = { deletingMember = member }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = AccentIndigo,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_friend_fab")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = s.addFriend)
        }
    }

    if (showAddDialog || editingMember != null) {
        MemberEditorDialog(
            initial = editingMember,
            onDismiss = {
                showAddDialog = false
                editingMember = null
            },
            onSave = { member ->
                onSaveMember(member)
                showAddDialog = false
                editingMember = null
            }
        )
    }

    deletingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text(s.deleteFriendTitle) },
            text = { Text("${target.name} (${target.phone})\n${s.deleteFriendBody}") },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) { Text(s.cancel) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target)
                        deletingMember = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.delete)
                }
            }
        )
    }
}

@Composable
private fun MemberCard(
    member: FamilyMember,
    telemetry: DeviceTelemetry,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val distanceLabel = if (
        telemetry.latitude != null && telemetry.longitude != null &&
        member.latitude != null && member.longitude != null
    ) {
        LocationTracker.formatDistance(
            LocationTracker.distanceMeters(
                telemetry.latitude, telemetry.longitude, member.latitude, member.longitude
            )
        )
    } else null

    val accentPalette = listOf(AccentCyan, AccentIndigo, AccentViolet, AccentEmerald, AccentAmber, AccentCoral)
    val cardAccent = accentPalette[(member.name.hashCode() and 0x7FFFFFFF) % accentPalette.size]

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (member.emergencyContact) AccentCoral.copy(alpha = 0.35f)
            else cardAccent.copy(alpha = 0.22f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(cardAccent.copy(alpha = 0.18f))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarCircle(
                        emoji = member.avatarEmoji,
                        initials = member.name,
                        size = 52.dp,
                        online = member.online
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (member.emergencyContact) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = s.emergencyBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = member.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (member.statusNote.isNotBlank() || distanceLabel != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(
                                member.statusNote.takeIf { it.isNotBlank() },
                                distanceLabel?.let { "${s.distanceFormat}: $it" }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                BatteryBadge(percent = member.batteryPercent)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onCall,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AccentEmerald.copy(alpha = 0.14f),
                            contentColor = AccentEmerald
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("call_member_${member.id}")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = s.call, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.call, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onSms,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AccentIndigo.copy(alpha = 0.14f),
                            contentColor = AccentIndigo
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sms_member_${member.id}")
                    ) {
                        Icon(Icons.Rounded.Message, contentDescription = s.sms, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.sms, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = s.edit,
                            tint = cardAccent
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = s.delete,
                            tint = AccentCoral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberEditorDialog(
    initial: FamilyMember?,
    onDismiss: () -> Unit,
    onSave: (FamilyMember) -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "+62") }
    var note by remember { mutableStateOf(initial?.statusNote ?: "") }
    var emoji by remember { mutableStateOf(initial?.avatarEmoji ?: "🧑") }
    var emergency by remember { mutableStateOf(initial?.emergencyContact ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.addFriend else s.editFriend) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.avatarLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarEmojis.forEach { e ->
                        val selected = e == emoji
                        Box(
                            modifier = Modifier
                                .size(48.dp)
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
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(e, fontSize = 22.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text(s.fullNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMsg = null
                    },
                    label = { Text(s.phoneLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.statusNoteLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.emergencyContactSwitch, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.emergencyContactDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = emergency, onCheckedChange = { emergency = it })
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedPhone = phone.trim()
                    if (trimmedName.isEmpty()) {
                        errorMsg = s.nameRequiredError
                        return@Button
                    }
                    if (trimmedPhone.filter { it.isDigit() }.length < 6) {
                        errorMsg = s.phoneRequiredError
                        return@Button
                    }
                    onSave(
                        (initial ?: FamilyMember(name = trimmedName, phone = trimmedPhone)).copy(
                            name = trimmedName,
                            phone = trimmedPhone,
                            statusNote = note.trim(),
                            avatarEmoji = emoji,
                            emergencyContact = emergency,
                            lastSeenMs = System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("member_save_button")
            ) {
                Text(s.save)
            }
        }
    )
}
