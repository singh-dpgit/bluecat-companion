package com.companion.bluecat

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.min
import kotlin.math.sin

/**
 * Tiny lounging mini-companion positioned right near the battery corner.
 * Turns automatically RED with a pulsing alert when battery <= 20%.
 */
class MiniBatteryPetView(context: Context) : View(context) {

    var batteryPercent: Int = 100
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var isCharging: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var animTime = 0f
    private var lastFrameNs = System.nanoTime()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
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

        val lowBattery = batteryPercent <= 20
        val u = min(width, height) / 48f
        val pulse = if (lowBattery) 1f + sin(animTime * 8f) * 0.06f else 1f
        val breathe = sin(animTime * 2.5f) * 0.8f * u

        val bodyColor = when {
            lowBattery -> Color.parseColor("#E53935")
            isCharging -> Color.parseColor("#10B981")
            else -> Color.parseColor("#1D9BF0")
        }

        canvas.save()
        canvas.translate(width / 2f, height * 0.58f + breathe)
        canvas.scale(pulse, pulse)

        // Bindas lounging pillow bar
        paint.color = if (lowBattery) Color.argb(65, 229, 57, 53) else Color.argb(45, 29, 155, 240)
        rectF.set(-22f * u, 6f * u, 22f * u, 14f * u)
        canvas.drawRoundRect(rectF, 5f * u, 5f * u, paint)

        // Lounging horizontal body
        paint.color = bodyColor
        rectF.set(-14f * u, -5f * u, 16f * u, 9f * u)
        canvas.drawRoundRect(rectF, 7f * u, 7f * u, paint)

        // Chill head
        paint.color = bodyColor
        canvas.drawCircle(-11f * u, -4f * u, 9f * u, paint)
        paint.color = Color.WHITE
        rectF.set(-18f * u, -8f * u, -4f * u, 4f * u)
        canvas.drawOval(rectF, paint)

        // Cute eyes / alert eyes
        strokePaint.color = Color.parseColor("#1A2433")
        strokePaint.strokeWidth = 1.4f * u
        if (lowBattery) {
            paint.color = Color.parseColor("#7F1D1D")
            canvas.drawCircle(-13.5f * u, -4.5f * u, 1.3f * u, paint)
            canvas.drawCircle(-8.5f * u, -4.5f * u, 1.3f * u, paint)
        } else {
            // Relaxed squinting eyes
            canvas.drawLine(-15.5f * u, -4.5f * u, -12f * u, -4.5f * u, strokePaint)
            canvas.drawLine(-10f * u, -4.5f * u, -6.5f * u, -4.5f * u, strokePaint)
        }

        // Tiny battery % tag
        textPaint.color = if (lowBattery) Color.parseColor("#B91C1C") else Color.parseColor("#0F172A")
        textPaint.textSize = 7.5f * u
        val label = if (lowBattery) "${batteryPercent}%!" else if (isCharging) "⚡${batteryPercent}%" else "${batteryPercent}%"
        canvas.drawText(label, 6f * u, 5f * u, textPaint)

        canvas.restore()
        postInvalidateOnAnimation()
    }
}
