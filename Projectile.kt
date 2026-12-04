package com.stickmanfury.game.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.stickmanfury.game.engine.WeaponType
import kotlin.math.cos
import kotlin.math.sin

data class Bullet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val damage: Float,
    val knockback: Float,
    val fromPlayer: Boolean,
    var lifeSec: Float = 0.75f,
    val color: Int = Color.parseColor("#FFE066")
) {
    val prevX: Float get() = x - vx * 0.018f
    val prevY: Float get() = y - vy * 0.018f
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var lifeSec: Float,
    val maxLifeSec: Float,
    val size: Float,
    val color: Int,
    val gravity: Float = 900f
)

data class FloatingText(
    var x: Float,
    var y: Float,
    var vy: Float = -95f,
    val text: String,
    val color: Int,
    val textSize: Float = 32f,
    var lifeSec: Float = 0.65f,
    val maxLifeSec: Float = 0.65f
)

enum class PickupKind {
    COIN,
    HEALTH,
    AMMO,
    WEAPON_KATANA,
    WEAPON_SHOTGUN,
    WEAPON_RIFLE
}

data class PickupItem(
    var x: Float,
    var y: Float,
    var vy: Float,
    val kind: PickupKind,
    val value: Int = 10,
    var lifeSec: Float = 14f,
    var bobPhase: Float = 0f
)

object EffectsRenderer {
    private val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val pickupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pickupStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.WHITE
    }

    fun drawBullet(canvas: Canvas, b: Bullet, camX: Float) {
        val sx = b.x - camX
        val px = b.prevX - camX
        bulletPaint.color = b.color
        bulletPaint.strokeWidth = 5f
        canvas.drawLine(px, b.y, sx, b.y, bulletPaint)
        bulletPaint.color = Color.WHITE
        bulletPaint.strokeWidth = 2.5f
        canvas.drawCircle(sx, b.y, 3.5f, bulletPaint)
    }

    fun drawParticle(canvas: Canvas, p: Particle, camX: Float) {
        val alpha = ((p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f) * 255).toInt()
        particlePaint.color = p.color
        particlePaint.alpha = alpha
        canvas.drawCircle(p.x - camX, p.y, p.size * (0.4f + 0.6f * (p.lifeSec / p.maxLifeSec)), particlePaint)
    }

    fun drawFloatingText(canvas: Canvas, ft: FloatingText, camX: Float) {
        val alpha = ((ft.lifeSec / ft.maxLifeSec).coerceIn(0f, 1f) * 255).toInt()
        textPaint.textSize = ft.textSize
        textPaint.color = Color.BLACK
        textPaint.alpha = alpha
        canvas.drawText(ft.text, ft.x - camX + 2f, ft.y + 2f, textPaint)
        textPaint.color = ft.color
        textPaint.alpha = alpha
        canvas.drawText(ft.text, ft.x - camX, ft.y, textPaint)
    }

    fun drawPickup(canvas: Canvas, item: PickupItem, camX: Float) {
        val sx = item.x - camX
        val sy = item.y + sin(item.bobPhase) * 6f
        when (item.kind) {
            PickupKind.COIN -> {
                pickupPaint.color = Color.parseColor("#FFD166")
                canvas.drawCircle(sx, sy, 13f, pickupPaint)
                pickupStroke.color = Color.parseColor("#B57B00")
                canvas.drawCircle(sx, sy, 13f, pickupStroke)
            }
            PickupKind.HEALTH -> {
                pickupPaint.color = Color.parseColor("#2EC4B6")
                canvas.drawRoundRect(sx - 15f, sy - 12f, sx + 15f, sy + 12f, 5f, 5f, pickupPaint)
                pickupPaint.color = Color.WHITE
                canvas.drawRect(sx - 3f, sy - 8f, sx + 3f, sy + 8f, pickupPaint)
                canvas.drawRect(sx - 8f, sy - 3f, sx + 8f, sy + 3f, pickupPaint)
            }
            PickupKind.AMMO -> {
                pickupPaint.color = Color.parseColor("#FF9F1C")
                canvas.drawRoundRect(sx - 14f, sy - 11f, sx + 14f, sy + 11f, 4f, 4f, pickupPaint)
                pickupStroke.color = Color.WHITE
                canvas.drawRoundRect(sx - 14f, sy - 11f, sx + 14f, sy + 11f, 4f, 4f, pickupStroke)
            }
            PickupKind.WEAPON_KATANA, PickupKind.WEAPON_SHOTGUN, PickupKind.WEAPON_RIFLE -> {
                val color = when (item.kind) {
                    PickupKind.WEAPON_KATANA -> Color.parseColor("#72EFDD")
                    PickupKind.WEAPON_SHOTGUN -> Color.parseColor("#FF6B6B")
                    else -> Color.parseColor("#A78BFA")
                }
                pickupPaint.color = color
                canvas.drawRoundRect(sx - 18f, sy - 11f, sx + 18f, sy + 11f, 6f, 6f, pickupPaint)
                pickupStroke.color = Color.WHITE
                canvas.drawRoundRect(sx - 18f, sy - 11f, sx + 18f, sy + 11f, 6f, 6f, pickupStroke)
            }
        }
    }

    fun weaponTypeForPickup(kind: PickupKind): WeaponType? = when (kind) {
        PickupKind.WEAPON_KATANA -> WeaponType.KATANA
        PickupKind.WEAPON_SHOTGUN -> WeaponType.SHOTGUN
        PickupKind.WEAPON_RIFLE -> WeaponType.RIFLE
        else -> null
    }
}
