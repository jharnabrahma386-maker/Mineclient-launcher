package com.example.domain.skin

import android.graphics.Color
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.LibrarySkinItem
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType

enum class WardrobeCategory(val label: String) {
    CLOTHES("Clothes"),
    HAIRSTYLES("Hairstyles"),
    FACES("Faces"),
    ACCESSORIES("Accessories")
}

data class WardrobeItem(
    val id: String,
    val name: String,
    val category: WardrobeCategory,
    val previewColor: Int,
    val applyToSkin: (IntArray, SkinModelType) -> IntArray
)

data class SkinPaletteSpec(
    val skinTone: Int,
    val skinShade: Int,
    val hair: Int,
    val hairHighlight: Int,
    val eye: Int,
    val shirt: Int,
    val shirtAccent: Int,
    val pants: Int,
    val shoes: Int,
    val overlayAccent: Int = Color.TRANSPARENT,
    val pattern: Int = 0
)

object SkinPresets {

    val supportedMinecraftVersions: List<MinecraftVersionInfo> = listOf(
        // Target Installed Official Release (v1.26.66) + Dec 2026 Releases
        MinecraftVersionInfo(
            "ver_1_26_66",
            "1.26.66",
            "Installed Official • Add-on Ready",
            MinecraftVersionTrack.OFFICIAL,
            "Dec 2026",
            "Primary target version for BlockCraft Builder Tools .mcaddon & .mcpack skins"
        ),
        MinecraftVersionInfo(
            "ver_1_26_70",
            "1.26.70",
            "Winter Drop II • Official",
            MinecraftVersionTrack.OFFICIAL,
            "Dec 2026",
            "Latest December 2026 Official Bedrock release • Full .mcpack & HD skin support"
        ),
        MinecraftVersionInfo(
            "ver_1_26_60",
            "1.26.60",
            "Holiday Drop Patch • Official",
            MinecraftVersionTrack.OFFICIAL,
            "Dec 2026",
            "December 2026 Official release • Dressing Room & Vibrant Visuals ready"
        ),
        MinecraftVersionInfo(
            "ver_1_26_50",
            "1.26.50",
            "Frost & Copper Update",
            MinecraftVersionTrack.OFFICIAL,
            "Nov 2026",
            "Official release • Classic & Slim 64x64 / 128x128 supported"
        ),
        MinecraftVersionInfo(
            "ver_1_26_40",
            "1.26.40",
            "Deep Caverns Update",
            MinecraftVersionTrack.OFFICIAL,
            "Oct 2026",
            "Official release • Full custom skin pack import support"
        ),
        MinecraftVersionInfo(
            "ver_1_26_20",
            "1.26.20",
            "Vibrant Visuals Update",
            MinecraftVersionTrack.OFFICIAL,
            "Aug 2026",
            "Major official release • Lighting & PBR material compatibility"
        ),
        MinecraftVersionInfo(
            "ver_1_26_0",
            "1.26.0",
            "Chase the Skies & Beyond",
            MinecraftVersionTrack.OFFICIAL,
            "Jun 2026",
            "Major 1.26 official Bedrock release"
        ),
        MinecraftVersionInfo(
            "ver_1_21_60",
            "1.21.60",
            "The Garden Awakens",
            MinecraftVersionTrack.OFFICIAL,
            "2025",
            "Legacy 1.21 official Bedrock release"
        ),
        MinecraftVersionInfo(
            "ver_1_20_80",
            "1.20.80",
            "Armored Paws",
            MinecraftVersionTrack.OFFICIAL,
            "2024",
            "Legacy 1.20 official Bedrock release"
        ),
        // Latest December 2026 Beta / Preview Versions
        MinecraftVersionInfo(
            "beta_1_26_70_28",
            "1.26.70.28 (Beta)",
            "Dec 2026 Preview Build",
            MinecraftVersionTrack.BETA,
            "Dec 2026",
            "Latest Android Beta/Preview • Experimental 26.70 features & skins"
        ),
        MinecraftVersionInfo(
            "beta_1_26_70_24",
            "1.26.70.24 (Beta)",
            "26.70 Snapshot Preview",
            MinecraftVersionTrack.BETA,
            "Dec 2026",
            "December 2026 Google Play Beta • .mcpack skins verified"
        ),
        MinecraftVersionInfo(
            "beta_1_26_60_26",
            "1.26.60.26 (Beta)",
            "26.60 Holiday Preview",
            MinecraftVersionTrack.BETA,
            "Dec 2026",
            "December 2026 Preview • Classic & Slim geometry"
        ),
        MinecraftVersionInfo(
            "beta_1_26_60_21",
            "1.26.60.21 (Beta)",
            "26.60 Beta Snapshot",
            MinecraftVersionTrack.BETA,
            "Nov 2026",
            "Android Preview testing build • Full Dressing Room import"
        ),
        MinecraftVersionInfo(
            "beta_1_26_50_25",
            "1.26.50.25 (Beta)",
            "Frost Drop Preview",
            MinecraftVersionTrack.BETA,
            "Oct 2026",
            "Beta preview • Experimental features supported"
        ),
        MinecraftVersionInfo(
            "beta_1_21_70_24",
            "1.21.70.24 (Beta)",
            "Spring Drop Legacy Beta",
            MinecraftVersionTrack.BETA,
            "2025",
            "Legacy Android Beta build"
        )
    )

