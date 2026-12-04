package com.example.domain.skin

import android.graphics.Color
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType

data class DefaultCharacterModel(
    val id: String,
    val name: String,
    val modelType: SkinModelType,
    val roleTag: String,
    val accentColor: Int,
    val buildPixels: () -> IntArray
)

object DefaultCharacterModels {

    val all: List<DefaultCharacterModel> = listOf(
        DefaultCharacterModel(
            id = "char_ari",
            name = "Ari",
            modelType = SkinModelType.CLASSIC,
            roleTag = "Wide 4px",
            accentColor = Color.rgb(74, 156, 98),
            buildPixels = ::buildAri
        ),
        DefaultCharacterModel(
            id = "char_eve",
            name = "Eve",
            modelType = SkinModelType.SLIM,
            roleTag = "Slim 3px",
            accentColor = Color.rgb(168, 92, 232),
            buildPixels = ::buildEve
        ),
        DefaultCharacterModel(
            id = "char_juri",
            name = "Juri",
            modelType = SkinModelType.CLASSIC,
            roleTag = "Wide 4px",
            accentColor = Color.rgb(212, 54, 66),
            buildPixels = ::buildJuri
        ),
        DefaultCharacterModel(
            id = "char_noor",
            name = "Noor",
            modelType = SkinModelType.SLIM,
            roleTag = "Slim 3px",
            accentColor = Color.rgb(236, 92, 68),
            buildPixels = ::buildNoor
        ),
        DefaultCharacterModel(
            id = "char_sunny",
            name = "Sunny",
            modelType = SkinModelType.CLASSIC,
            roleTag = "Wide 4px",
            accentColor = Color.rgb(238, 186, 48),
            buildPixels = ::buildSunny
        ),
        DefaultCharacterModel(
            id = "char_kai",
            name = "Kai",
            modelType = SkinModelType.SLIM,
            roleTag = "Slim 3px",
            accentColor = Color.rgb(42, 198, 212),
            buildPixels = ::buildKai
        ),
        DefaultCharacterModel(
            id = "char_makena",
            name = "Makena",
            modelType = SkinModelType.SLIM,
            roleTag = "Slim 3px",
            accentColor = Color.rgb(244, 196, 56),
            buildPixels = ::buildMakena
        ),
        DefaultCharacterModel(
            id = "char_zuri",
            name = "Zuri",
            modelType = SkinModelType.CLASSIC,
            roleTag = "Wide 4px",
            accentColor = Color.rgb(198, 46, 52),
            buildPixels = ::buildZuri
        )
    )

