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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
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
    onSaveAndLaunch: (String, String) -> Unit,
    onSaveOnly: (String, String) -> Unit,
    onOpenXboxAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var emailInput by remember(settings.gamerEmail) { mutableStateOf(settings.gamerEmail) }
    var gamertagInput by remember(settings.gamerTag) { mutableStateOf(settings.gamerTag) }

    LaunchedEffect(pickedSavedEmail) {
        if (!pickedSavedEmail.isNullOrBlank()) {
            emailInput = pickedSavedEmail
            if (gamertagInput.isBlank()) {
                gamertagInput = pickedSavedEmail.substringBefore("@").take(18)
            }
        }
    }

    val emailValid = remember(emailInput) {
        val clean = emailInput.trim()
        clean.isNotEmpty() && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(clean)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.size(64.dp)) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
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
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (settings.isProfileConnected) EmeraldGlow else GoldAccent)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.isProfileConnected) {
                            settings.gamerTag.ifBlank { "Minecraft Player" }
                        } else {
                            "Minecraft / Xbox Profile"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (settings.isProfileConnected) {
                            "Saved Account: ${settings.gamerEmail}"
                        } else {
                            "1-Tap Saved Email • Zero Password Needed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.isProfileConnected) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledTonalButton(
                onClick = onPickSavedEmail,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_saved_email_button")
            ) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Pick Saved Google / Xbox Email (No Password)",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = { Text("Saved Google / Microsoft Email") },
                placeholder = { Text("player@gmail.com") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_email_input")
            )

            OutlinedTextField(
                value = gamertagInput,
                onValueChange = { gamertagInput = it },
                label = { Text("Gamertag / Display Name (Optional)") },
                placeholder = { Text("Auto-filled from email if blank") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_gamertag_input")
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
            ) {
                Text(
                    text = "Only your email address is required — never any Google or Microsoft password. " +
                        "BlockCraft saves your gamer profile locally and launches the official Minecraft app, " +
                        "which keeps using your already signed-in Xbox / Microsoft account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = {
                    onSaveAndLaunch(emailInput, gamertagInput)
                    if (emailValid) onDismiss()
                },
                enabled = emailValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color(0xFF041A0B)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_connect_and_launch_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (installedInfo.isAnyInstalled) {
                        "SIGN IN & LAUNCH GAME"
                    } else {
                        "SAVE PROFILE & LAUNCH"
                    },
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveOnly(emailInput, gamertagInput)
                        if (emailValid) onDismiss()
                    },
                    enabled = emailValid,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_save_button")
                ) {
                    Text("Save Profile")
                }
                OutlinedButton(
                    onClick = onOpenXboxAccount,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_open_xbox_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (installedInfo.isXboxAppInstalled) "Xbox App" else "Xbox Web")
                }
            }

            if (settings.isProfileConnected) {
                TextButton(
                    onClick = {
                        onSignOut()
                        onDismiss()
                    },
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("profile_signout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Sign Out Profile")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

