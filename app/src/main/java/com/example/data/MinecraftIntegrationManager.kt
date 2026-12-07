package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.SavedSkin
import com.example.domain.skin.SkinPixelUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class LaunchResult {
    data class Launched(val packageLaunched: String) : LaunchResult()
    data object OpenedPlayStore : LaunchResult()
    data class Error(val message: String) : LaunchResult()
}

data class InstalledMinecraftInfo(
    val isOfficialInstalled: Boolean = false,
    val officialVersionName: String? = null,
    val isBetaInstalled: Boolean = false,
    val betaVersionName: String? = null,
    val isXboxAppInstalled: Boolean = false
) {
    val isAnyInstalled: Boolean get() = isOfficialInstalled || isBetaInstalled
}

data class McPackExportResult(
    val file: File,
    val contentUri: Uri,
    val launchedMinecraft: Boolean,
    val statusMessage: String,
    val pngLocation: String? = null,
    val pngScanConfirmed: Boolean = false,
    val validationSummary: String? = null,
    val directPackWritten: Boolean = false,
    val cacheNote: String? = null,
    val cacheDirectAccessBlocked: Boolean = false,
    val updatedInPlace: Boolean = false
)

class MinecraftIntegrationManager(private val context: Context) {

    companion object {
        const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
        const val MINECRAFT_BETA_PACKAGE = "com.mojang.minecraftbeta"
        const val XBOX_APP_PACKAGE = "com.microsoft.xboxone.smartglass"
    }

    fun getInstalledMinecraftInfo(): InstalledMinecraftInfo {
        val officialVer = getPackageVersionName(MINECRAFT_PACKAGE)
        val betaVer = getPackageVersionName(MINECRAFT_BETA_PACKAGE)
        val xboxInstalled = getPackageVersionName(XBOX_APP_PACKAGE) != null
        return InstalledMinecraftInfo(
            isOfficialInstalled = officialVer != null,
            officialVersionName = officialVer,
            isBetaInstalled = betaVer != null,
            betaVersionName = betaVer,
            isXboxAppInstalled = xboxInstalled
        )
    }

    fun isMinecraftInstalled(): Boolean = getInstalledMinecraftInfo().isAnyInstalled

