package com.example.domain.skin

import android.graphics.Color
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import kotlin.random.Random

enum class BodyStructure(
    val label: String,
    val subtitle: String,
    val modelType: SkinModelType,
    val shoulderHighlight: Boolean = false,
    val compactWaist: Boolean = false
) {
    STANDARD_WIDE("Standard", "Classic 4px arms", SkinModelType.CLASSIC),
    AGILE_SLIM("Agile Slim", "Streamlined 3px arms", SkinModelType.SLIM),
    ATHLETIC_BROAD("Athletic Broad", "Armored 4px shoulders", SkinModelType.CLASSIC, shoulderHighlight = true),
    PETITE_COMPACT("Compact", "Tapered 3px silhouette", SkinModelType.SLIM, compactWaist = true)
}

enum class SkinTonePreset(val label: String, val baseColor: Int, val shadeColor: Int) {
    PORCELAIN("Porcelain", Color.rgb(248, 222, 206), Color.rgb(224, 190, 170)),
    WARM_PEACH("Warm Peach", Color.rgb(232, 188, 154), Color.rgb(200, 154, 122)),
    GOLDEN_OLIVE("Golden Olive", Color.rgb(206, 164, 120), Color.rgb(174, 134, 92)),
    CARAMEL("Caramel", Color.rgb(176, 126, 86), Color.rgb(144, 98, 64)),
    RICH_UMBER("Rich Umber", Color.rgb(132, 86, 58), Color.rgb(102, 62, 40)),
    DEEP_ESPRESSO("Espresso", Color.rgb(88, 56, 38), Color.rgb(64, 38, 24)),
    FROST_ELF("Frost Myth", Color.rgb(206, 228, 242), Color.rgb(168, 198, 218)),
    OBSIDIAN_CYBER("Cyber Slate", Color.rgb(64, 72, 88), Color.rgb(44, 50, 64))
}

enum class HairStyle(val label: String) {
    SHORT_TEXTURED("Textured Short"),
    SPIKY_ANIME("Spiky Anime"),
    FLOWING_LONG("Flowing Long"),
    CYBER_UNDERCUT("Cyber Undercut"),
    HIGH_PONYTAIL("High Ponytail"),
    CURLY_AFRO("Curly Crown"),
    SLEEK_BOB("Sleek Bob"),
    BRAIDED_BACK("Braided")
}

enum class EyeStyle(val label: String) {
    CLASSIC("Classic"),
    ANIME_SPARKLE("Anime Bright"),
    CYBER_VISOR("Cyber Visor"),
    FIERCE_PVP("Fierce PvP"),
    COZY_SOFT("Cozy Soft"),
    MYTHIC_GLOW("Mythic Glow")
}

enum class ClothingTopStyle(val label: String) {
    STREET_HOODIE("Street Hoodie"),
    CYBER_JACKET("Cyber Jacket"),
    MEDIEVAL_PLATE("Knight Tunic"),
    COZY_SWEATER("Knit Sweater"),
    ANIME_HAORI("Anime Haori"),
    TACTICAL_VEST("Tactical Vest"),
    ROYAL_COAT("Royal Coat"),
    VARSITY_BOMBER("Varsity Bomber")
}

enum class ClothingBottomStyle(val label: String) {
    CARGO_JOGGERS("Cargo Joggers"),
    ARMORED_GREAVES("Knight Greaves"),
    DENIM_SNEAKERS("Denim & Kicks"),
    TECHWEAR_STRAPS("Techwear"),
    COZY_SHORTS("Cozy Shorts"),
    ROYAL_BOOTS("Royal Boots")
}

enum class HeadAccessory(val label: String) {
    NONE("None"),
    HEADPHONES("Headphones"),
    GOLD_CROWN("Crown"),
    TECH_GOGGLES("Tech Goggles"),
    CAT_EARS("Cat Ears"),
    NINJA_SCARF("Ninja Mask")
}

