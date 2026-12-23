package com.companion.bluecat

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

/**
 * Ultra-lightweight 60fps hardware-accelerated procedural Canvas companion.
 * Zero bitmap/GIF decoding overhead -> silky smooth & zero lag on Pixel 8a.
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

    private var animTime = 0f
    private var stateTime = 0f
    private var lastFrameNs = System.nanoTime()
    private var blinkTimer = 0f
    private var isBlinking = false
    private var nextBlinkAt = 2.8f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rectF = RectF()

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = now

        animTime += dt
        stateTime += dt
        blinkTimer += dt

        if (!isBlinking && blinkTimer >= nextBlinkAt) {
            isBlinking = true
            blinkTimer = 0f
        } else if (isBlinking && blinkTimer >= 0.14f) {
            isBlinking = false
            blinkTimer = 0f
            nextBlinkAt = 2.2f + ((animTime * 1.7f) % 2.4f)
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val unit = min(w, h) / 120f

        canvas.save()
        canvas.translate(w / 2f, h * 0.64f)

        val mainColor = if (lowBatteryMode) Color.parseColor("#E53935") else Color.parseColor("#1D9BF0")
        val darkEdge = if (lowBatteryMode) Color.parseColor("#991B1B") else Color.parseColor("#0D6EBD")

        val showBed = (state == PetState.SLEEPING_ON_BED || state == PetState.WAKING_ON_BED)
        if (showBed) {
            drawBed(canvas, unit)
        }

        val walkPhase = if (state == PetState.WALKING_OFF || state == PetState.WALKING_IN) sin(animTime * 13f) else 0f
        val bobY = when (state) {
            PetState.SLEEPING_ON_BED -> sin(animTime * 2.1f) * 2.2f * unit
            PetState.WAKING_ON_BED -> -abs(sin(min(stateTime * 2.8f, PI.toFloat()))) * 14f * unit
            PetState.IDLE_WATCH -> sin(animTime * 3.0f) * 2.0f * unit
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 5.2f) * 3.0f * unit
            PetState.WALKING_OFF, PetState.WALKING_IN -> -abs(walkPhase) * 6.5f * unit
            PetState.SNACK_TIME -> sin(animTime * 6.0f) * 2.5f * unit
            PetState.HIDDEN_FOR_VIDEO -> 0f
        }

        val headTilt = when (state) {
            PetState.IDLE_WATCH -> sin(animTime * 1.2f) * 5f
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 5f) * 7f
            PetState.SLEEPING_ON_BED -> -8f + sin(animTime * 2f) * 2f
            PetState.WALKING_OFF, PetState.WALKING_IN -> walkPhase * 4.5f
            else -> 0f
        }

        canvas.save()
        if (!facingRight) canvas.scale(-1f, 1f)
        canvas.translate(0f, bobY)

        if (state == PetState.SLEEPING_ON_BED) {
            drawSleepingCharacter(canvas, unit, mainColor, darkEdge)
        } else {
            drawAwakeCharacter(canvas, unit, mainColor, darkEdge, headTilt, walkPhase)
        }

        canvas.restore()

        // Floating Zzz when sleeping
        if (state == PetState.SLEEPING_ON_BED) {
            drawZzz(canvas, unit)
        }

        // Cute speech bubble
        if (showBubbles) {
            val bubble = customBubbleText ?: when (state) {
                PetState.WAKING_ON_BED -> "Good morning!"
                PetState.WAVING_HI -> "Hiii!"
                PetState.WAVING_BYE -> "Bye-bye!"
                PetState.SNACK_TIME -> "Yum!"
                else -> if (lowBatteryMode) "Low Battery!" else null
            }
            if (bubble != null) {
                drawSpeechBubble(canvas, unit, bubble)
            }
        }

        canvas.restore()

        if (state != PetState.HIDDEN_FOR_VIDEO) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawBed(canvas: Canvas, u: Float) {
        // Wooden frame
        paint.color = Color.parseColor("#8D6E63")
        rectF.set(-46f * u, 14f * u, 46f * u, 30f * u)
        canvas.drawRoundRect(rectF, 8f * u, 8f * u, paint)

        // Mattress
        paint.color = Color.parseColor("#FFFFFF")
        rectF.set(-43f * u, 4f * u, 43f * u, 21f * u)
        canvas.drawRoundRect(rectF, 8f * u, 8f * u, paint)

        // Soft pillow
        paint.color = Color.parseColor("#FFF8E1")
        rectF.set(-39f * u, -2f * u, -10f * u, 14f * u)
        canvas.drawRoundRect(rectF, 6f * u, 6f * u, paint)

        // Blanket edge
        paint.color = Color.parseColor("#FFAB91")
        rectF.set(-14f * u, 8f * u, 42f * u, 23f * u)
        canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)
    }

    private fun drawSleepingCharacter(canvas: Canvas, u: Float, mainColor: Int, darkEdge: Int) {
        // Curled lying body on mattress
        paint.color = mainColor
        rectF.set(-22f * u, -12f * u, 28f * u, 17f * u)
        canvas.drawRoundRect(rectF, 14f * u, 14f * u, paint)

        // White belly/blanket peak
        paint.color = Color.parseColor("#FFFFFF")
        rectF.set(-2f * u, -5f * u, 22f * u, 14f * u)
        canvas.drawOval(rectF, paint)

        // Head resting on pillow
        canvas.save()
        canvas.translate(-22f * u, -7f * u)
        paint.color = mainColor
        canvas.drawCircle(0f, 0f, 18f * u, paint)
        paint.color = Color.WHITE
        rectF.set(-13f * u, -9f * u, 14f * u, 15f * u)
        canvas.drawOval(rectF, paint)

        // Closed sleepy eyes
        strokePaint.color = Color.parseColor("#1A2433")
        strokePaint.strokeWidth = 2.4f * u
        rectF.set(-8f * u, -3f * u, -1f * u, 2f * u)
        canvas.drawArc(rectF, 10f, 160f, false, strokePaint)
        rectF.set(2f * u, -3f * u, 9f * u, 2f * u)
        canvas.drawArc(rectF, 10f, 160f, false, strokePaint)

        // Red nose
        paint.color = Color.parseColor("#E63946")
        canvas.drawCircle(1f * u, 3f * u, 3f * u, paint)

        // Red collar hint
        paint.color = Color.parseColor("#E63946")
        rectF.set(-11f * u, 13f * u, 12f * u, 17f * u)
        canvas.drawRoundRect(rectF, 2f * u, 2f * u, paint)

        strokePaint.color = darkEdge
        strokePaint.strokeWidth = 1.6f * u
        canvas.drawCircle(0f, 0f, 18f * u, strokePaint)
        canvas.restore()
    }

    private fun drawAwakeCharacter(
        canvas: Canvas,
        u: Float,
        mainColor: Int,
        darkEdge: Int,
        headTilt: Float,
        walkPhase: Float
    ) {
        // Shadow
        paint.color = Color.argb(40, 0, 0, 0)
        rectF.set(-22f * u, 20f * u, 22f * u, 27f * u)
        canvas.drawOval(rectF, paint)

        // Feet
        val leftFootX = -10f * u + walkPhase * 7f * u
        val rightFootX = 10f * u - walkPhase * 7f * u
        paint.color = Color.WHITE
        rectF.set(leftFootX - 8f * u, 14f * u, leftFootX + 8f * u, 24f * u)
        canvas.drawOval(rectF, paint)
        rectF.set(rightFootX - 8f * u, 14f * u, rightFootX + 8f * u, 24f * u)
        canvas.drawOval(rectF, paint)
        strokePaint.color = darkEdge
        strokePaint.strokeWidth = 1.5f * u
        canvas.drawOval(leftFootX - 8f * u, 14f * u, leftFootX + 8f * u, 24f * u, strokePaint)
        canvas.drawOval(rightFootX - 8f * u, 14f * u, rightFootX + 8f * u, 24f * u, strokePaint)

        // Body
        paint.color = mainColor
        rectF.set(-20f * u, -10f * u, 20f * u, 19f * u)
        canvas.drawRoundRect(rectF, 14f * u, 14f * u, paint)

        // White tummy
        paint.color = Color.WHITE
        rectF.set(-13f * u, -4f * u, 13f * u, 16f * u)
        canvas.drawOval(rectF, paint)

        // Magic pocket semicircle
        strokePaint.color = Color.parseColor("#334155")
        strokePaint.strokeWidth = 1.6f * u
        rectF.set(-8f * u, 2f * u, 8f * u, 12f * u)
        canvas.drawArc(rectF, 0f, 180f, true, strokePaint)

        // Left arm
        paint.color = mainColor
        canvas.save()
        canvas.translate(-20f * u, -2f * u)
        val leftArmAngle = if (state == PetState.WALKING_OFF || state == PetState.WALKING_IN) -walkPhase * 32f else 18f
        canvas.rotate(leftArmAngle)
        rectF.set(-5f * u, -3f * u, 5f * u, 16f * u)
        canvas.drawRoundRect(rectF, 5f * u, 5f * u, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, 16f * u, 5.5f * u, paint)
        canvas.restore()

        // Right arm (waving high for Hi/Bye!)
        paint.color = mainColor
        canvas.save()
        canvas.translate(20f * u, -2f * u)
        val waveAngle = when (state) {
            PetState.WAVING_HI, PetState.WAVING_BYE -> -135f + sin(animTime * 15f) * 28f
            PetState.WAKING_ON_BED -> -110f + sin(animTime * 8f) * 18f
            PetState.WALKING_OFF, PetState.WALKING_IN -> walkPhase * 32f
            PetState.SNACK_TIME -> -95f + sin(animTime * 10f) * 10f
            else -> -18f + sin(animTime * 2.5f) * 4f
        }
        canvas.rotate(waveAngle)
        rectF.set(-5f * u, -3f * u, 5f * u, 17f * u)
        canvas.drawRoundRect(rectF, 5f * u, 5f * u, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, 17f * u, 5.8f * u, paint)
        if (state == PetState.SNACK_TIME) {
            // Tiny dorayaki pancake snack!
            paint.color = Color.parseColor("#D97706")
            rectF.set(-7f * u, 14f * u, 7f * u, 23f * u)
            canvas.drawOval(rectF, paint)
        }
        canvas.restore()

        // Red collar & golden bell
        paint.color = Color.parseColor("#E63946")
        rectF.set(-16f * u, -11f * u, 16f * u, -5f * u)
        canvas.drawRoundRect(rectF, 3f * u, 3f * u, paint)
        paint.color = Color.parseColor("#FFD166")
        canvas.drawCircle(0f, -4f * u, 5.5f * u, paint)
        strokePaint.color = Color.parseColor("#92400E")
        strokePaint.strokeWidth = 1.3f * u
        canvas.drawCircle(0f, -4f * u, 5.5f * u, strokePaint)

        // Head
        canvas.save()
        canvas.translate(0f, -29f * u)
        canvas.rotate(headTilt)

        paint.color = mainColor
        canvas.drawCircle(0f, 0f, 23f * u, paint)
        strokePaint.color = darkEdge
        strokePaint.strokeWidth = 1.7f * u
        canvas.drawCircle(0f, 0f, 23f * u, strokePaint)

        // White face mask
        paint.color = Color.WHITE
        rectF.set(-18f * u, -11f * u, 18f * u, 20f * u)
        canvas.drawOval(rectF, paint)

        // Eyes (blinking vs happy vs normal)
        if (isBlinking || state == PetState.WAVING_HI || state == PetState.WAVING_BYE) {
            strokePaint.color = Color.parseColor("#1A2433")
            strokePaint.strokeWidth = 2.6f * u
            rectF.set(-11f * u, -13f * u, -1f * u, -4f * u)
            canvas.drawArc(rectF, 190f, 160f, false, strokePaint)
            rectF.set(1f * u, -13f * u, 11f * u, -4f * u)
            canvas.drawArc(rectF, 190f, 160f, false, strokePaint)
        } else {
            paint.color = Color.WHITE
            rectF.set(-10.5f * u, -15f * u, -0.5f * u, -2f * u)
            canvas.drawOval(rectF, paint)
            rectF.set(0.5f * u, -15f * u, 10.5f * u, -2f * u)
            canvas.drawOval(rectF, paint)

            strokePaint.color = Color.parseColor("#1A2433")
            strokePaint.strokeWidth = 1.6f * u
            rectF.set(-10.5f * u, -15f * u, -0.5f * u, -2f * u)
            canvas.drawOval(rectF, strokePaint)
            rectF.set(0.5f * u, -15f * u, 10.5f * u, -2f * u)
            canvas.drawOval(rectF, strokePaint)

            // Pupils subtly look around
            val lookX = sin(animTime * 0.9f) * 1.4f * u
            paint.color = Color.parseColor("#1A2433")
            canvas.drawCircle(-4.5f * u + lookX, -7.5f * u, 2.3f * u, paint)
            canvas.drawCircle(4.5f * u + lookX, -7.5f * u, 2.3f * u, paint)
            paint.color = Color.WHITE
            canvas.drawCircle(-3.8f * u + lookX, -8.5f * u, 0.9f * u, paint)
            canvas.drawCircle(5.2f * u + lookX, -8.5f * u, 0.9f * u, paint)
        }

        // Red nose & highlight
        paint.color = Color.parseColor("#E63946")
        canvas.drawCircle(0f, -1f * u, 3.6f * u, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(-1f * u, -2f * u, 1.1f * u, paint)

        // Smile
        strokePaint.color = Color.parseColor("#1A2433")
        strokePaint.strokeWidth = 1.8f * u
        canvas.drawLine(0f, 2.6f * u, 0f, 9f * u, strokePaint)
        rectF.set(-12f * u, 1f * u, 12f * u, 12f * u)
        canvas.drawArc(rectF, 20f, 140f, false, strokePaint)

        // Whiskers
        strokePaint.strokeWidth = 1.3f * u
        canvas.drawLine(-19f * u, 0f, -7f * u, 2.5f * u, strokePaint)
        canvas.drawLine(-20f * u, 5f * u, -7f * u, 5f * u, strokePaint)
        canvas.drawLine(-18f * u, 10f * u, -7f * u, 7.5f * u, strokePaint)

        canvas.drawLine(19f * u, 0f, 7f * u, 2.5f * u, strokePaint)
        canvas.drawLine(20f * u, 5f * u, 7f * u, 5f * u, strokePaint)
        canvas.drawLine(18f * u, 10f * u, 7f * u, 7.5f * u, strokePaint)

        canvas.restore()
    }

    private fun drawZzz(canvas: Canvas, u: Float) {
        textPaint.color = Color.parseColor("#1D4ED8")
        for (i in 0..2) {
            val phase = ((animTime * 0.7f + i * 0.33f) % 1f)
            val alpha = ((1f - abs(phase - 0.5f) * 2f) * 255f).toInt().coerceIn(0, 255)
            textPaint.alpha = alpha
            textPaint.textSize = (8f + i * 3f) * u
            canvas.drawText("Z", (-32f + phase * 12f + i * 5f) * u, (-22f - phase * 22f) * u, textPaint)
        }
        textPaint.alpha = 255
    }

    private fun drawSpeechBubble(canvas: Canvas, u: Float, text: String) {
        textPaint.textSize = 9.5f * u
        val padX = 8f * u
        val tw = textPaint.measureText(text)
        val bw = tw + padX * 2f
        val bh = 18f * u
        val bx = -bw / 2f
        val by = -78f * u

        paint.color = Color.WHITE
        rectF.set(bx, by, bx + bw, by + bh)
        canvas.drawRoundRect(rectF, 9f * u, 9f * u, paint)

        strokePaint.color = if (lowBatteryMode) Color.parseColor("#E53935") else Color.parseColor("#1D9BF0")
        strokePaint.strokeWidth = 1.6f * u
        canvas.drawRoundRect(rectF, 9f * u, 9f * u, strokePaint)

        textPaint.color = if (lowBatteryMode) Color.parseColor("#B91C1C") else Color.parseColor("#1A2433")
        canvas.drawText(text, 0f, by + bh * 0.68f, textPaint)
    }
}
