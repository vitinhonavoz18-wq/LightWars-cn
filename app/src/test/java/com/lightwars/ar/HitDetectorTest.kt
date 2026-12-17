package com.lightwars.ar

import org.junit.Assert.*
import org.junit.Test

class HitDetectorTest {
    private val w = 480
    private val h = 640

    /** Pessoa em pé, de frente, com o rosto deslocado em (dx, dy) a partir do centro da imagem. */
    private fun person(headX: Float, headY: Float): Map<BodyPart, Pt> = mapOf(
        BodyPart.NOSE to Pt(headX, headY),
        BodyPart.LEFT_EYE to Pt(headX - 10, headY - 8),
        BodyPart.RIGHT_EYE to Pt(headX + 10, headY - 8),
        BodyPart.LEFT_EAR to Pt(headX - 22, headY - 4),
        BodyPart.RIGHT_EAR to Pt(headX + 22, headY - 4),
        BodyPart.LEFT_SHOULDER to Pt(headX - 60, headY + 70),
        BodyPart.RIGHT_SHOULDER to Pt(headX + 60, headY + 70),
        BodyPart.LEFT_HIP to Pt(headX - 40, headY + 230),
        BodyPart.RIGHT_HIP to Pt(headX + 40, headY + 230),
    )

    @Test fun aimOnFaceIsHeadshot() {
        val r = HitDetector.detect(person(240f, 320f), w, h)
        assertEquals(LockType.HEAD, r.type)
    }

    @Test fun aimOnChestIsBodyShot() {
        // Rosto 150px acima do centro: mira fica no peito.
        val r = HitDetector.detect(person(240f, 170f), w, h)
        assertEquals(LockType.BODY, r.type)
    }

    @Test fun aimBesidePersonIsMiss() {
        val r = HitDetector.detect(person(60f, 170f), w, h)
        assertEquals(LockType.NONE, r.type)
        assertNotNull(r.body)
    }

    @Test fun noPointsIsMiss() {
        assertEquals(LockType.NONE, HitDetector.detect(emptyMap(), w, h).type)
    }

    @Test fun closeRangeWithoutHipsStillHitsBody() {
        val pts = mapOf(
            BodyPart.LEFT_SHOULDER to Pt(100f, 250f),
            BodyPart.RIGHT_SHOULDER to Pt(380f, 250f),
        )
        assertEquals(LockType.BODY, HitDetector.detect(pts, w, h).type)
    }

    @Test fun sideViewGetsMinimumWidth() {
        val pts = mapOf(
            BodyPart.LEFT_SHOULDER to Pt(238f, 200f),
            BodyPart.LEFT_HIP to Pt(236f, 420f),
        )
        val r = HitDetector.detect(pts, w, h)
        assertEquals(LockType.BODY, r.type)
        assertTrue(r.body!!.right - r.body!!.left > 60f)
    }
}
