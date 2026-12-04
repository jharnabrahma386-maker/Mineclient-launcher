package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.McPackExportResult

@Composable
fun MinecraftImportResultDialog(
    result: McPackExportResult,
    isMinecraftInstalled: Boolean,
    onSavePngViaSaf: () -> Unit,
    onSaveMcPackViaSaf: () -> Unit,
    onInstallMinecraft: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (result.launchedMinecraft) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (result.launchedMinecraft) "Skin Pack Exported" else "Pack Ready (${result.file.name})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = result.statusMessage,
                    style = MaterialTheme.typography.bodyMedium
                )
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "How to apply in Official Minecraft:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "1. Open Minecraft & wait for 'Import Successful'.\n" +
                                "2. Tap Dressing Room → Classic Skins (hanger icon).\n" +
                                "3. Scroll to Owned → select your BlockCraft skin pack.\n" +
                                "4. Or save the .png below and pick 'Choose New Skin' inside Minecraft.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveMcPackViaSaf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("saf_save_mcpack_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Save .mcpack")
                    }
                    OutlinedButton(
                        onClick = onSavePngViaSaf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("saf_save_png_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Save .png")
                    }
                }
                if (!isMinecraftInstalled) {
                    Button(
                        onClick = onInstallMinecraft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_get_minecraft_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Get Official Minecraft on Google Play")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("import_dialog_done_button")
            ) {
                Text("Done")
            }
        }
    )
}
