package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.OutlinedButton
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
import com.example.data.CloudUserProfile
import com.example.data.FamilyMember
import com.example.data.FriendInvite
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
import com.example.ui.theme.StatusOnlineGreen
import com.example.util.LokasikuIdUtils
import com.example.util.PhoneUtils

@Composable
fun FriendsScreen(
    members: List<FamilyMember>,
    cloudFriends: List<CloudUserProfile>,
    incomingInvites: List<FriendInvite>,
    outgoingInvites: List<FriendInvite>,
    myUserName: String,
    myUserPhone: String,
    telemetry: DeviceTelemetry,
    languageCode: String,
    onSendInvite: (nameHint: String, phoneRaw: String) -> Unit,
    onAcceptInvite: (FriendInvite) -> Unit,
    onDeclineInvite: (FriendInvite) -> Unit,
    onCancelInvite: (FriendInvite) -> Unit,
    onRemoveCloudFriend: (CloudUserProfile) -> Unit,
    onSaveMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    onFocusFriendOnMap: ((lat: Double, lng: Double) -> Unit)? = null,
) {
    val s = LocalAppStrings.current
    val vs = remember(languageCode) { vipStringsFor(AppLanguage.fromCode(languageCode)) }
    val context = LocalContext.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Online, 2=Darurat
    var searchQuery by remember { mutableStateOf("") }
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<FamilyMember?>(null) }
    var deletingMember by remember { mutableStateOf<FamilyMember?>(null) }
    var deletingCloudFriend by remember { mutableStateOf<CloudUserProfile?>(null) }

    val pendingOutgoing = remember(outgoingInvites) {
        outgoingInvites.filter { it.status == "pending" || it.status == "declined" }
    }

    val myLokasikuId = remember(myUserPhone) { LokasikuIdUtils.encodeFromPhone(myUserPhone) }

    val filteredCloud = remember(cloudFriends, filterIndex, searchQuery) {
        val byTab = when (filterIndex) {
            1 -> cloudFriends.filter { it.online }
            2 -> cloudFriends.filter { it.sosActive }
            else -> cloudFriends
        }
        if (searchQuery.isBlank()) byTab
        else byTab.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.phoneDisplay.contains(searchQuery, ignoreCase = true) ||
                LokasikuIdUtils.encodeFromPhone(it.phoneNormalized).contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredLocal = remember(members, filterIndex, searchQuery) {
        val byTab = when (filterIndex) {
            1 -> members.filter { it.online }
            2 -> members.filter { it.emergencyContact }
            else -> members
        }
        if (searchQuery.isBlank()) byTab
        else byTab.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.phone.contains(searchQuery, ignoreCase = true)
        }
    }

    val copyMyId: () -> Unit = {
        if (myLokasikuId.isNotEmpty()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("ID Lokasiku", myLokasikuId))
            Toast.makeText(context, "ID Lokasiku disalin: $myLokasikuId", Toast.LENGTH_SHORT).show()
        }
    }

    val shareMyId: () -> Unit = {
        if (myLokasikuId.isNotEmpty()) {
            val msg = "Tambahkan aku di Lokasiku!\nID Lokasiku: $myLokasikuId\nNomor WA: $myUserPhone\nSetelah ku-acc, lokasi kita langsung muncul real-time di peta."
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan ID Lokasiku").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }

    val openWhatsAppInvite: (String) -> Unit = { phoneNorm ->
        val idLine = if (myLokasikuId.isNotEmpty()) "ID Lokasikuku: $myLokasikuId. " else ""
        val msg = "Hai! Aku ($myUserName) mengundangmu terhubung di aplikasi Lokasiku agar kita bisa saling melihat lokasi secara real-time. ${idLine}Masuk dengan nomor WhatsApp ini (+$phoneNorm) lalu terima permintaan pertemananku!"
        val url = PhoneUtils.buildWhatsAppInviteUrl(phoneNorm, msg)
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            SosHelper.openSmsComposer(context, listOf("+$phoneNorm"), msg)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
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
                                        DeepNavy.copy(alpha = 0.88f),
                                        AccentIndigo.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = s.friendsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AccentCyan.copy(alpha = 0.92f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "${cloudFriends.size} Real-Time",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (incomingInvites.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = AccentCoral.copy(alpha = 0.94f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "${incomingInvites.size} Masuk",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        IconButton(
                            onClick = { showInviteDialog = true },
                            modifier = Modifier.testTag("add_friend_topbar_button")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = "Tambah teman WA", tint = AccentIndigo)
                        }
                    }
                }
            }

            // My Unique Lokasiku ID & WA Number card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = AccentIndigo.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, AccentIndigo.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(AccentIndigo.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ID Lokasiku Kamu",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentIndigo,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = myLokasikuId.ifBlank { "Isi nomor WA di Profil" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "WA: ${myUserPhone.ifBlank { "Belum diatur" }} • Unik per nomor",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (myLokasikuId.isNotEmpty()) {
                            IconButton(
                                onClick = copyMyId,
                                modifier = Modifier.testTag("copy_my_lokasiku_id_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin ID Lokasiku", tint = AccentIndigo)
                            }
                            IconButton(
                                onClick = shareMyId,
                                modifier = Modifier.testTag("share_my_lokasiku_id_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Bagikan ID Lokasiku", tint = AccentEmerald)
                            }
                        }
                    }
                }
            }

            // Incoming Friend Requests (Real-Time Notification Cards!)
            if (incomingInvites.isNotEmpty()) {
                item {
                    Text(
                        text = "Permintaan Pertemanan Masuk (${incomingInvites.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentCoral,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(incomingInvites, key = { "in_${it.id}" }) { invite ->
                    IncomingInviteCard(
                        invite = invite,
                        onAccept = { onAcceptInvite(invite) },
                        onDecline = { onDeclineInvite(invite) }
                    )
                }
            }

            // Search & filter chips when friends exist
            if (cloudFriends.isNotEmpty() || members.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(vs.searchHint) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterIndex == 0,
                            onClick = { filterIndex = 0 },
                            label = { Text("${s.filterAll} (${cloudFriends.size + members.size})") },
                            modifier = Modifier.testTag("friends_filter_all")
                        )
                        FilterChip(
                            selected = filterIndex == 1,
                            onClick = { filterIndex = 1 },
                            label = { Text("${s.filterOnline} (${cloudFriends.count { it.online }})") },
                            modifier = Modifier.testTag("friends_filter_online")
                        )
                        FilterChip(
                            selected = filterIndex == 2,
                            onClick = { filterIndex = 2 },
                            label = { Text("SOS/Darurat (${cloudFriends.count { it.sosActive } + members.count { it.emergencyContact }})") },
                            leadingIcon = { Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("friends_filter_sos")
                        )
                    }
                }
            }

            // Real-Time Connected Cloud Friends
            if (filteredCloud.isNotEmpty()) {
                item {
                    Text(
                        text = "Teman Terhubung (Real-Time di Peta)",
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(filteredCloud, key = { "cloud_${it.userId}" }) { friend ->
                    CloudFriendCard(
                        friend = friend,
                        telemetry = telemetry,
                        onShowOnMap = {
                            if (friend.latitude != null && friend.longitude != null) {
                                onFocusFriendOnMap?.invoke(friend.latitude, friend.longitude)
                            }
                        },
                        onCall = { SosHelper.openDialer(context, friend.phoneDisplay) },
                        onSms = { SosHelper.openSmsComposer(context, listOf(friend.phoneDisplay), "") },
                        onRemove = { deletingCloudFriend = friend }
                    )
                }
            }

            // Outgoing Pending Invites
            if (pendingOutgoing.isNotEmpty()) {
                item {
                    Text(
                        text = "Menunggu Konfirmasi (${pendingOutgoing.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(pendingOutgoing, key = { "out_${it.id}" }) { invite ->
                    OutgoingInviteCard(
                        invite = invite,
                        onShareWa = { openWhatsAppInvite(invite.toPhone) },
                        onCancel = { onCancelInvite(invite) }
                    )
                }
            }

            // Optional local emergency contacts
            if (filteredLocal.isNotEmpty()) {
                item {
                    Text(
                        text = "Kontak Darurat Lokal",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(filteredLocal, key = { "local_${it.id}" }) { member ->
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

            // Empty state if nothing at all
            if (cloudFriends.isEmpty() && incomingInvites.isEmpty() && pendingOutgoing.isEmpty() && members.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Belum Ada Teman Terhubung",
                        subtitle = "Tambahkan nomor WhatsApp teman atau keluarga. Mereka akan langsung menerima notifikasi pertemanan dan otomatis muncul di petamu setelah menerima!",
                        actionLabel = "Tambah Teman via WA",
                        onAction = { showInviteDialog = true }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showInviteDialog = true },
            containerColor = AccentIndigo,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 92.dp)
                .testTag("add_friend_fab")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = "Tambah teman via WA")
        }
    }

    if (showInviteDialog) {
        SendInviteDialog(
            onDismiss = { showInviteDialog = false },
            onSendInvite = { nameHint, idOrPhone, shareViaWa ->
                showInviteDialog = false
                onSendInvite(nameHint, idOrPhone)
                if (shareViaWa) {
                    val norm = LokasikuIdUtils.resolveTargetPhone(idOrPhone)
                    if (norm != null) openWhatsAppInvite(norm)
                }
            }
        )
    }

    editingMember?.let { target ->
        MemberEditorDialog(
            initial = target,
            onDismiss = { editingMember = null },
            onSave = { member ->
                onSaveMember(member)
                editingMember = null
            }
        )
    }

    deletingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text(s.deleteFriendTitle) },
            text = { Text("${target.name} (${target.phone})\n${s.deleteFriendBody}") },
            dismissButton = { TextButton(onClick = { deletingMember = null }) { Text(s.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target)
                        deletingMember = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            }
        )
    }

    deletingCloudFriend?.let { friend ->
        AlertDialog(
            onDismissRequest = { deletingCloudFriend = null },
            title = { Text("Putuskan Pertemanan?") },
            text = { Text("${friend.name} (${friend.phoneDisplay}) tidak akan lagi terlihat secara real-time di petamu.") },
            dismissButton = { TextButton(onClick = { deletingCloudFriend = null }) { Text(s.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveCloudFriend(friend)
                        deletingCloudFriend = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            }
        )
    }
}

@Composable
private fun IncomingInviteCard(
    invite: FriendInvite,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AccentCoral.copy(alpha = 0.08f)),
        border = BorderStroke(1.5.dp, AccentCoral.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_invite_${invite.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(
                    emoji = invite.fromAvatarEmoji,
                    initials = invite.fromName,
                    size = 48.dp,
                    online = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invite.fromName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val senderId = remember(invite.fromPhone) { LokasikuIdUtils.encodeFromPhone(invite.fromPhone) }
                    Text(
                        text = listOfNotNull(
                            senderId.takeIf { it.isNotEmpty() },
                            "+${invite.fromPhone}",
                            "Ingin berbagi lokasi real-time"
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentEmerald,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("accept_invite_${invite.id}")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Terima", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("decline_invite_${invite.id}")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tolak")
                }
            }
        }
    }
}

@Composable
private fun OutgoingInviteCard(
    invite: FriendInvite,
    onShareWa: () -> Unit,
    onCancel: () -> Unit,
) {
    val declined = invite.status == "declined"
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (declined) AccentCoral.copy(alpha = 0.3f) else AccentAmber.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background((if (declined) AccentCoral else AccentAmber).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (declined) AccentCoral else AccentAmber,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                val targetId = remember(invite.toPhone) { LokasikuIdUtils.encodeFromPhone(invite.toPhone) }
                Text(
                    text = if (targetId.isNotEmpty()) "$targetId • +${invite.toPhone}" else "+${invite.toPhone}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (declined) "Ditolak • Ketuk WA untuk undang ulang"
                    else "Menunggu mereka menerima notifikasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShareWa) {
                Icon(Icons.Rounded.Share, contentDescription = "Kirim via WA", tint = AccentEmerald)
            }
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = "Batalkan undangan", tint = AccentCoral)
            }
        }
    }
}