    val libraryCatalog: List<LibrarySkinItem> = listOf(
        // Featured User-Uploaded Skins (Real 64x64 PNGs + RGB Preview Inspired)
        LibrarySkinItem(
            "lib_hashira_nezuko",
            "Hashira Nezuko",
            "Uploaded Skin",
            SkinCategory.ANIME_POP,
            SkinModelType.CLASSIC,
            "Detailed demon-slayer haori, floral hairpins, and vibrant rose eyes",
            48920,
            "Featured Upload",
            assetPath = "skins/hashira_nezuko.png"
        ),
        LibrarySkinItem(
            "lib_ren_yamashiro",
            "Ren Yamashiro",
            "Uploaded Skin",
            SkinCategory.ANIME_POP,
            SkinModelType.CLASSIC,
            "2026 Anti-Demon Corps commander jacket with crimson trim & violet eyes",
            44150,
            "2026 Anime",
            assetPath = "skins/ren_yamashiro.png"
        ),
        LibrarySkinItem(
            "lib_rgb_swoosh_ninja",
            "RGB Swoosh Ninja",
            "Uploaded Preview",
            SkinCategory.MINIMALIST_TECH,
            SkinModelType.CLASSIC,
            "Rainbow RGB headset, stealth mask, cyan-emerald swoosh hoodie & fiery kicks",
            51200,
            "RGB Client",
            assetPath = null
        ),
        LibrarySkinItem(
            "lib_posiblemente_tech",
            "Posiblemente Tech",
            "Uploaded Skin",
            SkinCategory.MINIMALIST_TECH,
            SkinModelType.CLASSIC,
            "Clean monochrome streetwear with electric violet cuffs & rain emblem",
            37800,
            "Minimalist",
            assetPath = "skins/posiblemente_tech.png"
        ),
        LibrarySkinItem(
            "lib_cool_boy_summer",
            "Cool Boy Summer XD",
            "Uploaded Skin",
            SkinCategory.AESTHETIC_COZY,
            SkinModelType.CLASSIC,
            "Ocean cyan striped summer hoodie with crisp teal shading",
            41600,
            "Cozy Vibes",
            assetPath = "skins/cool_boy_summer.png"
        ),
        LibrarySkinItem(
            "lib_sommer_2026",
            "Sommer 2026 Cozy",
            "Uploaded Skin",
            SkinCategory.AESTHETIC_COZY,
            SkinModelType.CLASSIC,
            "Warm sand-beige Nike-style cozy hoodie with slate beanie & terracotta accents",
            46300,
            "2026 Cozy",
            assetPath = "skins/sommer_2026.png"
        ),
        LibrarySkinItem(
            "lib_technotlade_royal",
            "Technotlade Royal Pig",
            "Uploaded Skin",
            SkinCategory.RETRO_MOB,
            SkinModelType.CLASSIC,
            "Iconic jeweled crown, royal crimson cape, and legendary pig snout",
            62400,
            "Legend Mob",
            assetPath = "skins/technotlade_royal.png"
        ),

        // 1. Fantasy, Medieval & Mythical Hybrids
        LibrarySkinItem("lib_astral_dragon", "Astral Dragon Knight", "MythicForge", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.CLASSIC, "Cosmic purple dragon-scale plate with glowing eyes", 31900, "Mythical"),
        LibrarySkinItem("lib_golden_paladin", "Suncrest Paladin", "MythicForge", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.CLASSIC, "Royal gold & ivory paladin armor with crown", 29400, "Medieval"),
        LibrarySkinItem("lib_void_reaper", "Void Reaper", "ShadowCraft", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.CLASSIC, "Ender-violet cloak with glowing amethyst eyes", 35800, "Mythical"),
        LibrarySkinItem("lib_solar_mage", "Solaris Archmage", "ArcaneVox", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.SLIM, "Golden sun-crest robes with arcane cuffs", 22820, "Fantasy"),
        LibrarySkinItem("lib_phoenix_flare", "Crimson Phoenix", "ArcaneVox", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.SLIM, "Fiery ember robes with golden crest", 26300, "Hybrid"),
        LibrarySkinItem("lib_emerald_knight", "Emerald Vanguard", "BlockCraft Studio", SkinCategory.FANTASY_MEDIEVAL, SkinModelType.CLASSIC, "Signature emerald & obsidian armor warrior", 28420, "Knight"),

        // 2. Aesthetic & Cozy Styles
        LibrarySkinItem("lib_cozy_panda", "Cozy Panda Hoodie", "MochiCraft", SkinCategory.AESTHETIC_COZY, SkinModelType.SLIM, "Soft monochrome panda ears & pastel scarf", 41040, "Cozy"),
        LibrarySkinItem("lib_berry_cat", "Strawberry Neko", "MochiCraft", SkinCategory.AESTHETIC_COZY, SkinModelType.SLIM, "Warm berry sweater with cat-ear hood", 29720, "Aesthetic"),
        LibrarySkinItem("lib_axolotl_pastel", "Pastel Axolotl", "CozyBlocks", SkinCategory.AESTHETIC_COZY, SkinModelType.SLIM, "Bubblegum pink axolotl onesie with gill ears", 38500, "Pastel"),
        LibrarySkinItem("lib_arctic_fox", "Arctic Fox Scout", "VoxelLabs", SkinCategory.AESTHETIC_COZY, SkinModelType.SLIM, "Snowy white & ice-cyan parka with fox ears", 25100, "Winter"),
        LibrarySkinItem("lib_matcha_bear", "Matcha Latte Bear", "CozyBlocks", SkinCategory.AESTHETIC_COZY, SkinModelType.SLIM, "Creamy sage cardigan & soft espresso bear hood", 27400, "Cozy"),

        // 3. Minimalist & Future-Tech
        LibrarySkinItem("lib_cyber_oni", "Cyber Ronin", "NeonForge", SkinCategory.MINIMALIST_TECH, SkinModelType.CLASSIC, "Futuristic neon cyan visor & tactical cloak", 27650, "Future-Tech"),
        LibrarySkinItem("lib_emerald_hacker", "Matrix Runner", "NeonForge", SkinCategory.MINIMALIST_TECH, SkinModelType.CLASSIC, "Dark tactical hoodie with neon green circuit trim", 30900, "Tech"),
        LibrarySkinItem("lib_titan_steel", "Titan Alloy MK-II", "NovaStudios", SkinCategory.MINIMALIST_TECH, SkinModelType.CLASSIC, "Crimson & titanium cybernetic suit", 27110, "Mech"),
        LibrarySkinItem("lib_volt_hero", "Volt Guardian", "NovaStudios", SkinCategory.MINIMALIST_TECH, SkinModelType.CLASSIC, "Electric gold & cobalt future-tech suit", 23100, "Cyber"),
        LibrarySkinItem("lib_monochrome_void", "Monochrome Grid", "PixelZero", SkinCategory.MINIMALIST_TECH, SkinModelType.SLIM, "Ultra-clean charcoal jacket with glowing cyan line", 21400, "Minimalist"),

        // 4. High-Detail Anime & Pop Culture
        LibrarySkinItem("lib_neon_kitsune", "Neon Kitsune", "KiraPixel", SkinCategory.ANIME_POP, SkinModelType.SLIM, "Cyber-fox mask with vibrant magenta & cyan kimono", 36410, "Anime"),
        LibrarySkinItem("lib_sakura_blade", "Sakura Striker", "KiraPixel", SkinCategory.ANIME_POP, SkinModelType.SLIM, "Pastel blossom haori with dark katana sash", 29240, "Anime"),
        LibrarySkinItem("lib_cherry_miko", "Cherry Spirit", "KiraPixel", SkinCategory.ANIME_POP, SkinModelType.SLIM, "Crimson & cream shrine maiden inspired outfit", 24900, "Pop Culture"),
        LibrarySkinItem("lib_obsidian_ninja", "Midnight Shinobi", "ShadowCraft", SkinCategory.ANIME_POP, SkinModelType.CLASSIC, "Stealth indigo wraps with glowing emerald mask", 31200, "Shinobi"),
        LibrarySkinItem("lib_starlight_nova", "Starlight Idol", "NovaStudios", SkinCategory.ANIME_POP, SkinModelType.SLIM, "Cosmic purple stage armor with glowing visor", 26450, "Pop"),
        LibrarySkinItem("lib_prism_streamer", "Prism Creator", "BlockCraft Studio", SkinCategory.ANIME_POP, SkinModelType.SLIM, "Vibrant rainbow-trim gamer jacket & headset", 27500, "Creator"),

        // 5. Retro Nostalgia & Funny/Mob Skins
        LibrarySkinItem("lib_classic_09", "Classic '09 Explorer", "RetroVault", SkinCategory.RETRO_MOB, SkinModelType.CLASSIC, "Nostalgic 2009 teal-shirt & denim retro pixel shading", 39200, "Retro '09"),
        LibrarySkinItem("lib_derpy_creeper", "Derpy Creeper Suit", "MobCraft", SkinCategory.RETRO_MOB, SkinModelType.CLASSIC, "Bright mossy creeper mosaic with goofy blocky grin", 44100, "Funny Mob"),
        LibrarySkinItem("lib_tux_enderman", "Tuxedo Enderman", "MobCraft", SkinCategory.RETRO_MOB, SkinModelType.CLASSIC, "Dapper purple-eyed Enderman wearing a crisp red tie", 38700, "Mob Suit"),
        LibrarySkinItem("lib_mint_frog", "Taco Frog Onesie", "CozyBlocks", SkinCategory.RETRO_MOB, SkinModelType.CLASSIC, "Goofy wide-eyed green frog hood & bright overalls", 33300, "Funny"),
        LibrarySkinItem("lib_galaxy_slime", "Galaxy Slime Mob", "MochiCraft", SkinCategory.RETRO_MOB, SkinModelType.CLASSIC, "Bouncy starry cyan slime face & cosmic hoodie", 24700, "Slime Mob"),
        LibrarySkinItem("lib_crimson_pvp", "Retro Red Bedwars", "ArenaPro", SkinCategory.RETRO_MOB, SkinModelType.SLIM, "Classic 2016 tournament red/obsidian hoodie", 34310, "Nostalgia")
    )

