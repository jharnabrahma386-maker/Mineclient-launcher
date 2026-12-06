package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.MinecraftIntegrationManager
import com.example.data.SettingsRepository
import com.example.data.SkinRepository
import com.example.domain.model.ControlElementLayout
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.skin.BodyStructure
import com.example.domain.skin.CharacterBuildConfig
import com.example.domain.skin.CharacterCustomizationEngine
import com.example.domain.skin.ClothingTopStyle
import com.example.domain.skin.HairStyle
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.UnlimitedSkinGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun characterCustomizationEngine_supportsAllBodyStructuresAndIndependentEdits() {
        val baseConfig = CharacterBuildConfig()
        val basePixels = CharacterCustomizationEngine.buildPixels(baseConfig)
        assertEquals(SkinPixelUtils.PIXEL_COUNT, basePixels.size)

        BodyStructure.entries.forEach { structure ->
            val px = CharacterCustomizationEngine.buildPixels(baseConfig.copy(bodyStructure = structure))
            assertEquals("Expected 4096 pixels for $structure", SkinPixelUtils.PIXEL_COUNT, px.size)
        }

        val differentHair = CharacterCustomizationEngine.buildPixels(
            baseConfig.copy(hairStyle = HairStyle.FLOWING_LONG)
        )
        assertFalse("Changing hairStyle should modify pixels", basePixels.contentEquals(differentHair))

        val differentTop = CharacterCustomizationEngine.buildPixels(
            baseConfig.copy(topStyle = ClothingTopStyle.ROYAL_COAT)
        )
        assertFalse("Changing topStyle should modify pixels", basePixels.contentEquals(differentTop))
    }

    @Test
    fun settingsRepository_persistsOverlayHudConfigAndControlLayouts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val customControls = listOf(
            ControlElementLayout("dpad", "MOVE", 0.18f, 0.68f, 80f),
            ControlElementLayout("jump", "CRIT", 0.82f, 0.72f, 60f)
        )
        val config = OverlayHudConfig(
            targetFps = 240,
            showChunkBorders = true,
            dynamicZoomEnabled = true,
            zoomMultiplier = 3.5f,
            thermalGuardEnabled = true,
            controlPreset = ControlLayoutPreset.PRO_PVP,
            controlElements = customControls
        )

        repo.saveOverlayConfig(config)
        val loaded = repo.settingsFlow.first().overlayConfig
        assertEquals(240, loaded.targetFps)
        assertTrue(loaded.showChunkBorders)
        assertTrue(loaded.dynamicZoomEnabled)
        assertEquals(3.5f, loaded.zoomMultiplier, 0.01f)
        assertTrue(loaded.thermalGuardEnabled)
        assertEquals(ControlLayoutPreset.PRO_PVP, loaded.controlPreset)
        assertEquals(2, loaded.controlElements.size)
        assertEquals("dpad", loaded.controlElements[0].id)
        assertEquals(0.18f, loaded.controlElements[0].xFraction, 0.001f)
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
