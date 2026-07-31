package com.barcz.spacexsimulator

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

/**
 * Draws a caricature puppet-style Elon Musk head.
 * The head bobs, blinks, and the mouth opens/closes to simulate talking.
 * Puppet aesthetic: visible strings, slightly exaggerated features.
 */
class ElonPuppet {

    private val skinPaint = Paint().apply {
        color = 0xFFF5DEB3.toInt() // wheat
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val skinShadowPaint = Paint().apply {
        color = 0xFFE8C89A.toInt()
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val hairPaint = Paint().apply {
        color = 0xFF3E2723.toInt() // dark brown
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val eyeWhitePaint = Paint().apply {
        color = Color.WHITE
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val eyePaint = Paint().apply {
        color = 0xFF4A6FA5.toInt() // blue-gray
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val mouthPaint = Paint().apply {
        color = 0xFFB71C1C.toInt() // red
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val teethPaint = Paint().apply {
        color = 0xFFFFF8E1.toInt()
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val stringPaint = Paint().apply {
        color = 0x88FFFFFF.toInt()
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val noseShadowPaint = Paint().apply {
        color = 0xFFE0B080.toInt()
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    private val textBubblePaint = Paint().apply {
        color = 0xFFFFFFFF.toInt()
        isAntiAlias = true
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 2f
    }
    private val textBubbleBorder = Paint().apply {
        color = 0xFF666666.toInt()
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val textPaint = Paint().apply {
        color = Color.BLACK
        isAntiAlias = true
        textSize = 28f
        textAlign = Paint.Align.LEFT
        isFakeBoldText = true
    }
    private val cheekPaint = Paint().apply {
        color = 0x44E91E63
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    /** Current speech bubble text, null = no bubble */
    var speechText: String? = null

    /** Mouth openness: 0 = closed, 1 = fully open */
    var mouthOpen: Float = 0f

    /** Whether eyes are blinking */
    private var blinkTimer: Float = 0f
    var blinkProgress: Float = 0f
        private set

    /** Head bob offset */
    private var bobTimer: Float = 0f
    var bobOffset: Float = 0f
        private set

    private var time: Float = 0f

    fun update(dt: Float, isTalking: Boolean) {
        time += dt

        // Head bob — more enthusiastic when talking
        val bobSpeed = if (isTalking) 5f else 1.5f
        val bobAmp = if (isTalking) 8f else 3f
        bobOffset = sin(time * bobSpeed) * bobAmp

        // Blinking — natural blink every 3-5 seconds
        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            blinkProgress = 1f
            blinkTimer = 2f + Math.random().toFloat() * 3f
        }
        if (blinkProgress > 0f) {
            blinkProgress -= dt * 8f // quick blink
            if (blinkProgress < 0f) blinkProgress = 0f
        }

        // Mouth animation when talking
        if (isTalking) {
            mouthOpen = (sin(time * 12f) * 0.5f + 0.5f) * (0.5f + Math.random().toFloat() * 0.5f)
        } else {
            mouthOpen = mouthOpen * 0.9f // close gradually
        }
    }

    /**
     * Draw the puppet head at the given center position.
     * @param cx center X
     * @param cy center Y
     * @param scale overall size multiplier
     * @param isTalking whether the puppet is currently talking
     */
    fun draw(canvas: Canvas, cx: Float, cy: Float, scale: Float, isTalking: Boolean) {
        canvas.save()
        canvas.translate(cx, cy + bobOffset)
        canvas.scale(scale, scale)

        val s = scale // just for readability

        // Puppet strings (from top corners of head going up off-screen)
        stringPaint.alpha = 80
        // Left string
        canvas.drawLine(-35f, -70f, -35f, -200f, stringPaint)
        // Right string
        canvas.drawLine(35f, -70f, 35f, -200f, stringPaint)
        // Head string (center)
        canvas.drawLine(0f, -75f, 0f, -200f, stringPaint)

        // Neck (puppet style — thin, cylindrical)
        skinShadowPaint.color = 0xFFE8C89A.toInt()
        canvas.drawRect(RectF(-15f, 35f, 15f, 60f), skinShadowPaint)

        // Head shape — slightly oval, caricature-style elongated
        val headRect = RectF(-40f, -75f, 40f, 55f)
        canvas.drawOval(headRect, skinPaint)

        // Jaw shadow
        skinShadowPaint.color = 0xFFDCC090.toInt()
        canvas.drawOval(RectF(-30f, 20f, 30f, 50f), skinShadowPaint)

        // Hair — short, slightly receding hairline (caricature)
        val hairPath = Path().apply {
            moveTo(-38f, -35f)
            cubicTo(-42f, -70f, -25f, -85f, 0f, -82f)
            cubicTo(25f, -85f, 42f, -70f, 38f, -35f)
            // hairline dip in center
            cubicTo(30f, -45f, 15f, -40f, 5f, -45f)
            cubicTo(-5f, -42f, -20f, -48f, -30f, -42f)
            close()
        }
        canvas.drawPath(hairPath, hairPaint)

        // Ears
        canvas.drawOval(RectF(-48f, -5f, -38f, 12f), skinPaint)
        canvas.drawOval(RectF(38f, -5f, 48f, 12f), skinPaint)

        // Eyebrows — slightly raised, expressive
        val browPaint = Paint(hairPaint).apply { strokeWidth = 4f; style = Paint.Style.STROKE }
        // Left brow
        canvas.drawLine(-30f, -30f, -10f, -32f, browPaint)
        // Right brow
        canvas.drawLine(10f, -32f, 30f, -30f, browPaint)

        // Eyes
        drawEye(canvas, -18f, -15f, blinkProgress)
        drawEye(canvas, 18f, -15f, blinkProgress)

        // Cheeks (rosy, puppet-like)
        canvas.drawCircle(-25f, 5f, 10f, cheekPaint)
        canvas.drawCircle(25f, 5f, 10f, cheekPaint)

        // Nose — simple caricature
        val nosePath = Path().apply {
            moveTo(-3f, -5f)
            lineTo(3f, -5f)
            lineTo(5f, 12f)
            quadTo(0f, 16f, -5f, 12f)
            close()
        }
        canvas.drawPath(nosePath, noseShadowPaint)
        // Nose highlight
        canvas.drawCircle(0f, 8f, 2f, skinPaint)

        // Mouth — animated when talking
        val mouthCY = 28f
        val mouthW = 22f
        val mouthH = 8f + mouthOpen * 18f
        if (mouthOpen > 0.1f) {
            // Open mouth — dark interior
            mouthPaint.color = 0xFF5D1A1A.toInt()
            canvas.drawOval(RectF(-mouthW / 2f, mouthCY - mouthH / 2f, mouthW / 2f, mouthCY + mouthH / 2f), mouthPaint)
            // Teeth
            if (mouthOpen > 0.3f) {
                teethPaint.color = 0xFFFFF8E1.toInt()
                canvas.drawRect(RectF(-mouthW / 2f + 2f, mouthCY - mouthH / 2f + 1f, mouthW / 2f - 2f, mouthCY - mouthH / 2f + 6f), teethPaint)
            }
        } else {
            // Closed mouth — slight smirk
            val smirk = Path().apply {
                moveTo(-mouthW / 2f, mouthCY)
                quadTo(0f, mouthCY + 4f, mouthW / 2f, mouthCY - 2f)
            }
            mouthPaint.color = 0xFFB71C1C.toInt()
            mouthPaint.style = Paint.Style.STROKE
            mouthPaint.strokeWidth = 3f
            canvas.drawPath(smirk, mouthPaint)
            mouthPaint.style = Paint.Style.FILL
        }

        // Puppet cross-bar at top (the control bar)
        stringPaint.alpha = 120
        canvas.save()
        canvas.translate(0f, -195f)
        val barPaint = Paint().apply {
            color = 0xFF8D6E63.toInt()
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(RectF(-60f, -3f, 60f, 3f), barPaint)
        canvas.restore()

        canvas.restore()

        // Speech bubble (drawn in screen space, not scaled with head)
        speechText?.let { text ->
            drawSpeechBubble(canvas, cx, cy + bobOffset - 120f * scale, text, scale)
        }
    }

    private fun drawEye(canvas: Canvas, cx: Float, cy: Float, blink: Float) {
        if (blink > 0.5f) {
            // Blinking — draw a line
            canvas.drawLine(cx - 8f, cy, cx + 8f, cy, Paint().apply {
                color = 0xFF333333.toInt(); strokeWidth = 2.5f; isAntiAlias = true
            })
        } else {
            // Eye white
            canvas.drawOval(RectF(cx - 9f, cy - 7f, cx + 9f, cy + 7f), eyeWhitePaint)
            // Iris
            val irisOffset = (sin(time * 0.5f) * 1.5f)
            canvas.drawCircle(cx + irisOffset, cy, 4.5f, eyePaint)
            // Pupil
            canvas.drawCircle(cx + irisOffset, cy, 2f, Paint().apply {
                color = Color.BLACK; isAntiAlias = true
            })
            // Eye glint
            canvas.drawCircle(cx + irisOffset + 1.5f, cy - 1.5f, 1f, eyeWhitePaint)
        }
    }

    private fun drawSpeechBubble(canvas: Canvas, cx: Float, cy: Float, text: String, scale: Float) {
        val padding = 16f * scale
        val textWidth = textPaint.measureText(text)
        val bubbleW = textWidth + padding * 2
        val bubbleH = 44f * scale + padding

        val left = cx - bubbleW / 2f
        val top = cy - bubbleH / 2f

        // Bubble background
        canvas.drawRoundRect(
            RectF(left, top, left + bubbleW, top + bubbleH),
            12f * scale, 12f * scale,
            textBubblePaint
        )
        // Bubble border
        canvas.drawRoundRect(
            RectF(left, top, left + bubbleW, top + bubbleH),
            12f * scale, 12f * scale,
            textBubbleBorder
        )

        // Tail
        val tailPath = Path().apply {
            val tailBaseY = top + bubbleH
            moveTo(cx - 10f * scale, tailBaseY - 5f)
            lineTo(cx, tailBaseY + 20f * scale)
            lineTo(cx + 10f * scale, tailBaseY - 5f)
            close()
        }
        canvas.drawPath(tailPath, textBubblePaint)
        canvas.drawPath(tailPath, textBubbleBorder)

        // Text
        canvas.drawText(text, left + padding, top + padding + 28f * scale, textPaint)
    }
}