    fun generateDefaultAdventurerPixels(modelType: SkinModelType = SkinModelType.CLASSIC): IntArray {
        return buildStructuredSkin(
            palette = SkinPaletteSpec(
                skinTone = Color.rgb(229, 184, 148),
                skinShade = Color.rgb(203, 154, 118),
                hair = Color.rgb(58, 39, 28),
                hairHighlight = Color.rgb(88, 60, 42),
                eye = Color.rgb(46, 174, 79),
                shirt = Color.rgb(34, 139, 75),
                shirtAccent = Color.rgb(82, 196, 26),
                pants = Color.rgb(42, 52, 65),
                shoes = Color.rgb(26, 29, 34),
                overlayAccent = Color.rgb(96, 224, 65),
                pattern = 1
            ),
            modelType = modelType
        )
    }

    fun generateRandomStylishSkin(modelType: SkinModelType = SkinModelType.CLASSIC): IntArray {
        return UnlimitedSkinGenerator.generateRandomStylishSkin(modelType, SkinCategory.ALL)
    }

    fun generateLibrarySkinPixels(id: String): IntArray {
        if (id == "lib_rgb_swoosh_ninja") {
            return buildRgbSwooshNinjaSkin()
        }
        val item = libraryCatalog.firstOrNull { it.id == id }
        val model = item?.modelType ?: SkinModelType.CLASSIC
        val palette = when (id) {
            "lib_emerald_knight" -> SkinPaletteSpec(
                Color.rgb(225, 182, 146), Color.rgb(198, 152, 118),
                Color.rgb(40, 32, 28), Color.rgb(72, 58, 50),
                Color.rgb(66, 232, 92), Color.rgb(28, 108, 64),
                Color.rgb(82, 220, 74), Color.rgb(30, 38, 44),
                Color.rgb(22, 26, 30), Color.rgb(112, 245, 96), 2
            )
            "lib_astral_dragon" -> SkinPaletteSpec(
                Color.rgb(218, 186, 212), Color.rgb(184, 152, 182),
                Color.rgb(42, 22, 68), Color.rgb(122, 64, 212),
                Color.rgb(0, 245, 212), Color.rgb(56, 28, 98),
                Color.rgb(174, 92, 255), Color.rgb(32, 18, 56),
                Color.rgb(22, 12, 38), Color.rgb(0, 245, 212), 2
            )
            "lib_neon_kitsune" -> SkinPaletteSpec(
                Color.rgb(248, 222, 210), Color.rgb(224, 190, 178),
                Color.rgb(255, 248, 252), Color.rgb(255, 138, 212),
                Color.rgb(0, 232, 255), Color.rgb(232, 46, 138),
                Color.rgb(0, 232, 255), Color.rgb(34, 24, 48),
                Color.rgb(24, 16, 34), Color.rgb(255, 120, 210), 4
            )
            "lib_sakura_blade" -> SkinPaletteSpec(
                Color.rgb(248, 218, 200), Color.rgb(226, 190, 172),
                Color.rgb(245, 165, 192), Color.rgb(255, 205, 224),
                Color.rgb(184, 52, 110), Color.rgb(244, 142, 178),
                Color.rgb(255, 245, 248), Color.rgb(46, 34, 48),
                Color.rgb(34, 24, 36), Color.rgb(255, 190, 214), 3
            )
            "lib_cyber_oni" -> SkinPaletteSpec(
                Color.rgb(212, 176, 152), Color.rgb(184, 148, 126),
                Color.rgb(24, 28, 40), Color.rgb(52, 62, 88),
                Color.rgb(0, 238, 255), Color.rgb(30, 34, 48),
                Color.rgb(0, 220, 255), Color.rgb(22, 25, 36),
                Color.rgb(15, 17, 24), Color.rgb(0, 255, 214), 2
            )
            "lib_crimson_pvp" -> SkinPaletteSpec(
                Color.rgb(232, 188, 156), Color.rgb(205, 158, 128),
                Color.rgb(32, 24, 26), Color.rgb(64, 42, 46),
                Color.rgb(255, 58, 68), Color.rgb(168, 28, 38),
                Color.rgb(255, 84, 92), Color.rgb(26, 26, 30),
                Color.rgb(18, 18, 22), Color.rgb(255, 120, 120), 1
            )
            "lib_cozy_panda" -> SkinPaletteSpec(
                Color.rgb(246, 214, 194), Color.rgb(222, 186, 166),
                Color.rgb(42, 42, 46), Color.rgb(245, 245, 248),
                Color.rgb(64, 180, 116), Color.rgb(242, 244, 246),
                Color.rgb(40, 42, 46), Color.rgb(44, 46, 52),
                Color.rgb(30, 30, 34), Color.rgb(36, 38, 42), 4
            )
            "lib_berry_cat" -> SkinPaletteSpec(
                Color.rgb(250, 218, 202), Color.rgb(226, 190, 174),
                Color.rgb(132, 74, 58), Color.rgb(172, 102, 82),
                Color.rgb(255, 96, 146), Color.rgb(255, 118, 158),
                Color.rgb(255, 232, 238), Color.rgb(68, 52, 66),
                Color.rgb(48, 36, 46), Color.rgb(255, 168, 198), 4
            )
            "lib_axolotl_pastel" -> SkinPaletteSpec(
                Color.rgb(255, 214, 226), Color.rgb(236, 182, 202),
                Color.rgb(255, 154, 196), Color.rgb(255, 198, 224),
                Color.rgb(62, 42, 74), Color.rgb(255, 148, 192),
                Color.rgb(255, 224, 238), Color.rgb(224, 114, 162),
                Color.rgb(188, 86, 134), Color.rgb(255, 118, 176), 4
            )
            "lib_matcha_bear" -> SkinPaletteSpec(
                Color.rgb(244, 212, 190), Color.rgb(216, 182, 160),
                Color.rgb(112, 74, 54), Color.rgb(154, 104, 76),
                Color.rgb(86, 172, 92), Color.rgb(142, 204, 132),
                Color.rgb(245, 238, 220), Color.rgb(92, 66, 52),
                Color.rgb(64, 46, 36), Color.rgb(142, 204, 132), 4
            )
            "lib_volt_hero" -> SkinPaletteSpec(
                Color.rgb(214, 168, 132), Color.rgb(186, 140, 106),
                Color.rgb(38, 30, 26), Color.rgb(74, 58, 48),
                Color.rgb(255, 214, 42), Color.rgb(32, 88, 196),
                Color.rgb(255, 204, 34), Color.rgb(24, 64, 148),
                Color.rgb(255, 188, 24), Color.rgb(255, 236, 94), 2
            )
            "lib_starlight_nova" -> SkinPaletteSpec(
                Color.rgb(236, 196, 172), Color.rgb(208, 166, 142),
                Color.rgb(98, 56, 168), Color.rgb(154, 104, 236),
                Color.rgb(255, 216, 102), Color.rgb(72, 40, 132),
                Color.rgb(255, 212, 92), Color.rgb(48, 28, 92),
                Color.rgb(36, 20, 68), Color.rgb(208, 156, 255), 3
            )
            "lib_solar_mage" -> SkinPaletteSpec(
                Color.rgb(232, 188, 152), Color.rgb(204, 160, 124),
                Color.rgb(236, 176, 56), Color.rgb(255, 224, 112),
                Color.rgb(255, 140, 42), Color.rgb(168, 72, 32),
                Color.rgb(255, 204, 64), Color.rgb(108, 44, 26),
                Color.rgb(72, 30, 18), Color.rgb(255, 216, 84), 3
            )
            "lib_mint_frog" -> SkinPaletteSpec(
                Color.rgb(242, 208, 188), Color.rgb(216, 180, 160),
                Color.rgb(92, 188, 106), Color.rgb(142, 228, 152),
                Color.rgb(34, 46, 38), Color.rgb(104, 206, 118),
                Color.rgb(234, 248, 220), Color.rgb(72, 156, 86),
                Color.rgb(52, 116, 62), Color.rgb(154, 240, 164), 4
            )
            "lib_titan_steel" -> SkinPaletteSpec(
                Color.rgb(210, 166, 134), Color.rgb(182, 138, 108),
                Color.rgb(44, 46, 52), Color.rgb(84, 88, 98),
                Color.rgb(92, 226, 255), Color.rgb(154, 34, 38),
                Color.rgb(214, 174, 64), Color.rgb(96, 102, 112),
                Color.rgb(56, 60, 68), Color.rgb(148, 236, 255), 2
            )
            "lib_monochrome_void" -> SkinPaletteSpec(
                Color.rgb(228, 228, 232), Color.rgb(198, 200, 208),
                Color.rgb(24, 26, 32), Color.rgb(56, 60, 72),
                Color.rgb(0, 234, 255), Color.rgb(26, 28, 34),
                Color.rgb(0, 234, 255), Color.rgb(18, 20, 26),
                Color.rgb(10, 12, 16), Color.rgb(0, 234, 255), 2
            )
            "lib_void_reaper" -> SkinPaletteSpec(
                Color.rgb(54, 48, 66), Color.rgb(38, 32, 48),
                Color.rgb(22, 18, 30), Color.rgb(94, 44, 168),
                Color.rgb(214, 92, 255), Color.rgb(28, 22, 38),
                Color.rgb(176, 72, 255), Color.rgb(18, 14, 24),
                Color.rgb(12, 10, 16), Color.rgb(214, 92, 255), 2
            )
            "lib_golden_paladin" -> SkinPaletteSpec(
                Color.rgb(234, 192, 156), Color.rgb(206, 162, 128),
                Color.rgb(228, 182, 72), Color.rgb(255, 222, 118),
                Color.rgb(52, 168, 255), Color.rgb(232, 186, 46),
                Color.rgb(255, 246, 212), Color.rgb(212, 218, 228),
                Color.rgb(188, 142, 32), Color.rgb(255, 226, 94), 3
            )
            "lib_phoenix_flare" -> SkinPaletteSpec(
                Color.rgb(238, 196, 166), Color.rgb(210, 166, 136),
                Color.rgb(232, 68, 34), Color.rgb(255, 178, 42),
                Color.rgb(255, 216, 56), Color.rgb(196, 46, 28),
                Color.rgb(255, 174, 38), Color.rgb(68, 24, 22),
                Color.rgb(48, 16, 14), Color.rgb(255, 144, 32), 2
            )
            "lib_emerald_hacker" -> SkinPaletteSpec(
                Color.rgb(220, 182, 154), Color.rgb(192, 154, 128),
                Color.rgb(26, 30, 34), Color.rgb(46, 204, 96),
                Color.rgb(52, 242, 92), Color.rgb(22, 26, 30),
                Color.rgb(46, 232, 88), Color.rgb(18, 22, 26),
                Color.rgb(12, 14, 18), Color.rgb(64, 248, 108), 2
            )
            "lib_galaxy_slime" -> SkinPaletteSpec(
                Color.rgb(120, 218, 255), Color.rgb(88, 182, 232),
                Color.rgb(74, 136, 255), Color.rgb(184, 142, 255),
                Color.rgb(255, 255, 255), Color.rgb(56, 42, 128),
                Color.rgb(92, 232, 255), Color.rgb(38, 28, 92),
                Color.rgb(26, 18, 66), Color.rgb(154, 242, 255), 1
            )
            "lib_classic_09" -> SkinPaletteSpec(
                Color.rgb(216, 168, 132), Color.rgb(182, 134, 102),
                Color.rgb(64, 42, 24), Color.rgb(92, 60, 34),
                Color.rgb(58, 72, 182), Color.rgb(0, 172, 176),
                Color.rgb(0, 142, 146), Color.rgb(64, 72, 148),
                Color.rgb(96, 96, 98), Color.TRANSPARENT, 0
            )
            "lib_derpy_creeper" -> SkinPaletteSpec(
                Color.rgb(84, 198, 72), Color.rgb(56, 152, 46),
                Color.rgb(48, 132, 40), Color.rgb(112, 226, 96),
                Color.rgb(18, 22, 18), Color.rgb(72, 178, 62),
                Color.rgb(124, 236, 104), Color.rgb(48, 136, 42),
                Color.rgb(26, 44, 24), Color.rgb(124, 236, 104), 4
            )
            "lib_tux_enderman" -> SkinPaletteSpec(
                Color.rgb(22, 22, 26), Color.rgb(14, 14, 18),
                Color.rgb(18, 18, 22), Color.rgb(34, 34, 42),
                Color.rgb(208, 78, 255), Color.rgb(28, 30, 36),
                Color.rgb(224, 42, 54), Color.rgb(20, 22, 26),
                Color.rgb(12, 12, 16), Color.rgb(245, 245, 248), 1
            )
            "lib_cherry_miko" -> SkinPaletteSpec(
                Color.rgb(248, 218, 202), Color.rgb(226, 192, 176),
                Color.rgb(38, 32, 42), Color.rgb(76, 62, 84),
                Color.rgb(224, 54, 82), Color.rgb(246, 242, 238),
                Color.rgb(218, 42, 68), Color.rgb(196, 34, 58),
                Color.rgb(68, 38, 34), Color.rgb(255, 142, 172), 3
            )
            "lib_arctic_fox" -> SkinPaletteSpec(
                Color.rgb(246, 216, 200), Color.rgb(220, 188, 172),
                Color.rgb(240, 246, 252), Color.rgb(148, 224, 255),
                Color.rgb(46, 182, 246), Color.rgb(228, 242, 252),
                Color.rgb(64, 194, 248), Color.rgb(64, 84, 108),
                Color.rgb(42, 56, 74), Color.rgb(138, 224, 255), 4
            )
            "lib_prism_streamer" -> SkinPaletteSpec(
                Color.rgb(236, 196, 168), Color.rgb(208, 168, 142),
                Color.rgb(48, 38, 62), Color.rgb(112, 84, 224),
                Color.rgb(54, 232, 178), Color.rgb(34, 40, 54),
                Color.rgb(54, 224, 168), Color.rgb(24, 28, 38),
                Color.rgb(255, 86, 148), Color.rgb(0, 232, 255), 2
            )
            "lib_obsidian_ninja" -> SkinPaletteSpec(
                Color.rgb(218, 176, 144), Color.rgb(190, 148, 118),
                Color.rgb(28, 30, 42), Color.rgb(54, 60, 86),
                Color.rgb(74, 242, 108), Color.rgb(26, 28, 38),
                Color.rgb(66, 224, 98), Color.rgb(20, 22, 30),
                Color.rgb(14, 16, 22), Color.rgb(66, 224, 98), 2
            )
            else -> return generateDefaultAdventurerPixels(model)
        }
        return buildStructuredSkin(palette, model)
    }

