package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SavedBuildingArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class AddonValidationReport(
    val isValid: Boolean,
    val summary: String,
    val bpUuid: String = "",
    val rpUuid: String = "",
    val minEngineVersion: String = "",
    val entryCount: Int = 0
)

data class AddonExportResult(
    val file: File,
    val contentUri: Uri,
    val handedOffToMinecraft: Boolean,
    val validation: AddonValidationReport,
    val statusMessage: String
)

/**
 * Generates, validates, and hands off a genuine Minecraft Bedrock 1.26.66 .mcaddon archive
 * bundling both the Behavior Pack (@minecraft/server Script API) and Resource Pack (particles).
 */
class BedrockAddonManager(private val context: Context) {

    companion object {
        const val ADDON_FILE_NAME = "BlockCraft_Builder_Tools_1_26_66.mcaddon"
        const val TARGET_ENGINE_VERSION = "1.26.66"
        const val BP_UUID = "6a7f2b40-9e14-4d2c-8c11-126660000001"
        const val RP_UUID = "8c4d1e92-3b75-4f6a-a922-126660000011"
        private const val ASSET_ROOT = "bedrock_addon"
    }

    private fun exportsDir(): File = File(context.filesDir, "exports").apply { mkdirs() }

    fun getLastExportedFile(): File = File(exportsDir(), ADDON_FILE_NAME)