data class CharacterBuildConfig(
    val bodyStructure: BodyStructure = BodyStructure.STANDARD_WIDE,
    val skinTone: SkinTonePreset = SkinTonePreset.WARM_PEACH,
    val hairStyle: HairStyle = HairStyle.CYBER_UNDERCUT,
    val hairColor: Int = Color.rgb(34, 38, 52),
    val eyeStyle: EyeStyle = EyeStyle.ANIME_SPARKLE,
    val eyeColor: Int = Color.rgb(34, 211, 238),
    val topStyle: ClothingTopStyle = ClothingTopStyle.CYBER_JACKET,
    val topPrimaryColor: Int = Color.rgb(28, 34, 48),
    val topAccentColor: Int = Color.rgb(82, 196, 26),
    val bottomStyle: ClothingBottomStyle = ClothingBottomStyle.TECHWEAR_STRAPS,
    val bottomColor: Int = Color.rgb(38, 44, 58),
    val shoeColor: Int = Color.rgb(236, 240, 246),
    val accessory: HeadAccessory = HeadAccessory.HEADPHONES
)

object CharacterCustomizationEngine {

    val hairColorSwatches: List<Int> = listOf(
        Color.rgb(26, 28, 34),
        Color.rgb(74, 48, 32),
        Color.rgb(162, 74, 42),
        Color.rgb(232, 194, 96),
        Color.rgb(232, 238, 246),
        Color.rgb(142, 72, 218),
        Color.rgb(236, 72, 140),
        Color.rgb(34, 196, 218),
        Color.rgb(42, 186, 112),
        Color.rgb(212, 48, 62)
    )

    val eyeColorSwatches: List<Int> = listOf(
        Color.rgb(34, 211, 238),
        Color.rgb(82, 196, 26),
        Color.rgb(72, 128, 244),
        Color.rgb(168, 85, 247),
        Color.rgb(244, 63, 94),
        Color.rgb(245, 184, 46),
        Color.rgb(78, 52, 36),
        Color.rgb(240, 248, 255)
    )

    val outfitColorSwatches: List<Int> = listOf(
        Color.rgb(28, 34, 48),
        Color.rgb(82, 196, 26),
        Color.rgb(34, 186, 214),
        Color.rgb(138, 72, 224),
        Color.rgb(214, 48, 66),
        Color.rgb(242, 178, 44),
        Color.rgb(236, 98, 152),
        Color.rgb(232, 236, 242),
        Color.rgb(54, 98, 168),
        Color.rgb(112, 82, 58)
    )

    fun randomize(seed: Long = System.nanoTime()): CharacterBuildConfig {
        val rng = Random(seed)
        return CharacterBuildConfig(
            bodyStructure = BodyStructure.entries[rng.nextInt(BodyStructure.entries.size)],
            skinTone = SkinTonePreset.entries[rng.nextInt(SkinTonePreset.entries.size)],
            hairStyle = HairStyle.entries[rng.nextInt(HairStyle.entries.size)],
            hairColor = hairColorSwatches[rng.nextInt(hairColorSwatches.size)],
            eyeStyle = EyeStyle.entries[rng.nextInt(EyeStyle.entries.size)],
            eyeColor = eyeColorSwatches[rng.nextInt(eyeColorSwatches.size)],
            topStyle = ClothingTopStyle.entries[rng.nextInt(ClothingTopStyle.entries.size)],
            topPrimaryColor = outfitColorSwatches[rng.nextInt(outfitColorSwatches.size)],
            topAccentColor = outfitColorSwatches[rng.nextInt(outfitColorSwatches.size)],
            bottomStyle = ClothingBottomStyle.entries[rng.nextInt(ClothingBottomStyle.entries.size)],
            bottomColor = outfitColorSwatches[rng.nextInt(outfitColorSwatches.size)],
            shoeColor = outfitColorSwatches[rng.nextInt(outfitColorSwatches.size)],
            accessory = HeadAccessory.entries[rng.nextInt(HeadAccessory.entries.size)]
        )
    }

