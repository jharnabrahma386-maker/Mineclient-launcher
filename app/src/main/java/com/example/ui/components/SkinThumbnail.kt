package com.example.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinUvMap

private val frontThumbnailCache = LruCache<Long, ImageBitmap>(128)
private val headAvatarCache = LruCache<Long, ImageBitmap>(48)

fun trimThumbnailCaches(): Int {
    val evicted = frontThumbnailCache.size() + headAvatarCache.size()
    frontThumbnailCache.evictAll()
    headAvatarCache.evictAll()
    return evicted
}

@Composable
fun SkinFrontThumbnail(
    pixels: IntArray,
    modelType: SkinModelType,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(pixels, modelType) {
        val key = computePixelHash(pixels, modelType.ordinal)
        frontThumbnailCache.get(key) ?: renderFrontComposite(pixels, modelType).asImageBitmap().also {
            frontThumbnailCache.put(key, it)
        }
    }
    Image(
        bitmap = imageBitmap,
        contentDescription = stringResource(R.string.cd_skin_preview),
        modifier = modifier,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None
    )
}

@Composable
fun SkinHeadAvatar(
    pixels: IntArray,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.cd_skin_preview)
) {
    val imageBitmap = remember(pixels) {
        val key = computePixelHash(pixels, 99)
        headAvatarCache.get(key) ?: renderHeadComposite(pixels).asImageBitmap().also {
            headAvatarCache.put(key, it)
        }
    }
    Image(
        bitmap = imageBitmap,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.None
    )
}

private fun computePixelHash(pixels: IntArray, salt: Int): Long {
    var h = 1125899906842597L + salt * 31L
    val len = pixels.size
    var i = 0
    while (i < len) {
        h = 31L * h + pixels[i]
        i++
    }
    return h
}

private fun renderHeadComposite(pixels: IntArray): Bitmap {
    val out = IntArray(8 * 8)
    if (pixels.size >= SkinPixelUtils.PIXEL_COUNT) {
        val baseRect = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.BASE, SkinModelType.CLASSIC)
        val overRect = SkinUvMap.getFaceRect(BodyPart.HEAD, CubeFace.FRONT, SkinLayer.OVERLAY, SkinModelType.CLASSIC)
        blitRect(pixels, out, 8, baseRect.x, baseRect.y, 0, 0, 8, 8)
        blitRect(pixels, out, 8, overRect.x, overRect.y, 0, 0, 8, 8)
    }
    return Bitmap.createBitmap(out, 8, 8, Bitmap.Config.ARGB_8888)
}

private fun renderFrontComposite(pixels: IntArray, model: SkinModelType): Bitmap {
    val out = IntArray(16 * 32)
    if (pixels.size >= SkinPixelUtils.PIXEL_COUNT) {
        val armW = if (model == SkinModelType.SLIM) 3 else 4

        fun drawPart(part: BodyPart, layer: SkinLayer, dstX: Int, dstY: Int, w: Int, h: Int) {
            val r = SkinUvMap.getFaceRect(part, CubeFace.FRONT, layer, model)
            blitRect(pixels, out, 16, r.x, r.y, dstX, dstY, w, h)
        }

        drawPart(BodyPart.HEAD, SkinLayer.BASE, 4, 0, 8, 8)
        drawPart(BodyPart.BODY, SkinLayer.BASE, 4, 8, 8, 12)
        drawPart(BodyPart.RIGHT_ARM, SkinLayer.BASE, 4 - armW, 8, armW, 12)
        drawPart(BodyPart.LEFT_ARM, SkinLayer.BASE, 12, 8, armW, 12)
        drawPart(BodyPart.RIGHT_LEG, SkinLayer.BASE, 4, 20, 4, 12)
        drawPart(BodyPart.LEFT_LEG, SkinLayer.BASE, 8, 20, 4, 12)

        drawPart(BodyPart.HEAD, SkinLayer.OVERLAY, 4, 0, 8, 8)
        drawPart(BodyPart.BODY, SkinLayer.OVERLAY, 4, 8, 8, 12)
        drawPart(BodyPart.RIGHT_ARM, SkinLayer.OVERLAY, 4 - armW, 8, armW, 12)
        drawPart(BodyPart.LEFT_ARM, SkinLayer.OVERLAY, 12, 8, armW, 12)
        drawPart(BodyPart.RIGHT_LEG, SkinLayer.OVERLAY, 4, 20, 4, 12)
        drawPart(BodyPart.LEFT_LEG, SkinLayer.OVERLAY, 8, 20, 4, 12)
    }
    return Bitmap.createBitmap(out, 16, 32, Bitmap.Config.ARGB_8888)
}

private fun blitRect(
    src: IntArray,
    dst: IntArray,
    dstStride: Int,
    srcX: Int,
    srcY: Int,
    dstX: Int,
    dstY: Int,
    w: Int,
    h: Int
) {
    for (dy in 0 until h) {
        val sy = srcY + dy
        val ty = dstY + dy
        for (dx in 0 until w) {
            val sx = srcX + dx
            val tx = dstX + dx
            val srcColor = src[sy * 64 + sx]
            val srcA = (srcColor ushr 24) and 0xFF
            if (srcA == 0) continue
            val dstIdx = ty * dstStride + tx
            if (srcA == 255) {
                dst[dstIdx] = srcColor
            } else {
                dst[dstIdx] = alphaOver(dst[dstIdx], srcColor, srcA)
            }
        }
    }
}

private fun alphaOver(dst: Int, src: Int, srcA: Int): Int {
    val invA = 255 - srcA
    val dstA = (dst ushr 24) and 0xFF
    val sr = (src ushr 16) and 0xFF
    val sg = (src ushr 8) and 0xFF
    val sb = src and 0xFF
    val dr = (dst ushr 16) and 0xFF
    val dg = (dst ushr 8) and 0xFF
    val db = dst and 0xFF

    val outA = srcA + (dstA * invA) / 255
    val outR = (sr * srcA + dr * invA) / 255
    val outG = (sg * srcA + dg * invA) / 255
    val outB = (sb * srcA + db * invA) / 255
    return (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
}

