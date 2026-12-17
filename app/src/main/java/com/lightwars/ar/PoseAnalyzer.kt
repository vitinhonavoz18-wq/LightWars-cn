package com.lightwars.ar

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

/**
 * Analisa cada quadro da câmera no próprio celular (sem internet) e informa
 * se a mira está sobre a cabeça, o corpo ou nada.
 */
class PoseAnalyzer(
    private val onResult: (lock: LockResult, imageWidth: Int, imageHeight: Int) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (media == null) {
            proxy.close()
            return
        }
        val rotation = proxy.imageInfo.rotationDegrees
        val (w, h) = if (rotation % 180 == 0) proxy.width to proxy.height else proxy.height to proxy.width
        val input = InputImage.fromMediaImage(media, rotation)

        detector.process(input)
            .addOnSuccessListener { pose ->
                val points = HashMap<BodyPart, Pt>()
                for ((type, part) in LANDMARKS) {
                    val lm = pose.getPoseLandmark(type) ?: continue
                    if (lm.inFrameLikelihood < MIN_LIKELIHOOD) continue
                    points[part] = Pt(lm.position.x, lm.position.y)
                }
                onResult(HitDetector.detect(points, w, h), w, h)
            }
            .addOnFailureListener { onResult(LockResult.NONE, w, h) }
            .addOnCompleteListener { proxy.close() }
    }

    fun close() = detector.close()

    companion object {
        private const val MIN_LIKELIHOOD = 0.5f
        private val LANDMARKS = mapOf(
            PoseLandmark.NOSE to BodyPart.NOSE,
            PoseLandmark.LEFT_EYE to BodyPart.LEFT_EYE,
            PoseLandmark.RIGHT_EYE to BodyPart.RIGHT_EYE,
            PoseLandmark.LEFT_EAR to BodyPart.LEFT_EAR,
            PoseLandmark.RIGHT_EAR to BodyPart.RIGHT_EAR,
            PoseLandmark.LEFT_SHOULDER to BodyPart.LEFT_SHOULDER,
            PoseLandmark.RIGHT_SHOULDER to BodyPart.RIGHT_SHOULDER,
            PoseLandmark.LEFT_HIP to BodyPart.LEFT_HIP,
            PoseLandmark.RIGHT_HIP to BodyPart.RIGHT_HIP,
        )
    }
}
