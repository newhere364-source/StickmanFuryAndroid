package com.stickmanfury.game.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import kotlin.math.hypot

data class CircleButton(
    val id: String,
    val label: String,
    var cx: Float = 0f,
    var cy: Float = 0f,
    var radius: Float = 56f,
    val color: Int,
    var pressed: Boolean = false
) {
    fun contains(x: Float, y: Float): Boolean = hypot(x - cx, y - cy) <= radius * 1.18f
}

class TouchControls(private val world: com.stickmanfury.game.engine.GameWorld) {

    val btnLeft = CircleButton("left", "◀", color = Color.parseColor("#334155"))
    val btnRight = CircleButton("right", "▶", color = Color.parseColor("#334155"))
    val btnJump = CircleButton("jump", "JUMP", color = Color.parseColor("#0EA5E9"))
    val btnDash = CircleButton("dash", "DASH", color = Color.parseColor("#6366F1"))

    val btnPunch = CircleButton("punch", "PUNCH", color = Color.parseColor("#EF4444"))
    val btnKick = CircleButton("kick", "KICK", color = Color.parseColor("#F97316"))
    val btnShoot = CircleButton("shoot", "SHOOT", color = Color.parseColor("#EAB308"))
    val btnSwap = CircleButton("swap", "SWAP", color = Color.parseColor("#14B8A6"))
    val btnRage = CircleButton("rage", "RAGE", color = Color.parseColor("#EC4899"))

    val pauseRect = RectF()
    val shopRect = RectF()

    private val allButtons = listOf(btnLeft, btnRight, btnJump, btnDash, btnPunch, btnKick, btnShoot, btnSwap, btnRage)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.argb(190, 255, 255, 255)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    fun layout(w: Float, h: Float) {
        val r = (h * 0.068f).coerceIn(42f, 68f)
        val rSmall = r * 0.82f
        val bottomY = h - r - 24f

        btnLeft.apply { cx = r + 32f; cy = bottomY; radius = r }
        btnRight.apply { cx = r * 3.1f + 44f; cy = bottomY; radius = r }
        btnDash.apply { cx = r * 2.05f + 38f; cy = bottomY - r * 1.65f; radius = rSmall }

        btnPunch.apply { cx = w - r * 2.75f - 44f; cy = bottomY; radius = r * 1.06f }
        btnKick.apply { cx = w - r - 30f; cy = bottomY - r * 1.35f; radius = r }
        btnShoot.apply { cx = w - r - 30f; cy = bottomY; radius = r }
        btnJump.apply { cx = w - r * 2.75f - 44f; cy = bottomY - r * 1.85f; radius = rSmall }
        btnSwap.apply { cx = w - r * 4.35f - 52f; cy = bottomY; radius = rSmall }
        btnRage.apply { cx = w - r * 4.35f - 52f; cy = bottomY - r * 1.55f; radius = rSmall }

        pauseRect.set(w - 110f, 22f, w - 24f, 80f)
        shopRect.set(w - 216f, 22f, w - 124f, 80f)
    }

    fun handleTouch(event: MotionEvent, onPause: () -> Unit, onShop: () -> Unit) {
        val action = event.actionMasked
        val pointerIndex = event.actionIndex

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val x = event.getX(pointerIndex)
            val y = event.getY(pointerIndex)
            if (pauseRect.contains(x, y)) {
                onPause()
                return
            }
            if (shopRect.contains(x, y)) {
                onShop()
                return
            }
            when {
                btnJump.contains(x, y) -> world.triggerJump()
                btnDash.contains(x, y) -> world.triggerDash()
                btnPunch.contains(x, y) -> world.triggerPunch()
                btnKick.contains(x, y) -> world.triggerKick()
                btnShoot.contains(x, y) -> world.triggerShoot()
                btnSwap.contains(x, y) -> world.swapWeapon()
                btnRage.contains(x, y) -> world.triggerOverdrive()
            }
        }

        // Re-evaluate held buttons across all active pointers
        for (b in allButtons) b.pressed = false
        for (i in 0 until event.pointerCount) {
            val isUpPointer = (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && i == pointerIndex
            if (isUpPointer) continue
            val px = event.getX(i)
            val py = event.getY(i)
            for (b in allButtons) {
                if (b.contains(px, py)) b.pressed = true
            }
        }

        val moveDir = when {
            btnLeft.pressed && !btnRight.pressed -> -1
            btnRight.pressed && !btnLeft.pressed -> 1
            else -> 0
        }
        world.setMoveInput(moveDir)
    }

    fun draw(canvas: Canvas, rageReady: Boolean) {
        for (b in allButtons) {
            val alpha = when {
                b == btnRage && !rageReady -> 70
                b.pressed -> 225
                else -> 145
            }
            fillPaint.color = b.color
            fillPaint.alpha = alpha
            canvas.drawCircle(b.cx, b.cy, b.radius, fillPaint)
            strokePaint.alpha = if (b == btnRage && rageReady) 255 else 170
            canvas.drawCircle(b.cx, b.cy, b.radius, strokePaint)

            labelPaint.textSize = b.radius * 0.36f
            labelPaint.alpha = if (b == btnRage && !rageReady) 120 else 255
            canvas.drawText(b.label, b.cx, b.cy + labelPaint.textSize * 0.35f, labelPaint)
        }

        // Top-right Pause & Shop buttons
        fillPaint.color = Color.argb(160, 20, 25, 40)
        canvas.drawRoundRect(pauseRect, 14f, 14f, fillPaint)
        canvas.drawRoundRect(pauseRect, 14f, 14f, strokePaint)
        labelPaint.textSize = 24f
        labelPaint.alpha = 255
        canvas.drawText("II", pauseRect.centerX(), pauseRect.centerY() + 8f, labelPaint)

        canvas.drawRoundRect(shopRect, 14f, 14f, fillPaint)
        canvas.drawRoundRect(shopRect, 14f, 14f, strokePaint)
        canvas.drawText("SHOP", shopRect.centerX(), shopRect.centerY() + 8f, labelPaint)
    }
}