    fun buildPixels(config: CharacterBuildConfig): IntArray {
        val model = config.bodyStructure.modelType
        val pixels = SkinPixelUtils.createBlankPixels()

        val skin = config.skinTone.baseColor
        val skinShade = config.skinTone.shadeColor
        val hair = config.hairColor
        val hairLight = adjustBrightness(hair, 1.24f)
        val hairDark = adjustBrightness(hair, 0.78f)
        val top = config.topPrimaryColor
        val topShade = adjustBrightness(top, 0.78f)
        val topLight = adjustBrightness(top, 1.18f)
        val accent = config.topAccentColor
        val bottom = config.bottomColor
        val bottomShade = adjustBrightness(bottom, 0.76f)
        val shoe = config.shoeColor
        val shoeShade = adjustBrightness(shoe, 0.74f)

        // 1. Base skin fill across head, body, arms, legs
        BodyPart.entries.forEach { part ->
            SkinPixelUtils.fillBoxSolid(pixels, part, SkinLayer.BASE, model, skin)
        }

        // Subtle face & limb depth shading
        val headFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        for (x in 0..7) {
            setPx(pixels, headFront.x + x, headFront.y + 7, skinShade)
        }
        setPx(pixels, headFront.x + 3, headFront.y + 6, adjustBrightness(skinShade, 0.90f))
        setPx(pixels, headFront.x + 4, headFront.y + 6, adjustBrightness(skinShade, 0.90f))

        // 2. Eyes & Expression
        applyEyes(pixels, headFront, config.eyeStyle, config.eyeColor, skinShade, hairDark)

        // 3. Hairstyle (Base + Overlay depth)
        applyHair(pixels, model, config.hairStyle, hair, hairLight, hairDark)

        // 4. Clothing Top (Body + Arms)
        applyTop(pixels, model, config.topStyle, config.bodyStructure, top, topLight, topShade, accent, skin, skinShade)

        // 5. Clothing Bottom & Footwear (Legs)
        applyBottom(pixels, model, config.bottomStyle, bottom, bottomShade, accent, shoe, shoeShade, skin)

        // 6. Independent Head Accessories
        applyAccessory(pixels, model, config.accessory, accent, hairLight)

        return pixels
    }

    private fun applyEyes(
        pixels: IntArray,
        hf: UvRect,
        style: EyeStyle,
        eyeColor: Int,
        skinShade: Int,
        browColor: Int
    ) {
        val white = Color.rgb(245, 248, 252)
        val darkEye = adjustBrightness(eyeColor, 0.65f)
        when (style) {
            EyeStyle.CLASSIC -> {
                setPx(pixels, hf.x + 1, hf.y + 4, white)
                setPx(pixels, hf.x + 2, hf.y + 4, eyeColor)
                setPx(pixels, hf.x + 5, hf.y + 4, eyeColor)
                setPx(pixels, hf.x + 6, hf.y + 4, white)
            }
            EyeStyle.ANIME_SPARKLE -> {
                // 2px tall bright eyes with white highlight
                setPx(pixels, hf.x + 1, hf.y + 3, browColor)
                setPx(pixels, hf.x + 2, hf.y + 3, browColor)
                setPx(pixels, hf.x + 5, hf.y + 3, browColor)
                setPx(pixels, hf.x + 6, hf.y + 3, browColor)

                setPx(pixels, hf.x + 1, hf.y + 4, white)
                setPx(pixels, hf.x + 2, hf.y + 4, darkEye)
                setPx(pixels, hf.x + 1, hf.y + 5, eyeColor)
                setPx(pixels, hf.x + 2, hf.y + 5, eyeColor)

                setPx(pixels, hf.x + 5, hf.y + 4, darkEye)
                setPx(pixels, hf.x + 6, hf.y + 4, white)
                setPx(pixels, hf.x + 5, hf.y + 5, eyeColor)
                setPx(pixels, hf.x + 6, hf.y + 5, eyeColor)
            }
            EyeStyle.CYBER_VISOR -> {
                for (x in 0..7) {
                    val col = if (x in 1..6) eyeColor else Color.rgb(24, 28, 36)
                    setPx(pixels, hf.x + x, hf.y + 4, col)
                    setPx(pixels, hf.x + x, hf.y + 3, Color.rgb(28, 34, 46))
                }
                setPx(pixels, hf.x + 2, hf.y + 4, white)
                setPx(pixels, hf.x + 3, hf.y + 4, adjustBrightness(eyeColor, 1.35f))
            }
            EyeStyle.FIERCE_PVP -> {
                setPx(pixels, hf.x + 1, hf.y + 3, browColor)
                setPx(pixels, hf.x + 2, hf.y + 3, Color.rgb(18, 18, 22))
                setPx(pixels, hf.x + 5, hf.y + 3, Color.rgb(18, 18, 22))
                setPx(pixels, hf.x + 6, hf.y + 3, browColor)
                setPx(pixels, hf.x + 1, hf.y + 4, Color.rgb(24, 24, 28))
                setPx(pixels, hf.x + 2, hf.y + 4, eyeColor)
                setPx(pixels, hf.x + 5, hf.y + 4, eyeColor)
                setPx(pixels, hf.x + 6, hf.y + 4, Color.rgb(24, 24, 28))
            }
            EyeStyle.COZY_SOFT -> {
                val blush = Color.rgb(236, 148, 156)
                setPx(pixels, hf.x + 1, hf.y + 4, white)
                setPx(pixels, hf.x + 2, hf.y + 4, darkEye)
                setPx(pixels, hf.x + 5, hf.y + 4, darkEye)
                setPx(pixels, hf.x + 6, hf.y + 4, white)
                setPx(pixels, hf.x + 0, hf.y + 5, blush)
                setPx(pixels, hf.x + 7, hf.y + 5, blush)
            }
            EyeStyle.MYTHIC_GLOW -> {
                val glow = adjustBrightness(eyeColor, 1.4f)
                setPx(pixels, hf.x + 1, hf.y + 4, glow)
                setPx(pixels, hf.x + 2, hf.y + 4, white)
                setPx(pixels, hf.x + 5, hf.y + 4, white)
                setPx(pixels, hf.x + 6, hf.y + 4, glow)
                setPx(pixels, hf.x + 1, hf.y + 5, skinShade)
                setPx(pixels, hf.x + 6, hf.y + 5, skinShade)
            }
        }
    }

