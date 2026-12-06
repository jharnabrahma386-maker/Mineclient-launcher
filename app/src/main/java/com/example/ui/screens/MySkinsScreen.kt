package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinSource
import com.example.domain.skin.SkinPixelUtils
import com.example.ui.components.SkinFrontThumbnail

@Composable
fun MySkinsScreen(
    skins: List<SavedSkin>,
    pixelCache: Map<String, IntArray>,
    activeSkinId: String?,
    onSetActiveSkin: (String) -> Unit,
    onCreateNewSkin: () -> Unit,
    onEditSkin: (SavedSkin) -> Unit,
    onRenameSkin: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDuplicateSkin: (String) -> Unit,
    onDeleteSkin: (String) -> Unit,
    onImportToMinecraft: (SavedSkin) -> Unit,
    onOpenDownloads: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<SavedSkin?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedSkin?>(null) }

    val displayed = remember(skins, selectedTab) {
        when (selectedTab) {
            0 -> skins.filter { it.source == SkinSource.CUSTOM }
            1 -> skins.filter { it.source == SkinSource.DOWNLOADED }
            else -> skins.filter { it.isFavorite }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateNewSkin,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("create_new_skin_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create New Skin")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.my_skins),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TextButton(
                        onClick = onOpenDownloads,
                        modifier = Modifier.testTag("my_skins_open_exports_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Exports (.mcpack)")
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Custom") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Downloaded") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Favorites") })
                }

                if (displayed.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> "No custom skins yet. Tap + to create one!"
                                1 -> "No downloaded skins yet. Browse the Skin Library!"
                                else -> "No favorite skins yet."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(displayed, key = { it.id }) { skin ->
                            val pixels = pixelCache[skin.id] ?: SkinPixelUtils.EMPTY_SKIN_PIXELS
                            val isActive = skin.id == activeSkinId
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SkinFrontThumbnail(
                                                pixels = pixels,
                                                modelType = skin.modelType,
                                                modifier = Modifier.size(54.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = skin.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${skin.modelType.label} • ${skin.source.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onToggleFavorite(skin.id) }) {
                                            Icon(
                                                imageVector = if (skin.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "Favorite",
                                                tint = if (skin.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row {
                                            IconButton(onClick = { onSetActiveSkin(skin.id) }) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = "Set Active",
                                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { onEditSkin(skin) }) {
                                                Icon(Icons.Filled.Brush, contentDescription = "Edit")
                                            }
                                            IconButton(onClick = { renameTarget = skin }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Rename")
                                            }
                                            IconButton(onClick = { onDuplicateSkin(skin.id) }) {
                                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate")
                                            }
                                            IconButton(onClick = { deleteTarget = skin }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                            }
                                        }

                                        Button(
                                            onClick = { onImportToMinecraft(skin) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Export", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { skin ->
        var draft by remember(skin.id) { mutableStateOf(skin.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Skin") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("New Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameSkin(skin.id, draft)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { skin ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete '${skin.name}'?") },
            text = { Text("This permanently deletes the local skin file from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSkin(skin.id)
                    deleteTarget = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