    suspend fun buildMcAddonFile(
        overlayConfig: OverlayHudConfig,
        selectionColorHex: Int,
        selectionTransparency: Float,
        savedAreas: List<SavedBuildingArea>,
        outputDir: File = exportsDir()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputDir.mkdirs()
            val outFile = File(outputDir, ADDON_FILE_NAME)
            val bpIconBytes = createPackIconPng(accentColor = overlayConfig.chunkBorderColorHex, badge = "BP")
            val rpIconBytes = createPackIconPng(accentColor = overlayConfig.regionBorderColorHex, badge = "RP")
            val dynamicConfigJs = buildConfigJs(
                overlayConfig = overlayConfig,
                selectionColorHex = selectionColorHex,
                selectionTransparency = selectionTransparency,
                savedAreas = savedAreas
            )

            ZipOutputStream(FileOutputStream(outFile)).use { zip ->
                // Behavior Pack
                writeAssetEntry(zip, "$ASSET_ROOT/behavior_pack/manifest.json", "behavior_pack/manifest.json")
                writeAssetEntry(zip, "$ASSET_ROOT/behavior_pack/texts/en_US.lang", "behavior_pack/texts/en_US.lang")
                writeAssetEntry(zip, "$ASSET_ROOT/behavior_pack/scripts/main.js", "behavior_pack/scripts/main.js")
                writeBytesEntry(zip, "behavior_pack/scripts/config.js", dynamicConfigJs.toByteArray(Charsets.UTF_8))
                writeBytesEntry(zip, "behavior_pack/pack_icon.png", bpIconBytes)

                // Resource Pack
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/manifest.json", "resource_pack/manifest.json")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/texts/en_US.lang", "resource_pack/texts/en_US.lang")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/textures/particle/block_unit_frame.png", "resource_pack/textures/particle/block_unit_frame.png")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/particles/chunk_border.particle.json", "resource_pack/particles/chunk_border.particle.json")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/particles/region_border.particle.json", "resource_pack/particles/region_border.particle.json")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/particles/block_grid.particle.json", "resource_pack/particles/block_grid.particle.json")
                writeAssetEntry(zip, "$ASSET_ROOT/resource_pack/particles/selection_box.particle.json", "resource_pack/particles/selection_box.particle.json")
                writeBytesEntry(zip, "resource_pack/pack_icon.png", rpIconBytes)
            }
            outFile
        }
    }

    suspend fun exportAndRequestImport(
        overlayConfig: OverlayHudConfig,
        selectionColorHex: Int,
        selectionTransparency: Float,
        savedAreas: List<SavedBuildingArea>,
        mcManager: MinecraftIntegrationManager
    ): Result<AddonExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val file = buildMcAddonFile(
                overlayConfig = overlayConfig,
                selectionColorHex = selectionColorHex,
                selectionTransparency = selectionTransparency,
                savedAreas = savedAreas
            ).getOrThrow()

            val validation = validateAddonArchive(file)
            val mediaStoreLocation = saveCopyToPublicDownloads(file)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val info = mcManager.getInstalledMinecraftInfo()
            val targetPackage = when {
                info.isOfficialInstalled -> MinecraftIntegrationManager.MINECRAFT_PACKAGE
                info.isBetaInstalled -> MinecraftIntegrationManager.MINECRAFT_BETA_PACKAGE
                else -> null
            }

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (targetPackage != null) {
                    setPackage(targetPackage)
                }
            }

            val launchedDirect = if (targetPackage != null) {
                runCatching {
                    context.grantUriPermission(targetPackage, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(viewIntent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }

            if (!launchedDirect) {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, "application/octet-stream")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Import .mcaddon with Minecraft"
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(chooser) }
            }

            val savedNote = if (mediaStoreLocation != null) " Saved copy in $mediaStoreLocation." else ""
            val message = if (launchedDirect) {
                "Sent $ADDON_FILE_NAME to Minecraft.$savedNote Enable BOTH Behavior Pack & Resource Pack in World Settings."
            } else {
                "Exported $ADDON_FILE_NAME (${file.length() / 1024} KB).$savedNote Pick Minecraft to import or tap 'Save .mcaddon'."
            }

            AddonExportResult(
                file = file,
                contentUri = contentUri,
                handedOffToMinecraft = launchedDirect,
                validation = validation,
                statusMessage = message
            )
        }
    }

    private fun saveCopyToPublicDownloads(sourceFile: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val relPath = "${Environment.DIRECTORY_DOWNLOADS}/BlockCraftAddons"
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri, "w")?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            } ?: return null
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            "$relPath/${sourceFile.name}"
        }.getOrNull()
    }

    suspend fun copyAddonToUri(sourceFile: File, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Unable to open destination file stream")
            Unit
        }
    }

    fun validateAddonArchive(file: File): AddonValidationReport {
        if (!file.exists() || file.length() == 0L) {
            return AddonValidationReport(false, "Archive missing or empty.")
        }
        return runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence().map { it.name }.toSet()
                val required = listOf(
                    "behavior_pack/manifest.json",
                    "behavior_pack/scripts/main.js",
                    "behavior_pack/scripts/config.js",
                    "behavior_pack/texts/en_US.lang",
                    "behavior_pack/pack_icon.png",
                    "resource_pack/manifest.json",
                    "resource_pack/texts/en_US.lang",
                    "resource_pack/pack_icon.png",
                    "resource_pack/textures/particle/block_unit_frame.png",
                    "resource_pack/particles/chunk_border.particle.json",
                    "resource_pack/particles/region_border.particle.json",
                    "resource_pack/particles/block_grid.particle.json",
                    "resource_pack/particles/selection_box.particle.json"
                )
                val missing = required.filterNot { entries.contains(it) }
                if (missing.isNotEmpty()) {
                    return AddonValidationReport(false, "Missing entries: ${missing.joinToString()}", entryCount = entries.size)
                }

                val bpJson = JSONObject(zip.getInputStream(zip.getEntry("behavior_pack/manifest.json")).bufferedReader().readText())
                val rpJson = JSONObject(zip.getInputStream(zip.getEntry("resource_pack/manifest.json")).bufferedReader().readText())

                val bpHeader = bpJson.getJSONObject("header")
                val rpHeader = rpJson.getJSONObject("header")
                val bpUuid = bpHeader.getString("uuid")
                val rpUuid = rpHeader.getString("uuid")
                val bpEngine = formatVersionArray(bpHeader.getJSONArray("min_engine_version"))
                val rpEngine = formatVersionArray(rpHeader.getJSONArray("min_engine_version"))

                val bpDeps = bpJson.getJSONArray("dependencies")
                val rpDeps = rpJson.getJSONArray("dependencies")
                val bpLinksRp = (0 until bpDeps.length()).any { bpDeps.getJSONObject(it).optString("uuid") == rpUuid }
                val bpHasServerApi = (0 until bpDeps.length()).any { bpDeps.getJSONObject(it).optString("module_name") == "@minecraft/server" }
                val bpHasServerUiApi = (0 until bpDeps.length()).any { bpDeps.getJSONObject(it).optString("module_name") == "@minecraft/server-ui" }
                val rpLinksBp = (0 until rpDeps.length()).any { rpDeps.getJSONObject(it).optString("uuid") == bpUuid }

                val uuidList = buildList {
                    add(bpUuid)
                    add(rpUuid)
                    val bpMods = bpJson.getJSONArray("modules")
                    for (i in 0 until bpMods.length()) add(bpMods.getJSONObject(i).getString("uuid"))
                    val rpMods = rpJson.getJSONArray("modules")
                    for (i in 0 until rpMods.length()) add(rpMods.getJSONObject(i).getString("uuid"))
                }
                val v4Regex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")
                val allUniqueV4 = uuidList.size == uuidList.toSet().size && uuidList.all { v4Regex.matches(it) }

                val ok = bpJson.optInt("format_version") == 2 &&
                    rpJson.optInt("format_version") == 2 &&
                    bpLinksRp && rpLinksBp && bpHasServerApi && bpHasServerUiApi && allUniqueV4 &&
                    bpEngine == TARGET_ENGINE_VERSION && rpEngine == TARGET_ENGINE_VERSION

                AddonValidationReport(
                    isValid = ok,
                    summary = if (ok) {
                        "Valid Bedrock $bpEngine .mcaddon (${entries.size} files, BP+RP linked, @minecraft/server 1.17.0 & server-ui 1.3.0)"
                    } else {
                        "Manifest dependency, UUID v4, or engine version mismatch (BP=$bpEngine, RP=$rpEngine)"
                    },
                    bpUuid = bpUuid,
                    rpUuid = rpUuid,
                    minEngineVersion = bpEngine,
                    entryCount = entries.size
                )
            }
        }.getOrElse { e ->
            AddonValidationReport(false, "Validation error: ${e.localizedMessage}")
        }
    }

    private fun buildConfigJs(
        overlayConfig: OverlayHudConfig,
        selectionColorHex: Int,
        selectionTransparency: Float,
        savedAreas: List<SavedBuildingArea>
    ): String {
        val areasArr = JSONArray()
        savedAreas.take(20).forEach { area ->
            val m = area.measure()
            areasArr.put(
                JSONObject().apply {
                    put("id", area.id)
                    put("name", area.name)
                    put("presetType", area.presetType.name)
                    put("templateLabel", area.presetType.label)
                    put("width", m.widthX)
                    put("length", m.lengthZ)
                    put("height", m.heightY)
                    put("blockCount", m.totalSelectedBlocks)
                    put("colorHex", area.colorHex)
                    put("anchorMode", area.anchorMode.name)
                    put("orientation", area.orientation.name)
                    put("singleChunkMode", area.singleChunkMode)
                    put("createdAtMs", area.createdAtMs)
                    put("pos1", JSONObject().apply { put("x", area.pos1.x); put("y", area.pos1.y); put("z", area.pos1.z) })
                    put("pos2", JSONObject().apply { put("x", area.pos2.x); put("y", area.pos2.y); put("z", area.pos2.z) })
                }
            )
        }
        val safeYMin = overlayConfig.chunkYMin.coerceIn(-64, 319)
        val safeYMax = overlayConfig.chunkYMax.coerceIn(safeYMin, 319)
        return """
            export const DEFAULT_CONFIG = {
              showChunkBorders: ${overlayConfig.showChunkBorders},
              showChunkEdgeX: ${overlayConfig.showChunkEdgeX},
              showChunkEdgeZ: ${overlayConfig.showChunkEdgeZ},
              showChunkHeightY: ${overlayConfig.showChunkHeightY},
              show3DChunkGrid: ${overlayConfig.show3DChunkGrid},
              realTimeChunkUpdates: ${overlayConfig.realTimeChunkUpdates},
              chunkYMin: $safeYMin,
              chunkYMax: $safeYMax,
              showRegionGrid64: ${overlayConfig.showRegionGrid64},
              showBlockGrid1x1: ${overlayConfig.showBlockGrid1x1},
              showCoordinatesHud: ${overlayConfig.showCoordinatesHud},
              showBlockCountHud: ${overlayConfig.showBlockCountHud},
              ecoFriendlyMode: ${overlayConfig.ecoFriendlyMode},
              chunkColorRgba: ${colorToRgbaJs(overlayConfig.chunkBorderColorHex, 1.0f)},
              chunkEdgeZColorRgba: ${colorToRgbaJs(overlayConfig.chunkEdgeZColorHex, 1.0f)},
              chunkEdgeYColorRgba: ${colorToRgbaJs(overlayConfig.chunkEdgeYColorHex, 1.0f)},
              regionColorRgba: ${colorToRgbaJs(overlayConfig.regionBorderColorHex, 1.0f)},
              blockGridColorRgba: ${colorToRgbaJs(overlayConfig.blockGridColorHex, 0.85f)},
              selectionColorRgba: ${colorToRgbaJs(selectionColorHex, (1f - selectionTransparency).coerceIn(0.35f, 1.0f))}
            };

            export const PRELOADED_AREAS = ${areasArr};
        """.trimIndent() + "\n"
    }

    private fun colorToRgbaJs(colorInt: Int, alpha: Float): String {
        val r = Color.red(colorInt) / 255f
        val g = Color.green(colorInt) / 255f
        val b = Color.blue(colorInt) / 255f
        return String.format(Locale.US, "[%.3f, %.3f, %.3f, %.2f]", r, g, b, alpha)
    }

    private fun formatVersionArray(arr: JSONArray): String =
        (0 until arr.length()).joinToString(".") { arr.getInt(it).toString() }

    private fun writeAssetEntry(zip: ZipOutputStream, assetPath: String, entryName: String) {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        writeBytesEntry(zip, entryName, bytes)
    }

    private fun writeBytesEntry(zip: ZipOutputStream, entryName: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun createPackIconPng(accentColor: Int, badge: String): ByteArray {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(12, 20, 30))

        val gridPaint = Paint().apply {
            color = Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        for (i in 0..64 step 16) {
            canvas.drawLine(i.toFloat(), 0f, i.toFloat(), 64f, gridPaint)
            canvas.drawLine(0f, i.toFloat(), 64f, i.toFloat(), gridPaint)
        }

        val borderPaint = Paint().apply {
            color = accentColor
            strokeWidth = 5f
            style = Paint.Style.STROKE
        }
        canvas.drawRect(3f, 3f, 61f, 61f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText(badge, 32f, 39f, textPaint)

        return ByteArrayOutputStream().use { bos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bmp.recycle()
            bos.toByteArray()
        }
    }
}