    private fun applyHair(
        pixels: IntArray,
        model: SkinModelType,
        style: HairStyle,
        hair: Int,
        hairLight: Int,
        hairDark: Int
    ) {
        val top = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.BASE, model)
        val back = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.BACK, SkinLayer.BASE, model)
        val left = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.LEFT, SkinLayer.BASE, model)
        val right = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.RIGHT, SkinLayer.BASE, model)
        val front = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, model)
        val frontOv = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
        val topOv = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.OVERLAY, model)
        val backOv = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.BACK, SkinLayer.OVERLAY, model)
        val leftOv = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.LEFT, SkinLayer.OVERLAY, model)
        val rightOv = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.RIGHT, SkinLayer.OVERLAY, model)

        // Base top & upper crown
        for (y in 0..7) {
            for (x in 0..7) {
                val c = if ((x + y) % 3 == 0) hairLight else if ((x * 2 + y) % 5 == 0) hairDark else hair
                setPx(pixels, top.x + x, top.y + y, c)
                if (y <= 5) setPx(pixels, back.x + x, back.y + y, c)
            }
        }

        val sideDepth = when (style) {
            HairStyle.CYBER_UNDERCUT -> 2
            HairStyle.SHORT_TEXTURED, HairStyle.SPIKY_ANIME -> 4
            HairStyle.SLEEK_BOB, HairStyle.FLOWING_LONG, HairStyle.BRAIDED_BACK -> 7
            HairStyle.HIGH_PONYTAIL, HairStyle.CURLY_AFRO -> 5
        }
        for (y in 0..sideDepth) {
            for (x in 0..7) {
                val c = if (y == sideDepth) hairDark else if ((x + y) % 3 == 0) hairLight else hair
                if (style != HairStyle.CYBER_UNDERCUT || y <= 1) {
                    setPx(pixels, left.x + x, left.y + y, c)
                    setPx(pixels, right.x + x, right.y + y, c)
                }
            }
        }

        // Front hairline + distinctive overlay bangs
        for (x in 0..7) {
            setPx(pixels, front.x + x, front.y + 0, hair)
            setPx(pixels, front.x + x, front.y + 1, if (x % 2 == 0) hairLight else hair)
        }

        when (style) {
            HairStyle.SHORT_TEXTURED -> {
                for (x in 0..7) setPx(pixels, frontOv.x + x, frontOv.y + 0, hairLight)
                setPx(pixels, frontOv.x + 0, frontOv.y + 2, hairDark)
                setPx(pixels, frontOv.x + 7, frontOv.y + 2, hairDark)
                setPx(pixels, frontOv.x + 3, frontOv.y + 2, hair)
            }
            HairStyle.SPIKY_ANIME -> {
                for (x in 0..7) {
                    val spike = if (x in listOf(0, 2, 4, 7)) 3 else 2
                    for (y in 0 until spike) {
                        setPx(pixels, frontOv.x + x, frontOv.y + y, if (y == 0) hairLight else hair)
                    }
                    setPx(pixels, topOv.x + x, topOv.y + (x % 3), hairLight)
                }
            }
            HairStyle.FLOWING_LONG -> {
                for (y in 0..7) {
                    setPx(pixels, back.x + 0, back.y + y, hairDark)
                    for (x in 0..7) setPx(pixels, back.x + x, back.y + y, if (x % 2 == 0) hair else hairLight)
                }
                for (y in 0..6) {
                    setPx(pixels, frontOv.x + 0, frontOv.y + y, hair)
                    setPx(pixels, frontOv.x + 7, frontOv.y + y, hair)
                }
                // Drape hair onto upper back torso overlay
                val bodyBackOv = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.BACK, SkinLayer.OVERLAY, model)
                for (y in 0..5) {
                    for (x in 1..6) {
                        setPx(pixels, bodyBackOv.x + x, bodyBackOv.y + y, if ((x + y) % 3 == 0) hairLight else hair)
                    }
                }
            }
            HairStyle.CYBER_UNDERCUT -> {
                // Shaved buzz fade on sides + bold sweeping top
                val buzz = adjustBrightness(hairDark, 0.7f)
                for (y in 2..4) {
                    for (x in 1..6) {
                        setPx(pixels, left.x + x, left.y + y, buzz)
                        setPx(pixels, right.x + x, right.y + y, buzz)
                    }
                }
                for (x in 1..7) {
                    setPx(pixels, frontOv.x + x, frontOv.y + 0, hairLight)
                    if (x >= 3) setPx(pixels, frontOv.x + x, frontOv.y + 1, hair)
                    if (x >= 5) setPx(pixels, frontOv.x + x, frontOv.y + 2, hairDark)
                }
                for (x in 2..5) {
                    for (y in 0..7) setPx(pixels, topOv.x + x, topOv.y + y, hairLight)
                }
            }
            HairStyle.HIGH_PONYTAIL -> {
                for (x in 0..7) setPx(pixels, frontOv.x + x, frontOv.y + 1, hair)
                for (y in 2..7) {
                    for (x in 2..5) setPx(pixels, backOv.x + x, backOv.y + y, if (y == 2) hairLight else hair)
                }
                val bodyBackOv = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.BACK, SkinLayer.OVERLAY, model)
                for (y in 0..4) {
                    setPx(pixels, bodyBackOv.x + 3, bodyBackOv.y + y, hair)
                    setPx(pixels, bodyBackOv.x + 4, bodyBackOv.y + y, hairLight)
                }
            }
            HairStyle.CURLY_AFRO -> {
                listOf(topOv, backOv, leftOv, rightOv).forEach { r ->
                    for (y in 0..if (r == topOv) 7 else 4) {
                        for (x in 0..7) {
                            if ((x + y) % 2 == 0) setPx(pixels, r.x + x, r.y + y, hair)
                            else setPx(pixels, r.x + x, r.y + y, hairDark)
                        }
                    }
                }
                for (x in 0..7) {
                    setPx(pixels, frontOv.x + x, frontOv.y + 0, hairDark)
                    setPx(pixels, frontOv.x + x, frontOv.y + 1, if (x % 2 == 0) hair else hairLight)
                }
            }
            HairStyle.SLEEK_BOB -> {
                for (y in 0..5) {
                    setPx(pixels, frontOv.x + 0, frontOv.y + y, hairLight)
                    setPx(pixels, frontOv.x + 7, frontOv.y + y, hairLight)
                }
                for (x in 1..6) setPx(pixels, frontOv.x + x, frontOv.y + 1, hair)
                for (y in 0..6) {
                    for (x in 0..7) setPx(pixels, back.x + x, back.y + y, hair)
                }
            }
            HairStyle.BRAIDED_BACK -> {
                for (x in 0..7) setPx(pixels, frontOv.x + x, frontOv.y + 0, hair)
                setPx(pixels, frontOv.x + 0, frontOv.y + 2, hair)
                setPx(pixels, frontOv.x + 7, frontOv.y + 2, hair)
                val bodyBackOv = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.BACK, SkinLayer.OVERLAY, model)
                for (y in 0..7) {
                    val col = if (y % 2 == 0) hairLight else hairDark
                    setPx(pixels, bodyBackOv.x + 3, bodyBackOv.y + y, col)
                    setPx(pixels, bodyBackOv.x + 4, bodyBackOv.y + y, if (y % 2 == 0) hairDark else hairLight)
                }
            }
        }
    }

    private fun applyTop(
        pixels: IntArray,
        model: SkinModelType,
        style: ClothingTopStyle,
        structure: BodyStructure,
        top: Int,
        topLight: Int,
        topShade: Int,
        accent: Int,
        skin: Int,
        skinShade: Int
    ) {
        // Fill body with top primary
        SkinPixelUtils.fillBoxSolid(pixels, BodyPart.BODY, SkinLayer.BASE, model, top)
        val bf = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.BASE, model)
        val bb = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.BACK, SkinLayer.BASE, model)
        val bfo = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.OVERLAY, model)

        // Arms sleeve depth
        val sleeveLen = when (style) {
            ClothingTopStyle.TACTICAL_VEST -> 4
            ClothingTopStyle.VARSITY_BOMBER, ClothingTopStyle.STREET_HOODIE,
            ClothingTopStyle.CYBER_JACKET, ClothingTopStyle.COZY_SWEATER,
            ClothingTopStyle.ROYAL_COAT -> 10
            ClothingTopStyle.MEDIEVAL_PLATE -> 9
            ClothingTopStyle.ANIME_HAORI -> 8
        }
        listOf(BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM).forEach { arm ->
            CubeFace.entries.forEach { face ->
                val r = SkinUvMap.getFaceRect(arm, face, SkinLayer.BASE, model)
                val ro = SkinUvMap.getFaceRect(arm, face, SkinLayer.OVERLAY, model)
                if (face == CubeFace.TOP) {
                    for (y in 0 until r.height) for (x in 0 until r.width) setPx(pixels, r.x + x, r.y + y, topLight)
                } else if (face != CubeFace.BOTTOM) {
                    for (y in 0 until sleeveLen.coerceAtMost(r.height)) {
                        for (x in 0 until r.width) {
                            val col = when {
                                style == ClothingTopStyle.VARSITY_BOMBER -> Color.rgb(236, 240, 246)
                                y == sleeveLen - 1 -> accent
                                else -> if (x == 0) topShade else top
                            }
                            setPx(pixels, r.x + x, r.y + y, col)
                        }
                    }
                    if (structure.shoulderHighlight) {
                        for (y in 0..2) for (x in 0 until r.width) setPx(pixels, ro.x + x, ro.y + y, accent)
                    }
                }
            }
        }

        // Torso details by style
        when (style) {
            ClothingTopStyle.STREET_HOODIE -> {
                for (y in 0..10) {
                    setPx(pixels, bf.x + 2, bf.y + y, if (y in 1..4) Color.WHITE else top)
                    setPx(pixels, bf.x + 5, bf.y + y, if (y in 1..4) Color.WHITE else top)
                }
                for (x in 1..6) {
                    setPx(pixels, bfo.x + x, bfo.y + 8, topShade)
                    setPx(pixels, bfo.x + x, bfo.y + 9, topShade)
                    setPx(pixels, bf.x + x, bf.y + 11, accent)
                }
            }
            ClothingTopStyle.CYBER_JACKET -> {
                for (y in 0..11) {
                    setPx(pixels, bf.x + 3, bf.y + y, accent)
                    setPx(pixels, bf.x + 4, bf.y + y, topShade)
                }
                for (x in 1..6) {
                    setPx(pixels, bfo.x + x, bfo.y + 0, accent)
                    setPx(pixels, bb.x + x, bb.y + 4, accent)
                    setPx(pixels, bb.x + x, bb.y + 5, topLight)
                }
            }
            ClothingTopStyle.MEDIEVAL_PLATE -> {
                val steel = Color.rgb(164, 174, 188)
                val steelDark = Color.rgb(108, 118, 134)
                for (y in 1..9) {
                    for (x in 1..6) {
                        setPx(pixels, bfo.x + x, bfo.y + y, if (x in 3..4 && y in 2..6) accent else if ((x + y) % 2 == 0) steel else steelDark)
                    }
                }
                for (x in 0..7) setPx(pixels, bf.x + x, bf.y + 10, Color.rgb(112, 72, 42))
            }
            ClothingTopStyle.COZY_SWEATER -> {
                for (y in 0..11) {
                    for (x in 0..7) {
                        val knit = if (y in listOf(3, 7)) accent else if ((x + y) % 2 == 0) topLight else top
                        setPx(pixels, bf.x + x, bf.y + y, knit)
                        setPx(pixels, bb.x + x, bb.y + y, knit)
                    }
                }
            }
            ClothingTopStyle.ANIME_HAORI -> {
                for (y in 0..11) {
                    for (x in 0..7) {
                        val col = when {
                            x in 3..4 -> Color.rgb(242, 240, 246)
                            (x + y) % 2 == 0 -> top
                            else -> accent
                        }
                        setPx(pixels, bf.x + x, bf.y + y, col)
                    }
                }
                for (x in 0..7) setPx(pixels, bfo.x + x, bfo.y + 8, Color.rgb(244, 198, 64))
            }
            ClothingTopStyle.TACTICAL_VEST -> {
                for (y in 1..10) {
                    for (x in 1..6) setPx(pixels, bfo.x + x, bfo.y + y, if (y in listOf(2, 6, 9)) topShade else topLight)
                }
                setPx(pixels, bfo.x + 2, bfo.y + 3, accent)
                setPx(pixels, bfo.x + 5, bfo.y + 3, accent)
            }
            ClothingTopStyle.ROYAL_COAT -> {
                val gold = Color.rgb(246, 202, 62)
                for (y in 0..11) {
                    setPx(pixels, bf.x + 3, bf.y + y, Color.WHITE)
                    setPx(pixels, bf.x + 4, bf.y + y, Color.WHITE)
                    if (y % 2 == 1) setPx(pixels, bf.x + 3, bf.y + y, gold)
                    setPx(pixels, bfo.x + 2, bfo.y + y, gold)
                    setPx(pixels, bfo.x + 5, bfo.y + y, gold)
                }
                for (x in 1..6) for (y in 0..11) setPx(pixels, bb.x + x, bb.y + y, accent)
            }
            ClothingTopStyle.VARSITY_BOMBER -> {
                for (y in 0..11) {
                    setPx(pixels, bf.x + 3, bf.y + y, Color.WHITE)
                    setPx(pixels, bf.x + 4, bf.y + y, accent)
                }
                setPx(pixels, bfo.x + 1, bfo.y + 3, accent)
                setPx(pixels, bfo.x + 1, bfo.y + 4, accent)
                for (x in 0..7) setPx(pixels, bf.x + x, bf.y + 11, Color.WHITE)
            }
        }

        // Neck V cutout
        setPx(pixels, bf.x + 3, bf.y + 0, skin)
        setPx(pixels, bf.x + 4, bf.y + 0, skinShade)

        // Compact waist taper shading
        if (structure.compactWaist) {
            for (y in 7..11) {
                setPx(pixels, bf.x + 0, bf.y + y, topShade)
                setPx(pixels, bf.x + 7, bf.y + y, topShade)
            }
        }
    }

    private fun applyBottom(
        pixels: IntArray,
        model: SkinModelType,
        style: ClothingBottomStyle,
        bottom: Int,
        bottomShade: Int,
        accent: Int,
        shoe: Int,
        shoeShade: Int,
        skin: Int
    ) {
        listOf(BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG).forEach { leg ->
            CubeFace.entries.forEach { face ->
                val r = SkinUvMap.getFaceRect(leg, face, SkinLayer.BASE, model)
                val ro = SkinUvMap.getFaceRect(leg, face, SkinLayer.OVERLAY, model)
                if (face == CubeFace.BOTTOM) {
                    for (y in 0 until r.height) for (x in 0 until r.width) setPx(pixels, r.x + x, r.y + y, shoeShade)
                } else if (face != CubeFace.TOP) {
                    for (y in 0 until r.height) {
                        for (x in 0 until r.width) {
                            val col = when {
                                y >= 10 -> if (y == 11) shoeShade else shoe
                                style == ClothingBottomStyle.COZY_SHORTS && y in 5..9 -> skin
                                style == ClothingBottomStyle.ARMORED_GREAVES && y in 6..9 -> Color.rgb(148, 158, 174)
                                style == ClothingBottomStyle.ROYAL_BOOTS && y in 7..9 -> shoe
                                else -> if (x == 0 || y == 0) bottomShade else bottom
                            }
                            setPx(pixels, r.x + x, r.y + y, col)
                        }
                    }
                    when (style) {
                        ClothingBottomStyle.CARGO_JOGGERS -> {
                            setPx(pixels, ro.x + 1, ro.y + 5, bottomShade)
                            setPx(pixels, ro.x + 2, ro.y + 5, bottomShade)
                            setPx(pixels, ro.x + 1, ro.y + 6, accent)
                        }
                        ClothingBottomStyle.TECHWEAR_STRAPS -> {
                            for (x in 0 until r.width) {
                                setPx(pixels, ro.x + x, ro.y + 4, accent)
                                setPx(pixels, ro.x + x, ro.y + 8, Color.rgb(22, 26, 34))
                            }
                        }
                        ClothingBottomStyle.DENIM_SNEAKERS -> {
                            setPx(pixels, r.x + 1, r.y + 10, Color.WHITE)
                            setPx(pixels, r.x + 2, r.y + 10, Color.WHITE)
                        }
                        ClothingBottomStyle.ARMORED_GREAVES -> {
                            setPx(pixels, ro.x + 1, ro.y + 6, accent)
                            setPx(pixels, ro.x + 2, ro.y + 6, accent)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun applyAccessory(
        pixels: IntArray,
        model: SkinModelType,
        accessory: HeadAccessory,
        accent: Int,
        hairLight: Int
    ) {
        val hf = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, model)
        val ht = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.TOP, SkinLayer.OVERLAY, model)
        val hl = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.LEFT, SkinLayer.OVERLAY, model)
        val hr = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.RIGHT, SkinLayer.OVERLAY, model)

        when (accessory) {
            HeadAccessory.NONE -> Unit
            HeadAccessory.HEADPHONES -> {
                val band = Color.rgb(28, 32, 42)
                for (x in 0..7) setPx(pixels, ht.x + x, ht.y + 4, band)
                listOf(hl, hr).forEach { side ->
                    for (y in 2..5) {
                        for (x in 2..5) {
                            val isCore = x in 3..4 && y in 3..4
                            setPx(pixels, side.x + x, side.y + y, if (isCore) accent else band)
                        }
                    }
                }
            }
            HeadAccessory.GOLD_CROWN -> {
                val gold = Color.rgb(252, 206, 48)
                val gem = Color.rgb(232, 46, 78)
                listOf(hf, hl, hr, SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.BACK, SkinLayer.OVERLAY, model)).forEach { f ->
                    for (x in 0..7) {
                        setPx(pixels, f.x + x, f.y + 1, gold)
                        if (x % 2 == 0) setPx(pixels, f.x + x, f.y + 0, gold)
                    }
                }
                setPx(pixels, hf.x + 3, hf.y + 1, gem)
                setPx(pixels, hf.x + 4, hf.y + 1, Color.rgb(52, 212, 242))
            }
            HeadAccessory.TECH_GOGGLES -> {
                val frame = Color.rgb(36, 42, 54)
                for (x in 0..7) {
                    setPx(pixels, hf.x + x, hf.y + 1, frame)
                    setPx(pixels, hf.x + x, hf.y + 2, if (x in listOf(1, 2, 5, 6)) accent else frame)
                }
                setPx(pixels, hf.x + 1, hf.y + 2, Color.WHITE)
                setPx(pixels, hf.x + 5, hf.y + 2, Color.WHITE)
            }
            HeadAccessory.CAT_EARS -> {
                val inner = Color.rgb(248, 152, 182)
                setPx(pixels, hf.x + 0, hf.y + 0, hairLight)
                setPx(pixels, hf.x + 1, hf.y + 0, inner)
                setPx(pixels, hf.x + 6, hf.y + 0, inner)
                setPx(pixels, hf.x + 7, hf.y + 0, hairLight)
                setPx(pixels, ht.x + 0, ht.y + 6, hairLight)
                setPx(pixels, ht.x + 7, ht.y + 6, hairLight)
            }
            HeadAccessory.NINJA_SCARF -> {
                val mask = Color.rgb(22, 26, 34)
                for (y in 5..7) {
                    for (x in 0..7) {
                        setPx(pixels, hf.x + x, hf.y + y, if (y == 7) accent else mask)
                    }
                }
            }
        }
    }

    private fun adjustBrightness(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun setPx(pixels: IntArray, x: Int, y: Int, color: Int) {
        if (x in 0 until 64 && y in 0 until 64) {
            pixels[y * 64 + x] = color
        }
    }
}
