package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InstalledMinecraftInfo
import com.example.data.UserSettings
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.SavedSkin
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.VioletAccent

@Composable
fun LauncherPlayBottomDock(
    activeSkin: SavedSkin?,
    activePixels: IntArray,
    selectedVersion: MinecraftVersionInfo,
    installedInfo: InstalledMinecraftInfo,
    onOpenVersionPicker: () -> Unit,
    onLaunchMinecraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(EmeraldPrimary.copy(alpha = 0.55f), CyanAccent.copy(alpha = 0.45f)))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Circular active skin avatar badge
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.5.dp, EmeraldPrimary.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                SkinHeadAvatar(
                    pixels = activePixels,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            // Version selector pill (Java/Bedrock launcher style)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenVersionPicker)
                    .testTag("dock_version_picker_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val badgeColor = if (selectedVersion.track == MinecraftVersionTrack.BETA) {
                                GoldAccent
                            } else {
                                EmeraldPrimary
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = selectedVersion.versionName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = selectedVersion.track.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Switch Minecraft Version",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Glowing Java-Style LAUNCH Button
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(EmeraldDark, EmeraldPrimary, EmeraldGlow)
                        )
                    )
                    .clickable(onClick = onLaunchMinecraft)
                    .padding(horizontal = 16.dp)
                    .testTag("persistent_launch_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (installedInfo.isAnyInstalled) {
                            Icons.Filled.PlayArrow
                        } else {
                            Icons.AutoMirrored.Filled.OpenInNew
                        },
                        contentDescription = "Launch Minecraft",
                        tint = Color(0xFF041A0B),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "LAUNCH",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF041A0B),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportedVersionsSheet(
    selectedVersion: MinecraftVersionInfo,
    supportedVersions: List<MinecraftVersionInfo>,
    installedInfo: InstalledMinecraftInfo,
    onSelectVersion: (MinecraftVersionInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTrackTab by remember {
        mutableIntStateOf(if (selectedVersion.track == MinecraftVersionTrack.BETA) 1 else 0)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Minecraft Supported Versions (Dec 2026)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = buildString {
                    append("Installed on device: ")
                    if (installedInfo.isOfficialInstalled) {
                        append("Official (${installedInfo.officialVersionName})")
                    }
                    if (installedInfo.isBetaInstalled) {
                        if (installedInfo.isOfficialInstalled) append(" • ")
                        append("Beta (${installedInfo.betaVersionName})")
                    }
                    if (!installedInfo.isAnyInstalled) {
                        append("Not installed — tap Launch to open Google Play")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            TabRow(selectedTabIndex = selectedTrackTab) {
                Tab(
                    selected = selectedTrackTab == 0,
                    onClick = { selectedTrackTab = 0 },
                    text = { Text("Official (1.26.70–1.20)") }
                )
                Tab(
                    selected = selectedTrackTab == 1,
                    onClick = { selectedTrackTab = 1 },
                    text = { Text("Beta / Preview") }
                )
            }

            val trackFilter = if (selectedTrackTab == 0) {
                MinecraftVersionTrack.OFFICIAL
            } else {
                MinecraftVersionTrack.BETA
            }
            val versions = supportedVersions.filter { it.track == trackFilter }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(versions, key = { it.id }) { ver ->
                    val isSelected = ver.id == selectedVersion.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectVersion(ver)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ver.versionName} — ${ver.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${ver.releaseYear} • ${ver.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamerProfileSheet(
    settings: UserSettings,
    activeSkin: SavedSkin?,
    activePixels: IntArray,
    installedInfo: InstalledMinecraftInfo,
    pickedSavedEmail: String?,
    onPickSavedEmail: () -> Unit,
    onSaveAndLaunch: (email: String, gamertag: String, xboxTag: String, linkXbox: Boolean) -> Unit,
    onSaveOnly: (email: String, gamertag: String, xboxTag: String, linkXbox: Boolean) -> Unit,
    onSyncGamertagOnXbox: (String) -> Unit,
    onOpenXboxAccount: () -> Unit,
    onExportActiveSkin: (() -> Unit)? = null,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var emailInput by remember(settings.gamerEmail) { mutableStateOf(settings.gamerEmail) }
    var gamertagInput by remember(settings.gamerTag) { mutableStateOf(settings.gamerTag) }
    var xboxTagInput by remember(settings.xboxLinkedGamertag) {
        mutableStateOf(settings.xboxLinkedGamertag.ifBlank { settings.gamerTag })
    }
    var linkWithXbox by remember(settings.isXboxGamertagLinked) { mutableStateOf(settings.isXboxGamertagLinked) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(pickedSavedEmail) {
        if (!pickedSavedEmail.isNullOrBlank()) {
            emailInput = pickedSavedEmail
            if (gamertagInput.isBlank()) {
                val derived = pickedSavedEmail.substringBefore("@").take(16)
                gamertagInput = derived
                if (xboxTagInput.isBlank()) xboxTagInput = derived
            }
        }
    }

    val emailValid = remember(emailInput) {
        val clean = emailInput.trim()
        clean.isNotEmpty() && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(clean)
    }

    val effectiveTag = gamertagInput.trim().ifBlank {
        emailInput.trim().substringBefore("@").take(16).ifBlank { "Player" }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header Row with Circular DP + Status + Pick Email Shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(54.dp)) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = 2.5.dp,
                                brush = Brush.linearGradient(
                                    if (settings.isProfileConnected) {
                                        listOf(EmeraldGlow, CyanAccent)
                                    } else {
                                        listOf(CyanAccent, VioletAccent)
                                    }
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (settings.isProfileConnected || emailValid) {
                            SkinHeadAvatar(
                                pixels = activePixels,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (settings.isProfileConnected) EmeraldGlow else GoldAccent)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (settings.isProfileConnected) {
                                settings.gamerTag.ifBlank { "Minecraft Player" }
                            } else {
                                "Minecraft / Xbox Profile"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.isXboxGamertagLinked && settings.xboxLinkedGamertag.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldPrimary.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "XBOX LINKED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldGlow,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            if (settings.isProfileConnected) {
                                append(settings.gamerEmail)
                                append(" • ")
                                append(if (settings.isXboxGamertagLinked) "Xbox: ${settings.xboxLinkedGamertag}" else "Local Profile")
                            } else {
                                append("Signed Out • 1-Tap Email • Zero Password")
                            }
                            if (activeSkin != null) {
                                append(" • Skin: ${activeSkin.name}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (settings.isProfileConnected) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (activeSkin != null && onExportActiveSkin != null) {
                    OutlinedButton(
                        onClick = { onExportActiveSkin() },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanAccent),
                        modifier = Modifier.testTag("profile_export_skin_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export Skin", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CyanAccent)
                    }
                }

                FilledTonalButton(
                    onClick = onPickSavedEmail,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("pick_saved_email_button")
                ) {
                    Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Pick Email", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }

                if (settings.isProfileConnected) {
                    TextButton(
                        onClick = {
                            onSignOut()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("profile_signout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Landscape-friendly side-by-side Email & Custom Gamertag fields
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Google / Microsoft Email") },
                    placeholder = { Text("player@gmail.com") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_email_input")
                )

                OutlinedTextField(
                    value = gamertagInput,
                    onValueChange = { next ->
                        val trimmed = next.take(16)
                        gamertagInput = trimmed
                        if (linkWithXbox) xboxTagInput = trimmed
                    },
                    label = { Text("Custom Gamertag / Display Name (${gamertagInput.length}/16)") },
                    placeholder = { Text("Your custom player name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_gamertag_input")
                )
            }

            // Primary Action Row ALWAYS visible above the fold in landscape: Save Profile + Sign In & Launch Game
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveOnly(emailInput, gamertagInput, xboxTagInput, linkWithXbox)
                        if (emailValid) onDismiss()
                    },
                    enabled = emailValid,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, if (emailValid) CyanAccent else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(0.42f)
                        .height(48.dp)
                        .testTag("profile_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SAVE PROFILE", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }

                Button(
                    onClick = {
                        onSaveAndLaunch(emailInput, gamertagInput, xboxTagInput, linkWithXbox)
                        if (emailValid) onDismiss()
                    },
                    enabled = emailValid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color(0xFF041A0B)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(48.dp)
                        .testTag("profile_connect_and_launch_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    val emailChanged = settings.isProfileConnected &&
                        !emailInput.trim().equals(settings.gamerEmail.trim(), ignoreCase = true)
                    val tagChanged = settings.isProfileConnected &&
                        effectiveTag != settings.gamerTag.trim().ifBlank { settings.gamerEmail.substringBefore("@").take(16) }
                    val launchLabel = when {
                        !emailValid -> "ENTER EMAIL TO LAUNCH"
                        emailChanged -> "SWITCH & LAUNCH AS $effectiveTag"
                        tagChanged -> "SYNC & LAUNCH AS $effectiveTag"
                        settings.isProfileConnected && installedInfo.isAnyInstalled -> "LAUNCH AS $effectiveTag"
                        installedInfo.isAnyInstalled -> "SIGN IN & LAUNCH GAME"
                        else -> "SAVE & LAUNCH MINECRAFT"
                    }
                    Text(
                        text = launchLabel,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Link with Official Minecraft PE Xbox / Microsoft Gamertag Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (linkWithXbox) EmeraldPrimary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = "Link with Official Minecraft PE Xbox / Microsoft Gamertag",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Keeps your BlockCraft display name matched with your Xbox Live gamertag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = linkWithXbox,
                            onCheckedChange = { enabled ->
                                linkWithXbox = enabled
                                if (enabled && xboxTagInput.isBlank()) {
                                    xboxTagInput = effectiveTag
                                }
                            },
                            modifier = Modifier.testTag("profile_link_xbox_switch")
                        )
                    }

                    if (linkWithXbox) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = xboxTagInput,
                                onValueChange = { xboxTagInput = it.take(16) },
                                label = { Text("Official Xbox Live Gamertag") },
                                placeholder = { Text("Same as Minecraft PE gamertag") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_xbox_gamertag_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    val tagToCopy = xboxTagInput.trim().ifBlank { effectiveTag }
                                    clipboard.setText(AnnotatedString(tagToCopy))
                                    onSyncGamertagOnXbox(tagToCopy)
                                },
                                modifier = Modifier.testTag("profile_sync_xbox_gamertag_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy & Update on Xbox", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onOpenXboxAccount,
                                modifier = Modifier.testTag("profile_open_xbox_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (installedInfo.isXboxAppInstalled) "Xbox App" else "Xbox Web", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Text(
                        text = "Honest Note: No password is ever needed here. Your custom gamertag saves immediately inside BlockCraft Client. Because Microsoft secures Xbox Live accounts and Android sandboxes Minecraft PE, changing your official in-game Xbox gamertag must be confirmed inside Microsoft's Change Gamertag page (use 'Copy & Update on Xbox') or Minecraft → Settings → Profile.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

