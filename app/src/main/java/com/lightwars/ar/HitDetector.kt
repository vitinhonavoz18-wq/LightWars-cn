package com.lightwars.ar

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class LockType { NONE, BODY, HEAD }

enum class BodyPart {
    NOSE, LEFT_EYE, RIGHT_EYE, LEFT_EAR, RIGHT_EAR,
    LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP
}

data class Pt(val x: Float, val y: Float) {
    fun dist(o: Pt): Float = hypot(x - o.x, y - o.y)
}

data class Circle(val center: Pt, val radius: Float) {
    fun contains(p: Pt) = center.dist(p) <= radius
}

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(p: Pt) = p.x in left..right && p.y in top..bottom
}

data class LockResult(val type: LockType, val head: Circle?, val body: Box?) {
    companion object { val NONE = LockResult(LockType.NONE, null, null) }
}

/**
 * Decide se a mira (centro da imagem) está sobre a cabeça ou o corpo do adversário,
 * a partir dos pontos do corpo detectados pela câmera. Cabeça tem prioridade.
 */
object HitDetector {

    private val HEAD_PARTS = listOf(
        BodyPart.NOSE, BodyPart.LEFT_EYE, BodyPart.RIGHT_EYE, BodyPart.LEFT_EAR, BodyPart.RIGHT_EAR
    )

    fun detect(points: Map<BodyPart, Pt>, imageWidth: Int, imageHeight: Int): LockResult {
        if (points.isEmpty() || imageWidth <= 0 || imageHeight <= 0) return LockResult.NONE
        val aim = Pt(imageWidth / 2f, imageHeight / 2f)
        val minDim = min(imageWidth, imageHeight).toFloat()

        val ls = points[BodyPart.LEFT_SHOULDER]
        val rs = points[BodyPart.RIGHT_SHOULDER]
        val shoulderWidth = if (ls != null && rs != null) ls.dist(rs) else 0f

        val head = headCircle(points, shoulderWidth, minDim)
        val body = bodyBox(points, shoulderWidth, imageHeight.toFloat())

        val type = when {
            head != null && head.contains(aim) -> LockType.HEAD
            body != null && body.contains(aim) -> LockType.BODY
            else -> LockType.NONE
        }
        return LockResult(type, head, body)
    }

    private fun headCircle(points: Map<BodyPart, Pt>, shoulderWidth: Float, minDim: Float): Circle? {
        val pts = HEAD_PARTS.mapNotNull { points[it] }
        if (pts.isEmpty()) return null
        val center = Pt(pts.map { it.x }.average().toFloat(), pts.map { it.y }.average().toFloat())
        val spread = pts.maxOf { it.dist(center) }
        val le = points[BodyPart.LEFT_EAR]
        val re = points[BodyPart.RIGHT_EAR]
        val earWidth = if (le != null && re != null) le.dist(re) else 0f
        val radius = maxOf(spread * 1.6f, earWidth * 0.75f, shoulderWidth * 0.3f, minDim * 0.03f)
        return Circle(center, radius)
    }

    private fun bodyBox(points: Map<BodyPart, Pt>, shoulderWidth: Float, imageHeight: Float): Box? {
        val torso = listOf(
            BodyPart.LEFT_SHOULDER, BodyPart.RIGHT_SHOULDER, BodyPart.LEFT_HIP, BodyPart.RIGHT_HIP
        ).mapNotNull { points[it] }
        val hasShoulder = points[BodyPart.LEFT_SHOULDER] != null || points[BodyPart.RIGHT_SHOULDER] != null
        if (torso.size < 2 || !hasShoulder) return null

        var left = torso.minOf { it.x }
        var right = torso.maxOf { it.x }
        val top = torso.minOf { it.y }
        var bottom = torso.maxOf { it.y }

        val hasHip = points[BodyPart.LEFT_HIP] != null || points[BodyPart.RIGHT_HIP] != null
        if (!hasHip) {
            // Adversário muito perto: quadril fora do quadro. Estima o tronco a partir dos ombros.
            bottom = min(imageHeight, top + max(shoulderWidth * 1.4f, bottom - top))
        }
        val height = bottom - top
        // De lado, os ombros ficam quase sobrepostos: garante uma largura mínima.
        val minWidth = height * 0.35f
        if (right - left < minWidth) {
            val cx = (left + right) / 2f
            left = cx - minWidth / 2f
            right = cx + minWidth / 2f
        }
        val padX = (right - left) * 0.15f
        val padTop = height * 0.08f
        return Box(left - padX, top - padTop, right + padX, bottom)
    }
}
