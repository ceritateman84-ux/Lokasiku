package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserSettings
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.VipTier
import com.example.i18n.vipStringsFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldAccent = Color(0xFFF59E0B)
private val GoldDeep = Color(0xFFB45309)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VipScreen(
    settings: UserSettings,
    onSelectTier: (VipTier, billingCycle: String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalAppStrings.current
    val vs = remember(settings.languageCode) {
        vipStringsFor(AppLanguage.fromCode(settings.languageCode))
    }
    var billingCycle by remember { mutableStateOf(settings.vipBillingCycle.ifBlank { "yearly" }) }
    val isYearly = billingCycle == "yearly"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        TopAppBar(
            title = { Text(vs.vipTitle, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("vip_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.close)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Premium Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(GoldDeep, GoldAccent, Color(0xFF00897B))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column {
                            Text(
                                text = vs.vipTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${vs.vipActiveLabel}: ${
                                    when (settings.vipTier) {
                                        VipTier.FREE -> vs.tierFreeName
                                        VipTier.PLUS -> vs.tierPlusName
                                        VipTier.FAMILY_VIP -> vs.tierFamilyName
                                    }
                                }",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                    Text(
                        text = vs.vipSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.94f)
                    )
                    if (settings.vipTier != VipTier.FREE && settings.vipExpiresAtMs > 0L) {
                        val dateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            .format(Date(settings.vipExpiresAtMs))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "${vs.activeUntilLabel}: $dateText",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Monthly / Yearly Segmented Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (!isYearly) MaterialTheme.colorScheme.surface else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { billingCycle = "monthly" }
                            .testTag("vip_billing_monthly")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = vs.billingMonthly,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (!isYearly) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isYearly) MaterialTheme.colorScheme.surface else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { billingCycle = "yearly" }
                            .testTag("vip_billing_yearly")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = vs.billingYearly,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isYearly) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GoldAccent.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = vs.saveBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Tier 3: Family VIP (Recommended)
            VipTierCard(
                title = vs.tierFamilyName,
                price = if (isYearly) vs.priceFamilyYearly else vs.priceFamilyMonthly,
                badge = vs.recommendedBadge,
                accentColor = GoldAccent,
                isCurrent = settings.vipTier == VipTier.FAMILY_VIP,
                currentBadge = vs.currentPlanBadge,
                highlighted = true,
                features = listOf(
                    vs.featZonesUnlimited to true,
                    vs.featContactsUnlimited to true,
                    vs.featFastGps to true,
                    vs.featBatteryAlert to true,
                    vs.featSpeedAlert to true,
                    vs.featExportLogs to true,
                    "${vs.featHistoryDays}: 90" to true,
                ),
                buttonLabel = vs.activatePlanBtn,
                onSelect = { onSelectTier(VipTier.FAMILY_VIP, billingCycle) },
                testTag = "vip_activate_family"
            )

            // Tier 2: Plus
            VipTierCard(
                title = vs.tierPlusName,
                price = if (isYearly) vs.pricePlusYearly else vs.pricePlusMonthly,
                badge = null,
                accentColor = MaterialTheme.colorScheme.primary,
                isCurrent = settings.vipTier == VipTier.PLUS,
                currentBadge = vs.currentPlanBadge,
                highlighted = false,
                features = listOf(
                    vs.featZonesPlus to true,
                    vs.featContactsPlus to true,
                    vs.featFastGps to true,
                    vs.featBatteryAlert to true,
                    "${vs.featHistoryDays}: 30" to true,
                    vs.featSpeedAlert to false,
                    vs.featExportLogs to false,
                ),
                buttonLabel = vs.activatePlanBtn,
                onSelect = { onSelectTier(VipTier.PLUS, billingCycle) },
                testTag = "vip_activate_plus"
            )

            // Tier 1: Free
            VipTierCard(
                title = vs.tierFreeName,
                price = vs.priceFree,
                badge = null,
                accentColor = MaterialTheme.colorScheme.outline,
                isCurrent = settings.vipTier == VipTier.FREE,
                currentBadge = vs.currentPlanBadge,
                highlighted = false,
                features = listOf(
                    vs.featZonesFree to true,
                    vs.featContactsFree to true,
                    "${vs.featHistoryDays}: 3" to true,
                    vs.featFastGps to false,
                    vs.featBatteryAlert to false,
                    vs.featSpeedAlert to false,
                    vs.featExportLogs to false,
                ),
                buttonLabel = vs.cancelPlanBtn,
                onSelect = { onSelectTier(VipTier.FREE, billingCycle) },
                testTag = "vip_select_free"
            )

            // Honest Demo Preview notice
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = vs.demoNoticeTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = vs.demoNoticeBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VipTierCard(
    title: String,
    price: String,
    badge: String?,
    accentColor: Color,
    isCurrent: Boolean,
    currentBadge: String,
    highlighted: Boolean,
    features: List<Pair<String, Boolean>>,
    buttonLabel: String,
    onSelect: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = when {
            isCurrent -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            highlighted -> BorderStroke(1.8.dp, accentColor.copy(alpha = 0.85f))
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (highlighted) 3.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (isCurrent) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = currentBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GoldAccent.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldDeep,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = price,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (highlighted) GoldDeep else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                features.forEach { (label, included) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (included) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (included) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (included) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            if (!isCurrent) {
                if (highlighted) {
                    Button(
                        onClick = onSelect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(testTag)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(buttonLabel, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onSelect,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(testTag)
                    ) {
                        Text(buttonLabel)
                    }
                }
            }
        }
    }
}
