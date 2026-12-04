package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InstalledMinecraftInfo
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinModelType
import com.example.ui.components.Skin3DPreview
import com.example.ui.components.SkinHeadAvatar
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    activeSkin: SavedSkin?,
    activePixels: IntArray,
    installedInfo: InstalledMinecraftInfo,
    selectedVersion: MinecraftVersionInfo,
    supportedVersions: List<MinecraftVersionInfo>,
    performanceProfile: PerformanceProfile,
    deviceRefreshRateHz: Int,
    totalSavedCount: Int,
    gamerEmail: String,
    gamerTag: String,
    isProfileConnected: Boolean,
    isAnyModalOpen: Boolean = false,
    onOpenProfile: () -> Unit,
    onLaunchMinecraft: () -> Unit,
    onOpenVersionPicker: () -> Unit,
    onSelectPerformanceProfile: (PerformanceProfile) -> Unit,
    onImportActiveSkin: () -> Unit,
    onRandomizeQuickSkin: () -> Unit,
    onOpenSkinEditor: () -> Unit,
    onOpenSkinLibrary: () -> Unit,
    onOpenMySkins: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    var showFpsGuideDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val launcherBorder = Brush.linearGradient(
        colors = listOf(EmeraldPrimary, CyanAccent, VioletAccent)
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top-Left YouTube / Bedrock Circular Profile DP + Client Header & MCPE Status Chip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(999.dp))
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenProfile)
                                .padding(end = 10.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("top_left_profile_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Circular YouTube / Minecraft Bedrock Style Profile DP
                            Box(modifier = Modifier.size(48.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                if (isProfileConnected) {
                                                    listOf(EmeraldDark, EmeraldPrimary.copy(alpha = 0.4f))
                                                } else {
                                                    listOf(CyanAccent.copy(alpha = 0.25f), VioletAccent.copy(alpha = 0.25f))
                                                }
                                            )
                                        )
                                        .border(
                                            width = 2.dp,
                                            brush = Brush.linearGradient(
                                                if (isProfileConnected) {
                                                    listOf(EmeraldGlow, CyanAccent)
                                                } else {
                                                    listOf(CyanAccent, VioletAccent)
                                                }
                                            ),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isProfileConnected) {
                                        SkinHeadAvatar(
                                            pixels = activePixels,
                                            contentDescription = "User Profile Avatar",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.AccountCircle,
                                            contentDescription = "Sign In Profile Avatar",
                                            tint = CyanAccent,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                // Status ring dot on bottom-right rim of circular DP
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(if (isProfileConnected) EmeraldGlow else GoldAccent)
                                )
                            }

                            Column {
                                Text(
                                    text = if (isProfileConnected) {
                                        gamerTag.ifBlank { gamerEmail }
                                    } else {
                                        "Sign In"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isProfileConnected) {
                                        gamerEmail
                                    } else {
                                        "Xbox / Saved Email"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isProfileConnected) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (installedInfo.isAnyInstalled) {
                            EmeraldPrimary.copy(alpha = 0.16f)
                        } else {
                            GoldAccent.copy(alpha = 0.16f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (installedInfo.isAnyInstalled) EmeraldPrimary else GoldAccent
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onLaunchMinecraft)
                            .testTag("mcpe_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (installedInfo.isAnyInstalled) EmeraldGlow else GoldAccent)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    installedInfo.isOfficialInstalled -> "v${installedInfo.officialVersionName}"
                                    installedInfo.isBetaInstalled -> "Beta ${installedInfo.betaVersionName}"
                                    else -> stringResource(R.string.status_mcpe_missing)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (installedInfo.isAnyInstalled) EmeraldGlow else GoldAccent
                            )
                        }
                    }
                }
                Text(
                    text = "BLOCKCRAFT CLIENT • Java-Style Bedrock Launcher & Skin Studio",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                }
            }

            // 2. Colorful 3D Character Hero Showcase + Java Play Dock
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 8 })
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, launcherBorder),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_voxel_studio_backdrop),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .matchParentSize()
                                    .alpha(0.40f)
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                            )
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ACTIVE PROFILE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = activeSkin?.name ?: "BlockCraft Adventurer",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = VioletAccent.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(onClick = onRandomizeQuickSkin)
                                                .testTag("home_randomize_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Filled.AutoAwesome,
                                                    contentDescription = "Random Skin",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Random",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = (activeSkin?.modelType ?: SkinModelType.CLASSIC).shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Skin3DPreview(
                                    pixels = activePixels,
                                    modelType = activeSkin?.modelType ?: SkinModelType.CLASSIC,
                                    autoAnimate = performanceProfile != PerformanceProfile.LOW_END_LITE && !isAnyModalOpen && !showFpsGuideDialog,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                )

                                Text(
                                    text = stringResource(R.string.drag_rotate_pinch_zoom),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(Modifier.height(12.dp))

                                // Java-Launcher Version Selector Pill
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onOpenVersionPicker)
                                        .testTag("version_selector_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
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
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(badgeColor.copy(alpha = 0.2f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = selectedVersion.track.label.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = badgeColor,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Bedrock ${selectedVersion.versionName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = selectedVersion.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Select Minecraft Version"
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Iconic Java Launcher PLAY / LAUNCH Bar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(EmeraldDark, EmeraldPrimary, EmeraldGlow)
                                                )
                                            )
                                            .clickable(onClick = onLaunchMinecraft)
                                            .testTag("launch_minecraft_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (installedInfo.isAnyInstalled) {
                                                    Icons.Filled.PlayArrow
                                                } else {
                                                    Icons.AutoMirrored.Filled.OpenInNew
                                                },
                                                contentDescription = null,
                                                tint = Color(0xFF041A0B),
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Column {
                                                Text(
                                                    text = "LAUNCH MINECRAFT",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF041A0B),
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (isProfileConnected) {
                                                        "${selectedVersion.versionName} • ${gamerTag.ifBlank { gamerEmail }}"
                                                    } else {
                                                        selectedVersion.versionName
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF062912),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = onImportActiveSkin,
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("home_import_skin_button"),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.5.dp, CyanAccent)
                                    ) {
                                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = CyanAccent)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Import\nSkin",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Performance & Low-End Device Studio Optimizer Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CyanAccent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Speed, contentDescription = null, tint = CyanAccent)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Performance & Low-End Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Display Refresh: ${deviceRefreshRateHz} Hz • Studio Optimization",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showFpsGuideDialog = true },
                                modifier = Modifier.testTag("fps_guide_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("MCPE FPS Tips")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = performanceProfile == profile,
                                    onClick = { onSelectPerformanceProfile(profile) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("perf_${profile.name.lowercase()}_chip"),
                                    label = {
                                        Text(
                                            text = profile.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        Text(
                            text = performanceProfile.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.studio_tools_header),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 4. Colorful Java-Client Module Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HomeActionTile(
                        title = stringResource(R.string.skin_editor),
                        subtitle = "Pixel 3D Studio",
                        icon = Icons.Filled.Brush,
                        accent = EmeraldPrimary,
                        secondaryAccent = CyanAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("skin_editor_tile"),
                        onClick = onOpenSkinEditor
                    )
                    HomeActionTile(
                        title = "Skin Marketplace",
                        subtitle = "Unlimited 5-Genre Skins",
                        icon = Icons.Filled.Collections,
                        accent = CyanAccent,
                        secondaryAccent = VioletAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("skin_library_tile"),
                        onClick = onOpenSkinLibrary
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HomeActionTile(
                        title = stringResource(R.string.my_skins),
                        subtitle = "$totalSavedCount saved locally",
                        icon = Icons.Filled.Folder,
                        accent = GoldAccent,
                        secondaryAccent = RoseAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("my_skins_tile"),
                        onClick = onOpenMySkins
                    )
                    HomeActionTile(
                        title = stringResource(R.string.downloads),
                        subtitle = ".mcpack & Exports",
                        icon = Icons.Filled.Download,
                        accent = VioletAccent,
                        secondaryAccent = RoseAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("downloads_tile"),
                        onClick = onOpenDownloads
                    )
                }
            }
        }
    }

    if (showFpsGuideDialog) {
        AlertDialog(
            onDismissRequest = { showFpsGuideDialog = false },
            title = { Text("Low-End FPS & Smoothness Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Android prevents external launchers from modifying Minecraft's internal game FPS or overriding your screen's hardware refresh rate (${deviceRefreshRateHz} Hz). However, you can maximize real in-game FPS on low-end devices inside Minecraft Settings → Video:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("• Render Distance: 6 – 8 chunks", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Max Framerate: Unlimited (or match ${deviceRefreshRateHz} Hz)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Fancy Graphics & Beautiful Skies: OFF", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Smooth Lighting & Fancy Leaves: OFF", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Anti-Aliasing: 1 (minimum)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        text = "In BlockCraft Client, select 'Low-End Smooth' to pause continuous 3D background animation and minimize RAM usage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFpsGuideDialog = false }) { Text("Got It") }
            }
        )
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    secondaryAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(accent.copy(alpha = 0.6f), secondaryAccent.copy(alpha = 0.25f)))
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.25f), secondaryAccent.copy(alpha = 0.14f))
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
