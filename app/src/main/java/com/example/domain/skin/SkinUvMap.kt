package com.example.domain.skin

import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType

data class UvRect(val x: Int, val y: Int, val width: Int, val height: Int)

object SkinUvMap {

    data class PartBox(val u: Int, val v: Int, val w: Int, val h: Int, val d: Int)

    fun getPartBox(
        part: BodyPart,
        layer: SkinLayer,
        modelType: SkinModelType
    ): PartBox {
        val armWidth = if (modelType == SkinModelType.SLIM) 3 else 4
        return when (part) {
            BodyPart.HEAD -> if (layer == SkinLayer.BASE) PartBox(0, 0, 8, 8, 8) else PartBox(32, 0, 8, 8, 8)
            BodyPart.BODY -> if (layer == SkinLayer.BASE) PartBox(16, 16, 8, 12, 4) else PartBox(16, 32, 8, 12, 4)
            BodyPart.RIGHT_ARM -> if (layer == SkinLayer.BASE) PartBox(40, 16, armWidth, 12, 4) else PartBox(40, 32, armWidth, 12, 4)
            BodyPart.LEFT_ARM -> if (layer == SkinLayer.BASE) PartBox(32, 48, armWidth, 12, 4) else PartBox(48, 48, armWidth, 12, 4)
            BodyPart.RIGHT_LEG -> if (layer == SkinLayer.BASE) PartBox(0, 16, 4, 12, 4) else PartBox(0, 32, 4, 12, 4)
            BodyPart.LEFT_LEG -> if (layer == SkinLayer.BASE) PartBox(16, 48, 4, 12, 4) else PartBox(0, 48, 4, 12, 4)
        }
    }

    fun getFaceRect(
        part: BodyPart,
        face: CubeFace,
        layer: SkinLayer,
        modelType: SkinModelType
    ): UvRect {
        val box = getPartBox(part, layer, modelType)
        val u = box.u
        val v = box.v
        val w = box.w
        val h = box.h
        val d = box.d
        return when (face) {
            CubeFace.TOP -> UvRect(u + d, v, w, d)
            CubeFace.BOTTOM -> UvRect(u + d + w, v, w, d)
            CubeFace.RIGHT -> UvRect(u, v + d, d, h)
            CubeFace.FRONT -> UvRect(u + d, v + d, w, h)
            CubeFace.LEFT -> UvRect(u + d + w, v + d, d, h)
            CubeFace.BACK -> UvRect(u + d + w + d, v + d, w, h)
        }
    }
}