@Composable
private fun CloudFriendCard(
    friend: CloudUserProfile,
    telemetry: DeviceTelemetry,
    onShowOnMap: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onRemove: () -> Unit,
) {
    val s = LocalAppStrings.current
    val fLat = friend.latitude
    val fLng = friend.longitude
    val tLat = telemetry.latitude
    val tLng = telemetry.longitude
    val hasCoords = fLat != null && fLng != null && friend.sharingEnabled
    val distanceLabel = if (tLat != null && tLng != null && fLat != null && fLng != null && friend.sharingEnabled) {
        LocationTracker.formatDistance(
            LocationTracker.distanceMeters(tLat, tLng, fLat, fLng)
        )
    } else null
    val updatedMs = friend.updatedAt?.toDate()?.time ?: 0L
    val relTime = if (updatedMs > 0L) formatRelativeTime(updatedMs, s.justNow) else "menunggu GPS"

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (friend.sosActive) 2.dp else 1.dp,
            color = if (friend.sosActive) AccentCoral else AccentEmerald.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_friend_card_${friend.userId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarCircle(
                    emoji = friend.avatarEmoji,
                    initials = friend.name,
                    size = 52.dp,
                    online = friend.online
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = friend.name.ifBlank { friend.phoneDisplay },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (friend.sosActive) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AccentCoral
                            ) {
                                Text(
                                    text = "SOS!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (friend.online) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(StatusOnlineGreen)
                            )
                        }
                    }
                    val friendId = remember(friend.phoneNormalized) {
                        LokasikuIdUtils.encodeFromPhone(friend.phoneNormalized)
                    }
                    Text(
                        text = listOfNotNull(
                            friendId.takeIf { it.isNotEmpty() },
                            friend.phoneDisplay,
                            relTime
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            friend.sosActive && friend.sosMessage.isNotBlank() -> friend.sosMessage
                            hasCoords && distanceLabel != null -> "Jarak: $distanceLabel" +
                                (friend.speedMps?.let { if (it > 1.5) " • ${(it * 3.6).toInt()} km/j" else "" } ?: "")
                            hasCoords -> "Lokasi live aktif di peta"
                            !friend.sharingEnabled -> "Berbagi lokasi dijeda"
                            else -> "Menunggu sinyal GPS teman..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (friend.sosActive) AccentCoral else AccentEmerald,
                        fontWeight = FontWeight.Medium
                    )
                }
                BatteryBadge(percent = friend.batteryPercent, charging = friend.charging == true)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasCoords) {
                    Button(
                        onClick = onShowOnMap,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentCyan,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("show_friend_map_${friend.userId}")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Peta", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AccentEmerald.copy(alpha = 0.14f),
                        contentColor = AccentEmerald
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = s.call, modifier = Modifier.size(16.dp))
                }
                FilledTonalButton(
                    onClick = onSms,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AccentIndigo.copy(alpha = 0.14f),
                        contentColor = AccentIndigo
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Message, contentDescription = s.sms, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus teman", tint = AccentCoral)
                }
            }
        }
    }
}

