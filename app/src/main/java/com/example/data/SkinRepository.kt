package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.domain.model.ExportedPackFile
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class StorageStats(
    val customSkinsBytes: Long,
    val downloadedSkinsBytes: Long,
    val exportsBytes: Long
) {
    val totalBytes: Long get() = customSkinsBytes + downloadedSkinsBytes + exportsBytes
}

class SkinRepository(private val context: Context) {

    private val skinsDir: File by lazy { File(context.filesDir, "skins").apply { mkdirs() } }
    val exportsDir: File by lazy { File(context.filesDir, "exports").apply { mkdirs() } }
    private val indexFile: File by lazy { File(skinsDir, "skins_index.json") }

    suspend fun loadAllSkins(): List<SavedSkin> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) {
            val starter = createStarterSkinInternal()
            saveIndexInternal(listOf(starter))
            return@withContext listOf(starter)
        }
        val raw = runCatching { indexFile.readText() }.getOrDefault("[]")
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val list = mutableListOf<SavedSkin>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val fileName = obj.optString("fileName")
            if (fileName.isBlank() || !File(skinsDir, fileName).exists()) continue
            list.add(
                SavedSkin(
                    id = obj.optString("id"),
                    name = obj.optString("name", "Untitled Skin"),
                    fileName = fileName,
                    modelType = runCatching {
                        SkinModelType.valueOf(obj.optString("modelType"))
                    }.getOrDefault(SkinModelType.CLASSIC),
                    source = runCatching {
                        SkinSource.valueOf(obj.optString("source"))
                    }.getOrDefault(SkinSource.CUSTOM),
                    category = runCatching {
                        SkinCategory.valueOf(obj.optString("category"))
                    }.getOrDefault(SkinCategory.CUSTOM),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }
        if (list.isEmpty()) {
            val starter = createStarterSkinInternal()
            saveIndexInternal(listOf(starter))
            list.add(starter)
        }
        list.sortedByDescending { it.updatedAt }
    }

    private fun createStarterSkinInternal(): SavedSkin {
        val id = UUID.randomUUID().toString()
        val fileName = "skin_$id.png"
        val pixels = SkinPresets.generateDefaultAdventurerPixels(SkinModelType.CLASSIC)
        writePixelsToFile(pixels, File(skinsDir, fileName))
        return SavedSkin(
            id = id,
            name = "BlockCraft Adventurer",
            fileName = fileName,
            modelType = SkinModelType.CLASSIC,
            source = SkinSource.CUSTOM,
            category = SkinCategory.CUSTOM
        )
    }

    suspend fun loadSkinPixels(fileName: String): IntArray = withContext(Dispatchers.IO) {
        val file = File(skinsDir, fileName)
        if (!file.exists()) return@withContext SkinPresets.generateDefaultAdventurerPixels()
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
            ?: return@withContext SkinPresets.generateDefaultAdventurerPixels()
        val pixels = SkinPixelUtils.bitmapToPixels(bmp)
        bmp.recycle()
        pixels
    }

    suspend fun saveSkin(
        existingId: String?,
        name: String,
        pixels: IntArray,
        modelType: SkinModelType,
        source: SkinSource,
        category: SkinCategory,
        isFavorite: Boolean = false
    ): SavedSkin = withContext(Dispatchers.IO) {
        val current = loadAllSkins().toMutableList()
        val existing = existingId?.let { id -> current.firstOrNull { it.id == id } }
        val now = System.currentTimeMillis()
        val target = if (existing != null) {
            writePixelsToFile(pixels, File(skinsDir, existing.fileName))
            val updated = existing.copy(
                name = name.trim().ifEmpty { existing.name },
                modelType = modelType,
                updatedAt = now
            )
            val idx = current.indexOfFirst { it.id == existing.id }
            if (idx >= 0) current[idx] = updated
            updated
        } else {
            val id = UUID.randomUUID().toString()
            val fileName = "skin_$id.png"
            writePixelsToFile(pixels, File(skinsDir, fileName))
            val created = SavedSkin(
                id = id,
                name = name.trim().ifEmpty { "Custom Skin" },
                fileName = fileName,
                modelType = modelType,
                source = source,
                category = category,
                isFavorite = isFavorite,
                createdAt = now,
                updatedAt = now
            )
            current.add(0, created)
            created
        }
        saveIndexInternal(current)
        target
    }

    suspend fun renameSkin(skinId: String, newName: String): List<SavedSkin> = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext loadAllSkins()
        val updated = loadAllSkins().map {
            if (it.id == skinId) it.copy(name = clean, updatedAt = System.currentTimeMillis()) else it
        }
        saveIndexInternal(updated)
        updated
    }

    suspend fun toggleFavorite(skinId: String): List<SavedSkin> = withContext(Dispatchers.IO) {
        val updated = loadAllSkins().map {
            if (it.id == skinId) it.copy(isFavorite = !it.isFavorite) else it
        }
        saveIndexInternal(updated)
        updated
    }

    suspend fun duplicateSkin(skinId: String): SavedSkin? = withContext(Dispatchers.IO) {
        val all = loadAllSkins()
        val original = all.firstOrNull { it.id == skinId } ?: return@withContext null
        val pixels = loadSkinPixels(original.fileName)
        saveSkin(
            existingId = null,
            name = "${original.name} Copy",
            pixels = pixels,
            modelType = original.modelType,
            source = SkinSource.CUSTOM,
            category = SkinCategory.CUSTOM
        )
    }

    suspend fun deleteSkin(skinId: String): List<SavedSkin> = withContext(Dispatchers.IO) {
        val current = loadAllSkins().toMutableList()
        val target = current.firstOrNull { it.id == skinId } ?: return@withContext current
        File(skinsDir, target.fileName).delete()
        current.removeAll { it.id == skinId }
        saveIndexInternal(current)
        loadAllSkins()
    }

    suspend fun importPngFromUri(uri: Uri, modelType: SkinModelType = SkinModelType.CLASSIC): Result<SavedSkin> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open the selected image file.")
                val decoded = inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: error("Selected file is not a valid PNG image.")

                val validDimensions = (decoded.width == 64 && decoded.height == 64) ||
                    (decoded.width == 64 && decoded.height == 32) ||
                    (decoded.width == 128 && decoded.height == 128)
                if (!validDimensions) {
                    decoded.recycle()
                    error("Invalid skin size (${decoded.width}x${decoded.height}). Minecraft Bedrock skins must be 64x64, 64x32, or 128x128 PNG.")
                }

                val pixels = SkinPixelUtils.bitmapToPixels(decoded)
                decoded.recycle()
                val displayName = "Imported ${System.currentTimeMillis() % 10000}"
                saveSkin(
                    existingId = null,
                    name = displayName,
                    pixels = pixels,
                    modelType = modelType,
                    source = SkinSource.DOWNLOADED,
                    category = SkinCategory.CUSTOM
                )
            }
        }

    suspend fun importSkinFromUrl(
        rawUrl: String,
        customName: String = "",
        modelType: SkinModelType = SkinModelType.CLASSIC
    ): Result<SavedSkin> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawUrl.trim()
            require(trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
                "URL must start with https:// or http://"
            }
            val parsed = URL(trimmed)
            val connection = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "BlockCraftClient-Android/1.0")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    error("Server returned HTTP $code. Check that the link points directly to a PNG skin file.")
                }
                val maxBytes = 5 * 1024 * 1024
                val buffer = ByteArray(8192)
                val baos = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) error("File exceeds 5 MB skin limit.")
                        baos.write(buffer, 0, read)
                    }
                }
                val bytes = baos.toByteArray()
                val opts = BitmapFactory.Options().apply { inScaled = false }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: error("Downloaded file is not a valid image. Use a direct PNG skin URL.")
                val validDimensions = (decoded.width == 64 && decoded.height == 64) ||
                    (decoded.width == 64 && decoded.height == 32) ||
                    (decoded.width == 128 && decoded.height == 128)
                if (!validDimensions) {
                    val w = decoded.width
                    val h = decoded.height
                    decoded.recycle()
                    error("Invalid skin size (${w}x${h}). Must be 64x64, 64x32, or 128x128 PNG.")
                }
                val pixels = SkinPixelUtils.bitmapToPixels(decoded)
                decoded.recycle()
                val derivedName = customName.trim().ifEmpty {
                    parsed.path.substringAfterLast('/')
                        .substringBeforeLast('.')
                        .replace(Regex("[^A-Za-z0-9 _-]"), " ")
                        .trim()
                        .take(26)
                        .ifEmpty { "Web Skin ${System.currentTimeMillis() % 10000}" }
                }
                saveSkin(
                    existingId = null,
                    name = derivedName,
                    pixels = pixels,
                    modelType = modelType,
                    source = SkinSource.DOWNLOADED,
                    category = SkinCategory.CUSTOM
                )
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun listExportedFiles(): List<ExportedPackFile> = withContext(Dispatchers.IO) {
        exportsDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".mcpack") || it.name.endsWith(".png")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                ExportedPackFile(
                    name = it.name,
                    path = it.absolutePath,
                    sizeBytes = it.length(),
                    lastModified = it.lastModified(),
                    isMcPack = it.name.endsWith(".mcpack")
                )
            } ?: emptyList()
    }

    suspend fun deleteExportedFile(path: String) = withContext(Dispatchers.IO) {
        File(path).delete()
    }

    suspend fun clearExportsCache() = withContext(Dispatchers.IO) {
        exportsDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val skins = loadAllSkins()
        var customBytes = 0L
        var downloadedBytes = 0L
        skins.forEach { skin ->
            val len = File(skinsDir, skin.fileName).length()
            if (skin.source == SkinSource.CUSTOM) customBytes += len else downloadedBytes += len
        }
        val exportBytes = exportsDir.listFiles()?.sumOf { it.length() } ?: 0L
        StorageStats(customBytes, downloadedBytes, exportBytes)
    }


    private fun writePixelsToFile(pixels: IntArray, file: File) {
        val bmp = SkinPixelUtils.pixelsToBitmap(pixels)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    private fun saveIndexInternal(skins: List<SavedSkin>) {
        val arr = JSONArray()
        skins.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("fileName", s.fileName)
                    put("modelType", s.modelType.name)
                    put("source", s.source.name)
                    put("category", s.category.name)
                    put("isFavorite", s.isFavorite)
                    put("createdAt", s.createdAt)
                    put("updatedAt", s.updatedAt)
                }
            )
        }
        indexFile.writeText(arr.toString(2))
    }
}