    private fun getPackageVersionName(packageName: String): String? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            info.versionName ?: "Installed"
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    fun launchOfficialMinecraft(preferredTrack: MinecraftVersionTrack = MinecraftVersionTrack.OFFICIAL): LaunchResult {
        val info = getInstalledMinecraftInfo()
        val targetPackage = when {
            preferredTrack == MinecraftVersionTrack.BETA && info.isBetaInstalled -> MINECRAFT_BETA_PACKAGE
            info.isOfficialInstalled -> MINECRAFT_PACKAGE
            info.isBetaInstalled -> MINECRAFT_BETA_PACKAGE
            else -> null
        }

        if (targetPackage != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return LaunchResult.Launched(targetPackage)
            }
        }
        return openMinecraftPlayStore()
    }

    fun openMinecraftPlayStore(): LaunchResult {
        return try {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$MINECRAFT_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(marketIntent)
            LaunchResult.OpenedPlayStore
        } catch (_: ActivityNotFoundException) {
            try {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$MINECRAFT_PACKAGE")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(webIntent)
                LaunchResult.OpenedPlayStore
            } catch (e: Exception) {
                LaunchResult.Error("Unable to open Google Play Store: ${e.localizedMessage}")
            }
        }
    }

    fun openXboxAccountManager(): LaunchResult {
        val xboxIntent = context.packageManager.getLaunchIntentForPackage(XBOX_APP_PACKAGE)
        if (xboxIntent != null) {
            xboxIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(xboxIntent)
            return LaunchResult.Launched(XBOX_APP_PACKAGE)
        }
        return try {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://account.xbox.com/profile")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
            LaunchResult.OpenedPlayStore
        } catch (e: Exception) {
            LaunchResult.Error("Unable to open Xbox Account page: ${e.localizedMessage}")
        }
    }

    fun openXboxChangeGamertagPortal(): LaunchResult {
        val uri = Uri.parse(MinecraftSyncManager.XBOX_CHANGE_GAMERTAG_URL)
        // 1. Standard external browser intent (exact URL, zero extra path or tracking parameters)
        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedStandard = runCatching {
            context.startActivity(browserIntent)
            true
        }.getOrDefault(false)
        if (openedStandard) return LaunchResult.OpenedPlayStore

        // 2. Custom Tab-style fallback intent
        val customTabIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtras(Bundle().apply {
                putBinder("android.support.customtabs.extra.SESSION", null)
            })
        }
        val openedCustomTab = runCatching {
            context.startActivity(customTabIntent)
            true
        }.getOrDefault(false)
        if (openedCustomTab) return LaunchResult.OpenedPlayStore

        // 3. Clear error if no browser is installed
        return LaunchResult.Error(
            "No web browser installed. Open ${MinecraftSyncManager.XBOX_CHANGE_GAMERTAG_URL} in a browser to change your Xbox gamertag."
        )
    }

    fun openMinecraftAppStorageSettings(
        preferredTrack: MinecraftVersionTrack = MinecraftVersionTrack.OFFICIAL
    ): LaunchResult {
        val info = getInstalledMinecraftInfo()
        val targetPkg = when {
            preferredTrack == MinecraftVersionTrack.BETA && info.isBetaInstalled -> MINECRAFT_BETA_PACKAGE
            info.isOfficialInstalled -> MINECRAFT_PACKAGE
            info.isBetaInstalled -> MINECRAFT_BETA_PACKAGE
            else -> return LaunchResult.Error("Minecraft is not installed on this device.")
        }
        return try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$targetPkg")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            LaunchResult.Launched(targetPkg)
        } catch (e: Exception) {
            LaunchResult.Error("Could not open Minecraft App Info: ${e.localizedMessage}")
        }
    }

    fun getDetectedVersionForTrack(preferredTrack: MinecraftVersionTrack = MinecraftVersionTrack.OFFICIAL): String? {
        val info = getInstalledMinecraftInfo()
        return when {
            preferredTrack == MinecraftVersionTrack.BETA && info.isBetaInstalled -> info.betaVersionName
            info.isOfficialInstalled -> info.officialVersionName
            info.isBetaInstalled -> info.betaVersionName
            else -> null
        }
    }

    fun openExternalUrl(url: String): LaunchResult {
        return try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
            LaunchResult.OpenedPlayStore
        } catch (e: Exception) {
            LaunchResult.Error("Unable to open link: ${e.localizedMessage}")
        }
    }

    fun openMinecraftMarketplace(): LaunchResult {
        val info = getInstalledMinecraftInfo()
        if (info.isAnyInstalled) {
            val deepLink = Intent(Intent.ACTION_VIEW, Uri.parse("minecraft://openStore/?showStoreOffer=home"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(deepLink)
                true
            }.getOrDefault(false)
            if (launched) return LaunchResult.Launched(MINECRAFT_PACKAGE)
            return launchOfficialMinecraft()
        }
        return openExternalUrl("https://www.minecraft.net/en-us/marketplace")
    }

    suspend fun createMcPack(
        skin: SavedSkin,
        pixels: IntArray,
        exportsDir: File,
        preferredTrack: MinecraftVersionTrack = MinecraftVersionTrack.OFFICIAL
    ): Result<File> {
        val syncManager = MinecraftSyncManager(context)
        val detectedVersion = getDetectedVersionForTrack(preferredTrack)
        return syncManager.buildOrUpdateBedrockSkinPack(
            skin = skin,
            pixels = pixels,
            exportsDir = exportsDir,
            detectedMinecraftVersion = detectedVersion
        ).map { it.mcPackFile }
    }

    fun getShareUri(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun openFileWithMinecraft(
        file: File,
        preferredTrack: MinecraftVersionTrack = MinecraftVersionTrack.OFFICIAL
    ): McPackExportResult {
        val uri = getShareUri(file)
        val info = getInstalledMinecraftInfo()
        if (!info.isAnyInstalled) {
            return McPackExportResult(
                file = file,
                contentUri = uri,
                launchedMinecraft = false,
                statusMessage = "Skin pack created (${file.name}), but official Minecraft was not detected on this device. Install Minecraft from Google Play or save the file via SAF below."
            )
        }

        val targetPkg = when {
            preferredTrack == MinecraftVersionTrack.BETA && info.isBetaInstalled -> MINECRAFT_BETA_PACKAGE
            info.isOfficialInstalled -> MINECRAFT_PACKAGE
            else -> MINECRAFT_BETA_PACKAGE
        }

        val directIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            setPackage(targetPkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(directIntent)
            McPackExportResult(
                file = file,
                contentUri = uri,
                launchedMinecraft = true,
                statusMessage = "Sent ${file.name} to Minecraft! Once Minecraft opens and displays 'Import Successful', go to Dressing Room → Classic Skins → Owned to equip your skin."
            )
        } catch (_: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/octet-stream")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Open Skin Pack with Minecraft"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(chooser)
                McPackExportResult(
                    file = file,
                    contentUri = uri,
                    launchedMinecraft = true,
                    statusMessage = "Choose Minecraft in the system prompt to import ${file.name}, then equip it under Dressing Room → Classic Skins → Owned."
                )
            } catch (e: Exception) {
                McPackExportResult(
                    file = file,
                    contentUri = uri,
                    launchedMinecraft = false,
                    statusMessage = "Pack saved at ${file.name}, but Android could not launch an importer (${e.localizedMessage}). Use 'Save .mcpack' and open it from your Files app."
                )
            }
        }
    }

    suspend fun writePngToSafUri(uri: Uri, pixels: IntArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = SkinPixelUtils.pixelsToBitmap(pixels)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Cannot write to selected destination.")
            bmp.recycle()
        }
    }

    suspend fun copyFileToSafUri(sourceFile: File, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Cannot write to selected destination.")
            Unit
        }
    }
}
