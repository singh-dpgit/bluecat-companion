package com.companion.bluecat

import android.content.Context
import android.graphics.*
import android.view.View
import java.util.Calendar
import kotlin.math.*

/**
 * Crisp full-opacity animated sprite renderer for BlueCat Companion.
 * Always vibrant sky-blue with golden-yellow bell, zero ANR, smooth motion & time-based greeting.
 */
class PetCanvasView(context: Context) : View(context) {

    var state: PetState = PetState.SLEEPING_ON_BED
        set(value) {
            if (field != value) {
                field = value
                stateTime = 0f
                invalidate()
            }
        }

    var facingRight: Boolean = true
    var showBubbles: Boolean = true
    var customBubbleText: String? = null
    var lowBatteryMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val spriteBlue: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sprite)
    private val spriteRed: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.bluecat_red)

    private var animTime = 0f
    private var stateTime = 0f
    private var lastFrameNs = System.nanoTime()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 255 }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rectF = RectF()
    private val drawRect = RectF()

    init {
        setLayerType(LAYER_TYPE_NONE, null)
    }

    private fun timeGreeting(): String {
        return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning!"
            in 12..16 -> "Good afternoon!"
            in 17..20 -> "Good evening!"
            else -> "Hey! Late night?"
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == PetState.HIDDEN_FOR_VIDEO) return

        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = now
        animTime += dt
        stateTime += dt

        val w = width.toFloat()
        val h = height.toFloat()
        val u = min(w, h) / 138f

        val topPad = h * 0.20f
        val availH = h * 0.77f
        val availW = w * 0.90f

        val activeBmp = if (lowBatteryMode) spriteRed else spriteBlue
        val ratio = activeBmp.width.toFloat() / activeBmp.height.toFloat().coerceAtLeast(1f)
        var drawH = availH
        var drawW = drawH * ratio
        if (drawW > availW) {
            drawW = availW
            drawH = drawW / ratio
        }

        val cx = w / 2f
        val bottomY = topPad + availH

        val isWalking = (state == PetState.WALKING_OFF || state == PetState.WALKING_IN)
        val wave = if (isWalking) sin(animTime * 11f) else sin(animTime * 2.2f)

        val bounceY = when (state) {
            PetState.SLEEPING_ON_BED -> sin(animTime * 1.9f) * 1.8f * u
            PetState.WAKING_ON_BED -> -abs(sin(min(stateTime * 2.8f, PI.toFloat()))) * 12f * u
            PetState.WAVING_HI, PetState.WAVING_BYE -> -abs(sin(animTime * 5.2f)) * 5.5f * u
            PetState.WALKING_OFF, PetState.WALKING_IN -> -abs(wave) * 7.0f * u
            PetState.SNACK_TIME -> -abs(sin(animTime * 6.0f)) * 4.5f * u
            else -> sin(animTime * 2.1f) * 1.8f * u
        }

        val tiltDeg = when (state) {
            PetState.SLEEPING_ON_BED -> -18f + sin(animTime * 1.8f) * 2.0f
            PetState.WALKING_OFF, PetState.WALKING_IN -> wave * 4.2f
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 6.0f) * 4.0f
            else -> sin(animTime * 1.2f) * 1.6f
        }

        val breatheY = 1f + sin(animTime * 2.3f) * 0.017f
        val breatheX = 1f - sin(animTime * 2.3f) * 0.009f

        // Soft bed underneath when sleeping/waking
        if (state == PetState.SLEEPING_ON_BED || state == PetState.WAKING_ON_BED) {
            paint.color = Color.parseColor("#8D6E63")
            rectF.set(cx - drawW * 0.50f, bottomY - 11f * u, cx + drawW * 0.50f, bottomY + 4f * u)
            canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)
            paint.color = Color.WHITE
            rectF.set(cx - drawW * 0.46f, bottomY - 18f * u, cx + drawW * 0.46f, bottomY - 4f * u)
            canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)
        } else {
            // Soft shadow
            paint.color = Color.argb(40, 15, 23, 42)
            rectF.set(cx - drawW * 0.34f, bottomY - 5f * u, cx + drawW * 0.34f, bottomY + 3f * u)
            canvas.drawOval(rectF, paint)
        }

        // Draw crisp full-opacity BlueCat sprite (NEVER tinted red!)
        canvas.save()
        canvas.translate(cx, bottomY + bounceY)
        canvas.rotate(tiltDeg)
        val flipX = if (facingRight) 1f else -1f
        canvas.scale(breatheX * flipX, breatheY)
        drawRect.set(-drawW / 2f, -drawH, drawW / 2f, 0f)
        canvas.drawBitmap(activeBmp, null, drawRect, bmpPaint)
        canvas.restore()

        if (state == PetState.SLEEPING_ON_BED) {
            drawZzz(canvas, u, cx, bottomY - drawH * 0.72f)
        }

        if (showBubbles) {
            val bubble = customBubbleText ?: when (state) {
                PetState.WAKING_ON_BED -> timeGreeting()
                PetState.WAVING_HI -> "Hiii!"
                PetState.WAVING_BYE -> "Bye-bye!"
                PetState.SNACK_TIME -> "Yum!"
                else -> if (lowBatteryMode) "Low Battery!" else null
            }
            if (bubble != null) {
                drawSpeechBubble(canvas, u, cx, max(16f * u, bottomY - drawH - 2f * u), bubble)
            }
        }

        postInvalidateDelayed(if (state == PetState.IDLE_WATCH) 38L else 22L)
    }

    private fun drawZzz(canvas: Canvas, u: Float, cx: Float, baseY: Float) {
        textPaint.color = Color.parseColor("#1D4ED8")
        for (i in 0..2) {
            val phase = ((animTime * 0.7f + i * 0.33f) % 1f)
            textPaint.alpha = ((1f - abs(phase - 0.5f) * 2f) * 255f).toInt().coerceIn(0, 255)
            textPaint.textSize = (8.5f + i * 2.5f) * u
            canvas.drawText("Z", cx + (12f + phase * 14f + i * 5f) * u, baseY - phase * 22f * u, textPaint)
        }
        textPaint.alpha = 255
    }

    private fun drawSpeechBubble(canvas: Canvas, u: Float, cx: Float, yBottom: Float, text: String) {
        textPaint.textSize = 9.5f * u
        val padX = 9f * u
        val tw = textPaint.measureText(text)
        val bw = tw + padX * 2f
        val bh = 20f * u
        val bx = (cx - bw / 2f).coerceIn(2f, width - bw - 2f)
        val by = (yBottom - bh).coerceAtLeast(2f)

        paint.color = Color.argb(245, 255, 255, 255)
        rectF.set(bx, by, bx + bw, by + bh)
        canvas.drawRoundRect(rectF, 10f * u, 10f * u, paint)

        linePaint.color = Color.parseColor("#0095D9")
        linePaint.strokeWidth = 1.6f * u
        canvas.drawRoundRect(rectF, 10f * u, 10f * u, linePaint)

        textPaint.color = Color.parseColor("#0F172A")
        canvas.drawText(text, bx + bw / 2f, by + bh * 0.68f, textPaint)
    }
}
