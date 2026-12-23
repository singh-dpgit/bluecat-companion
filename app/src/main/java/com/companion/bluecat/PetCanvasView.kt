package com.companion.bluecat

import android.content.Context
import android.graphics.*
import android.view.View
import java.util.Calendar
import kotlin.math.*

class PetCanvasView(context: Context) : View(context) {

    var state: PetState = PetState.IDLE_WATCH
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

    private val sitBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sit)
    private val sitRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sit_red)
    private val sitBlinkBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sit_blink)
    private val sitBlinkRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sit_blink_red)
    private val wishBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sprite)
    private val wishRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_sprite_red)
    private val danceBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_dance)
    private val danceRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_dance_red)
    private val heartBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_heart)
    private val heartRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_heart_red)
    private val walkBlue = BitmapFactory.decodeResource(resources, R.drawable.bluecat_moonwalk)
    private val walkRed = BitmapFactory.decodeResource(resources, R.drawable.bluecat_moonwalk_red)

    private var animTime = 0f
    private var stateTime = 0f
    private var blinkTimer = 0f
    private var isBlinking = false
    private var nextBlinkAt = 2.6f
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
        blinkTimer += dt
        if (!isBlinking && blinkTimer >= nextBlinkAt) {
            isBlinking = true
            blinkTimer = 0f
        } else if (isBlinking && blinkTimer >= 0.16f) {
            isBlinking = false
            blinkTimer = 0f
            nextBlinkAt = 2.4f + ((animTime * 1.9f) % 2.5f)
        }

        val activeBmp = when (state) {
            PetState.WAVING_HI, PetState.WAVING_BYE, PetState.WAKING_ON_BED, PetState.SNACK_TIME ->
                if (lowBatteryMode) wishRed else wishBlue
            PetState.DANCING ->
                if (lowBatteryMode) danceRed else danceBlue
            PetState.HEART_SHOW ->
                if (lowBatteryMode) heartRed else heartBlue
            PetState.MOONWALK, PetState.WALKING_OFF, PetState.WALKING_IN ->
                if (lowBatteryMode) walkRed else walkBlue
            else ->
                if (isBlinking) {
                    if (lowBatteryMode) sitBlinkRed else sitBlinkBlue
                } else {
                    if (lowBatteryMode) sitRed else sitBlue
                }
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val u = min(w, h) / 138f

        val topPad = h * 0.20f
        val availH = h * 0.77f
        val availW = w * 0.90f

        val ratio = activeBmp.width.toFloat() / activeBmp.height.toFloat().coerceAtLeast(1f)
        var drawH = availH
        var drawW = drawH * ratio
        if (drawW > availW) {
            drawW = availW
            drawH = drawW / ratio
        }

        val cx = w / 2f
        val bottomY = topPad + availH

        val bounceY = when (state) {
            PetState.DANCING -> -abs(sin(animTime * 9.5f)) * 10.5f * u
            PetState.MOONWALK -> -abs(sin(animTime * 11.5f)) * 4.5f * u
            PetState.WALKING_OFF, PetState.WALKING_IN -> -abs(sin(animTime * 11f)) * 7.0f * u
            PetState.HEART_SHOW -> -abs(sin(animTime * 3.8f)) * 4.0f * u
            PetState.WAVING_HI, PetState.WAVING_BYE -> -abs(sin(animTime * 5.2f)) * 5.0f * u
            PetState.WAKING_ON_BED -> -abs(sin(min(stateTime * 2.8f, PI.toFloat()))) * 11f * u
            PetState.PEEKING -> sin(animTime * 2.5f) * 2.2f * u
            else -> sin(animTime * 2.0f) * 1.4f * u
        }

        val tiltDeg = when (state) {
            PetState.DANCING -> sin(animTime * 7.5f) * 9.0f
            PetState.MOONWALK -> -6.5f + sin(animTime * 10f) * 3.0f
            PetState.WALKING_OFF, PetState.WALKING_IN -> sin(animTime * 11f) * 4.5f
            PetState.PEEKING -> if (facingRight) 14f else -14f
            PetState.SLEEPING_ON_BED -> -18f + sin(animTime * 1.8f) * 2.0f
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 5.5f) * 4.0f
            else -> sin(animTime * 1.2f) * 1.2f
        }

        // Flip playfully during dance for true lively movement!
        val danceFlip = if (state == PetState.DANCING && ((animTime * 2.2f).toInt() % 2 == 1)) -1f else 1f
        val dirFlip = if (facingRight) 1f else -1f
        val breatheY = 1f + sin(animTime * 2.4f) * (if (state == PetState.HEART_SHOW) 0.025f else 0.015f)
        val breatheX = 1f - sin(animTime * 2.4f) * 0.008f

        // Soft bed when sleeping/waking
        if (state == PetState.SLEEPING_ON_BED || state == PetState.WAKING_ON_BED) {
            paint.color = Color.parseColor("#8D6E63")
            rectF.set(cx - drawW * 0.50f, bottomY - 11f * u, cx + drawW * 0.50f, bottomY + 4f * u)
            canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)
            paint.color = Color.WHITE
            rectF.set(cx - drawW * 0.46f, bottomY - 18f * u, cx + drawW * 0.46f, bottomY - 4f * u)
            canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)
        } else if (state != PetState.PEEKING) {
            paint.color = Color.argb(40, 15, 23, 42)
            rectF.set(cx - drawW * 0.34f, bottomY - 5f * u, cx + drawW * 0.34f, bottomY + 3f * u)
            canvas.drawOval(rectF, paint)
        }

        canvas.save()
        canvas.translate(cx, bottomY + bounceY)
        canvas.rotate(tiltDeg)
        canvas.scale(breatheX * dirFlip * danceFlip, breatheY)
        drawRect.set(-drawW / 2f, -drawH, drawW / 2f, 0f)
        canvas.drawBitmap(activeBmp, null, drawRect, bmpPaint)
        canvas.restore()

        // Extra floating cute effects
        if (state == PetState.HEART_SHOW) {
            drawFloatingHearts(canvas, u, cx, bottomY - drawH * 0.65f)
        } else if (state == PetState.MOONWALK) {
            drawFootSparkles(canvas, u, cx, bottomY - 6f * u)
        } else if (state == PetState.SLEEPING_ON_BED) {
            drawZzz(canvas, u, cx, bottomY - drawH * 0.72f)
        }

        if (showBubbles) {
            val bubble = customBubbleText ?: when (state) {
                PetState.WAKING_ON_BED -> timeGreeting()
                PetState.WAVING_HI -> timeGreeting()
                PetState.WAVING_BYE -> "Bye-bye!"
                PetState.DANCING -> "Woohoo!"
                PetState.HEART_SHOW -> "Love you!"
                PetState.MOONWALK -> "Smooth!"
                PetState.PEEKING -> "Peek!"
                else -> if (lowBatteryMode) "Low Battery!" else null
            }
            if (bubble != null) {
                drawSpeechBubble(canvas, u, cx, max(16f * u, bottomY - drawH - 2f * u), bubble)
            }
        }

        val delay = if (state == PetState.IDLE_WATCH || state == PetState.PEEKING) 40L else 22L
        postInvalidateDelayed(delay)
    }

    private fun drawFloatingHearts(canvas: Canvas, u: Float, cx: Float, baseY: Float) {
        textPaint.textSize = 14f * u
        textPaint.color = Color.parseColor("#E63946")
        for (i in 0..2) {
            val p = (animTime * 0.9f + i * 0.33f) % 1f
            textPaint.alpha = ((1f - p) * 255f).toInt().coerceIn(0, 255)
            val hx = cx + sin(p * 6f + i * 2f) * 18f * u + (i - 1) * 16f * u
            val hy = baseY - p * 34f * u
            canvas.drawText("♥", hx, hy, textPaint)
        }
        textPaint.alpha = 255
    }

    private fun drawFootSparkles(canvas: Canvas, u: Float, cx: Float, baseY: Float) {
        paint.color = Color.parseColor("#F59E0B")
        for (i in 0..3) {
            val p = (animTime * 1.6f + i * 0.25f) % 1f
            paint.alpha = ((1f - p) * 220f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx + (p * 26f - 6f) * u, baseY - sin(p * PI.toFloat()) * 9f * u, (2.4f - p * 1.2f) * u, paint)
        }
        paint.alpha = 255
    }

    private fun drawZzz(canvas: Canvas, u: Float, cx: Float, baseY: Float) {
        textPaint.color = Color.parseColor("#1D4ED8")
        for (i in 0..2) {
            val p = (animTime * 0.7f + i * 0.33f) % 1f
            textPaint.alpha = ((1f - abs(p - 0.5f) * 2f) * 255f).toInt().coerceIn(0, 255)
            textPaint.textSize = (8.5f + i * 2.5f) * u
            canvas.drawText("Z", cx + (12f + p * 14f + i * 5f) * u, baseY - p * 22f * u, textPaint)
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

        linePaint.color = if (lowBatteryMode) Color.parseColor("#E53935") else Color.parseColor("#0095D9")
        linePaint.strokeWidth = 1.6f * u
        canvas.drawRoundRect(rectF, 10f * u, 10f * u, linePaint)

        textPaint.color = Color.parseColor("#0F172A")
        canvas.drawText(text, bx + bw / 2f, by + bh * 0.68f, textPaint)
    }
}
