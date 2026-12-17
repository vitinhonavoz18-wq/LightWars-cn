package com.lightwars.ar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.min

/** Desenha a mira no centro da tela (branca / teal no corpo / dourada na cabeça) e o alvo detectado. */
class CrosshairOverlayView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var lock: LockResult = LockResult.NONE
    private var imgW = 0
    private var imgH = 0
    private var hitMarkerUntil = 0L

    private val dp = resources.displayMetrics.density
    private val idleColor = Color.WHITE
    private val bodyColor = ContextCompat.getColor(context, R.color.lock_body)
    private val headColor = ContextCompat.getColor(context, R.color.lock_head)

    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3 * dp; strokeCap = Paint.Cap.ROUND
    }
    private val target = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2 * dp
    }

    val currentColor: Int
        get() = when (lock.type) {
            LockType.HEAD -> headColor
            LockType.BODY -> bodyColor
            LockType.NONE -> idleColor
        }

    fun update(result: LockResult, imageWidth: Int, imageHeight: Int) {
        lock = result; imgW = imageWidth; imgH = imageHeight
        invalidate()
    }

    fun clear() = update(LockResult.NONE, imgW, imgH)

    fun showHitMarker() {
        hitMarkerUntil = System.currentTimeMillis() + 180
        invalidate()
        postDelayed({ invalidate() }, 200)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawTargets(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val gap = 8 * dp
        val len = 18 * dp
        cross.color = currentColor
        canvas.drawLine(cx - gap - len, cy, cx - gap, cy, cross)
        canvas.drawLine(cx + gap, cy, cx + gap + len, cy, cross)
        canvas.drawLine(cx, cy - gap - len, cx, cy - gap, cross)
        canvas.drawLine(cx, cy + gap, cx, cy + gap + len, cross)
        canvas.drawCircle(cx, cy, 2.5f * dp, cross)

        if (System.currentTimeMillis() < hitMarkerUntil) {
            val d = 14 * dp
            val e = 6 * dp
            cross.color = Color.WHITE
            canvas.drawLine(cx - d, cy - d, cx - e, cy - e, cross)
            canvas.drawLine(cx + d, cy - d, cx + e, cy - e, cross)
            canvas.drawLine(cx - d, cy + d, cx - e, cy + e, cross)
            canvas.drawLine(cx + d, cy + d, cx + e, cy + e, cross)
        }
    }

    /** Converte coordenadas da imagem analisada para a tela (pré-visualização em FILL_CENTER). */
    private fun drawTargets(canvas: Canvas) {
        if (imgW == 0 || imgH == 0) return
        val scale = max(width / imgW.toFloat(), height / imgH.toFloat())
        val dx = (width - imgW * scale) / 2f
        val dy = (height - imgH * scale) / 2f
        fun x(v: Float) = v * scale + dx
        fun y(v: Float) = v * scale + dy

        lock.body?.let {
            target.color = if (lock.type == LockType.BODY) bodyColor else TARGET_IDLE
            canvas.drawRoundRect(x(it.left), y(it.top), x(it.right), y(it.bottom), 12 * dp, 12 * dp, target)
        }
        lock.head?.let {
            target.color = if (lock.type == LockType.HEAD) headColor else TARGET_IDLE
            canvas.drawCircle(x(it.center.x), y(it.center.y), min(it.radius * scale, width.toFloat()), target)
        }
    }

    companion object {
        private val TARGET_IDLE = Color.argb(110, 255, 255, 255)
    }
}
