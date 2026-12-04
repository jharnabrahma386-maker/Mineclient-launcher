package com.example

import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinUvMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun uvMap_allFacesStayWithin64x64Atlas() {
        for (model in SkinModelType.entries) {
            for (part in BodyPart.entries) {
                for (layer in SkinLayer.entries) {
                    for (face in CubeFace.entries) {
                        val rect = SkinUvMap.getFaceRect(part, face, layer, model)
                        assertTrue("x >= 0", rect.x >= 0)
                        assertTrue("y >= 0", rect.y >= 0)
                        assertTrue("x+w <= 64", rect.x + rect.width <= 64)
                        assertTrue("y+h <= 64", rect.y + rect.height <= 64)
                    }
                }
            }
        }
    }

    @Test
    fun uvMap_slimArmsAre3PxWide_classicAre4PxWide() {
        val classicArm = SkinUvMap.getFaceRect(
            BodyPart.RIGHT_ARM,
            CubeFace.FRONT,
            SkinLayer.BASE,
            SkinModelType.CLASSIC
        )
        val slimArm = SkinUvMap.getFaceRect(
            BodyPart.RIGHT_ARM,
            CubeFace.FRONT,
            SkinLayer.BASE,
            SkinModelType.SLIM
        )
        assertEquals(4, classicArm.width)
        assertEquals(3, slimArm.width)
    }

    @Test
    fun floodFill_onlyFillsInsideTargetRect() {
        val pixels = SkinPixelUtils.createBlankPixels()
        val rect = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, SkinModelType.CLASSIC)
        val filledColor = 0xFF52C41A.toInt()
        val result = SkinPixelUtils.floodFillInRect(pixels, rect, 2, 2, filledColor)

        assertEquals(filledColor, result[(rect.y + 0) * 64 + (rect.x + 0)])
        assertEquals(filledColor, result[(rect.y + 7) * 64 + (rect.x + 7)])
        assertEquals(0, result[0])
    }
}