@Composable
private fun SendInviteDialog(
    onDismiss: () -> Unit,
    onSendInvite: (nameHint: String, idOrPhone: String, shareViaWa: Boolean) -> Unit,
) {
    var nameHint by remember { mutableStateOf("") }
    var targetInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val resolvedPhone = remember(targetInput) { LokasikuIdUtils.resolveTargetPhone(targetInput) }
    val looksLikeId = remember(targetInput) { LokasikuIdUtils.isIdInput(targetInput) }
    val previewId = remember(resolvedPhone) {
        resolvedPhone?.let { LokasikuIdUtils.encodeFromPhone(it) }.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Teman via ID / Nomor WA") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan ID Lokasiku teman (contoh: LK-...) atau nomor WhatsApp (contoh: 081234567890). Teman langsung menerima notifikasi — dan begitu diterima, lokasi HP mereka muncul real-time di petamu!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nameHint,
                    onValueChange = { nameHint = it },
                    label = { Text("Nama panggilan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_name_input")
                )
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = {
                        targetInput = it
                        errorMsg = null
                    },
                    label = { Text("ID Lokasiku atau Nomor WhatsApp") },
                    placeholder = { Text("LK-... atau 081234567890") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true,
                    supportingText = {
                        when {
                            targetInput.isBlank() -> Unit
                            resolvedPhone != null && looksLikeId -> Text(
                                text = "ID valid ✓ (WA: +$resolvedPhone)",
                                color = AccentEmerald
                            )
                            resolvedPhone != null -> Text(
                                text = "WA valid ✓ (ID: $previewId)",
                                color = AccentEmerald
                            )
                            looksLikeId -> Text(
                                text = "Format ID Lokasiku belum lengkap / salah ketik",
                                color = MaterialTheme.colorScheme.error
                            )
                            else -> Text(
                                text = "Minimal 8 digit nomor WA atau kode LK-...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("invite_phone_input")
                )
                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        if (resolvedPhone == null) {
                            errorMsg = if (looksLikeId) "ID Lokasiku tidak valid" else "Nomor WhatsApp atau ID tidak valid"
                            return@OutlinedButton
                        }
                        onSendInvite(nameHint.trim(), targetInput.trim(), true)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Kirim + WA")
                }
                Button(
                    onClick = {
                        if (resolvedPhone == null) {
                            errorMsg = if (looksLikeId) "ID Lokasiku tidak valid" else "Nomor WhatsApp atau ID tidak valid"
                            return@Button
                        }
                        onSendInvite(nameHint.trim(), targetInput.trim(), false)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("invite_send_button")
                ) {
                    Text("Undang")
                }
            }
        }
    )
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
        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.22f)),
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
                AvatarCircle(
                    emoji = member.avatarEmoji,
                    initials = member.name,
                    size = 48.dp,
                    online = member.online
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(member.phone, distanceLabel).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onCall) { Icon(Icons.Rounded.Call, contentDescription = s.call, tint = AccentEmerald) }
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = s.edit, tint = cardAccent) }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = AccentCoral) }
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
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text(s.fullNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; errorMsg = null },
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
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.emergencyContactSwitch, style = MaterialTheme.typography.titleSmall)
                    }
                    Switch(checked = emergency, onCheckedChange = { emergency = it })
                }
                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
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
            ) { Text(s.save) }
        }
    )
}
