package com.example.domain.skin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import java.util.ArrayDeque

object SkinPixelUtils {
    const val SKIN_SIZE = 64
    const val PIXEL_COUNT = SKIN_SIZE * SKIN_SIZE

    val EMPTY_SKIN_PIXELS: IntArray = IntArray(PIXEL_COUNT) { Color.TRANSPARENT }

    fun createBlankPixels(): IntArray = IntArray(PIXEL_COUNT) { Color.TRANSPARENT }

    fun bitmapToPixels(bitmap: Bitmap): IntArray {
        val normalized = normalizeTo64x64(bitmap)
        val pixels = IntArray(PIXEL_COUNT)
        normalized.getPixels(pixels, 0, SKIN_SIZE, 0, 0, SKIN_SIZE, SKIN_SIZE)
        if (normalized !== bitmap) {
            normalized.recycle()
        }
        return pixels
    }

    fun pixelsToBitmap(pixels: IntArray): Bitmap {
        val bmp = Bitmap.createBitmap(SKIN_SIZE, SKIN_SIZE, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, SKIN_SIZE, 0, 0, SKIN_SIZE, SKIN_SIZE)
        return bmp
    }

    fun normalizeTo64x64(source: Bitmap): Bitmap {
        if (source.width == 64 && source.height == 64) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        if (source.width == 64 && source.height == 32) {
            val srcPixels = IntArray(64 * 32)
            source.getPixels(srcPixels, 0, 64, 0, 0, 64, 32)
            val dstPixels = IntArray(PIXEL_COUNT)
            // Copy top 64x32 directly
            System.arraycopy(srcPixels, 0, dstPixels, 0, 64 * 32)
            // Copy right leg (0,16..16,32) -> left leg (16,48..32,64)
            for (y in 0 until 16) {
                for (x in 0 until 16) {
                    dstPixels[(48 + y) * 64 + (16 + x)] = srcPixels[(16 + y) * 64 + x]
                }
            }
            // Copy right arm (40,16..56,32) -> left arm (32,48..48,64)
            for (y in 0 until 16) {
                for (x in 0 until 16) {
                    dstPixels[(48 + y) * 64 + (32 + x)] = srcPixels[(16 + y) * 64 + (40 + x)]
                }
            }
            return pixelsToBitmap(dstPixels)
        }
        return Bitmap.createScaledBitmap(source, 64, 64, false).copy(Bitmap.Config.ARGB_8888, false)
    }

    fun floodFillInRect(
        pixels: IntArray,
        rect: UvRect,
        startLocalX: Int,
        startLocalY: Int,
        replacementColor: Int
    ): IntArray {
        if (startLocalX !in 0 until rect.width || startLocalY !in 0 until rect.height) return pixels
        val result = pixels.copyOf()
        val startIdx = (rect.y + startLocalY) * SKIN_SIZE + (rect.x + startLocalX)
        val targetColor = result[startIdx]
        if (targetColor == replacementColor) return result

        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(startLocalX to startLocalY)
        val visited = BooleanArray(rect.width * rect.height)

        while (queue.isNotEmpty()) {
            val (lx, ly) = queue.removeFirst()
            if (lx !in 0 until rect.width || ly !in 0 until rect.height) continue
            val vIdx = ly * rect.width + lx
            if (visited[vIdx]) continue
            visited[vIdx] = true

            val pIdx = (rect.y + ly) * SKIN_SIZE + (rect.x + lx)
            if (result[pIdx] != targetColor) continue

            result[pIdx] = replacementColor
            queue.add((lx + 1) to ly)
            queue.add((lx - 1) to ly)
            queue.add(lx to (ly + 1))
            queue.add(lx to (ly - 1))
        }
        return result
    }

    fun fillBoxSolid(
        pixels: IntArray,
        part: BodyPart,
        layer: SkinLayer,
        modelType: SkinModelType,
        color: Int
    ) {
        CubeFace.entries.forEach { face ->
            val rect = SkinUvMap.getFaceRect(part, face, layer, modelType)
            for (dy in 0 until rect.height) {
                for (dx in 0 until rect.width) {
                    pixels[(rect.y + dy) * SKIN_SIZE + (rect.x + dx)] = color
                }
            }
        }
    }
}
