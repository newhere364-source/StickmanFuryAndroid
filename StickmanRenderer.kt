package com.stickmanfury.game.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.stickmanfury.game.engine.EnemyType
import com.stickmanfury.game.engine.FighterState
import com.stickmanfury.game.engine.WeaponType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural articulated stickman renderer.
 * Draws dynamic poses, flowing scarf, weapons, slash arcs, and Overdrive aura.
 */
object StickmanRenderer {

    private val limbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
    }

    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 0, 0, 0)
        style = Paint.Style.FILL
    }

    private val hpBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 20, 20, 28)
    }

    private val hpFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slashPath = Path()

    fun draw(canvas: Canvas, f: Fighter, camX: Float, groundY: Float) {
        val sx = f.x - camX
        val sy = f.y
        val s = f.scale
        val dir = f.facing.toFloat()

        // Ground shadow
        val heightOffGround = (groundY - sy).coerceAtLeast(0f)
        val shadowScale = (1f - heightOffGround / 380f).coerceIn(0.35f, 1f)
        canvas.drawOval(
            sx - 26f * s * shadowScale,
            groundY - 6f,
            sx + 26f * s * shadowScale,
            groundY + 7f,
            shadowPaint
        )

        val baseColor = when {
            f.hurtFlashTimer > 0f -> Color.WHITE
            f.isPlayer && f.overdriveActive -> Color.parseColor("#FF9F1C")
            f.isPlayer -> Color.parseColor("#11131A")
            f.enemyType == EnemyType.BRAWLER -> Color.parseColor("#2B2D42")
            f.enemyType == EnemyType.BAT_THUG -> Color.parseColor("#3A0CA3")
            f.enemyType == EnemyType.GUNNER -> Color.parseColor("#1D3557")
            f.enemyType == EnemyType.BRUTE -> Color.parseColor("#6A040F")
            f.enemyType == EnemyType.BOSS -> Color.parseColor("#9D0208")
            else -> Color.BLACK
        }

        val outlineColor = when {
            f.isPlayer && f.overdriveActive -> Color.parseColor("#FFE066")
            f.isPlayer -> Color.parseColor("#00F5D4")
            f.enemyType == EnemyType.BOSS -> Color.parseColor("#FF4D6D")
            else -> Color.parseColor("#E5E5E5")
        }

        // Overdrive aura
        if (f.isPlayer && f.overdriveActive && !f.isDead) {
            val pulse = 4f + sin(f.animTime * 18f) * 3f
            auraPaint.color = Color.argb(130, 255, 165, 0)
            auraPaint.strokeWidth = 10f * s
            canvas.drawCircle(sx, sy - 56f * s, (48f + pulse) * s, auraPaint)
        }

        if (f.isDead) {
            drawDeadPose(canvas, sx, sy, s, dir, baseColor, outlineColor, f.deadTimer)
            return
        }

        // Compute joint offsets relative to foot anchor (sx, sy)
        val t = f.animTime
        val p = if (f.stateDuration > 0f) (f.stateTime / f.stateDuration).coerceIn(0f, 1f) else 0f

        var hipX = sx
        var hipY = sy - 48f * s
        var shoulderX = sx + dir * 3f * s
        var shoulderY = sy - 86f * s
        var headX = shoulderX + dir * 2f * s
        var headY = shoulderY - 17f * s

        var frontFootX = sx + dir * 13f * s
        var frontFootY = sy
        var backFootX = sx - dir * 13f * s
        var backFootY = sy

        var frontHandX = shoulderX + dir * 22f * s
        var frontHandY = shoulderY + 14f * s
        var backHandX = shoulderX - dir * 14f * s
        var backHandY = shoulderY + 16f * s

        when (f.state) {
            FighterState.IDLE -> {
                val bob = sin(t * 5.2f) * 2.5f * s
                hipY += bob
                shoulderY += bob
                headY += bob
                frontHandX = shoulderX + dir * 20f * s
                frontHandY = shoulderY + 8f * s + bob * 0.5f
                backHandX = shoulderX + dir * 8f * s
                backHandY = shoulderY + 14f * s - bob * 0.5f
            }
            FighterState.RUN -> {
                val cycle = t * 14f
                val stride = sin(cycle) * 24f * s
                val liftF = (cos(cycle).coerceAtLeast(0f)) * 12f * s
                val liftB = ((-cos(cycle)).coerceAtLeast(0f)) * 12f * s
                hipY += abs(sin(cycle)) * -4f * s
                shoulderX += dir * 10f * s
                shoulderY += abs(sin(cycle)) * -4f * s
                headX = shoulderX + dir * 4f * s
                headY = shoulderY - 16f * s

                frontFootX = sx + stride
                frontFootY = sy - liftF
                backFootX = sx - stride
                backFootY = sy - liftB

                frontHandX = shoulderX - stride * 0.8f
                frontHandY = shoulderY + 12f * s
                backHandX = shoulderX + stride * 0.8f
                backHandY = shoulderY + 12f * s
            }
            FighterState.JUMP -> {
                hipY -= 6f * s
                shoulderX += dir * 4f * s
                frontFootX = sx + dir * 15f * s
                frontFootY = sy - 16f * s
                backFootX = sx - dir * 14f * s
                backFootY = sy - 10f * s
                frontHandX = shoulderX + dir * 18f * s
                frontHandY = shoulderY - 12f * s
                backHandX = shoulderX - dir * 18f * s
                backHandY = shoulderY - 8f * s
            }
            FighterState.DASH -> {
                shoulderX += dir * 20f * s
                shoulderY += 8f * s
                headX = shoulderX + dir * 6f * s
                headY = shoulderY - 15f * s
                frontFootX = sx + dir * 22f * s
                frontFootY = sy - 8f * s
                backFootX = sx - dir * 28f * s
                backFootY = sy - 4f * s
                frontHandX = shoulderX - dir * 22f * s
                frontHandY = shoulderY + 10f * s
                backHandX = shoulderX - dir * 26f * s
                backHandY = shoulderY + 14f * s
            }
            FighterState.PUNCH_1 -> {
                val ext = sin(p * PI.toFloat())
                shoulderX += dir * 10f * s * ext
                headX = shoulderX + dir * 3f * s
                frontHandX = shoulderX + dir * (18f + 36f * ext) * s
                frontHandY = shoulderY + 4f * s
                backHandX = shoulderX - dir * 12f * s
                backHandY = shoulderY + 14f * s
            }
            FighterState.PUNCH_2 -> {
                val ext = sin(p * PI.toFloat())
                shoulderX += dir * 14f * s * ext
                headX = shoulderX + dir * 4f * s
                backHandX = shoulderX + dir * (20f + 42f * ext) * s
                backHandY = shoulderY + 2f * s
                frontHandX = shoulderX - dir * 10f * s
                frontHandY = shoulderY + 12f * s
            }
            FighterState.UPPERCUT -> {
                val ext = sin(p * PI.toFloat())
                hipY -= 8f * s * ext
                shoulderY -= 10f * s * ext
                shoulderX += dir * 10f * s * ext
                headY = shoulderY - 17f * s
                frontHandX = shoulderX + dir * 26f * s
                frontHandY = shoulderY - 34f * s * ext
                backHandX = shoulderX - dir * 12f * s
                backHandY = shoulderY + 12f * s
            }
            FighterState.KICK, FighterState.JUMP_KICK -> {
                val ext = sin(p * PI.toFloat())
                shoulderX -= dir * 10f * s * ext
                headX = shoulderX - dir * 2f * s
                frontFootX = hipX + dir * (16f + 46f * ext) * s
                frontFootY = hipY - 18f * s * ext
                backFootX = sx - dir * 10f * s
                backFootY = if (f.state == FighterState.JUMP_KICK) sy - 14f * s else sy
                frontHandX = shoulderX - dir * 16f * s
                frontHandY = shoulderY + 10f * s
            }
            FighterState.SHOOT -> {
                val recoil = sin(p * PI.toFloat()) * 6f * s
                shoulderX -= dir * recoil
                headX = shoulderX + dir * 2f * s
                frontHandX = shoulderX + dir * (32f * s - recoil)
                frontHandY = shoulderY + 4f * s
                backHandX = shoulderX + dir * (24f * s - recoil)
                backHandY = shoulderY + 7f * s
            }
            FighterState.HURT -> {
                shoulderX -= dir * 14f * s
                headX = shoulderX - dir * 6f * s
                frontHandX = shoulderX + dir * 10f * s
                frontHandY = shoulderY + 20f * s
                backHandX = shoulderX - dir * 16f * s
                backHandY = shoulderY + 18f * s
            }
            FighterState.DEAD -> {}
        }

        // Draw glow/outline pass + core stickman pass
        val strokeMain = 7.5f * s
        val strokeOutline = 11.5f * s

        drawSkeleton(
            canvas, strokeOutline, outlineColor,
            hipX, hipY, shoulderX, shoulderY, headX, headY,
            frontFootX, frontFootY, backFootX, backFootY,
            frontHandX, frontHandY, backHandX, backHandY,
            15f * s
        )
        drawSkeleton(
            canvas, strokeMain, baseColor,
            hipX, hipY, shoulderX, shoulderY, headX, headY,
            frontFootX, frontFootY, backFootX, backFootY,
            frontHandX, frontHandY, backHandX, backHandY,
            12.5f * s
        )

        // Player flowing headband
        if (f.isPlayer) {
            accentPaint.color = if (f.overdriveActive) Color.parseColor("#FF0054") else Color.parseColor("#FF4D6D")
            accentPaint.strokeWidth = 5f * s
            val wave1 = sin(t * 10f) * 6f * s
            val wave2 = cos(t * 12f) * 8f * s
            canvas.drawLine(headX - dir * 10f * s, headY - 4f * s, headX - dir * 26f * s, headY - 2f * s + wave1, accentPaint)
            canvas.drawLine(headX - dir * 10f * s, headY - 2f * s, headX - dir * 22f * s, headY + 5f * s + wave2, accentPaint)
        } else if (f.enemyType == EnemyType.BOSS) {
            // Boss visor / crown mark
            accentPaint.color = Color.parseColor("#FFD166")
            accentPaint.strokeWidth = 4.5f * s
            canvas.drawLine(headX - 8f * s, headY - 12f * s, headX + 8f * s, headY - 12f * s, accentPaint)
        }

        // Draw weapon in hand
        drawWeapon(canvas, f, frontHandX, frontHandY, dir, s, p)

        // Enemy HP bar above head
        if (!f.isPlayer && f.hp < f.maxHp) {
            val barW = 54f * s
            val barH = 7f
            val bx = sx - barW / 2f
            val by = headY - 28f * s
            canvas.drawRoundRect(bx, by, bx + barW, by + barH, 3f, 3f, hpBgPaint)
            val ratio = (f.hp / f.maxHp).coerceIn(0f, 1f)
            hpFillPaint.color = if (f.enemyType == EnemyType.BOSS) Color.parseColor("#FF9F1C") else Color.parseColor("#FF4D6D")
            canvas.drawRoundRect(bx, by, bx + barW * ratio, by + barH, 3f, 3f, hpFillPaint)
        }
    }

    private fun drawSkeleton(
        canvas: Canvas,
        stroke: Float,
        color: Int,
        hipX: Float, hipY: Float,
        shoulderX: Float, shoulderY: Float,
        headX: Float, headY: Float,
        frontFootX: Float, frontFootY: Float,
        backFootX: Float, backFootY: Float,
        frontHandX: Float, frontHandY: Float,
        backHandX: Float, backHandY: Float,
        headRadius: Float
    ) {
        limbPaint.strokeWidth = stroke
        limbPaint.color = color
        headPaint.color = color

        // Back leg & arm
        val backKneeX = (hipX + backFootX) * 0.5f + (if (backFootX >= hipX) 4f else -4f)
        val backKneeY = (hipY + backFootY) * 0.5f - 4f
        canvas.drawLine(hipX, hipY, backKneeX, backKneeY, limbPaint)
        canvas.drawLine(backKneeX, backKneeY, backFootX, backFootY, limbPaint)

        canvas.drawLine(shoulderX, shoulderY, backHandX, backHandY, limbPaint)

        // Torso
        canvas.drawLine(hipX, hipY, shoulderX, shoulderY, limbPaint)

        // Front leg & arm
        val frontKneeX = (hipX + frontFootX) * 0.5f + (if (frontFootX >= hipX) 6f else -6f)
        val frontKneeY = (hipY + frontFootY) * 0.5f - 5f
        canvas.drawLine(hipX, hipY, frontKneeX, frontKneeY, limbPaint)
        canvas.drawLine(frontKneeX, frontKneeY, frontFootX, frontFootY, limbPaint)

        canvas.drawLine(shoulderX, shoulderY, frontHandX, frontHandY, limbPaint)

        // Head
        canvas.drawCircle(headX, headY, headRadius, headPaint)
    }

    private fun drawWeapon(
        canvas: Canvas,
        f: Fighter,
        handX: Float,
        handY: Float,
        dir: Float,
        s: Float,
        attackProgress: Float
    ) {
        val weapon = f.currentWeapon()
        when (weapon) {
            WeaponType.FISTS -> {}
            WeaponType.KATANA -> {
                accentPaint.color = Color.parseColor("#72EFDD")
                accentPaint.strokeWidth = 4.5f * s
                val angle = if (f.isAttacking()) -0.9f + attackProgress * 2.1f else -0.45f
                val tipX = handX + dir * cos(angle) * 48f * s
                val tipY = handY + sin(angle) * 48f * s
                canvas.drawLine(handX, handY, tipX, tipY, accentPaint)

                if (f.isAttacking() && attackProgress in 0.2f..0.75f) {
                    slashPath.reset()
                    slashPath.moveTo(handX + dir * 20f * s, handY - 35f * s)
                    slashPath.quadTo(handX + dir * 68f * s, handY, handX + dir * 25f * s, handY + 35f * s)
                    accentPaint.color = Color.argb(180, 114, 239, 221)
                    accentPaint.strokeWidth = 7f * s
                    canvas.drawPath(slashPath, accentPaint)
                }
            }
            WeaponType.PISTOL -> {
                accentPaint.color = Color.parseColor("#CBD5E1")
                accentPaint.strokeWidth = 5f * s
                canvas.drawLine(handX, handY, handX + dir * 18f * s, handY, accentPaint)
                canvas.drawLine(handX, handY, handX - dir * 3f * s, handY + 9f * s, accentPaint)
            }
            WeaponType.SHOTGUN -> {
                accentPaint.color = Color.parseColor("#FF6B6B")
                accentPaint.strokeWidth = 6f * s
                canvas.drawLine(handX - dir * 8f * s, handY, handX + dir * 32f * s, handY, accentPaint)
            }
            WeaponType.RIFLE -> {
                accentPaint.color = Color.parseColor("#A78BFA")
                accentPaint.strokeWidth = 5.5f * s
                canvas.drawLine(handX - dir * 10f * s, handY, handX + dir * 36f * s, handY, accentPaint)
            }
        }
    }

    private fun drawDeadPose(
        canvas: Canvas,
        sx: Float,
        sy: Float,
        s: Float,
        dir: Float,
        baseColor: Int,
        outlineColor: Int,
        deadTimer: Float
    ) {
        val alpha = ((1f - (deadTimer / 1.4f)).coerceIn(0f, 1f) * 255).toInt()
        limbPaint.strokeWidth = 7f * s
        limbPaint.color = outlineColor
        limbPaint.alpha = alpha
        canvas.drawLine(sx - dir * 34f * s, sy - 6f, sx + dir * 28f * s, sy - 8f, limbPaint)
        limbPaint.color = baseColor
        limbPaint.alpha = alpha
        canvas.drawLine(sx - dir * 32f * s, sy - 6f, sx + dir * 26f * s, sy - 8f, limbPaint)
        headPaint.color = baseColor
        headPaint.alpha = alpha
        canvas.drawCircle(sx - dir * 40f * s, sy - 11f * s, 12f * s, headPaint)
        limbPaint.alpha = 255
        headPaint.alpha = 255
    }

    private fun abs(v: Float): Float = if (v < 0f) -v else v
}
