package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.MinecraftIntegrationManager
import com.example.data.SettingsRepository
import com.example.data.SkinRepository
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.skin.DefaultCharacterModels
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.UnlimitedSkinGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun appNameMatchesBlockCraftClient() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("BlockCraft Client", context.getString(R.string.app_name))
    }

    @Test
    fun legacy64x32Skin_normalizesTo64x64() {
        val legacy = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        legacy.setPixel(0, 16, 0xFF112233.toInt())
        val normalized = SkinPixelUtils.normalizeTo64x64(legacy)
        assertEquals(64, normalized.width)
        assertEquals(64, normalized.height)
        assertEquals(0xFF112233.toInt(), normalized.getPixel(16, 48))
        legacy.recycle()
        normalized.recycle()
    }

    @Test
    fun createMcPack_generatesValidBedrockSkinPackArchive() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MinecraftIntegrationManager(context)
        val exportsDir = File(context.filesDir, "test_exports")
        val skin = SavedSkin(
            id = "test_1",
            name = "Emerald Test",
            fileName = "emerald_test.png",
            modelType = SkinModelType.SLIM,
            source = SkinSource.CUSTOM
        )
        val pixels = SkinPresets.generateDefaultAdventurerPixels(SkinModelType.SLIM)
        val result = manager.createMcPack(skin, pixels, exportsDir)
        assertTrue(result.isSuccess)
        val packFile = result.getOrThrow()
        assertTrue(packFile.exists())

        ZipFile(packFile).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            assertTrue(names.contains("manifest.json"))
            assertTrue(names.contains("skins.json"))
            assertTrue(names.contains("texts/en_US.lang"))
            val skinsJson = zip.getInputStream(zip.getEntry("skins.json")).bufferedReader().readText()
            assertTrue(skinsJson.contains("geometry.humanoid.customSlim"))
        }
    }

    @Test
    fun skinRepository_savesRenamesDuplicatesAndDeletes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SkinRepository(context)
        val pixels = SkinPresets.generateDefaultAdventurerPixels()

        val saved = repo.saveSkin(
            existingId = null,
            name = "Test Warrior",
            pixels = pixels,
            modelType = SkinModelType.CLASSIC,
            source = SkinSource.CUSTOM,
            category = SkinCategory.CUSTOM
        )
        assertTrue(repo.loadAllSkins().any { it.id == saved.id && it.name == "Test Warrior" })

        repo.renameSkin(saved.id, "Renamed Warrior")
        assertTrue(repo.loadAllSkins().any { it.id == saved.id && it.name == "Renamed Warrior" })

        val copy = repo.duplicateSkin(saved.id)
        assertTrue(copy != null && copy.name.contains("Copy"))

        repo.deleteSkin(saved.id)
        assertTrue(repo.loadAllSkins().none { it.id == saved.id })
    }

    @Test
    fun libraryCatalogAndUnlimitedGenerator_coverFiveGenresAndAssets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val genres = listOf(
            SkinCategory.FANTASY_MEDIEVAL,
            SkinCategory.AESTHETIC_COZY,
            SkinCategory.MINIMALIST_TECH,
            SkinCategory.ANIME_POP,
            SkinCategory.RETRO_MOB
        )
        genres.forEach { cat ->
            assertTrue("Expected curated skins in $cat", SkinPresets.libraryCatalog.any { it.category == cat })
            val batch = UnlimitedSkinGenerator.generateUnlimitedBatch(cat, 1, 6, seedBase = 12345L)
            assertEquals(6, batch.size)
            batch.forEach { (item, px) ->
                assertEquals(cat, item.category)
                assertEquals(SkinPixelUtils.PIXEL_COUNT, px.size)
            }
        }
        val assetItems = SkinPresets.libraryCatalog.filter { it.assetPath != null }
        assertEquals(6, assetItems.size)
        assetItems.forEach { item ->
            context.assets.open(item.assetPath!!).use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                assertTrue("Expected decoded asset for ${item.name}", bmp != null)
                assertEquals(64, bmp!!.width)
                assertEquals(64, bmp.height)
                bmp.recycle()
            }
        }
    }

    @Test
    fun supportedVersions_includesDec2026OfficialAndBetaTracks() {
        val versions = SkinPresets.supportedMinecraftVersions
        assertTrue(versions.any { it.track == MinecraftVersionTrack.OFFICIAL && it.versionName.contains("1.26.70") })
        assertTrue(versions.any { it.track == MinecraftVersionTrack.OFFICIAL && it.versionName.contains("1.26.60") })
        assertTrue(versions.any { it.track == MinecraftVersionTrack.BETA && it.versionName.contains("1.26.70") })
        assertTrue(versions.any { it.track == MinecraftVersionTrack.BETA && it.versionName.contains("1.26.60") })
    }

    @Test
    fun defaultCharacterModels_includeModernCastAndExcludeSteveAlex() {
        val names = DefaultCharacterModels.all.map { it.name }.toSet()
        assertTrue(names.containsAll(listOf("Ari", "Eve", "Juri", "Noor", "Sunny", "Kai", "Makena", "Zuri")))
        assertTrue(!names.contains("Steve") && !names.contains("Alex"))
        DefaultCharacterModels.all.forEach { character ->
            assertEquals(SkinPixelUtils.PIXEL_COUNT, character.buildPixels().size)
        }
    }

    @Test
    fun settingsRepository_savesEmailOnlyGamerProfileAndSignsOut() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.saveGamerProfile("blockcrafter@example.com", "")
        val connected = repo.settingsFlow.first()
        assertTrue(connected.isProfileConnected)
        assertEquals("blockcrafter@example.com", connected.gamerEmail)
        assertEquals("blockcrafter", connected.gamerTag)

        repo.signOutGamerProfile()
        val signedOut = repo.settingsFlow.first()
        assertTrue(!signedOut.isProfileConnected)
    }
}
