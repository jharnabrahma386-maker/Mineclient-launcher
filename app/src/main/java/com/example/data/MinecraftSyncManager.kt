package com.example.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinModelType
import com.example.domain.skin.SkinPixelUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume

data class PngExportResult(
    val success: Boolean,
    val fileName: String = "",
    val displayLocation: String = "",
    val contentUri: Uri? = null,
    val scanConfirmed: Boolean = false,
    val needsLegacyStoragePermission: Boolean = false,
    val message: String
)

data class SkinPackValidationReport(
    val isValid: Boolean,
    val skinCount: Int,
    val headerUuid: String,
    val moduleUuid: String,
    val minEngineVersion: String,
    val errors: List<String> = emptyList()
) {
    val summary: String
        get() = if (isValid) {
            "Valid pack ($skinCount skin${if (skinCount == 1) "" else "s"}, min engine $minEngineVersion)"
        } else {
            "Pack validation issues: ${errors.joinToString("; ")}"
        }
}

data class MaintainedSkinPackResult(
    val mcPackFile: File,
    val directPackDir: File? = null,
    val updatedInPlace: Boolean = false,
    val directWriteBlocked: Boolean = false,
    val validation: SkinPackValidationReport,
    val packRevision: Int,
    val statusNote: String
)

data class CacheClearResult(
    val deletedEntries: Int,
    val freedBytes: Long,
    val directAccessBlocked: Boolean,
    val preservedSkinCount: Int,
    val message: String
)

data class GamertagSyncResult(
    val gamertag: String,
    val bedrockUpdatedDirectly: Boolean,
    val javaUpdatedDirectly: Boolean,
    val mirrorDirPath: String,
    val directAccessBlocked: Boolean,
    val summary: String
)

class MinecraftSyncManager(private val context: Context) {

    companion object {
        const val XBOX_CHANGE_GAMERTAG_URL = "https://social.xbox.com/changegamertag"
        private const val PUBLIC_FOLDER_NAME = "BlockCraftSkins"
        private const val PACK_SERIALIZE_NAME = "blockcraft_skins"
        private const val PACK_FOLDER_NAME = "BlockCraft_Skins"
        private const val PACK_ARCHIVE_NAME = "BlockCraft_Skins.mcpack"

        private const val REGISTRY_PREFS = "blockcraft_pack_registry"
        private const val KEY_HEADER_UUID = "header_uuid"
        private const val KEY_MODULE_UUID = "module_uuid"
        private const val KEY_PACK_REVISION = "pack_revision"
        private const val KEY_SKINS_INDEX_JSON = "skins_index_json"

        private val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )

        // Strictly protected folder name tokens that must NEVER be deleted during cache clearing
        private val PROTECTED_PATH_TOKENS = listOf(
            "minecraftworlds",
            "resource_packs",
            "behavior_packs",
            "development_resource_packs",
            "development_behavior_packs",
            "development_skin_packs",
            "options.txt",
            "blockcraft_skins",
            "skins_metadata"
        )

        fun parseVersionTriple(versionName: String?): IntArray {
            if (versionName.isNullOrBlank()) return intArrayOf(1, 16, 0)
            val match = Regex("(\\d+)\\.(\\d+)(?:\\.(\\d+))?").find(versionName)
                ?: return intArrayOf(1, 16, 0)
            val major = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
            val minor = match.groupValues[2].toIntOrNull()?.coerceAtLeast(0) ?: 16
            val patch = match.groupValues[3].toIntOrNull()?.coerceAtLeast(0) ?: 0
            return if (major == 1 && minor < 16) intArrayOf(1, 16, 0) else intArrayOf(major, minor, patch)
        }

        fun formatVersionTriple(triple: IntArray): String {
            return if (triple.size >= 3) "${triple[0]}.${triple[1]}.${triple[2]}" else "1.16.0"
        }

        fun sanitizeKey(raw: String, maxLen: Int = 28): String {
            val cleaned = raw.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(maxLen)
            return cleaned.ifEmpty { "custom_skin" }
        }

