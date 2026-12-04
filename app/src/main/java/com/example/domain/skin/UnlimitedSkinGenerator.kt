package com.example.domain.skin

import android.graphics.Color
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.LibrarySkinItem
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import kotlin.random.Random

object UnlimitedSkinGenerator {

    private val skinTones = listOf(
        Color.rgb(248, 214, 192) to Color.rgb(222, 184, 160),
        Color.rgb(229, 184, 148) to Color.rgb(198, 150, 114),
        Color.rgb(186, 136, 98) to Color.rgb(154, 108, 74),
        Color.rgb(122, 82, 58) to Color.rgb(96, 62, 42)
    )

    private val fantasyPrefixes = listOf("Astral", "Runic", "Obsidian", "Dragon", "Aether", "Valiant", "Celestial", "Crimson", "Frost", "Dwarven")
    private val fantasyNouns = listOf("Paladin", "Wyvern", "Valkyrie", "Warden", "Archmage", "Phoenix", "Gryphon", "Crusader")

    private val cozyPrefixes = listOf("Pastel", "Mochi", "Honey", "Cloud", "Matcha", "Berry", "Vanilla", "Autumn", "Breeze", "Starry")
    private val cozyNouns = listOf("Hoodie", "Knit", "Neko", "Bear", "Latte", "Sweater", "Plush", "Daydream")

    private val techPrefixes = listOf("Hyper", "Cyber", "Nano", "Prism", "Quantum", "Zero", "Vector", "Pulse", "Chrome", "Volt")
    private val techNouns = listOf("Runner", "Sentinel", "Visor", "Protocol", "Matrix", "Blade", "Proxy", "Unit")

    private val animePrefixes = listOf("Sakura", "Kitsune", "Shogun", "Akatsuki", "Hoshino", "Kuro", "Shinobi", "Tempest", "Mirai", "Sora")
    private val animeNouns = listOf("Striker", "Hashira", "Commander", "Spirit", "Senpai", "Samurai", "Idol", "Phantom")

    private val retroPrefixes = listOf("Pixel '09", "Blocky", "Crown", "Derpy", "Disco", "Lucky", "Golden", "Turbo", "Nether", "Classic")
    private val retroNouns = listOf("Piglin", "Creeper", "Slime", "Enderman", "Frog", "Miner", "Axolotl", "Noob")

    fun generateUnlimitedBatch(
        category: SkinCategory,
        startNumber: Int,
        count: Int,
        seedBase: Long = System.currentTimeMillis()
    ): List<Pair<LibrarySkinItem, IntArray>> {
        val selectableCategories = listOf(
            SkinCategory.FANTASY_MEDIEVAL,
            SkinCategory.AESTHETIC_COZY,
            SkinCategory.MINIMALIST_TECH,
            SkinCategory.ANIME_POP,
            SkinCategory.RETRO_MOB
        )
        return List(count) { offset ->
            val idx = startNumber + offset
            val targetCategory = if (category == SkinCategory.ALL || category == SkinCategory.CUSTOM) {
                selectableCategories[idx % selectableCategories.size]
            } else {
                category
            }
            val rng = Random(seedBase + idx * 7919L)
            val model = if (rng.nextBoolean()) SkinModelType.CLASSIC else SkinModelType.SLIM
            val name = pickTitle(targetCategory, idx, rng)
            val pixels = generateRandomStylishSkin(model, targetCategory, rng)
            val item = LibrarySkinItem(
                id = "gen_${targetCategory.name.lowercase()}_${seedBase}_$idx",
                name = name,
                author = "Unlimited Studio",
                category = targetCategory,
                modelType = model,
                description = "Procedurally generated ${targetCategory.fullTitle} skin #$idx",
                downloadsCount = rng.nextInt(1500, 48000),
                badge = "Unlimited"
            )
            item to pixels
        }
    }