    private fun buildAri(): IntArray {
        val pixels = SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(218, 174, 134),
                skinShade = Color.rgb(188, 144, 106),
                hair = Color.rgb(154, 66, 38),
                hairHighlight = Color.rgb(192, 92, 54),
                eye = Color.rgb(66, 128, 74),
                shirt = Color.rgb(74, 142, 94),
                shirtAccent = Color.rgb(208, 92, 58),
                pants = Color.rgb(62, 54, 48),
                shoes = Color.rgb(76, 46, 32),
                overlayAccent = Color.rgb(218, 102, 64),
                pattern = 1
            ),
            SkinModelType.CLASSIC
        )
        // Warm terracotta scarf collar on body overlay
        val bodyFront = SkinUvMap.getFaceRect(BodyPart.BODY, CubeFace.FRONT, SkinLayer.OVERLAY, SkinModelType.CLASSIC)
        for (x in 1..6) {
            setPx(pixels, bodyFront.x + x, bodyFront.y + 0, Color.rgb(212, 92, 58))
            setPx(pixels, bodyFront.x + x, bodyFront.y + 1, Color.rgb(184, 72, 44))
        }
        return pixels
    }

    private fun buildEve(): IntArray {
        val pixels = SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(142, 94, 66),
                skinShade = Color.rgb(112, 72, 48),
                hair = Color.rgb(118, 62, 168),
                hairHighlight = Color.rgb(164, 98, 224),
                eye = Color.rgb(92, 206, 218),
                shirt = Color.rgb(148, 88, 198),
                shirtAccent = Color.rgb(242, 202, 72),
                pants = Color.rgb(54, 48, 76),
                shoes = Color.rgb(232, 224, 240),
                overlayAccent = Color.rgb(245, 204, 74),
                pattern = 3
            ),
            SkinModelType.SLIM
        )
        // Gold hair clasp & teal sleeve trim
        val headFront = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, SkinModelType.SLIM)
        setPx(pixels, headFront.x + 1, headFront.y + 1, Color.rgb(255, 212, 64))
        setPx(pixels, headFront.x + 6, headFront.y + 1, Color.rgb(255, 212, 64))
        return pixels
    }

    private fun buildJuri(): IntArray {
        return SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(212, 162, 122),
                skinShade = Color.rgb(180, 132, 96),
                hair = Color.rgb(28, 28, 34),
                hairHighlight = Color.rgb(58, 62, 78),
                eye = Color.rgb(64, 46, 36),
                shirt = Color.rgb(194, 46, 58),
                shirtAccent = Color.rgb(242, 236, 224),
                pants = Color.rgb(42, 48, 64),
                shoes = Color.rgb(30, 32, 38),
                overlayAccent = Color.rgb(238, 192, 68),
                pattern = 2
            ),
            SkinModelType.CLASSIC
        )
    }

    private fun buildNoor(): IntArray {
        return SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(174, 122, 86),
                skinShade = Color.rgb(144, 96, 64),
                hair = Color.rgb(42, 30, 24),
                hairHighlight = Color.rgb(74, 52, 40),
                eye = Color.rgb(54, 38, 28),
                shirt = Color.rgb(224, 72, 56),
                shirtAccent = Color.rgb(255, 210, 74),
                pants = Color.rgb(48, 86, 154),
                shoes = Color.rgb(244, 244, 248),
                overlayAccent = Color.rgb(255, 210, 74),
                pattern = 1
            ),
            SkinModelType.SLIM
        )
    }

    private fun buildSunny(): IntArray {
        val pixels = SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(206, 156, 114),
                skinShade = Color.rgb(176, 128, 88),
                hair = Color.rgb(54, 36, 26),
                hairHighlight = Color.rgb(86, 58, 42),
                eye = Color.rgb(68, 138, 186),
                shirt = Color.rgb(236, 186, 48),
                shirtAccent = Color.rgb(58, 112, 168),
                pants = Color.rgb(54, 102, 154),
                shoes = Color.rgb(142, 76, 48),
                overlayAccent = Color.rgb(58, 112, 168),
                pattern = 1
            ),
            SkinModelType.CLASSIC
        )
        // Signature metallic silver-slate left prosthetic arm
        CubeFace.entries.forEach { face ->
            val r = SkinUvMap.getFaceRect(BodyPart.LEFT_ARM, face, SkinLayer.BASE, SkinModelType.CLASSIC)
            for (y in 4 until r.height) {
                for (x in 0 until r.width) {
                    val metal = if ((x + y) % 2 == 0) Color.rgb(156, 166, 178) else Color.rgb(122, 132, 144)
                    setPx(pixels, r.x + x, r.y + y, metal)
                }
            }
        }
        return pixels
    }

    private fun buildKai(): IntArray {
        return SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(244, 206, 184),
                skinShade = Color.rgb(216, 174, 152),
                hair = Color.rgb(112, 62, 118),
                hairHighlight = Color.rgb(162, 98, 172),
                eye = Color.rgb(42, 188, 198),
                shirt = Color.rgb(42, 174, 186),
                shirtAccent = Color.rgb(246, 202, 76),
                pants = Color.rgb(38, 42, 68),
                shoes = Color.rgb(28, 30, 44),
                overlayAccent = Color.rgb(246, 202, 76),
                pattern = 2
            ),
            SkinModelType.SLIM
        )
    }

    private fun buildMakena(): IntArray {
        return SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(118, 76, 52),
                skinShade = Color.rgb(92, 56, 38),
                hair = Color.rgb(28, 22, 22),
                hairHighlight = Color.rgb(58, 46, 46),
                eye = Color.rgb(72, 46, 32),
                shirt = Color.rgb(244, 194, 52),
                shirtAccent = Color.rgb(228, 86, 144),
                pants = Color.rgb(74, 62, 128),
                shoes = Color.rgb(246, 240, 232),
                overlayAccent = Color.rgb(228, 86, 144),
                pattern = 4
            ),
            SkinModelType.SLIM
        )
    }

    private fun buildZuri(): IntArray {
        return SkinPresets.buildStructuredSkin(
            SkinPaletteSpec(
                skinTone = Color.rgb(134, 86, 58),
                skinShade = Color.rgb(104, 64, 42),
                hair = Color.rgb(24, 20, 20),
                hairHighlight = Color.rgb(48, 40, 40),
                eye = Color.rgb(56, 38, 28),
                shirt = Color.rgb(196, 46, 52),
                shirtAccent = Color.rgb(242, 228, 202),
                pants = Color.rgb(56, 64, 78),
                shoes = Color.rgb(128, 74, 44),
                overlayAccent = Color.rgb(242, 228, 202),
                pattern = 1
            ),
            SkinModelType.CLASSIC
        )
    }

    private fun setPx(pixels: IntArray, x: Int, y: Int, color: Int) {
        if (x in 0 until 64 && y in 0 until 64) {
            pixels[y * 64 + x] = color
        }
    }
}