    private fun buildRgbSwooshNinjaSkin(): IntArray {
        val model = SkinModelType.CLASSIC
        val p = SkinPaletteSpec(
            skinTone = Color.rgb(246, 206, 174),
            skinShade = Color.rgb(216, 172, 140),
            hair = Color.rgb(88, 62, 46),
            hairHighlight = Color.rgb(118, 84, 62),
            eye = Color.rgb(18, 20, 24),
            shirt = Color.rgb(12, 13, 18),
            shirtAccent = Color.rgb(0, 228, 172),
            pants = Color.rgb(14, 15, 20),
            shoes = Color.rgb(255, 78, 18),
            overlayAccent = Color.rgb(0, 234, 255),
            pattern = 2
        )
        val pixels = buildStructuredSkin(p, model)

        // Black ninja mask across lower face
        val headFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        for (x in 0 until 8) {
            setPx(pixels, headFront.x + x, headFront.y + 5, Color.rgb(14, 15, 20))
            setPx(pixels, headFront.x + x, headFront.y + 6, Color.rgb(10, 11, 16))
            setPx(pixels, headFront.x + x, headFront.y + 7, Color.rgb(10, 11, 16))
        }
        // Asymmetric brown bangs + sharp eyes
        for (x in 0..5) setPx(pixels, headFront.x + x, headFront.y + 2, p.hair)
        setPx(pixels, headFront.x + 1, headFront.y + 3, p.hairHighlight)
        setPx(pixels, headFront.x + 2, headFront.y + 3, p.hair)

        // Rainbow RGB headset along head overlay sides & top
        val rainbow = intArrayOf(
            Color.rgb(0, 230, 255), Color.rgb(0, 255, 132),
            Color.rgb(120, 255, 42), Color.rgb(255, 220, 24),
            Color.rgb(255, 138, 18), Color.rgb(255, 42, 42),
            Color.rgb(212, 48, 255), Color.rgb(42, 128, 255)
        )
        val hatTop = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.OVERLAY, model)
        for (x in 0 until 8) {
            setPx(pixels, hatTop.x + x, hatTop.y + 3, rainbow[x])
            setPx(pixels, hatTop.x + x, hatTop.y + 4, rainbow[(x + 1) % 8])
        }
        listOf(CubeFace.LEFT, CubeFace.RIGHT, CubeFace.FRONT).forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.HEAD, face, SkinLayer.OVERLAY, model)
            for (y in 0 until 8) {
                val c = rainbow[y]
                if (face == CubeFace.FRONT) {
                    setPx(pixels, r.x + 0, r.y + y, c)
                    setPx(pixels, r.x + 7, r.y + y, c)
                } else {
                    for (x in 2..5) setPx(pixels, r.x + x, r.y + y, c)
                }
            }
        }

        // Cyan-emerald-blue diagonal swoosh emblem on chest front
        val bodyFront = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.BASE, model)
        for (y in 0 until 12) {
            for (x in 0 until 8) setPx(pixels, bodyFront.x + x, bodyFront.y + y, Color.rgb(12, 13, 18))
        }
        setPx(pixels, bodyFront.x + 3, bodyFront.y + 1, Color.rgb(168, 42, 255))
        setPx(pixels, bodyFront.x + 4, bodyFront.y + 1, Color.rgb(168, 42, 255))
        val swooshCoords = listOf(
            Triple(2, 6, Color.rgb(24, 242, 146)),
            Triple(3, 6, Color.rgb(24, 242, 146)),
            Triple(4, 6, Color.rgb(24, 242, 146)),
            Triple(2, 5, Color.rgb(0, 212, 255)),
            Triple(3, 5, Color.rgb(0, 212, 255)),
            Triple(4, 5, Color.rgb(0, 178, 255)),
            Triple(5, 4, Color.rgb(36, 118, 255)),
            Triple(6, 3, Color.rgb(42, 92, 255))
        )
        swooshCoords.forEach { (sx, sy, col) ->
            setPx(pixels, bodyFront.x + sx, bodyFront.y + sy, col)
        }

        // Fiery orange/red/white sneakers on legs
        listOf(BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG).forEach { leg ->
            CubeFace.entries.forEach { face ->
                val r = SkinUvMap.getFaceRect(leg, face, SkinLayer.BASE, model)
                for (x in 0 until r.width) {
                    setPx(pixels, r.x + x, r.y + 9, Color.rgb(255, 118, 18))
                    setPx(pixels, r.x + x, r.y + 10, Color.rgb(255, 36, 36))
                    setPx(pixels, r.x + x, r.y + 11, Color.WHITE)
                }
            }
        }
        return pixels
    }

    internal fun buildStructuredSkin(palette: SkinPaletteSpec, modelType: SkinModelType): IntArray {
        val pixels = SkinPixelUtils.createBlankPixels()

        BodyPart.entries.forEach { part ->
            SkinPixelUtils.fillBoxSolid(pixels, part, SkinLayer.BASE, modelType, palette.skinTone)
        }

        paintHead(pixels, palette, modelType)
        paintBody(pixels, palette, modelType)
        paintArm(pixels, BodyPart.RIGHT_ARM, palette, modelType)
        paintArm(pixels, BodyPart.LEFT_ARM, palette, modelType)
        paintLeg(pixels, BodyPart.RIGHT_LEG, palette, modelType)
        paintLeg(pixels, BodyPart.LEFT_LEG, palette, modelType)

        return pixels
    }

    private fun paintHead(pixels: IntArray, p: SkinPaletteSpec, model: SkinModelType) {
        listOf(CubeFace.TOP, CubeFace.BACK, CubeFace.LEFT, CubeFace.RIGHT).forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.HEAD, face, SkinLayer.BASE, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    val isFaceHair = face == CubeFace.TOP || face == CubeFace.BACK || y < 3 ||
                        (face == CubeFace.LEFT && x > 4) || (face == CubeFace.RIGHT && x < 3)
                    if (isFaceHair) {
                        val c = if ((x + y) % 3 == 0) p.hairHighlight else p.hair
                        setPx(pixels, r.x + x, r.y + y, c)
                    }
                }
            }
        }
        val front = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        for (x in 0 until 8) {
            setPx(pixels, front.x + x, front.y + 0, p.hair)
            setPx(pixels, front.x + x, front.y + 1, if (x in 2..5) p.hairHighlight else p.hair)
        }
        setPx(pixels, front.x + 0, front.y + 2, p.hair)
        setPx(pixels, front.x + 7, front.y + 2, p.hair)
        setPx(pixels, front.x + 1, front.y + 4, Color.WHITE)
        setPx(pixels, front.x + 2, front.y + 4, p.eye)
        setPx(pixels, front.x + 5, front.y + 4, p.eye)
        setPx(pixels, front.x + 6, front.y + 4, Color.WHITE)
        setPx(pixels, front.x + 3, front.y + 5, p.skinShade)
        setPx(pixels, front.x + 4, front.y + 5, p.skinShade)
        setPx(pixels, front.x + 3, front.y + 6, p.skinShade)
        setPx(pixels, front.x + 4, front.y + 6, p.skinShade)

        if (p.pattern == 4) {
            val hatTop = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.OVERLAY, model)
            for (dy in 1..2) {
                setPx(pixels, hatTop.x + 1, hatTop.y + dy, p.overlayAccent)
                setPx(pixels, hatTop.x + 6, hatTop.y + dy, p.overlayAccent)
            }
            val hatFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
            setPx(pixels, hatFront.x + 1, hatFront.y + 0, p.overlayAccent)
            setPx(pixels, hatFront.x + 6, hatFront.y + 0, p.overlayAccent)
        } else if (p.pattern == 2) {
            val hatFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
            for (x in 1..6) {
                setPx(pixels, hatFront.x + x, hatFront.y + 1, p.overlayAccent)
            }
        } else if (p.pattern == 3) {
            val hatFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
            setPx(pixels, hatFront.x + 2, hatFront.y + 0, p.overlayAccent)
            setPx(pixels, hatFront.x + 5, hatFront.y + 0, p.overlayAccent)
            for (x in 1..6) {
                setPx(pixels, hatFront.x + x, hatFront.y + 1, p.overlayAccent)
            }
        }
    }

    private fun paintBody(pixels: IntArray, p: SkinPaletteSpec, model: SkinModelType) {
        CubeFace.entries.forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.BODY, face, SkinLayer.BASE, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    val shade = if (y == r.height - 1 || (face == CubeFace.FRONT && (x == 0 || x == r.width - 1))) {
                        darken(p.shirt, 0.85f)
                    } else p.shirt
                    setPx(pixels, r.x + x, r.y + y, shade)
                }
            }
        }
        val front = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.BASE, model)
        setPx(pixels, front.x + 3, front.y + 0, p.skinShade)
        setPx(pixels, front.x + 4, front.y + 0, p.skinShade)
        for (y in 2..7) {
            setPx(pixels, front.x + 3, front.y + y, p.shirtAccent)
            setPx(pixels, front.x + 4, front.y + y, p.shirtAccent)
        }
        for (x in 0 until front.width) {
            setPx(pixels, front.x + x, front.y + 10, p.pants)
            setPx(pixels, front.x + x, front.y + 11, p.shirtAccent)
        }
        val jacketFront = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.OVERLAY, model)
        for (y in 1..9) {
            setPx(pixels, jacketFront.x + 1, jacketFront.y + y, p.shirtAccent)
            setPx(pixels, jacketFront.x + 6, jacketFront.y + y, p.shirtAccent)
        }
    }

    private fun paintArm(pixels: IntArray, part: BodyPart, p: SkinPaletteSpec, model: SkinModelType) {
        CubeFace.entries.forEach { face ->
            val r = SkinUvMap.getFaceRect(part, face, SkinLayer.BASE, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    val c = when {
                        face == CubeFace.BOTTOM -> p.skinShade
                        y < 8 -> if (y == 7) p.shirtAccent else p.shirt
                        else -> if ((x + y) % 4 == 0) p.skinShade else p.skinTone
                    }
                    setPx(pixels, r.x + x, r.y + y, c)
                }
            }
        }
    }

    private fun paintLeg(pixels: IntArray, part: BodyPart, p: SkinPaletteSpec, model: SkinModelType) {
        CubeFace.entries.forEach { face ->
            val r = SkinUvMap.getFaceRect(part, face, SkinLayer.BASE, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    val c = when {
                        face == CubeFace.BOTTOM || y >= 10 -> p.shoes
                        y == 9 -> p.shirtAccent
                        else -> if (x == 0 || x == r.width - 1) darken(p.pants, 0.88f) else p.pants
                    }
                    setPx(pixels, r.x + x, r.y + y, c)
                }
            }
        }
    }

    val wardrobeItems: List<WardrobeItem> = listOf(
        WardrobeItem("w_hoodie_emerald", "Emerald Hoodie", WardrobeCategory.CLOTHES, Color.rgb(52, 168, 83)) { src, model ->
            applyJacketStyle(src, model, Color.rgb(34, 139, 75), Color.rgb(82, 224, 65), zipper = true)
        },
        WardrobeItem("w_hoodie_crimson", "Crimson Streetwear", WardrobeCategory.CLOTHES, Color.rgb(205, 44, 56)) { src, model ->
            applyJacketStyle(src, model, Color.rgb(172, 28, 38), Color.rgb(255, 198, 72), zipper = true)
        },
        WardrobeItem("w_armor_iron", "Knight Plate", WardrobeCategory.CLOTHES, Color.rgb(160, 170, 184)) { src, model ->
            applyJacketStyle(src, model, Color.rgb(138, 148, 162), Color.rgb(212, 222, 236), zipper = false)
        },
        WardrobeItem("w_tux_obsidian", "Obsidian Tuxedo", WardrobeCategory.CLOTHES, Color.rgb(32, 36, 44)) { src, model ->
            val out = applyJacketStyle(src, model, Color.rgb(24, 26, 32), Color.rgb(245, 245, 248), zipper = true)
            val f = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.OVERLAY, model)
            setPx(out, f.x + 3, f.y + 1, Color.rgb(220, 48, 56))
            setPx(out, f.x + 4, f.y + 1, Color.rgb(220, 48, 56))
            out
        },
        WardrobeItem("w_hair_spiky", "Spiky Onyx Hair", WardrobeCategory.HAIRSTYLES, Color.rgb(42, 42, 54)) { src, model ->
            applyHairStyle(src, model, Color.rgb(32, 34, 44), Color.rgb(68, 74, 96))
        },
        WardrobeItem("w_hair_blonde", "Golden Waves", WardrobeCategory.HAIRSTYLES, Color.rgb(236, 196, 72)) { src, model ->
            applyHairStyle(src, model, Color.rgb(228, 178, 52), Color.rgb(255, 226, 118))
        },
        WardrobeItem("w_hair_sakura", "Sakura Bob", WardrobeCategory.HAIRSTYLES, Color.rgb(245, 152, 190)) { src, model ->
            applyHairStyle(src, model, Color.rgb(238, 138, 178), Color.rgb(255, 194, 218))
        },
        WardrobeItem("w_hair_azure", "Frost Spikes", WardrobeCategory.HAIRSTYLES, Color.rgb(92, 188, 255)) { src, model ->
            applyHairStyle(src, model, Color.rgb(72, 164, 236), Color.rgb(168, 224, 255))
        },
        WardrobeItem("w_face_emerald", "Bright Green Eyes", WardrobeCategory.FACES, Color.rgb(66, 212, 84)) { src, model ->
            applyFaceStyle(src, model, Color.rgb(54, 198, 76), smile = true)
        },
        WardrobeItem("w_face_cyber", "Neon Cyan Eyes", WardrobeCategory.FACES, Color.rgb(0, 224, 255)) { src, model ->
            applyFaceStyle(src, model, Color.rgb(0, 220, 255), smile = false)
        },
        WardrobeItem("w_face_ruby", "Crimson Hunter Eyes", WardrobeCategory.FACES, Color.rgb(236, 64, 72)) { src, model ->
            applyFaceStyle(src, model, Color.rgb(230, 52, 60), smile = false)
        },
        WardrobeItem("w_acc_shades", "Pixel Shades", WardrobeCategory.ACCESSORIES, Color.rgb(28, 32, 38)) { src, model ->
            val out = src.copyOf()
            val hatFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
            for (x in 1..6) {
                setPx(out, hatFront.x + x, hatFront.y + 3, Color.rgb(24, 26, 32))
                setPx(out, hatFront.x + x, hatFront.y + 4, if (x == 3 || x == 4) Color.rgb(40, 44, 52) else Color.rgb(18, 20, 26))
            }
            setPx(out, hatFront.x + 1, hatFront.y + 4, Color.rgb(120, 240, 255))
            setPx(out, hatFront.x + 5, hatFront.y + 4, Color.rgb(120, 240, 255))
            out
        },
        WardrobeItem("w_acc_crown", "Golden Crown", WardrobeCategory.ACCESSORIES, Color.rgb(255, 204, 34)) { src, model ->
            val out = src.copyOf()
            listOf(CubeFace.FRONT, CubeFace.BACK, CubeFace.LEFT, CubeFace.RIGHT).forEach { face ->
                val r = SkinUvMap.getFaceRect(BodyPart.HEAD, face, SkinLayer.OVERLAY, model)
                for (x in 0 until 8) {
                    setPx(out, r.x + x, r.y + 1, Color.rgb(245, 192, 32))
                    if (x % 2 == 0) setPx(out, r.x + x, r.y + 0, Color.rgb(255, 228, 84))
                }
                setPx(out, r.x + 3, r.y + 1, Color.rgb(82, 232, 92))
            }
            out
        },
        WardrobeItem("w_acc_headphones", "Gamer Headset", WardrobeCategory.ACCESSORIES, Color.rgb(82, 196, 26)) { src, model ->
            val out = src.copyOf()
            val top = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.OVERLAY, model)
            for (x in 0 until 8) {
                setPx(out, top.x + x, top.y + 3, Color.rgb(38, 42, 48))
                setPx(out, top.x + x, top.y + 4, Color.rgb(82, 196, 26))
            }
            listOf(CubeFace.LEFT, CubeFace.RIGHT).forEach { side ->
                val r = SkinUvMap.getFaceRect(BodyPart.HEAD, side, SkinLayer.OVERLAY, model)
                for (y in 2..5) {
                    for (x in 2..5) {
                        val c = if (x in 3..4 && y in 3..4) Color.rgb(82, 224, 65) else Color.rgb(34, 38, 44)
                        setPx(out, r.x + x, r.y + y, c)
                    }
                }
            }
            out
        }
    )

    private fun applyJacketStyle(src: IntArray, model: SkinModelType, main: Int, trim: Int, zipper: Boolean): IntArray {
        val out = src.copyOf()
        CubeFace.entries.forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.BODY, face, SkinLayer.OVERLAY, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    setPx(out, r.x + x, r.y + y, main)
                }
            }
        }
        val front = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.OVERLAY, model)
        if (zipper) {
            for (y in 0 until 12) {
                setPx(out, front.x + 3, front.y + y, trim)
                setPx(out, front.x + 4, front.y + y, Color.TRANSPARENT)
            }
        } else {
            for (x in 1..6) {
                setPx(out, front.x + x, front.y + 3, trim)
                setPx(out, front.x + x, front.y + 4, trim)
            }
        }
        return out
    }

    private fun applyHairStyle(src: IntArray, model: SkinModelType, base: Int, highlight: Int): IntArray {
        val out = src.copyOf()
        listOf(CubeFace.TOP, CubeFace.BACK, CubeFace.LEFT, CubeFace.RIGHT).forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.HEAD, face, SkinLayer.BASE, model)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    if (face == CubeFace.TOP || face == CubeFace.BACK || y < 3) {
                        setPx(out, r.x + x, r.y + y, if ((x + y) % 3 == 0) highlight else base)
                    }
                }
            }
        }
        val front = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        for (x in 0 until 8) {
            setPx(out, front.x + x, front.y + 0, base)
            setPx(out, front.x + x, front.y + 1, if (x in 2..5) highlight else base)
        }
        return out
    }

    private fun applyFaceStyle(src: IntArray, model: SkinModelType, eyeColor: Int, smile: Boolean): IntArray {
        val out = src.copyOf()
        val f = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        setPx(out, f.x + 1, f.y + 4, Color.WHITE)
        setPx(out, f.x + 2, f.y + 4, eyeColor)
        setPx(out, f.x + 5, f.y + 4, eyeColor)
        setPx(out, f.x + 6, f.y + 4, Color.WHITE)
        if (smile) {
            setPx(out, f.x + 3, f.y + 6, Color.rgb(168, 108, 84))
            setPx(out, f.x + 4, f.y + 6, Color.rgb(168, 108, 84))
        }
        return out
    }

    private fun setPx(pixels: IntArray, x: Int, y: Int, color: Int) {
        if (x in 0 until 64 && y in 0 until 64) {
            pixels[y * 64 + x] = color
        }
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }
}