        fun sanitizeDisplayFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(32)
            return cleaned.ifEmpty { "BlockCraft_Skin" }
        }
    }

    private val prefs by lazy {
        context.getSharedPreferences(REGISTRY_PREFS, Context.MODE_PRIVATE)
    }

    private val packStagingDir: File
        get() = File(context.filesDir, "maintained_skin_pack").apply { mkdirs() }

    private fun getOrCreateStablePackUuids(): Pair<String, String> {
        var headerUuid = prefs.getString(KEY_HEADER_UUID, null)
        var moduleUuid = prefs.getString(KEY_MODULE_UUID, null)
        if (headerUuid.isNullOrBlank()) {
            headerUuid = UUID.randomUUID().toString()
        }
        if (moduleUuid.isNullOrBlank() || moduleUuid == headerUuid) {
            do {
                moduleUuid = UUID.randomUUID().toString()
            } while (moduleUuid == headerUuid)
        }
        prefs.edit()
            .putString(KEY_HEADER_UUID, headerUuid)
            .putString(KEY_MODULE_UUID, moduleUuid)
            .apply()
        return headerUuid to moduleUuid
    }

    fun getStablePackUuids(): Pair<String, String> = getOrCreateStablePackUuids()

    private fun nextPackRevision(): Int {
        val next = (prefs.getInt(KEY_PACK_REVISION, 0) + 1).coerceAtLeast(1)
        prefs.edit().putInt(KEY_PACK_REVISION, next).apply()
        return next
    }

    fun needsLegacyWritePermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) != PackageManager.PERMISSION_GRANTED
    }

    // -------------------------------------------------------------------------
    // 1. PNG EXPORT WITH AUTOMATIC MEDIA SCANNER SYNC
    // -------------------------------------------------------------------------

    suspend fun exportSkinPngToGallery(
        skin: SavedSkin,
        pixels: IntArray
    ): PngExportResult = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val baseName = sanitizeDisplayFileName(skin.name)
        val fileName = "${baseName}_${timestamp}.png"

        val pngBytes = runCatching {
            val bmp = SkinPixelUtils.pixelsToBitmap(pixels)
            try {
                ByteArrayOutputStream().use { baos ->
                    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)) {
                        error("PNG compression failed.")
                    }
                    baos.toByteArray()
                }
            } finally {
                bmp.recycle()
            }
        }.getOrElse { err ->
            return@withContext PngExportResult(
                success = false,
                fileName = fileName,
                message = "Could not encode skin PNG: ${err.localizedMessage ?: "unknown error"}"
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Try Pictures/BlockCraftSkins first via MediaStore
            val primary = writeViaMediaStore(
                collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_PICTURES}/$PUBLIC_FOLDER_NAME",
                fileName = fileName,
                pngBytes = pngBytes
            )
            if (primary.success) return@withContext primary

            // Fallback to Download/BlockCraftSkins via MediaStore.Downloads
            val fallback = writeViaMediaStore(
                collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_FOLDER_NAME",
                fileName = fileName,
                pngBytes = pngBytes
            )
            if (fallback.success) return@withContext fallback

            PngExportResult(
                success = false,
                fileName = fileName,
                message = "Could not save skin PNG to Gallery: ${primary.message}"
            )
        } else {
            if (needsLegacyWritePermission()) {
                return@withContext PngExportResult(
                    success = false,
                    fileName = fileName,
                    needsLegacyStoragePermission = true,
                    message = "Storage permission is required on Android 9 and older to save skins to Pictures/$PUBLIC_FOLDER_NAME."
                )
            }
            writeLegacyPublicPng(fileName, pngBytes)
        }
    }

    private suspend fun writeViaMediaStore(
        collection: Uri,
        relativePath: String,
        fileName: String,
        pngBytes: ByteArray
    ): PngExportResult {
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            insertedUri = resolver.insert(collection, values)
                ?: return PngExportResult(
                    success = false,
                    fileName = fileName,
                    message = "MediaStore rejected creating $relativePath/$fileName."
                )

            resolver.openOutputStream(insertedUri, "w")?.use { out ->
                out.write(pngBytes)
                out.flush()
            } ?: error("Unable to open output stream for $insertedUri")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(insertedUri, publish, null, null)
            }

            resolver.notifyChange(insertedUri, null)

            // Resolve file path if available and trigger MediaScannerConnection callback confirmation
            val resolvedPath = queryMediaStorePath(insertedUri)
            val scanConfirmed = if (!resolvedPath.isNullOrBlank()) {
                awaitMediaScan(resolvedPath)
            } else {
                // Verify the MediaStore entry is published & readable (scoped storage indexes immediately on IS_PENDING=0)
                runCatching {
                    resolver.openInputStream(insertedUri)?.use { it.read() >= 0 } ?: false
                }.getOrDefault(false)
            }

            val location = "$relativePath/$fileName"
            val scanNote = if (scanConfirmed) " (Gallery synced)" else " (saved; open Photos if refresh delays)"
            PngExportResult(
                success = true,
                fileName = fileName,
                displayLocation = location,
                contentUri = insertedUri,
                scanConfirmed = scanConfirmed,
                message = "Saved PNG to $location$scanNote"
            )
        } catch (e: Exception) {
            if (insertedUri != null) {
                runCatching { resolver.delete(insertedUri, null, null) }
            }
            PngExportResult(
                success = false,
                fileName = fileName,
                message = e.localizedMessage ?: "Failed writing to $relativePath"
            )
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun writeLegacyPublicPng(fileName: String, pngBytes: ByteArray): PngExportResult {
        val candidates = listOf(
            Environment.DIRECTORY_PICTURES to File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                PUBLIC_FOLDER_NAME
            ),
            Environment.DIRECTORY_DOWNLOADS to File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                PUBLIC_FOLDER_NAME
            )
        )
        var lastError = "Unable to access public storage folder."
        for ((dirLabel, folder) in candidates) {
            try {
                if (!folder.exists() && !folder.mkdirs()) {
                    lastError = "Could not create $dirLabel/$PUBLIC_FOLDER_NAME."
                    continue
                }
                val outFile = File(folder, fileName)
                FileOutputStream(outFile).use { fos ->
                    fos.write(pngBytes)
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
                val scannedUri = awaitMediaScanUri(outFile.absolutePath)
                val location = "$dirLabel/$PUBLIC_FOLDER_NAME/$fileName"
                return PngExportResult(
                    success = true,
                    fileName = fileName,
                    displayLocation = location,
                    contentUri = scannedUri ?: Uri.fromFile(outFile),
                    scanConfirmed = scannedUri != null,
                    message = if (scannedUri != null) {
                        "Saved PNG to $location (Gallery synced)"
                    } else {
                        "Saved PNG to $location (media scan queued)"
                    }
                )
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: lastError
            }
        }
        return PngExportResult(
            success = false,
            fileName = fileName,
            message = "Could not save skin PNG: $lastError"
        )
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStorePath(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private suspend fun awaitMediaScan(filePath: String): Boolean {
        return awaitMediaScanUri(filePath) != null
    }

    private suspend fun awaitMediaScanUri(filePath: String): Uri? {
        return withTimeoutOrNull(3000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    MediaScannerConnection.scanFile(
                        context.applicationContext,
                        arrayOf(filePath),
                        arrayOf("image/png")
                    ) { scannedPath, scannedUri ->
                        if (cont.isActive) {
                            val ok = scannedUri != null || scannedPath == filePath
                            cont.resume(if (ok) (scannedUri ?: Uri.fromFile(File(filePath))) else null)
                        }
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. BEDROCK MAINTAINED SKIN PACK ("OWNED" REGISTRATION + NO DUPLICATES)
    // -------------------------------------------------------------------------

    private data class IndexedSkinEntry(
        val id: String,
        val localizationName: String,
        val displayName: String,
        val geometry: String,
        val textureFile: String
    )

    private fun loadIndexedSkins(): MutableList<IndexedSkinEntry> {
        val raw = prefs.getString(KEY_SKINS_INDEX_JSON, null) ?: return mutableListOf()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<IndexedSkinEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val loc = o.optString("localizationName")
                val name = o.optString("displayName")
                val geom = o.optString("geometry", SkinModelType.CLASSIC.bedrockGeometry)
                val tex = o.optString("textureFile")
                if (id.isNotBlank() && loc.isNotBlank() && tex.isNotBlank()) {
                    list.add(IndexedSkinEntry(id, loc, name.ifBlank { loc }, geom, tex))
                }
            }
            list
        }.getOrDefault(mutableListOf())
    }

    private fun saveIndexedSkins(entries: List<IndexedSkinEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("localizationName", e.localizationName)
                    put("displayName", e.displayName)
                    put("geometry", e.geometry)
                    put("textureFile", e.textureFile)
                }
            )
        }
        prefs.edit().putString(KEY_SKINS_INDEX_JSON, arr.toString()).apply()
    }

    suspend fun buildOrUpdateBedrockSkinPack(
        skin: SavedSkin,
        pixels: IntArray,
        exportsDir: File,
        detectedMinecraftVersion: String?
    ): Result<MaintainedSkinPackResult> = withContext(Dispatchers.IO) {
        runCatching {
            exportsDir.mkdirs()
            val (headerUuid, moduleUuid) = getOrCreateStablePackUuids()
            val revision = nextPackRevision()
            val minEngine = parseVersionTriple(detectedMinecraftVersion)

            val entries = loadIndexedSkins()
            // Remove stale entries whose staged PNG was deleted
            val validEntries = entries.filter { File(packStagingDir, it.textureFile).exists() }.toMutableList()

            val existingIdx = validEntries.indexOfFirst { it.id == skin.id }
            val skinKey = if (existingIdx >= 0) {
                validEntries[existingIdx].localizationName
            } else {
                val baseKey = sanitizeKey(skin.name, 22)
                val shortId = sanitizeKey(skin.id.takeLast(6), 6)
                val candidate = "${baseKey}_$shortId"
                if (validEntries.any { it.localizationName == candidate }) {
                    "${baseKey}_${revision}"
                } else candidate
            }
            val textureFileName = "$skinKey.png"

            // Write clean 64x64 RGBA PNG to staging dir (no watermark, transparent background preserved)
            val bmp = SkinPixelUtils.pixelsToBitmap(pixels)
            val pngBytes = try {
                ByteArrayOutputStream().use { baos ->
                    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)) {
                        error("Failed to compress skin texture PNG.")
                    }
                    baos.toByteArray()
                }
            } finally {
                bmp.recycle()
            }
            File(packStagingDir, textureFileName).writeBytes(pngBytes)

            val updatedEntry = IndexedSkinEntry(
                id = skin.id,
                localizationName = skinKey,
                displayName = skin.name.trim().ifEmpty { "Custom Skin" },
                geometry = skin.modelType.bedrockGeometry,
                textureFile = textureFileName
            )
            val updatedInPlace = existingIdx >= 0
            if (existingIdx >= 0) {
                validEntries[existingIdx] = updatedEntry
            } else {
                validEntries.add(0, updatedEntry)
            }
            saveIndexedSkins(validEntries)

            // Build manifest.json (format_version 2, header + separate skin_pack module UUID, min_engine_version)
            val manifestJson = JSONObject().apply {
                put("format_version", 2)
                put("header", JSONObject().apply {
                    put("name", "pack.name")
                    put("description", "pack.description")
                    put("uuid", headerUuid)
                    put("version", JSONArray().apply { put(1); put(0); put(revision) })
                    put("min_engine_version", JSONArray().apply {
                        put(minEngine[0]); put(minEngine[1]); put(minEngine[2])
                    })
                })
                put("modules", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "skin_pack")
                        put("uuid", moduleUuid)
                        put("version", JSONArray().apply { put(1); put(0); put(revision) })
                    })
                })
            }.toString(2)

            // Build skins.json
            val skinsJson = JSONObject().apply {
                put("serialize_name", PACK_SERIALIZE_NAME)
                put("localization_name", PACK_SERIALIZE_NAME)
                put("skins", JSONArray().apply {
                    validEntries.forEach { entry ->
                        put(JSONObject().apply {
                            put("localization_name", entry.localizationName)
                            put("geometry", entry.geometry)
                            put("texture", entry.textureFile)
                            put("type", "free")
                        })
                    }
                })
            }.toString(2)

            // Build texts/languages.json & texts/en_US.lang
            val languagesJson = JSONArray().apply { put("en_US") }.toString(2)
            val langContent = buildString {
                appendLine("pack.name=BlockCraft Skins")
                appendLine("pack.description=Custom skins created and synced with BlockCraft Client")
                appendLine("skinpack.$PACK_SERIALIZE_NAME=BlockCraft Skins")
                validEntries.forEach { entry ->
                    appendLine("skin.$PACK_SERIALIZE_NAME.${entry.localizationName}=${entry.displayName}")
                }
            }

            // Write staged pack files
            File(packStagingDir, "manifest.json").writeText(manifestJson, Charsets.UTF_8)
            File(packStagingDir, "skins.json").writeText(skinsJson, Charsets.UTF_8)
            val textsDir = File(packStagingDir, "texts").apply { mkdirs() }
            File(textsDir, "languages.json").writeText(languagesJson, Charsets.UTF_8)
            File(textsDir, "en_US.lang").writeText(langContent, Charsets.UTF_8)

            // Also attempt direct write into Bedrock's skin_packs directory (updating existing pack in place)
            val directTarget = tryWriteDirectlyToBedrockSkinPacks(
                headerUuid = headerUuid,
                manifestJson = manifestJson,
                skinsJson = skinsJson,
                languagesJson = languagesJson,
                langContent = langContent,
                entries = validEntries
            )

            // Always generate/update the single canonical BlockCraft_Skins.mcpack archive (no duplicate files)
            val mcPackFile = File(exportsDir, PACK_ARCHIVE_NAME)
            ZipOutputStream(FileOutputStream(mcPackFile)).use { zip ->
                writeZipText(zip, "manifest.json", manifestJson)
                writeZipText(zip, "skins.json", skinsJson)
                writeZipText(zip, "texts/languages.json", languagesJson)
                writeZipText(zip, "texts/en_US.lang", langContent)
                validEntries.forEach { entry ->
                    val texFile = File(packStagingDir, entry.textureFile)
                    if (texFile.exists()) {
                        zip.putNextEntry(ZipEntry(entry.textureFile))
                        zip.write(texFile.readBytes())
                        zip.closeEntry()
                    }
                }
            }

            // Validate the generated pack archive & JSON contents
            val validation = validateSkinPackArchive(mcPackFile)
            if (!validation.isValid) {
                error(validation.summary)
            }

            val note = buildString {
                if (directTarget != null) {
                    append("Updated Bedrock skin_packs directly (${directTarget.name}, v1.0.$revision). ")
                } else {
                    append("Direct skin_packs access is restricted by Android scoped storage; updated $PACK_ARCHIVE_NAME (v1.0.$revision). ")
                }
                append(
                    if (updatedInPlace) "Updated '${skin.name}' inside BlockCraft Skins (no duplicate created)."
                    else "Added '${skin.name}' to BlockCraft Skins (${validEntries.size} total)."
                )
            }

            MaintainedSkinPackResult(
                mcPackFile = mcPackFile,
                directPackDir = directTarget,
                updatedInPlace = updatedInPlace,
                directWriteBlocked = directTarget == null,
                validation = validation,
                packRevision = revision,
                statusNote = note
            )
        }
    }

    private fun writeZipText(zip: ZipOutputStream, entryName: String, content: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun findBedrockDataRoots(): List<File> {
        @Suppress("DEPRECATION")
        val ext = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return emptyList()
        return listOf(
            File(ext, "Android/data/${MinecraftIntegrationManager.MINECRAFT_PACKAGE}/files/games/com.mojang"),
            File(ext, "Android/data/${MinecraftIntegrationManager.MINECRAFT_BETA_PACKAGE}/files/games/com.mojang"),
            File(ext, "games/com.mojang")
        )
    }

    private fun tryWriteDirectlyToBedrockSkinPacks(
        headerUuid: String,
        manifestJson: String,
        skinsJson: String,
        languagesJson: String,
        langContent: String,
        entries: List<IndexedSkinEntry>
    ): File? {
        for (root in findBedrockDataRoots()) {
            val skinPacksDir = File(root, "skin_packs")
            val writable = runCatching {
                (skinPacksDir.exists() || (root.exists() && root.canWrite() && skinPacksDir.mkdirs())) &&
                    skinPacksDir.canWrite()
            }.getOrDefault(false)
            if (!writable) continue

            // Detect existing BlockCraft pack by folder name OR matching header UUID to update in place
            val existingDir = skinPacksDir.listFiles()?.firstOrNull { dir ->
                if (!dir.isDirectory) return@firstOrNull false
                if (dir.name.equals(PACK_FOLDER_NAME, ignoreCase = true)) return@firstOrNull true
                val mf = File(dir, "manifest.json")
                if (!mf.exists()) return@firstOrNull false
                runCatching {
                    JSONObject(mf.readText()).optJSONObject("header")?.optString("uuid") == headerUuid
                }.getOrDefault(false)
            } ?: File(skinPacksDir, PACK_FOLDER_NAME)

            val wrote = runCatching {
                if (!existingDir.exists() && !existingDir.mkdirs()) return@runCatching false
                val textsDir = File(existingDir, "texts").apply { mkdirs() }
                File(existingDir, "manifest.json").writeText(manifestJson, Charsets.UTF_8)
                File(existingDir, "skins.json").writeText(skinsJson, Charsets.UTF_8)
                File(textsDir, "languages.json").writeText(languagesJson, Charsets.UTF_8)
                File(textsDir, "en_US.lang").writeText(langContent, Charsets.UTF_8)
                entries.forEach { entry ->
                    val src = File(packStagingDir, entry.textureFile)
                    if (src.exists()) {
                        src.copyTo(File(existingDir, entry.textureFile), overwrite = true)
                    }
                }
                true
            }.getOrDefault(false)

            if (wrote) return existingDir
        }
        return null
    }

    fun validateSkinPackArchive(archiveFile: File): SkinPackValidationReport {
        val errors = mutableListOf<String>()
        var skinCount = 0
        var headerUuid = ""
        var moduleUuid = ""
        var minEngineStr = ""

        if (!archiveFile.exists() || archiveFile.length() == 0L) {
            return SkinPackValidationReport(false, 0, "", "", "", listOf("Archive file is missing or empty."))
        }

        runCatching {
            ZipFile(archiveFile).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toSet()
                val required = listOf("manifest.json", "skins.json", "texts/en_US.lang", "texts/languages.json")
                required.forEach { req ->
                    if (req !in names) errors.add("Missing required file: $req")
                }

                // Validate manifest.json
                zip.getEntry("manifest.json")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().readText()
                    val obj = runCatching { JSONObject(text) }.getOrNull()
                    if (obj == null) {
                        errors.add("manifest.json is not valid JSON.")
                    } else {
                        if (obj.optInt("format_version", -1) != 2) {
                            errors.add("manifest.json format_version must be 2.")
                        }
                        val header = obj.optJSONObject("header")
                        if (header == null) {
                            errors.add("manifest.json missing header.")
                        } else {
                            if (header.optString("name").isBlank()) errors.add("header.name is blank.")
                            if (header.optString("description").isBlank()) errors.add("header.description is blank.")
                            headerUuid = header.optString("uuid")
                            if (runCatching { UUID.fromString(headerUuid) }.isFailure) {
                                errors.add("header.uuid is invalid.")
                            }
                            val ver = header.optJSONArray("version")
                            if (ver == null || ver.length() != 3) errors.add("header.version must have 3 numbers.")
                            val minEng = header.optJSONArray("min_engine_version")
                            if (minEng == null || minEng.length() != 3) {
                                errors.add("header.min_engine_version must have 3 numbers.")
                            } else {
                                minEngineStr = "${minEng.optInt(0)}.${minEng.optInt(1)}.${minEng.optInt(2)}"
                            }
                        }
                        val modules = obj.optJSONArray("modules")
                        val mod0 = modules?.optJSONObject(0)
                        if (mod0 == null) {
                            errors.add("manifest.json missing skin_pack module.")
                        } else {
                            if (mod0.optString("type") != "skin_pack") {
                                errors.add("module.type must be skin_pack.")
                            }
                            moduleUuid = mod0.optString("uuid")
                            if (runCatching { UUID.fromString(moduleUuid) }.isFailure) {
                                errors.add("module.uuid is invalid.")
                            } else if (moduleUuid == headerUuid) {
                                errors.add("module.uuid must be separate from header.uuid.")
                            }
                        }
                    }
                }

                // Validate skins.json and referenced PNGs
                val expectedLangKeys = mutableListOf<String>()
                zip.getEntry("skins.json")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().readText()
                    val obj = runCatching { JSONObject(text) }.getOrNull()
                    if (obj == null) {
                        errors.add("skins.json is not valid JSON.")
                    } else {
                        val ser = obj.optString("serialize_name")
                        val loc = obj.optString("localization_name")
                        if (ser.isBlank() || loc.isBlank()) {
                            errors.add("skins.json missing serialize_name or localization_name.")
                        }
                        val skinsArr = obj.optJSONArray("skins")
                        if (skinsArr == null || skinsArr.length() == 0) {
                            errors.add("skins.json has no skin entries.")
                        } else {
                            skinCount = skinsArr.length()
                            val seenKeys = mutableSetOf<String>()
                            for (i in 0 until skinsArr.length()) {
                                val s = skinsArr.optJSONObject(i) ?: continue
                                val sLoc = s.optString("localization_name")
                                val sGeom = s.optString("geometry")
                                val sTex = s.optString("texture")
                                val sType = s.optString("type")
                                if (sLoc.isBlank() || sGeom.isBlank() || sTex.isBlank()) {
                                    errors.add("skins[$i] is missing localization_name, geometry, or texture.")
                                }
                                if (!seenKeys.add(sLoc)) {
                                    errors.add("Duplicate skin key detected: $sLoc")
                                }
                                if (sType != "free") {
                                    errors.add("skins[$i].type should be 'free'.")
                                }
                                expectedLangKeys.add("skin.$loc.$sLoc=")
                                val texEntry = zip.getEntry(sTex)
                                if (texEntry == null) {
                                    errors.add("Missing referenced PNG texture: $sTex")
                                } else {
                                    val headerBytes = ByteArray(8)
                                    val read = zip.getInputStream(texEntry).use { it.read(headerBytes) }
                                    if (read < 8 || !headerBytes.contentEquals(PNG_SIGNATURE)) {
                                        errors.add("Invalid PNG header in $sTex")
                                    }
                                }
                            }
                        }
                    }
                }

                // Validate texts/languages.json
                zip.getEntry("texts/languages.json")?.let { entry ->
                    val arr = runCatching {
                        JSONArray(zip.getInputStream(entry).bufferedReader().readText())
                    }.getOrNull()
                    val hasEnUs = arr != null && (0 until arr.length()).any { arr.optString(it) == "en_US" }
                    if (!hasEnUs) errors.add("texts/languages.json must include en_US.")
                }

                // Validate texts/en_US.lang
                zip.getEntry("texts/en_US.lang")?.let { entry ->
                    val langText = zip.getInputStream(entry).bufferedReader().readText()
                    if (!langText.contains("pack.name=")) errors.add("en_US.lang missing pack.name.")
                    expectedLangKeys.forEach { key ->
                        if (!langText.contains(key)) errors.add("en_US.lang missing localization key $key")
                    }
                }
            }
        }.onFailure { err ->
            errors.add("Failed reading archive: ${err.localizedMessage}")
        }

        return SkinPackValidationReport(
            isValid = errors.isEmpty(),
            skinCount = skinCount,
            headerUuid = headerUuid,
            moduleUuid = moduleUuid,
            minEngineVersion = minEngineStr,
            errors = errors
        )
    }

    // -------------------------------------------------------------------------
    // 3. SAFE SKIN & MARKETPLACE CACHE CLEARING
    // -------------------------------------------------------------------------

    suspend fun clearStaleGameCaches(
        preservedSkinCountProvider: suspend () -> Int,
        customRootsOverride: List<File>? = null
    ): CacheClearResult = withContext(Dispatchers.IO) {
        val roots = customRootsOverride ?: findBedrockDataRoots()
        // Explicitly allowed cache-only relative paths inside Bedrock data directory
        val allowedCacheRelPaths = listOf(
            "cache/skin_cache",
            "cache/marketplace",
            "cache/personas",
            "cache/images",
            "premium_cache/skin_packs",
            "temp"
        )

        var deletedCount = 0
        var freedBytes = 0L
        var anyAccessible = false

        for (root in roots) {
            val rootReadable = runCatching { root.exists() && root.canWrite() }.getOrDefault(false)
            if (!rootReadable) continue
            anyAccessible = true

            for (rel in allowedCacheRelPaths) {
                val target = File(root, rel)
                if (!target.exists() || !target.isDirectory) continue
                if (!isSafeCacheDirectory(target)) continue
                val (cnt, bytes) = deleteChildrenSafely(target)
                deletedCount += cnt
                freedBytes += bytes
            }
        }

        // Also clear BlockCraft's own temporary cacheDir files (never filesDir where user skins live)
        val appTempCache = File(context.cacheDir, "skin_temp")
        if (appTempCache.exists() && appTempCache.isDirectory) {
            val (cnt, bytes) = deleteChildrenSafely(appTempCache)
            deletedCount += cnt
            freedBytes += bytes
        }

        val intactSkins = runCatching { preservedSkinCountProvider() }.getOrDefault(0)
        val blocked = !anyAccessible && customRootsOverride == null
        val msg = when {
            deletedCount > 0 -> "Cleared $deletedCount stale cache item${if (deletedCount == 1) "" else "s"} • $intactSkins skins intact"
            blocked -> "Android scoped storage blocks direct game cache access ($intactSkins skins intact). Use guided cache screen if needed."
            else -> "Skin & marketplace cache already clean • $intactSkins skins intact"
        }
        CacheClearResult(
            deletedEntries = deletedCount,
            freedBytes = freedBytes,
            directAccessBlocked = blocked,
            preservedSkinCount = intactSkins,
            message = msg
        )
    }

    private fun isSafeCacheDirectory(dir: File): Boolean {
        val norm = dir.absolutePath.lowercase(Locale.US).replace('\\', '/')
        val isCachePath = norm.contains("/cache/") ||
            norm.contains("/premium_cache/") ||
            norm.endsWith("/temp") ||
            norm.contains("/skin_temp")
        if (!isCachePath) return false
        return PROTECTED_PATH_TOKENS.none { token -> norm.contains("/$token") || norm.endsWith(token) }
    }

    private fun deleteChildrenSafely(dir: File): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        val children = dir.listFiles() ?: return 0 to 0L
        for (child in children) {
            val childNorm = child.absolutePath.lowercase(Locale.US).replace('\\', '/')
            if (PROTECTED_PATH_TOKENS.any { childNorm.contains("/$it") || childNorm.endsWith(it) }) {
                continue
            }
            if (child.isDirectory) {
                val (subCnt, subBytes) = deleteChildrenSafely(child)
                count += subCnt
                bytes += subBytes
                if (runCatching { child.delete() }.getOrDefault(false)) count++
            } else {
                val len = child.length()
                if (runCatching { child.delete() }.getOrDefault(false)) {
                    count++
                    bytes += len
                }
            }
        }
        return count to bytes
    }

    // -------------------------------------------------------------------------
    // 4. GAMERTAG SYNC (BEDROCK + JAVA LAUNCHER CONFIGS)
    // -------------------------------------------------------------------------

    suspend fun syncGamertagToGameConfigs(
        gamertag: String,
        email: String = "",
        xboxLinkedGamertag: String = "",
        bedrockRootsOverride: List<File>? = null,
        javaRootsOverride: List<File>? = null
    ): GamertagSyncResult = withContext(Dispatchers.IO) {
        val cleanTag = gamertag.trim().take(16).ifEmpty { "Player" }
        val effectiveXbox = xboxLinkedGamertag.trim().take(16).ifEmpty { cleanTag }

        // Always keep an authoritative synchronized mirror inside app external files
        val mirrorRoot = File(context.getExternalFilesDir(null) ?: context.filesDir, "synced_configs")
        val bedrockMirror = File(mirrorRoot, "bedrock").apply { mkdirs() }
        val javaMirror = File(mirrorRoot, "java").apply { mkdirs() }
        runCatching {
            writeBedrockOptionsAndProfile(bedrockMirror, cleanTag, email, effectiveXbox)
            writeJavaLauncherProfile(javaMirror, cleanTag, email)
        }

        // Try direct Bedrock config update (options.txt + profile.json)
        val bedrockRoots = bedrockRootsOverride ?: findBedrockDataRoots().map { File(it, "minecraftpe") }
        var bedrockDirect = false
        for (dir in bedrockRoots) {
            val ok = runCatching {
                val optionsFile = File(dir, "options.txt")
                if ((dir.exists() && dir.canWrite()) || (optionsFile.exists() && optionsFile.canWrite())) {
                    writeBedrockOptionsAndProfile(dir, cleanTag, email, effectiveXbox)
                    true
                } else false
            }.getOrDefault(false)
            if (ok) bedrockDirect = true
        }

        // Try direct Java launcher config update (launcher_profiles.json)
        val javaRoots = javaRootsOverride ?: findJavaLauncherRoots()
        var javaDirect = false
        for (dir in javaRoots) {
            val ok = runCatching {
                if (dir.exists() && dir.canWrite()) {
                    writeJavaLauncherProfile(dir, cleanTag, email)
                    true
                } else false
            }.getOrDefault(false)
            if (ok) javaDirect = true
        }

        val blocked = !bedrockDirect && !javaDirect
        val summary = buildString {
            append("Gamertag '$cleanTag' synced")
            val targets = buildList {
                if (bedrockDirect) add("Bedrock")
                if (javaDirect) add("Java")
            }
            if (targets.isNotEmpty()) {
                append(" to ${targets.joinToString(" & ")} config")
            } else {
                append(" to app profile & local config mirror")
            }
        }

        GamertagSyncResult(
            gamertag = cleanTag,
            bedrockUpdatedDirectly = bedrockDirect,
            javaUpdatedDirectly = javaDirect,
            mirrorDirPath = mirrorRoot.absolutePath,
            directAccessBlocked = blocked,
            summary = summary
        )
    }

    private fun findJavaLauncherRoots(): List<File> {
        @Suppress("DEPRECATION")
        val ext = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return emptyList()
        return listOf(
            File(ext, "Android/data/net.kdt.pojavlaunch/files/.minecraft"),
            File(ext, "Android/data/com.movtery.zalithlauncher/files/.minecraft"),
            File(ext, "games/PojavLauncher/.minecraft"),
            File(ext, "games/minecraft")
        )
    }

    private fun writeBedrockOptionsAndProfile(
        dir: File,
        gamertag: String,
        email: String,
        xboxTag: String
    ) {
        dir.mkdirs()
        val optionsFile = File(dir, "options.txt")
        val lines = if (optionsFile.exists()) {
            optionsFile.readLines(Charsets.UTF_8).toMutableList()
        } else {
            mutableListOf()
        }
        var replaced = false
        for (i in lines.indices) {
            if (lines[i].startsWith("mp_username:")) {
                lines[i] = "mp_username:$gamertag"
                replaced = true
            }
        }
        if (!replaced) {
            lines.add("mp_username:$gamertag")
        }
        optionsFile.writeText(lines.joinToString("\n") + "\n", Charsets.UTF_8)

        val profileFile = File(dir, "account_profile.json")
        val existing = if (profileFile.exists()) {
            runCatching { JSONObject(profileFile.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
        } else JSONObject()
        existing.put("displayName", gamertag)
        existing.put("gamertag", gamertag)
        existing.put("xboxGamertag", xboxTag)
        if (email.isNotBlank()) existing.put("email", email)
        existing.put("syncedAtMs", System.currentTimeMillis())
        profileFile.writeText(existing.toString(2), Charsets.UTF_8)
    }

    private fun writeJavaLauncherProfile(
        dir: File,
        gamertag: String,
        email: String
    ) {
        dir.mkdirs()
        val file = File(dir, "launcher_profiles.json")
        val root = if (file.exists()) {
            runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
        } else JSONObject()

        val accountId = root.optJSONObject("selectedUser")?.optString("account")
            ?.takeIf { it.isNotBlank() } ?: "blockcraft_local_account"
        val profileId = root.optJSONObject("selectedUser")?.optString("profile")
            ?.takeIf { it.isNotBlank() } ?: "blockcraft_local_profile"

        val authDb = root.optJSONObject("authenticationDatabase") ?: JSONObject()
        val acctObj = authDb.optJSONObject(accountId) ?: JSONObject()
        acctObj.put("username", if (email.isNotBlank()) email else gamertag)
        val profilesObj = acctObj.optJSONObject("profiles") ?: JSONObject()
        val profObj = profilesObj.optJSONObject(profileId) ?: JSONObject()
        profObj.put("displayName", gamertag)
        profilesObj.put(profileId, profObj)
        acctObj.put("profiles", profilesObj)
        authDb.put(accountId, acctObj)

        root.put("authenticationDatabase", authDb)
        root.put("selectedUser", JSONObject().apply {
            put("account", accountId)
            put("profile", profileId)
        })
        root.put("username", gamertag)
        root.put("displayName", gamertag)
        root.put("syncedAtMs", System.currentTimeMillis())
        file.writeText(root.toString(2), Charsets.UTF_8)
    }
}
