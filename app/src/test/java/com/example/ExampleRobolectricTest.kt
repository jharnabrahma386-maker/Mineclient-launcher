package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.BedrockAddonManager
import com.example.data.MinecraftIntegrationManager
import com.example.data.MinecraftSyncManager
import com.example.data.SettingsRepository
import com.example.data.SkinRepository
import com.example.domain.model.AddonStatusInfo
import com.example.domain.model.AnchorMode
import com.example.domain.model.ApplyTargetKind
import com.example.domain.model.AreaMeasurement
import com.example.domain.model.BlockPos
import com.example.domain.model.BlockSelectionState
import com.example.domain.model.BuildingPresetType
import com.example.domain.model.ControlElementLayout
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.CoordinateEngine
import com.example.domain.model.CrosshairStyle
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PlacementOrientation
import com.example.domain.model.SavedBuildingArea
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.model.ThemeMode
import com.example.domain.skin.BodyStructure
import com.example.domain.skin.CharacterBuildConfig
import com.example.domain.skin.CharacterCustomizationEngine
import com.example.domain.skin.ClothingTopStyle
import com.example.domain.skin.HairStyle
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.UnlimitedSkinGenerator
import com.example.ui.components.WorldChunkPreviewCard
import com.example.ui.screens.ClientAddonHubScreen
import com.example.ui.theme.BlockCraftTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
    fun chunkAndRegionMath_handlesPositiveNegativeAndFullWorldHeight() {
        val origin = BlockPos(0, -64, 0)
        assertEquals(0, origin.chunkX)
        assertEquals(0, origin.chunkZ)
        assertEquals(0, origin.localX)
        assertEquals(0, origin.regionX)
        assertEquals(384, BlockPos.WORLD_HEIGHT)
        assertEquals(-64, BlockPos.WORLD_MIN_Y)
        assertEquals(319, BlockPos.WORLD_MAX_Y)

        val negative = BlockPos(-1, 64, -17)
        assertEquals(-1, negative.chunkX)
        assertEquals(15, negative.localX)
        assertEquals(-2, negative.chunkZ)
        assertEquals(15, negative.localZ)
        assertEquals(-1, negative.regionX)
        assertEquals(-1, negative.regionZ)

        val macro = BlockPos(64, 120, 127)
        assertEquals(4, macro.chunkX)
        assertEquals(1, macro.regionX)
        assertEquals(0, macro.regionLocalChunkX)
        assertEquals(1, macro.regionZ)
        assertEquals(3, macro.regionLocalChunkZ)
    }

    @Test
    fun blockSelectionAndPresets_measureInclusivelyAcrossChunkBoundaries() {
        val p1 = BlockPos(-2, 60, -2)
        val p2 = BlockPos(17, 71, 65)
        val m = AreaMeasurement.fromCorners(p1, p2)
        assertEquals(20, m.widthX)
        assertEquals(68, m.lengthZ)
        assertEquals(12, m.heightY)
        assertEquals(1360L, m.horizontalArea)
        assertEquals(16320L, m.volume)
        // Chunks X: -1, 0, 1 (3); Chunks Z: -1, 0, 1, 2, 3, 4 (6) => 18 chunks
        assertEquals(18, m.chunksCovered)
        // Regions X: -1, 0 (2); Regions Z: -1, 0, 1 (3) => 6 regions
        assertEquals(6, m.regionsCovered)

        var st = BlockSelectionState(playerPos = BlockPos(10, 64, 10))
            .selectPosition1(p1)
            .selectPosition2(p2)
            .markArea()
        assertTrue(st.isMarked)
        st = st.clearSelection()
        assertEquals(null, st.measurement)
        st = st.undo()
        assertEquals(16320L, st.measurement?.totalSelectedBlocks)
        st = st.redo()
        assertEquals(null, st.measurement)

        assertEquals(9, BuildingPresetType.entries.size)
        assertEquals(4, BuildingPresetType.houseTemplates.size)
        val iron = st.applyPreset(BuildingPresetType.IRON_FARM)
        assertEquals(21, iron.measurement?.widthX)
        assertEquals(21, iron.measurement?.lengthZ)
        assertEquals(14, iron.measurement?.heightY)
    }

    @Test
    fun settingsRepository_persistsEcoModeTargetFpsCircularControlsAndAreas() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)

        assertEquals(
            listOf(60, 64, 75, 80, 90, 100, 110, 120, 150, 160, 250, 300),
            OverlayHudConfig.FPS_PRESETS
        )

        val defaultControls = OverlayHudConfig.defaultControlsForPreset(ControlLayoutPreset.DEFAULT_BEDROCK)
        assertEquals(12, defaultControls.size)
        assertEquals(1, defaultControls.count { it.id == "crouch_sneak" })

        val customControls = listOf(
            ControlElementLayout("forward", "FWD", "সামনে", 0.16f, 0.56f, 54f, supportsDoubleTap = true),
            ControlElementLayout("crouch_sneak", "CROUCH", "Sneak", 0.16f, 0.70f, 46f, isToggleable = true, supportsDoubleTap = true)
        )
        val config = OverlayHudConfig(
            ecoFriendlyMode = true,
            targetFps = 160,
            showChunkBorders = true,
            showRegionGrid64 = true,
            showBlockGrid1x1 = true,
            customControlsEnabled = true,
            replaceDefaultButtons = true,
            showCrosshair = true,
            crosshairStyle = CrosshairStyle.PVP_CROSS,
            controlPreset = ControlLayoutPreset.PVP_COMBAT,
            controlElements = customControls
        )

        repo.saveOverlayConfig(config)
        val loaded = repo.settingsFlow.first().overlayConfig
        assertTrue(loaded.ecoFriendlyMode)
        assertEquals(160, loaded.targetFps)
        assertTrue(loaded.showChunkBorders)
        assertTrue(loaded.showRegionGrid64)
        assertTrue(loaded.showBlockGrid1x1)
        assertTrue(loaded.customControlsEnabled)
        assertTrue(loaded.replaceDefaultButtons)
        assertTrue(loaded.showCrosshair)
        assertEquals(CrosshairStyle.PVP_CROSS, loaded.crosshairStyle)
        assertEquals(ControlLayoutPreset.PVP_COMBAT, loaded.controlPreset)
        assertEquals(2, loaded.controlElements.size)

        val area = SavedBuildingArea(
            id = "a1",
            name = "Starter House",
            presetType = BuildingPresetType.SMALL_STARTER_HOUSE,
            pos1 = BlockPos(0, 64, 0),
            pos2 = BlockPos(7, 68, 7)
        )
        repo.saveBuildingAreas(listOf(area))
        val loadedAreas = repo.settingsFlow.first().savedBuildingAreas
        assertEquals(1, loadedAreas.size)
        assertEquals("Starter House", loadedAreas[0].name)
    }

    @Test
    fun bedrockAddonManager_buildsAndValidates12666McAddon() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BedrockAddonManager(context)
        val outDir = File(context.filesDir, "test_addons")
        val file = manager.buildMcAddonFile(
            overlayConfig = OverlayHudConfig(showChunkBorders = true, ecoFriendlyMode = true),
            selectionColorHex = 0xFF29B6F6.toInt(),
            selectionTransparency = 0.35f,
            savedAreas = listOf(
                SavedBuildingArea("s1", "Base", BuildingPresetType.COMPACT_MODERN_HOUSE, BlockPos(0, 64, 0), BlockPos(9, 69, 9))
            ),
            outputDir = outDir
        ).getOrThrow()

        assertTrue(file.exists())
        val report = manager.validateAddonArchive(file)
        assertTrue("Expected valid 1.26.66 .mcaddon: ${report.summary}", report.isValid)
        assertEquals("1.26.66", report.minEngineVersion)
        assertTrue(SkinPresets.supportedMinecraftVersions.any { it.versionName == "1.26.66" })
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

        repo.saveGamerProfile(
            email = "blockcrafter@example.com",
            gamertag = "EmeraldProYT",
            xboxLinkedGamertag = "EmeraldProYT",
            linkWithXbox = true
        )
        val linked = repo.settingsFlow.first()
        assertEquals("EmeraldProYT", linked.gamerTag)
        assertEquals("EmeraldProYT", linked.xboxLinkedGamertag)
        assertTrue(linked.isXboxGamertagLinked)

        repo.signOutGamerProfile()
        val signedOut = repo.settingsFlow.first()
        assertTrue(!signedOut.isProfileConnected)
        assertTrue(!signedOut.isXboxGamertagLinked)
    }

    @Test
    fun syncManager_updatesSingleMaintainedPackWithStableUuidsAndNoDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sync = MinecraftSyncManager(context)
        val exportsDir = File(context.filesDir, "test_maintained_pack").apply { deleteRecursively(); mkdirs() }
        val px = SkinPresets.generateDefaultAdventurerPixels(SkinModelType.CLASSIC)

        val skinA = SavedSkin("skin_alpha", "Alpha Knight", "alpha.png", SkinModelType.CLASSIC, SkinSource.CUSTOM)
        val first = sync.buildOrUpdateBedrockSkinPack(skinA, px, exportsDir, "1.26.66.01").getOrThrow()
        assertTrue(first.validation.isValid)
        assertEquals(1, first.validation.skinCount)
        assertEquals("1.26.66", first.validation.minEngineVersion)
        assertFalse(first.validation.headerUuid == first.validation.moduleUuid)

        // Re-exporting same skin updates in place with identical UUIDs and zero duplicates
        val second = sync.buildOrUpdateBedrockSkinPack(
            skinA.copy(name = "Alpha Knight v2"),
            px,
            exportsDir,
            "1.27.2"
        ).getOrThrow()
        assertTrue(second.updatedInPlace)
        assertTrue(second.validation.isValid)
        assertEquals(1, second.validation.skinCount)
        assertEquals(first.validation.headerUuid, second.validation.headerUuid)
        assertEquals(first.validation.moduleUuid, second.validation.moduleUuid)
        assertEquals("1.27.2", second.validation.minEngineVersion)

        // Exporting a second skin adds to the same pack
        val skinB = SavedSkin("skin_beta", "Beta Ranger", "beta.png", SkinModelType.SLIM, SkinSource.CUSTOM)
        val third = sync.buildOrUpdateBedrockSkinPack(skinB, px, exportsDir, null).getOrThrow()
        assertFalse(third.updatedInPlace)
        assertTrue(third.validation.isValid)
        assertEquals(2, third.validation.skinCount)
        assertEquals("1.16.0", third.validation.minEngineVersion)

        ZipFile(third.mcPackFile).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            assertTrue("texts/languages.json" in names)
            assertTrue("texts/en_US.lang" in names)
            assertTrue("manifest.json" in names)
            assertTrue("skins.json" in names)
        }
    }

    @Test
    fun syncManager_clearsOnlyAllowedCachesAndPreservesWorldsAndPacks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sync = MinecraftSyncManager(context)
        val fakeRoot = File(context.filesDir, "fake_mojang").apply { deleteRecursively(); mkdirs() }

        val staleSkinCache = File(fakeRoot, "cache/skin_cache/old.bin").apply { parentFile?.mkdirs(); writeText("stale") }
        val staleMarket = File(fakeRoot, "cache/marketplace/img.tmp").apply { parentFile?.mkdirs(); writeText("stale") }
        val worldFile = File(fakeRoot, "minecraftWorlds/my_world/level.dat").apply { parentFile?.mkdirs(); writeText("world") }
        val userPack = File(fakeRoot, "skin_packs/BlockCraft_Skins/manifest.json").apply { parentFile?.mkdirs(); writeText("pack") }
        val resPack = File(fakeRoot, "resource_packs/my_rp/manifest.json").apply { parentFile?.mkdirs(); writeText("rp") }
        val behPack = File(fakeRoot, "behavior_packs/my_bp/manifest.json").apply { parentFile?.mkdirs(); writeText("bp") }

        val res = sync.clearStaleGameCaches(
            preservedSkinCountProvider = { 5 },
            customRootsOverride = listOf(fakeRoot)
        )
        assertTrue(res.deletedEntries >= 2)
        assertEquals(5, res.preservedSkinCount)
        assertFalse(staleSkinCache.exists())
        assertFalse(staleMarket.exists())
        assertTrue(worldFile.exists())
        assertTrue(userPack.exists())
        assertTrue(resPack.exists())
        assertTrue(behPack.exists())
    }

    @Test
    fun syncManager_syncsGamertagToBedrockAndJavaConfigsAndUsesExactXboxUrl() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sync = MinecraftSyncManager(context)
        val fakeBedrock = File(context.filesDir, "fake_bedrock").apply { deleteRecursively(); mkdirs() }
        val fakeJava = File(context.filesDir, "fake_java").apply { deleteRecursively(); mkdirs() }
        File(fakeBedrock, "options.txt").writeText("gfx_vsync:1\nmp_username:OldName\n")

        val res = sync.syncGamertagToGameConfigs(
            gamertag = "EmeraldKing",
            email = "player@example.com",
            xboxLinkedGamertag = "EmeraldKing",
            bedrockRootsOverride = listOf(fakeBedrock),
            javaRootsOverride = listOf(fakeJava)
        )
        assertTrue(res.bedrockUpdatedDirectly)
        assertTrue(res.javaUpdatedDirectly)

        val optionsText = File(fakeBedrock, "options.txt").readText()
        assertTrue(optionsText.contains("gfx_vsync:1"))
        assertTrue(optionsText.contains("mp_username:EmeraldKing"))
        assertFalse(optionsText.contains("mp_username:OldName"))

        val javaProfile = File(fakeJava, "launcher_profiles.json").readText()
        assertTrue(javaProfile.contains("\"displayName\": \"EmeraldKing\""))
        assertEquals("https://social.xbox.com/changegamertag", MinecraftSyncManager.XBOX_CHANGE_GAMERTAG_URL)
    }

    @Test
    fun chunkSelection_lockGuardsMutationsAndReselectStartsFromPlayerPos() {
        val base = BlockSelectionState(playerPos = BlockPos(5, 70, -10))
            .selectPosition1(BlockPos(0, 64, 0))
            .selectPosition2(BlockPos(15, 75, 15))
        assertEquals(0xFF00E5FF.toInt(), base.selectionColorHex)

        val locked = base.toggleLock()
        assertTrue(locked.isLocked)
        assertEquals(base.pos1, locked.selectPosition1(BlockPos(99, 99, 99)).pos1)
        assertEquals(base.pos2, locked.selectPosition2(BlockPos(99, 99, 99)).pos2)
        assertEquals(base.pos1, locked.clearSelection().pos1)
        assertEquals(base.pos1, locked.reselect().pos1)
        assertEquals(base.pos1, locked.resetSelection().pos1)

        val unlocked = locked.toggleLock()
        assertFalse(unlocked.isLocked)
        val reselected = unlocked.reselect()
        assertEquals(BlockPos(5, 70, -10), reselected.pos1)
        assertEquals(null, reselected.pos2)
        assertFalse(reselected.isAreaSelected)
    }

    @Test
    fun upgradedMcAddon_containsStableServerUiPerAxisColorsAndUniqueV4Uuids() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BedrockAddonManager(context)
        val outDir = File(context.filesDir, "test_addons_v110").apply { deleteRecursively(); mkdirs() }
        val cfg = OverlayHudConfig(
            showChunkBorders = true,
            showChunkEdgeX = true,
            showChunkEdgeZ = true,
            showChunkHeightY = true,
            show3DChunkGrid = true,
            realTimeChunkUpdates = true,
            chunkYMin = -32,
            chunkYMax = 128,
            ecoFriendlyMode = true
        )
        // Verify default axis colors
        assertEquals(0xFF00E676.toInt(), cfg.chunkBorderColorHex) // X = Neon Green
        assertEquals(0xFFFF1744.toInt(), cfg.chunkEdgeZColorHex)  // Z = Bright Red
        assertEquals(0xFFFFEA00.toInt(), cfg.chunkEdgeYColorHex)  // Y = Yellow

        val file = manager.buildMcAddonFile(
            overlayConfig = cfg,
            selectionColorHex = 0xFF00E5FF.toInt(),
            selectionTransparency = 0.35f,
            savedAreas = emptyList(),
            outputDir = outDir
        ).getOrThrow()

        val report = manager.validateAddonArchive(file)
        assertTrue("Expected valid upgraded .mcaddon: ${report.summary}", report.isValid)

        ZipFile(file).use { zip ->
            val bpManifest = zip.getInputStream(zip.getEntry("behavior_pack/manifest.json")).bufferedReader().readText()
            val rpManifest = zip.getInputStream(zip.getEntry("resource_pack/manifest.json")).bufferedReader().readText()
            val mainJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/main.js")).bufferedReader().readText()
            val configJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/config.js")).bufferedReader().readText()

            assertTrue(bpManifest.contains("\"@minecraft/server\""))
            assertTrue(bpManifest.contains("\"1.17.0\""))
            assertTrue(bpManifest.contains("\"@minecraft/server-ui\""))
            assertTrue(bpManifest.contains("\"1.3.0\""))

            assertTrue(mainJs.contains("ActionFormData"))
            assertTrue(mainJs.contains("ModalFormData"))
            assertTrue(mainJs.contains("getBlockFromViewDirection"))
            assertTrue(mainJs.contains("playerInteractWithBlock"))
            assertTrue(mainJs.contains("Chunk Borders ON/OFF"))
            assertTrue(mainJs.contains("Chunk Edge X (East-West)"))
            assertTrue(mainJs.contains("Chunk Edge Z (North-South)"))
            assertTrue(mainJs.contains("Chunk Height / Y Pillars"))
            assertTrue(mainJs.contains("3D Chunk Grid Layers"))
            assertTrue(mainJs.contains("Real-Time Updates"))
            assertTrue(mainJs.contains("Show Selected Area"))
            assertTrue(mainJs.contains("Show Chunk Coordinates HUD"))
            assertTrue(mainJs.contains("Performance Mode (Throttle)"))
            assertTrue(mainJs.contains("Set Point A (Camera Raycast)"))
            assertTrue(mainJs.contains("Set Point B (Camera Raycast)"))
            assertTrue(mainJs.contains("spawnUnitLineX"))
            assertTrue(mainJs.contains("spawnUnitLineZ"))
            assertTrue(mainJs.contains("spawnUnitColumnY"))
            assertTrue(mainJs.contains("bx + 0.5"))

            val chunkParticle = zip.getInputStream(zip.getEntry("resource_pack/particles/chunk_border.particle.json")).bufferedReader().readText()
            val selParticle = zip.getInputStream(zip.getEntry("resource_pack/particles/selection_box.particle.json")).bufferedReader().readText()
            assertTrue(chunkParticle.contains("[0.5, 0.5]"))
            assertTrue(selParticle.contains("[0.5, 0.5]"))
            assertTrue(chunkParticle.contains("block_unit_frame"))
            assertTrue(selParticle.contains("block_unit_frame"))

            assertTrue(configJs.contains("showChunkEdgeX"))
            assertTrue(configJs.contains("showChunkEdgeZ"))
            assertTrue(configJs.contains("showChunkHeightY"))
            assertTrue(configJs.contains("show3DChunkGrid"))
            assertTrue(configJs.contains("realTimeChunkUpdates"))
            assertTrue(configJs.contains("-32"))
            assertTrue(configJs.contains("128"))
            assertTrue(configJs.contains("chunkEdgeZColorRgba"))
            assertTrue(configJs.contains("chunkEdgeYColorRgba"))

            val uuidRegex = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
            val bpUuids = uuidRegex.findAll(bpManifest).map { it.value }.toList()
            val rpUuids = uuidRegex.findAll(rpManifest).map { it.value }.toList()
            assertTrue("Expected valid v4 UUIDs in BP manifest", bpUuids.size >= 3)
            assertTrue("Expected valid v4 UUIDs in RP manifest", rpUuids.size >= 2)
        }
    }

    @Test
    fun settingsRepository_persistsPerAxisChunkBorderConfig() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val cfg = OverlayHudConfig(
            showChunkBorders = true,
            showChunkEdgeX = false,
            showChunkEdgeZ = true,
            showChunkHeightY = false,
            show3DChunkGrid = false,
            realTimeChunkUpdates = false,
            chunkYMin = -16,
            chunkYMax = 192,
            chunkEdgeZColorHex = 0xFFFF9100.toInt(),
            chunkEdgeYColorHex = 0xFFFFFFFF.toInt()
        )
        repo.saveOverlayConfig(cfg)
        val loaded = repo.settingsFlow.first().overlayConfig
        assertFalse(loaded.showChunkEdgeX)
        assertTrue(loaded.showChunkEdgeZ)
        assertFalse(loaded.showChunkHeightY)
        assertFalse(loaded.show3DChunkGrid)
        assertFalse(loaded.realTimeChunkUpdates)
        assertEquals(-16, loaded.chunkYMin)
        assertEquals(192, loaded.chunkYMax)
        assertEquals(0xFFFF9100.toInt(), loaded.chunkEdgeZColorHex)
        assertEquals(0xFFFFFFFF.toInt(), loaded.chunkEdgeYColorHex)
    }

    @Test
    fun testA_houseTemplatesHaveRealisticDimensionsAndFarmsArePreserved() {
        val houses = BuildingPresetType.houseTemplates
        assertEquals(4, houses.size)

        assertEquals(Triple(8, 8, 5), Triple(BuildingPresetType.SMALL_STARTER_HOUSE.defaultWidthX, BuildingPresetType.SMALL_STARTER_HOUSE.defaultLengthZ, BuildingPresetType.SMALL_STARTER_HOUSE.defaultHeightY))
        assertEquals(320L, BuildingPresetType.SMALL_STARTER_HOUSE.defaultBlockCount)

        assertEquals(Triple(10, 10, 6), Triple(BuildingPresetType.COMPACT_MODERN_HOUSE.defaultWidthX, BuildingPresetType.COMPACT_MODERN_HOUSE.defaultLengthZ, BuildingPresetType.COMPACT_MODERN_HOUSE.defaultHeightY))
        assertEquals(600L, BuildingPresetType.COMPACT_MODERN_HOUSE.defaultBlockCount)

        assertEquals(Triple(12, 12, 8), Triple(BuildingPresetType.MEDIUM_MODERN_HOUSE.defaultWidthX, BuildingPresetType.MEDIUM_MODERN_HOUSE.defaultLengthZ, BuildingPresetType.MEDIUM_MODERN_HOUSE.defaultHeightY))
        assertEquals(1152L, BuildingPresetType.MEDIUM_MODERN_HOUSE.defaultBlockCount)

        assertEquals(Triple(12, 12, 9), Triple(BuildingPresetType.LARGE_COMPACT_HOUSE.defaultWidthX, BuildingPresetType.LARGE_COMPACT_HOUSE.defaultLengthZ, BuildingPresetType.LARGE_COMPACT_HOUSE.defaultHeightY))
        assertEquals(1296L, BuildingPresetType.LARGE_COMPACT_HOUSE.defaultBlockCount)

        // Ensure NONE of the House templates are forced to 16x16
        assertTrue(houses.none { it.defaultWidthX == 16 && it.defaultLengthZ == 16 })

        // Verify all Farm templates remain completely unchanged
        assertEquals(Triple(9, 9, 28), Triple(BuildingPresetType.ZOMBIE_FARM.defaultWidthX, BuildingPresetType.ZOMBIE_FARM.defaultLengthZ, BuildingPresetType.ZOMBIE_FARM.defaultHeightY))
        assertEquals(Triple(12, 10, 6), Triple(BuildingPresetType.COW_FARM.defaultWidthX, BuildingPresetType.COW_FARM.defaultLengthZ, BuildingPresetType.COW_FARM.defaultHeightY))
        assertEquals(Triple(21, 21, 14), Triple(BuildingPresetType.IRON_FARM.defaultWidthX, BuildingPresetType.IRON_FARM.defaultLengthZ, BuildingPresetType.IRON_FARM.defaultHeightY))
        assertEquals(Triple(16, 16, 4), Triple(BuildingPresetType.CROP_FARM.defaultWidthX, BuildingPresetType.CROP_FARM.defaultLengthZ, BuildingPresetType.CROP_FARM.defaultHeightY))
        assertEquals(Triple(32, 32, 16), Triple(BuildingPresetType.CUSTOM.defaultWidthX, BuildingPresetType.CUSTOM.defaultLengthZ, BuildingPresetType.CUSTOM.defaultHeightY))
    }

    @Test
    fun testB_saveDoesNotApplyAndApplyDoesNotSaveDuplicateRecords() {
        val initialPos1 = BlockPos(100, 64, 100)
        val initialPos2 = BlockPos(104, 67, 104)
        val initial = BlockSelectionState(
            playerPos = BlockPos(20, 70, -10),
            pos1 = initialPos1,
            pos2 = initialPos2,
            isAreaSelected = true,
            isMarked = true,
            selectionColorHex = 0xFF00E5FF.toInt()
        )

        // SAVE preset must NOT touch active pos1/pos2/selection/undo/color
        val afterSaveOnly = initial.savePresetWithoutApplying(
            name = "My Starter House",
            preset = BuildingPresetType.SMALL_STARTER_HOUSE
        )
        assertEquals(initialPos1, afterSaveOnly.pos1)
        assertEquals(initialPos2, afterSaveOnly.pos2)
        assertEquals(initial.selectionColorHex, afterSaveOnly.selectionColorHex)
        assertEquals(initial.undoStack, afterSaveOnly.undoStack)
        assertEquals(1, afterSaveOnly.savedAreas.size)
        val savedMeasurement = afterSaveOnly.savedAreas.first().measure()
        assertEquals(8, savedMeasurement.widthX)
        assertEquals(8, savedMeasurement.lengthZ)
        assertEquals(5, savedMeasurement.heightY)
        assertEquals(320L, savedMeasurement.volume)

        // APPLY preset must update active selection & NEVER create or duplicate savedAreas
        val afterApplyPreset = afterSaveOnly.applyPreset(BuildingPresetType.MEDIUM_MODERN_HOUSE)
        assertEquals(1, afterApplyPreset.savedAreas.size)
        assertEquals(12, afterApplyPreset.measurement?.widthX)
        assertEquals(12, afterApplyPreset.measurement?.lengthZ)
        assertEquals(8, afterApplyPreset.measurement?.heightY)
        assertEquals(1152L, afterApplyPreset.measurement?.volume)

        // APPLY saved area must restore saved pos1/pos2 & NEVER duplicate savedAreas
        val savedItem = afterApplyPreset.savedAreas.first()
        val afterApplySaved = afterApplyPreset.applySavedArea(savedItem)
        assertEquals(1, afterApplySaved.savedAreas.size)
        assertEquals(savedItem.pos1, afterApplySaved.pos1)
        assertEquals(savedItem.pos2, afterApplySaved.pos2)
        assertEquals(320L, afterApplySaved.measurement?.volume)
    }

    @Test
    fun testC_mcAddonBundlesRichSavedAreaMetadataAndLegacyHouseDecodeWorks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val manager = BedrockAddonManager(context)

        val areas = listOf(
            SavedBuildingArea(
                id = "house_small_1",
                name = "Small Starter House",
                presetType = BuildingPresetType.SMALL_STARTER_HOUSE,
                pos1 = BlockPos(10, 64, 20),
                pos2 = BlockPos(17, 68, 27)
            ),
            SavedBuildingArea(
                id = "house_large_1",
                name = "Large Compact House",
                presetType = BuildingPresetType.LARGE_COMPACT_HOUSE,
                pos1 = BlockPos(30, 64, 40),
                pos2 = BlockPos(41, 72, 51)
            )
        )
        repo.saveBuildingAreas(areas)

        // Re-read using fresh repository instance to verify persistence across reloads
        val reloaded = SettingsRepository(context).settingsFlow.first().savedBuildingAreas
        assertEquals(2, reloaded.size)
        assertEquals(320L, reloaded[0].measure().volume)
        assertEquals(1296L, reloaded[1].measure().volume)

        val outDir = File(context.filesDir, "test_areas_sync").apply { deleteRecursively(); mkdirs() }
        val file = manager.buildMcAddonFile(
            overlayConfig = OverlayHudConfig(showChunkBorders = true),
            selectionColorHex = 0xFF00E5FF.toInt(),
            selectionTransparency = 0.35f,
            savedAreas = reloaded,
            outputDir = outDir
        ).getOrThrow()

        ZipFile(file).use { zip ->
            val configJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/config.js")).bufferedReader().readText()
            assertTrue(configJs.contains("\"id\":\"house_small_1\""))
            assertTrue(configJs.contains("\"name\":\"Small Starter House\""))
            assertTrue(configJs.contains("\"blockCount\":320"))
            assertTrue(configJs.contains("\"name\":\"Large Compact House\""))
            assertTrue(configJs.contains("\"blockCount\":1296"))

            val mainJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/main.js")).bufferedReader().readText()
            assertTrue(mainJs.contains("normalizeSavedArea"))
            assertTrue(mainJs.contains("openSavedAreaDetailMenu"))
            assertTrue(mainJs.contains("Apply at Saved Coordinates"))
            assertTrue(mainJs.contains("Apply at My Position"))
            assertTrue(mainJs.contains("return await openMainMenu(player)"))
            assertFalse(mainJs.uppercase().contains("BACK TO ANDROID APP"))
        }
    }

    @Test
    fun testD_applyAtMyPositionSavedPositionNegativeChunksAndManualCoordsWorkAccurately() {
        // Negative chunk floor division boundary checks: -1 & -16 => chunk -1 (-16..-1); -17 => chunk -2 (-32..-17)
        assertEquals(-1, CoordinateEngine.floorDivChunk(-1))
        assertEquals(-1, CoordinateEngine.floorDivChunk(-16))
        assertEquals(-16, CoordinateEngine.chunkMinBlock(-1))
        assertEquals(-1, CoordinateEngine.chunkMaxBlock(-1))
        assertEquals(-2, CoordinateEngine.floorDivChunk(-17))
        assertEquals(-32, CoordinateEngine.chunkMinBlock(-2))
        assertEquals(-17, CoordinateEngine.chunkMaxBlock(-2))

        // Case 1 & 2: 8x8x5 & 12x12x8 at player feet ground level vs Chunk Corner Anchor on negative coords
        val negPlayer = BlockPos(-1, 68, -17)
        val feetState = BlockSelectionState(
            playerPos = negPlayer,
            anchorMode = AnchorMode.PLAYER_FEET,
            orientation = PlacementOrientation.NORTH_EAST
        ).applyPreset(BuildingPresetType.SMALL_STARTER_HOUSE) // 8x8x5
        assertEquals(ApplyTargetKind.MY_POSITION, feetState.activeApplyTargetKind)
        assertEquals(BlockPos(-1, 68, -17), feetState.pos1)
        assertEquals(BlockPos(6, 72, -10), feetState.pos2)
        assertEquals(8, feetState.measurement?.widthX)
        assertEquals(8, feetState.measurement?.lengthZ)
        assertEquals(5, feetState.measurement?.heightY)
        assertEquals(320L, feetState.measurement?.volume)

        // Chunk Corner Anchor aligns base X/Z to min block of chunk(-1, -2) => (-16, 68, -32) while keeping ground Y = 68
        val cornerState = feetState.copy(anchorMode = AnchorMode.CHUNK_CORNER)
            .applyPreset(BuildingPresetType.MEDIUM_MODERN_HOUSE) // 12x12x8
        assertEquals(BlockPos(-16, 68, -32), cornerState.pos1)
        assertEquals(BlockPos(-5, 75, -21), cornerState.pos2)
        assertEquals(1, cornerState.measurement?.chunksCovered)
        assertEquals(1152L, cornerState.measurement?.volume)

        // Orientation check: SOUTH_WEST (-X, -Z) extends backward accurately
        val oriented = feetState.copy(anchorMode = AnchorMode.PLAYER_FEET, orientation = PlacementOrientation.SOUTH_WEST)
            .applyPreset(BuildingPresetType.SMALL_STARTER_HOUSE)
        assertEquals(BlockPos(-1, 68, -17), oriented.pos1)
        assertEquals(BlockPos(-8, 72, -24), oriented.pos2)
        assertEquals(8, oriented.measurement?.widthX)
        assertEquals(8, oriented.measurement?.lengthZ)

        // Case 3: 18x18x9 spans multiple chunks; NEVER crops/shrinks even when Single Chunk Mode is enabled
        val multiChunk = BlockSelectionState(
            playerPos = BlockPos(0, 64, 0),
            singleChunkMode = true
        ).applyPreset(BuildingPresetType.CUSTOM, widthX = 18, lengthZ = 18, heightY = 9)
        assertEquals(18, multiChunk.measurement?.widthX)
        assertEquals(18, multiChunk.measurement?.lengthZ)
        assertEquals(9, multiChunk.measurement?.heightY)
        assertEquals(2916L, multiChunk.measurement?.volume)
        assertEquals(4, multiChunk.measurement?.chunksCovered)
        assertTrue(multiChunk.singleChunkWarning?.contains("4 Chunks") == true)

        // Case 7 & 8: Apply at Saved Position vs Apply at My Position
        val savedArea = SavedBuildingArea(
            id = "saved_house_1",
            name = "Hilltop Cottage",
            presetType = BuildingPresetType.SMALL_STARTER_HOUSE,
            pos1 = BlockPos(240, 72, -110),
            pos2 = BlockPos(247, 76, -103),
            anchorMode = AnchorMode.PLAYER_FEET,
            orientation = PlacementOrientation.NORTH_EAST
        )
        val movedPlayer = multiChunk.copy(playerPos = BlockPos(900, 65, 900))
        val appliedAtSaved = movedPlayer.applySavedArea(savedArea)
        assertEquals(ApplyTargetKind.SAVED_POSITION, appliedAtSaved.activeApplyTargetKind)
        assertEquals(BlockPos(240, 72, -110), appliedAtSaved.pos1)
        assertEquals(BlockPos(247, 76, -103), appliedAtSaved.pos2)

        val appliedAtMine = appliedAtSaved.applySavedAreaAtMyPosition(savedArea, AnchorMode.PLAYER_FEET, PlacementOrientation.NORTH_EAST)
        assertEquals(ApplyTargetKind.MY_POSITION, appliedAtMine.activeApplyTargetKind)
        assertEquals(BlockPos(900, 65, 900), appliedAtMine.pos1)
        assertEquals(BlockPos(907, 69, 907), appliedAtMine.pos2)

        // Case 16: Manual Start/End coordinates update dimensions, block count & chunks accurately
        val manual = appliedAtMine.setManualCoordinates(BlockPos(-16, 60, -16), BlockPos(1, 68, 1))
        assertEquals(18, manual.measurement?.widthX)
        assertEquals(18, manual.measurement?.lengthZ)
        assertEquals(9, manual.measurement?.heightY)
        assertEquals(2916L, manual.measurement?.volume)
        assertEquals(4, manual.measurement?.chunksCovered)
    }

    @Test
    fun testE_mcAddonContainsBlockUnitTextureAndPlacementControls() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BedrockAddonManager(context)
        val outDir = File(context.filesDir, "test_1x1_lattice").apply { deleteRecursively(); mkdirs() }
        val area = SavedBuildingArea(
            id = "modern_1",
            name = "Modern Home",
            presetType = BuildingPresetType.MEDIUM_MODERN_HOUSE,
            pos1 = BlockPos(-16, 64, -16),
            pos2 = BlockPos(-5, 71, -5),
            anchorMode = AnchorMode.CHUNK_CORNER,
            orientation = PlacementOrientation.NORTH_EAST,
            singleChunkMode = false
        )
        val file = manager.buildMcAddonFile(
            overlayConfig = OverlayHudConfig(showChunkBorders = true),
            selectionColorHex = 0xFF00E5FF.toInt(),
            selectionTransparency = 0.35f,
            savedAreas = listOf(area),
            outputDir = outDir
        ).getOrThrow()

        val report = manager.validateAddonArchive(file)
        assertTrue("Expected valid archive with 1x1x1 texture: ${report.summary}", report.isValid)

        ZipFile(file).use { zip ->
            val texEntry = zip.getEntry("resource_pack/textures/particle/block_unit_frame.png")
            assertTrue(texEntry != null)
            val texBmp = BitmapFactory.decodeStream(zip.getInputStream(texEntry))
            assertTrue(texBmp != null && texBmp.width == 16 && texBmp.height == 16)
            texBmp?.recycle()

            val configJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/config.js")).bufferedReader().readText()
            assertTrue(configJs.contains("\"anchorMode\":\"CHUNK_CORNER\""))
            assertTrue(configJs.contains("\"orientation\":\"NORTH_EAST\""))

            val mainJs = zip.getInputStream(zip.getEntry("behavior_pack/scripts/main.js")).bufferedReader().readText()
            assertTrue(mainJs.contains("computeTargetBox"))
            assertTrue(mainJs.contains("getPlayerFeetPos"))
            assertTrue(mainJs.contains("checkSingleChunkWarning"))
            assertTrue(mainJs.contains("Anchor, Orientation & Single Chunk"))
            assertTrue(mainJs.contains("Manual Start / End Coordinates (X,Y,Z)"))
        }
    }

    @Test
    fun worldChunkPreviewCard_handlesZeroBoundsSafely() {
        val extremeOverlay = OverlayHudConfig(
            showChunkBorders = true,
            showChunkEdgeX = true,
            showChunkEdgeZ = true,
            showChunkHeightY = true,
            showRegionGrid64 = true,
            showBlockGrid1x1 = true,
            showCoordinatesHud = true,
            borderThicknessDp = Float.NaN
        )
        val extremeSelection = BlockSelectionState(
            playerPos = BlockPos(-30_000_000, -64, 30_000_000),
            pos1 = BlockPos(-30_000_000, -64, 29_999_990),
            pos2 = BlockPos(-29_999_985, -56, 30_000_000),
            isVisible = true,
            isMarked = true,
            selectionTransparency = Float.POSITIVE_INFINITY
        )

        composeTestRule.setContent {
            BlockCraftTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.size(0.dp)) {
                    WorldChunkPreviewCard(
                        overlayConfig = extremeOverlay,
                        selection = extremeSelection,
                        onStepPlayer = { _, _, _ -> },
                        onTapBlock = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun worldChunkPreviewCard_handlesCompactLandscapeExtremeAndZoomedGridSafely() {
        val extremeOverlay = OverlayHudConfig(
            showChunkBorders = true,
            showChunkEdgeX = true,
            showChunkEdgeZ = true,
            showChunkHeightY = true,
            showRegionGrid64 = true,
            showBlockGrid1x1 = true,
            showCoordinatesHud = true,
            borderThicknessDp = Float.NaN
        )
        val extremeSelection = BlockSelectionState(
            playerPos = BlockPos(-30_000_000, -64, 30_000_000),
            pos1 = BlockPos(-30_000_000, -64, 29_999_990),
            pos2 = BlockPos(-29_999_985, -56, 30_000_000),
            isVisible = true,
            isMarked = true,
            selectionTransparency = Float.POSITIVE_INFINITY
        )

        composeTestRule.setContent {
            BlockCraftTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.size(width = 240.dp, height = 180.dp)) {
                    WorldChunkPreviewCard(
                        overlayConfig = extremeOverlay,
                        selection = extremeSelection,
                        onStepPlayer = { _, _, _ -> },
                        onTapBlock = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_zoom_in_button").performClick()
        composeTestRule.onNodeWithTag("preview_zoom_in_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("world_chunk_preview_canvas").assertExists()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp")
    fun clientAddonHubScreen_rendersCompactLandscapeAndSwitchesTabs() {
        val overlay = OverlayHudConfig(
            showChunkBorders = true,
            showRegionGrid64 = true,
            showBlockGrid1x1 = true,
            showChunkHeightY = true
        )
        val selection = BlockSelectionState(
            playerPos = BlockPos(0, 64, 0)
        ).applyPreset(BuildingPresetType.SMALL_STARTER_HOUSE)

        composeTestRule.setContent {
            BlockCraftTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                    ClientAddonHubScreen(
                        overlayConfig = overlay,
                        selection = selection,
                        addonStatus = AddonStatusInfo(),
                        addonValidation = null,
                        isAddonExporting = false,
                        onUpdateOverlayConfig = {},
                        onInstallImportAddon = {},
                        onSaveAddonManual = {},
                        onCheckAddonStatus = {},
                        onConfirmAddonInstalled = {},
                        onStepPlayer = { _, _, _ -> },
                        onSetPlayerPos = { _, _, _ -> },
                        onSelectPos1 = {},
                        onSelectPos2 = {},
                        onSelect3DArea = {},
                        onMarkArea = {},
                        onToggleLock = {},
                        onReselect = {},
                        onClearSelection = {},
                        onUndoSelection = {},
                        onRedoSelection = {},
                        onShowSelection = {},
                        onHideSelection = {},
                        onResetSelection = {},
                        onUpdateSelectionColor = {},
                        onUpdateSelectionTransparency = {},
                        onApplyPreset = { _, _, _, _ -> },
                        onSaveArea = { _, _ -> },
                        onSavePresetArea = { _, _, _, _, _ -> },
                        onLoadArea = {},
                        onApplySavedAtMyPosition = {},
                        onSetAnchorMode = {},
                        onSetOrientation = {},
                        onSetSingleChunkMode = {},
                        onSetManualCoords = { _, _ -> },
                        onDeleteArea = {},
                        onShowCopiedToast = {},
                        onOpenOverlayTab = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("world_chunk_preview_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("install_import_addon_button").assertExists()

        composeTestRule.onNodeWithTag("addon_subtab_chunks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("addon_subtab_selection").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("addon_subtab_areas").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun clientAddonHubScreen_rendersCompactPortraitAndSwitchesTabs() {
        val overlay = OverlayHudConfig(
            showChunkBorders = true,
            showRegionGrid64 = true,
            showBlockGrid1x1 = true,
            showChunkHeightY = true
        )
        val selection = BlockSelectionState(
            playerPos = BlockPos(0, 64, 0)
        ).applyPreset(BuildingPresetType.SMALL_STARTER_HOUSE)

        composeTestRule.setContent {
            BlockCraftTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    ClientAddonHubScreen(
                        overlayConfig = overlay,
                        selection = selection,
                        addonStatus = AddonStatusInfo(),
                        addonValidation = null,
                        isAddonExporting = false,
                        onUpdateOverlayConfig = {},
                        onInstallImportAddon = {},
                        onSaveAddonManual = {},
                        onCheckAddonStatus = {},
                        onConfirmAddonInstalled = {},
                        onStepPlayer = { _, _, _ -> },
                        onSetPlayerPos = { _, _, _ -> },
                        onSelectPos1 = {},
                        onSelectPos2 = {},
                        onSelect3DArea = {},
                        onMarkArea = {},
                        onToggleLock = {},
                        onReselect = {},
                        onClearSelection = {},
                        onUndoSelection = {},
                        onRedoSelection = {},
                        onShowSelection = {},
                        onHideSelection = {},
                        onResetSelection = {},
                        onUpdateSelectionColor = {},
                        onUpdateSelectionTransparency = {},
                        onApplyPreset = { _, _, _, _ -> },
                        onSaveArea = { _, _ -> },
                        onSavePresetArea = { _, _, _, _, _ -> },
                        onLoadArea = {},
                        onApplySavedAtMyPosition = {},
                        onSetAnchorMode = {},
                        onSetOrientation = {},
                        onSetSingleChunkMode = {},
                        onSetManualCoords = { _, _ -> },
                        onDeleteArea = {},
                        onShowCopiedToast = {},
                        onOpenOverlayTab = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("world_chunk_preview_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("addon_subtab_chunks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("addon_subtab_selection").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("addon_subtab_areas").performClick()
        composeTestRule.waitForIdle()
    }
}
