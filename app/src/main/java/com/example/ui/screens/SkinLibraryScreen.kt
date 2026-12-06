package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.LibrarySkinItem
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinModelType
import com.example.domain.skin.SkinPixelUtils
import com.example.ui.components.Skin3DPreview
import com.example.ui.components.SkinFrontThumbnail
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent

@Composable
fun SkinLibraryScreen(
    skins: List<LibrarySkinItem>,
    pixelPreviews: Map<String, IntArray>,
    isWebImporting: Boolean,
    onImportPngFromPhone: () -> Unit,
    onImportFromWebUrl: (String, String, SkinModelType) -> Unit,
    onImportByUsername: (String, SkinModelType) -> Unit,
    onOpenExternalRepo: (String, String) -> Unit,
    onOpenMarketplace: () -> Unit,
    onSurpriseRandomSkin: () -> Unit,
    onGenerateMoreSkins: (SkinCategory) -> Unit,
    onDownloadSkin: (LibrarySkinItem, Boolean) -> Unit,
    onEditSkin: (LibrarySkinItem) -> Unit,
    onImportToMinecraft: (LibrarySkinItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SkinCategory.ALL) }
    var inspectedSkin by remember { mutableStateOf<LibrarySkinItem?>(null) }
    var showWebImportDialog by remember { mutableStateOf(false) }

    val browseCategories = remember {
        listOf(
            SkinCategory.ALL,
            SkinCategory.FANTASY_MEDIEVAL,
            SkinCategory.AESTHETIC_COZY,
            SkinCategory.MINIMALIST_TECH,
            SkinCategory.ANIME_POP,
            SkinCategory.RETRO_MOB
        )
    }

    val filtered = remember(skins, query, selectedCategory) {
        skins.filter { item ->
            val matchCat = selectedCategory == SkinCategory.ALL || item.category == selectedCategory
            val matchQuery = query.isBlank() ||
                item.name.contains(query, ignoreCase = true) ||
                item.category.fullTitle.contains(query, ignoreCase = true) ||
                item.badge.contains(query, ignoreCase = true) ||
                item.description.contains(query, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unlimited Skin Library",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${skins.size} skins loaded • Featured uploads & endless genres",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showWebImportDialog = true },
                        border = BorderStroke(1.dp, CyanAccent),
                        modifier = Modifier.testTag("library_web_import_button")
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web / User", color = CyanAccent, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onOpenMarketplace,
                        border = BorderStroke(1.dp, GoldAccent),
                        modifier = Modifier.testTag("library_marketplace_button")
                    ) {
                        Icon(Icons.Filled.Storefront, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Marketplace", color = GoldAccent, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onGenerateMoreSkins(selectedCategory) },
                        border = BorderStroke(1.dp, VioletAccent),
                        modifier = Modifier.testTag("library_unlimited_gen_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+12", color = VioletAccent, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onImportPngFromPhone,
                        modifier = Modifier.testTag("import_png_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PNG", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Fantasy, Cozy, Tech, Anime, Mob, Uploaded…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(browseCategories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.displayName) },
                        modifier = Modifier.testTag("cat_${category.name.lowercase()}")
                    )
                }
            }

            if (selectedCategory != SkinCategory.ALL) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedCategory.fullTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onSurpriseRandomSkin) {
                            Text("3D Random")
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No matching skins found.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onGenerateMoreSkins(selectedCategory) }) {
                            Text("Generate New Skins")
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val pixels = pixelPreviews[item.id] ?: SkinPixelUtils.EMPTY_SKIN_PIXELS
                        val categoryAccent = when (item.category) {
                            SkinCategory.FANTASY_MEDIEVAL -> VioletAccent
                            SkinCategory.AESTHETIC_COZY -> Color(0xFFEC4899)
                            SkinCategory.MINIMALIST_TECH -> CyanAccent
                            SkinCategory.ANIME_POP -> RoseAccent
                            SkinCategory.RETRO_MOB -> GoldAccent
                            else -> EmeraldPrimary
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, categoryAccent.copy(alpha = 0.42f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { inspectedSkin = item }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(136.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    categoryAccent.copy(alpha = 0.22f),
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SkinFrontThumbnail(
                                        pixels = pixels,
                                        modelType = item.modelType,
                                        modifier = Modifier.size(96.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = categoryAccent.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = item.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.category.displayName} • ${item.modelType.shortLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onDownloadSkin(item, false) }) {
                                        Icon(Icons.Filled.Download, contentDescription = "Download", tint = EmeraldPrimary)
                                    }
                                    IconButton(onClick = { onDownloadSkin(item, true) }) {
                                        Icon(Icons.Filled.FavoriteBorder, contentDescription = "Save Favorite", tint = RoseAccent)
                                    }
                                    IconButton(onClick = { onEditSkin(item) }) {
                                        Icon(Icons.Filled.Brush, contentDescription = "Edit", tint = CyanAccent)
                                    }
                                }
                            }
                        }
                    }

                    // Unlimited Skin Feed Footer
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Button(
                            onClick = { onGenerateMoreSkins(selectedCategory) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldDark,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("load_more_unlimited_skins_button")
                        ) {
                            Icon(Icons.Filled.AddCircleOutline, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Generate 12 More ${selectedCategory.displayName} Skins (Unlimited)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    inspectedSkin?.let { item ->
        val px = pixelPreviews[item.id] ?: SkinPixelUtils.EMPTY_SKIN_PIXELS
        AlertDialog(
            onDismissRequest = { inspectedSkin = null },
            title = { Text(item.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Skin3DPreview(
                        pixels = px,
                        modelType = item.modelType,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                    Text(item.category.fullTitle, style = MaterialTheme.typography.labelMedium, color = CyanAccent)
                    Text(item.description, style = MaterialTheme.typography.bodySmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDownloadSkin(item, false)
                                inspectedSkin = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Download")
                        }
                        OutlinedButton(
                            onClick = {
                                onEditSkin(item)
                                inspectedSkin = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit")
                        }
                    }
                    Button(
                        onClick = {
                            onImportToMinecraft(item)
                            inspectedSkin = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_dialog_import_button")
                    ) {
                        Text(stringResource(R.string.import_to_minecraft), fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedSkin = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showWebImportDialog) {
        var urlInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        var usernameInput by remember { mutableStateOf("") }
        var selectedModel by remember { mutableStateOf(SkinModelType.CLASSIC) }

        AlertDialog(
            onDismissRequest = { if (!isWebImporting) showWebImportDialog = false },
            title = { Text("Import from Web Repository", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Download any 64×64, 64×32, or 128×128 PNG skin directly from NameMC, The Skindex, Planet Minecraft, GitHub, or by Minecraft username.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedModel == SkinModelType.CLASSIC,
                            onClick = { selectedModel = SkinModelType.CLASSIC },
                            label = { Text("Wide 4px", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = selectedModel == SkinModelType.SLIM,
                            onClick = { selectedModel = SkinModelType.SLIM },
                            label = { Text("Slim 3px", style = MaterialTheme.typography.labelSmall) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Username Lookup (Minotar)") },
                            placeholder = { Text("e.g. Notch") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("web_import_username_input")
                        )
                        Button(
                            enabled = !isWebImporting && usernameInput.isNotBlank(),
                            onClick = {
                                onImportByUsername(usernameInput, selectedModel)
                                showWebImportDialog = false
                            },
                            modifier = Modifier.testTag("web_import_username_button")
                        ) {
                            Text("Fetch")
                        }
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Direct PNG Skin URL (https://...)") },
                        placeholder = { Text("https://example.com/skin.png") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_import_url_input")
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Custom Skin Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Browse External Repositories:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onOpenExternalRepo("https://www.minecraftskins.com/", "The Skindex") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Skindex", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenExternalRepo("https://namemc.com/minecraft-skins", "NameMC") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("NameMC", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenExternalRepo("https://www.planetminecraft.com/skins/", "Planet MC") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("PlanetMC", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }

                    if (isWebImporting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Downloading skin PNG…", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isWebImporting && urlInput.trim().startsWith("http"),
                    onClick = {
                        onImportFromWebUrl(urlInput, nameInput, selectedModel)
                        showWebImportDialog = false
                    },
                    modifier = Modifier.testTag("web_import_url_confirm_button")
                ) {
                    Text("Import URL")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isWebImporting,
                    onClick = { showWebImportDialog = false }
                ) { Text("Close") }
            }
        )
    }
}
