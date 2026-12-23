package com.companion.bluecat

import android.content.Context
import android.graphics.*
import android.view.View
import java.util.Calendar
import kotlin.math.*

/**
 * Cute, balanced, classic-proportion blue robot-cat Canvas animation:
 * - Big smooth round head with expressive eyes, wink/blink & cheerful smile
 * - Plump pear-shaped body with centered white belly & pocket
 * - Natural curved tubular arms with round white mitten hands (zero awkward sticks!)
 * - Softly seated white oval feet, clean red collar & golden bell
 * - Throttled ~30-45fps redraws & LAYER_TYPE_NONE for zero ANR and silky performance.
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

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rectF = RectF()
    private val path = Path()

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
        } else if (isBlinking && blinkTimer >= 0.15f) {
            isBlinking = false
            blinkTimer = 0f
            nextBlinkAt = 2.3f + ((animTime * 1.7f) % 2.4f)
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val u = min(w, h) / 128f

        canvas.save()
        canvas.translate(w / 2f, h * 0.68f)

        val mainColor = if (lowBatteryMode) Color.parseColor("#E53935") else Color.parseColor("#0095D9")
        val outlineColor = Color.parseColor("#1B2430")

        if (state == PetState.SLEEPING_ON_BED || state == PetState.WAKING_ON_BED) {
            drawBed(canvas, u, outlineColor)
        }

        val isWalking = (state == PetState.WALKING_OFF || state == PetState.WALKING_IN)
        val walkPhase = if (isWalking) sin(animTime * 12f) else 0f
        val bobY = when (state) {
            PetState.SLEEPING_ON_BED -> sin(animTime * 2.0f) * 2.0f * u
            PetState.WAKING_ON_BED -> -abs(sin(min(stateTime * 2.6f, PI.toFloat()))) * 12f * u
            PetState.IDLE_WATCH -> sin(animTime * 2.6f) * 1.8f * u
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 5.0f) * 2.8f * u
            PetState.WALKING_OFF, PetState.WALKING_IN -> -abs(walkPhase) * 6.0f * u
            PetState.SNACK_TIME -> sin(animTime * 5.5f) * 2.2f * u
            else -> 0f
        }

        val headTilt = when (state) {
            PetState.IDLE_WATCH -> sin(animTime * 1.2f) * 3.8f
            PetState.WAVING_HI, PetState.WAVING_BYE -> sin(animTime * 5f) * 5.2f
            PetState.WALKING_OFF, PetState.WALKING_IN -> walkPhase * 3.5f
            else -> 0f
        }

        canvas.save()
        if (!facingRight) canvas.scale(-1f, 1f)
        canvas.translate(0f, bobY)

        if (state == PetState.SLEEPING_ON_BED) {
            drawSleeping(canvas, u, mainColor, outlineColor)
        } else {
            drawStanding(canvas, u, mainColor, outlineColor, headTilt, walkPhase)
        }
        canvas.restore()

        if (state == PetState.SLEEPING_ON_BED) {
            drawZzz(canvas, u)
        }

        if (showBubbles) {
            val bubble = customBubbleText ?: when (state) {
                PetState.WAKING_ON_BED -> timeGreeting()
                PetState.WAVING_HI -> "Hiii!"
                PetState.WAVING_BYE -> "Bye-bye!"
                PetState.SNACK_TIME -> "Yum!"
                else -> null
            }
            if (bubble != null) {
                drawSpeechBubble(canvas, u, bubble, outlineColor)
            }
        }

        canvas.restore()
        postInvalidateDelayed(if (state == PetState.IDLE_WATCH) 38L else 22L)
    }

    private fun drawBed(canvas: Canvas, u: Float, outline: Int) {
        fillPaint.color = Color.parseColor("#8D6E63")
        rectF.set(-46f * u, 16f * u, 46f * u, 31f * u)
        canvas.drawRoundRect(rectF, 8f * u, 8f * u, fillPaint)
        fillPaint.color = Color.WHITE
        rectF.set(-43f * u, 5f * u, 43f * u, 22f * u)
        canvas.drawRoundRect(rectF, 8f * u, 8f * u, fillPaint)
        fillPaint.color = Color.parseColor("#FFF8E1")
        rectF.set(-39f * u, -1f * u, -10f * u, 15f * u)
        canvas.drawRoundRect(rectF, 6f * u, 6f * u, fillPaint)
        fillPaint.color = Color.parseColor("#FFAB91")
        rectF.set(-14f * u, 9f * u, 42f * u, 24f * u)
        canvas.drawRoundRect(rectF, 7f * u, 7f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.4f * u
        rectF.set(-43f * u, 5f * u, 43f * u, 22f * u)
        canvas.drawRoundRect(rectF, 8f * u, 8f * u, linePaint)
    }

    private fun drawSleeping(canvas: Canvas, u: Float, mainColor: Int, outline: Int) {
        fillPaint.color = mainColor
        rectF.set(-20f * u, -11f * u, 28f * u, 18f * u)
        canvas.drawRoundRect(rectF, 14f * u, 14f * u, fillPaint)
        fillPaint.color = Color.WHITE
        rectF.set(-2f * u, -4f * u, 21f * u, 15f * u)
        canvas.drawOval(rectF, fillPaint)

        canvas.save()
        canvas.translate(-22f * u, -6f * u)
        fillPaint.color = mainColor
        canvas.drawCircle(0f, 0f, 19f * u, fillPaint)
        fillPaint.color = Color.WHITE
        rectF.set(-14f * u, -8f * u, 15f * u, 16f * u)
        canvas.drawOval(rectF, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 2.2f * u
        rectF.set(-8.5f * u, -3f * u, -1.5f * u, 2f * u)
        canvas.drawArc(rectF, 15f, 150f, false, linePaint)
        rectF.set(2f * u, -3f * u, 9f * u, 2f * u)
        canvas.drawArc(rectF, 15f, 150f, false, linePaint)
        fillPaint.color = Color.parseColor("#E63946")
        canvas.drawCircle(0.5f * u, 3.2f * u, 3.2f * u, fillPaint)
        rectF.set(-11f * u, 13f * u, 12f * u, 17f * u)
        canvas.drawRoundRect(rectF, 2f * u, 2f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
        canvas.drawCircle(0f, 0f, 19f * u, linePaint)
        canvas.restore()
    }

    private fun drawCurvedArm(canvas: Canvas, u: Float, mainColor: Int, outline: Int, x0: Float, y0: Float, angleDeg: Float, reachRight: Boolean) {
        canvas.save()
        canvas.translate(x0, y0)
        canvas.rotate(angleDeg)
        val dir = if (reachRight) 1f else -1f

        // Smooth curved sleeve connected seamlessly to shoulder!
        path.reset()
        path.moveTo(0f, -6.5f * u)
        path.quadTo(11f * u * dir, -6f * u, 17f * u * dir, -1.5f * u)
        path.lineTo(15f * u * dir, 7.5f * u)
        path.quadTo(7f * u * dir, 5f * u, 0f, 6.5f * u)
        path.close()
        fillPaint.color = mainColor
        canvas.drawPath(path, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.8f * u
        canvas.drawPath(path, linePaint)

        // Plump round white mitten hand right on the wrist!
        fillPaint.color = Color.WHITE
        canvas.drawCircle(18.5f * u * dir, 2.5f * u, 6.8f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.8f * u
        canvas.drawCircle(18.5f * u * dir, 2.5f * u, 6.8f * u, linePaint)
        canvas.restore()
    }

    private fun drawStanding(canvas: Canvas, u: Float, mainColor: Int, outline: Int, headTilt: Float, walkPhase: Float) {
        // Soft ground shadow
        fillPaint.color = Color.argb(38, 15, 23, 42)
        rectF.set(-22f * u, 21f * u, 22f * u, 28f * u)
        canvas.drawOval(rectF, fillPaint)

        // Left & right arms seamlessly attached to upper torso!
        val isWaving = (state == PetState.WAVING_HI || state == PetState.WAVING_BYE || state == PetState.WAKING_ON_BED)
        val leftAngle = when {
            state == PetState.WALKING_OFF || state == PetState.WALKING_IN -> 18f - walkPhase * 22f
            isWaving -> -22f
            else -> 28f + sin(animTime * 2.2f) * 3f
        }
        val rightAngle = when {
            isWaving -> -56f + sin(animTime * 12f) * 18f
            state == PetState.SNACK_TIME -> -48f + sin(animTime * 8f) * 8f
            state == PetState.WALKING_OFF || state == PetState.WALKING_IN -> -18f + walkPhase * 22f
            else -> -28f - sin(animTime * 2.2f) * 3f
        }
        drawCurvedArm(canvas, u, mainColor, outline, -15f * u, -2f * u, leftAngle, reachRight = false)
        drawCurvedArm(canvas, u, mainColor, outline, 15f * u, -2f * u, rightAngle, reachRight = true)

        // Soft plump white oval feet tucked naturally below torso
        val lf = -10.5f * u + walkPhase * 6f * u
        val rf = 10.5f * u - walkPhase * 6f * u
        fillPaint.color = Color.WHITE
        rectF.set(lf - 9f * u, 13f * u, lf + 8.5f * u, 25f * u)
        canvas.drawOval(rectF, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.8f * u
        canvas.drawOval(rectF, linePaint)

        fillPaint.color = Color.WHITE
        rectF.set(rf - 8.5f * u, 13f * u, rf + 9f * u, 25f * u)
        canvas.drawOval(rectF, fillPaint)
        canvas.drawOval(rectF, linePaint)

        // Cute rounded pear-shaped blue body
        path.reset()
        path.moveTo(-16f * u, -10f * u)
        path.quadTo(-23f * u, 4f * u, -18f * u, 18f * u)
        path.quadTo(0f, 22f * u, 18f * u, 18f * u)
        path.quadTo(23f * u, 4f * u, 16f * u, -10f * u)
        path.close()
        fillPaint.color = mainColor
        canvas.drawPath(path, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.8f * u
        canvas.drawPath(path, linePaint)

        // Centered white belly circle
        fillPaint.color = Color.WHITE
        rectF.set(-14.5f * u, -7f * u, 14.5f * u, 17f * u)
        canvas.drawOval(rectF, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.5f * u
        canvas.drawOval(rectF, linePaint)

        // Semicircle front pocket
        linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
        rectF.set(-9.5f * u, 1f * u, 9.5f * u, 13f * u)
        canvas.drawArc(rectF, 0f, 180f, true, linePaint)

        // Smooth curved red collar hugging neck
        fillPaint.color = Color.parseColor("#E63946")
        rectF.set(-19f * u, -13f * u, 19f * u, -6.5f * u)
        canvas.drawRoundRect(rectF, 4f * u, 4f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.7f * u
        canvas.drawRoundRect(rectF, 4f * u, 4f * u, linePaint)

        // Crisp golden bell
        fillPaint.color = Color.parseColor("#FFD23F")
        canvas.drawCircle(0f, -5f * u, 6.2f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
        canvas.drawCircle(0f, -5f * u, 6.2f * u, linePaint)
        canvas.drawLine(-5.5f * u, -6.5f * u, 5.5f * u, -6.5f * u, linePaint)
        fillPaint.color = outline
        canvas.drawCircle(0f, -3.5f * u, 1.4f * u, fillPaint)
        canvas.drawLine(0f, -3.5f * u, 0f, 0.8f * u, linePaint)

        // Head
        canvas.save()
        canvas.translate(0f, -32f * u)
        canvas.rotate(headTilt)

        // Big smooth round blue head
        fillPaint.color = mainColor
        canvas.drawCircle(0f, 0f, 25.5f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.9f * u
        canvas.drawCircle(0f, 0f, 25.5f * u, linePaint)

        // Smooth white inner face contour
        fillPaint.color = Color.WHITE
        rectF.set(-21.5f * u, -11.5f * u, 21.5f * u, 23f * u)
        canvas.drawOval(rectF, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.4f * u
        canvas.drawOval(rectF, linePaint)

        // Expressive eyes (classic touching ovals!)
        fillPaint.color = Color.WHITE
        rectF.set(-11.2f * u, -18f * u, 0f, -4.5f * u)
        canvas.drawOval(rectF, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
        canvas.drawOval(rectF, linePaint)

        fillPaint.color = Color.WHITE
        rectF.set(0f, -18f * u, 11.2f * u, -4.5f * u)
        canvas.drawOval(rectF, fillPaint)
        canvas.drawOval(rectF, linePaint)

        if (isBlinking || isWaving) {
            // Cute playful wink/happy arch!
            linePaint.color = outline; linePaint.strokeWidth = 2.1f * u
            if (isWaving) {
                fillPaint.color = outline
                canvas.drawCircle(-4.2f * u, -10.5f * u, 2.3f * u, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(-3.6f * u, -11.3f * u, 0.9f * u, fillPaint)
                rectF.set(2.2f * u, -13.5f * u, 8.8f * u, -6.5f * u)
                canvas.drawArc(rectF, 190f, 160f, false, linePaint)
            } else {
                rectF.set(-8.8f * u, -13.5f * u, -2.2f * u, -6.5f * u)
                canvas.drawArc(rectF, 190f, 160f, false, linePaint)
                rectF.set(2.2f * u, -13.5f * u, 8.8f * u, -6.5f * u)
                canvas.drawArc(rectF, 190f, 160f, false, linePaint)
            }
        } else {
            val lookX = sin(animTime * 0.9f) * 1.4f * u
            fillPaint.color = outline
            canvas.drawCircle(-4.2f * u + lookX, -10.5f * u, 2.4f * u, fillPaint)
            canvas.drawCircle(4.2f * u + lookX, -10.5f * u, 2.4f * u, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(-3.5f * u + lookX, -11.5f * u, 0.9f * u, fillPaint)
            canvas.drawCircle(4.9f * u + lookX, -11.5f * u, 0.9f * u, fillPaint)
        }

        // Bright red nose & highlight
        fillPaint.color = Color.parseColor("#E63946")
        canvas.drawCircle(0f, -2.5f * u, 4.0f * u, fillPaint)
        linePaint.color = outline; linePaint.strokeWidth = 1.4f * u
        canvas.drawCircle(0f, -2.5f * u, 4.0f * u, linePaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(-1.2f * u, -3.7f * u, 1.2f * u, fillPaint)

        // Vertical mouth line
        linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
        canvas.drawLine(0f, 1.6f * u, 0f, 6.2f * u, linePaint)

        // Big joyful cartoon smile (open happy mouth when waving!)
        if (isWaving || state == PetState.SNACK_TIME) {
            fillPaint.color = Color.parseColor("#D62828")
            rectF.set(-14.5f * u, 4f * u, 14.5f * u, 19.5f * u)
            canvas.drawArc(rectF, 0f, 180f, true, fillPaint)
            fillPaint.color = Color.parseColor("#F77F00")
            rectF.set(-9.5f * u, 11.5f * u, 9.5f * u, 19.2f * u)
            canvas.drawArc(rectF, 0f, 180f, true, fillPaint)
            linePaint.color = outline; linePaint.strokeWidth = 1.6f * u
            rectF.set(-14.5f * u, 4f * u, 14.5f * u, 19.5f * u)
            canvas.drawArc(rectF, 0f, 180f, true, linePaint)
        } else {
            linePaint.color = outline; linePaint.strokeWidth = 1.7f * u
            rectF.set(-14f * u, 2f * u, 14f * u, 14.5f * u)
            canvas.drawArc(rectF, 18f, 144f, false, linePaint)
        }

        // Crisp whiskers (3 each side)
        linePaint.color = outline; linePaint.strokeWidth = 1.3f * u
        canvas.drawLine(-20.5f * u, -1.5f * u, -7.5f * u, 1.5f * u, linePaint)
        canvas.drawLine(-21.5f * u, 3.8f * u, -7.5f * u, 3.8f * u, linePaint)
        canvas.drawLine(-19.5f * u, 9.2f * u, -7.5f * u, 6.2f * u, linePaint)
        canvas.drawLine(20.5f * u, -1.5f * u, 7.5f * u, 1.5f * u, linePaint)
        canvas.drawLine(21.5f * u, 3.8f * u, 7.5f * u, 3.8f * u, linePaint)
        canvas.drawLine(19.5f * u, 9.2f * u, 7.5f * u, 6.2f * u, linePaint)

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

    private fun drawSpeechBubble(canvas: Canvas, u: Float, text: String, outline: Int) {
        textPaint.textSize = 9.5f * u
        val padX = 8f * u
        val tw = textPaint.measureText(text)
        val bw = tw + padX * 2f
        val bh = 18f * u
        val bx = -bw / 2f
        val by = -82f * u
        fillPaint.color = Color.WHITE
        rectF.set(bx, by, bx + bw, by + bh)
        canvas.drawRoundRect(rectF, 9f * u, 9f * u, fillPaint)
        linePaint.color = Color.parseColor("#0095D9")
        linePaint.strokeWidth = 1.6f * u
        canvas.drawRoundRect(rectF, 9f * u, 9f * u, linePaint)
        textPaint.color = outline
        canvas.drawText(text, 0f, by + bh * 0.68f, textPaint)
    }
}