    fun generateRandomStylishSkin(
        modelType: SkinModelType = SkinModelType.CLASSIC,
        category: SkinCategory = SkinCategory.ALL,
        rng: Random = Random.Default
    ): IntArray {
        val (skin, shade) = skinTones[rng.nextInt(skinTones.size)]
        val palette = when (category) {
            SkinCategory.FANTASY_MEDIEVAL -> {
                val mainArmor = listOf(
                    Triple(Color.rgb(66, 26, 118), Color.rgb(245, 198, 62), Color.rgb(34, 18, 56)),
                    Triple(Color.rgb(28, 108, 64), Color.rgb(112, 245, 96), Color.rgb(24, 34, 38)),
                    Triple(Color.rgb(168, 36, 36), Color.rgb(255, 192, 48), Color.rgb(42, 22, 24)),
                    Triple(Color.rgb(168, 178, 196), Color.rgb(82, 212, 255), Color.rgb(64, 72, 86))
                )[rng.nextInt(4)]
                SkinPaletteSpec(
                    skinTone = skin,
                    skinShade = shade,
                    hair = Color.rgb(rng.nextInt(30, 180), rng.nextInt(25, 130), rng.nextInt(40, 210)),
                    hairHighlight = Color.rgb(255, 224, 128),
                    eye = mainArmor.second,
                    shirt = mainArmor.first,
                    shirtAccent = mainArmor.second,
                    pants = mainArmor.third,
                    shoes = Color.rgb(24, 20, 26),
                    overlayAccent = mainArmor.second,
                    pattern = 3
                )
            }
            SkinCategory.AESTHETIC_COZY -> {
                val pastel = listOf(
                    Triple(Color.rgb(244, 168, 196), Color.rgb(255, 242, 248), Color.rgb(86, 68, 92)),
                    Triple(Color.rgb(138, 204, 168), Color.rgb(246, 242, 222), Color.rgb(74, 82, 72)),
                    Triple(Color.rgb(198, 152, 114), Color.rgb(248, 232, 212), Color.rgb(64, 52, 46)),
                    Triple(Color.rgb(122, 192, 246), Color.rgb(240, 250, 255), Color.rgb(52, 72, 98))
                )[rng.nextInt(4)]
                SkinPaletteSpec(
                    skinTone = skin,
                    skinShade = shade,
                    hair = listOf(Color.rgb(124, 82, 62), Color.rgb(245, 182, 206), Color.rgb(232, 192, 112), Color.rgb(62, 54, 68))[rng.nextInt(4)],
                    hairHighlight = Color.rgb(255, 236, 220),
                    eye = pastel.first,
                    shirt = pastel.first,
                    shirtAccent = pastel.second,
                    pants = pastel.third,
                    shoes = Color.rgb(244, 242, 246),
                    overlayAccent = pastel.second,
                    pattern = 4
                )
            }
            SkinCategory.MINIMALIST_TECH -> {
                val neon = listOf(
                    Color.rgb(0, 234, 255),
                    Color.rgb(54, 242, 118),
                    Color.rgb(174, 72, 255),
                    Color.rgb(255, 146, 28)
                )[rng.nextInt(4)]
                SkinPaletteSpec(
                    skinTone = skin,
                    skinShade = shade,
                    hair = Color.rgb(24, 26, 34),
                    hairHighlight = neon,
                    eye = neon,
                    shirt = Color.rgb(20, 22, 28),
                    shirtAccent = neon,
                    pants = Color.rgb(16, 18, 24),
                    shoes = neon,
                    overlayAccent = neon,
                    pattern = 2
                )
            }
            SkinCategory.ANIME_POP -> {
                val animeHair = listOf(
                    Color.rgb(255, 134, 182) to Color.rgb(255, 206, 228),
                    Color.rgb(58, 178, 255) to Color.rgb(154, 228, 255),
                    Color.rgb(148, 72, 236) to Color.rgb(212, 162, 255),
                    Color.rgb(34, 32, 46) to Color.rgb(220, 48, 86)
                )[rng.nextInt(4)]
                SkinPaletteSpec(
                    skinTone = skin,
                    skinShade = shade,
                    hair = animeHair.first,
                    hairHighlight = animeHair.second,
                    eye = animeHair.second,
                    shirt = listOf(Color.rgb(192, 34, 68), Color.rgb(42, 32, 68), Color.rgb(24, 108, 168))[rng.nextInt(3)],
                    shirtAccent = animeHair.second,
                    pants = Color.rgb(28, 26, 36),
                    shoes = Color.rgb(24, 20, 28),
                    overlayAccent = animeHair.first,
                    pattern = 3
                )
            }
            SkinCategory.RETRO_MOB -> {
                val mobHue = listOf(
                    Triple(Color.rgb(84, 198, 72), Color.rgb(56, 148, 46), Color.rgb(18, 22, 18)), // Creeper
                    Triple(Color.rgb(242, 164, 168), Color.rgb(208, 126, 132), Color.rgb(172, 28, 38)), // Royal Pig
                    Triple(Color.rgb(104, 214, 242), Color.rgb(68, 174, 210), Color.rgb(42, 54, 96)), // Slime
                    Triple(Color.rgb(26, 24, 30), Color.rgb(198, 72, 255), Color.rgb(224, 42, 54)) // Enderman
                )[rng.nextInt(4)]
                SkinPaletteSpec(
                    skinTone = mobHue.first,
                    skinShade = mobHue.second,
                    hair = mobHue.second,
                    hairHighlight = mobHue.first,
                    eye = mobHue.third,
                    shirt = mobHue.third,
                    shirtAccent = mobHue.first,
                    pants = Color.rgb(34, 36, 44),
                    shoes = Color.rgb(20, 22, 26),
                    overlayAccent = Color.rgb(255, 208, 48),
                    pattern = 4
                )
            }
            else -> {
                val accent = Color.rgb(rng.nextInt(80, 255), rng.nextInt(80, 255), rng.nextInt(80, 255))
                SkinPaletteSpec(
                    skinTone = skin,
                    skinShade = shade,
                    hair = Color.rgb(rng.nextInt(25, 220), rng.nextInt(25, 200), rng.nextInt(25, 230)),
                    hairHighlight = accent,
                    eye = accent,
                    shirt = Color.rgb(rng.nextInt(20, 200), rng.nextInt(20, 200), rng.nextInt(20, 200)),
                    shirtAccent = accent,
                    pants = Color.rgb(26, 30, 40),
                    shoes = Color.rgb(18, 20, 24),
                    overlayAccent = accent,
                    pattern = rng.nextInt(1, 5)
                )
            }
        }

        val pixels = SkinPresets.buildStructuredSkin(palette, modelType)
        // Category-specific extra details (stripes, visors, mob faces)
        if (category == SkinCategory.AESTHETIC_COZY) {
            val front = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.BASE, modelType)
            for (y in 2..9 step 2) {
                for (x in 0 until front.width) {
                    pixels[(front.y + y) * 64 + (front.x + x)] = palette.shirtAccent
                }
            }
        } else if (category == SkinCategory.MINIMALIST_TECH) {
            val hatFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, modelType)
            for (x in 1..6) {
                pixels[(hatFront.y + 4) * 64 + (hatFront.x + x)] = palette.overlayAccent
            }
        }
        return pixels
    }

    private fun pickTitle(category: SkinCategory, index: Int, rng: Random): String {
        val (pList, nList) = when (category) {
            SkinCategory.FANTASY_MEDIEVAL -> fantasyPrefixes to fantasyNouns
            SkinCategory.AESTHETIC_COZY -> cozyPrefixes to cozyNouns
            SkinCategory.MINIMALIST_TECH -> techPrefixes to techNouns
            SkinCategory.ANIME_POP -> animePrefixes to animeNouns
            SkinCategory.RETRO_MOB -> retroPrefixes to retroNouns
            else -> techPrefixes to animeNouns
        }
        val p = pList[(index + rng.nextInt(pList.size)) % pList.size]
        val n = nList[(index * 3 + rng.nextInt(nList.size)) % nList.size]
        return "$p $n"
    }
}
