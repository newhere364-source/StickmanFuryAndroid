package com.stickmanfury.game.model

import android.graphics.RectF
import com.stickmanfury.game.engine.EnemyType
import com.stickmanfury.game.engine.FighterState
import com.stickmanfury.game.engine.WeaponType
import kotlin.math.abs

class Fighter(
    val isPlayer: Boolean,
    val enemyType: EnemyType = EnemyType.BRAWLER,
    var x: Float,
    var y: Float,
    var maxHp: Float
) {
    var hp: Float = maxHp
    var vx: Float = 0f
    var vy: Float = 0f
    var facing: Int = if (isPlayer) 1 else -1 // 1 = right, -1 = left
    var onGround: Boolean = true

    var state: FighterState = FighterState.IDLE
    var stateTime: Float = 0f
    var stateDuration: Float = 0f
    var animTime: Float = 0f

    var scale: Float = when {
        isPlayer -> 1.0f
        enemyType == EnemyType.BRUTE -> 1.24f
        enemyType == EnemyType.BOSS -> 1.48f
        else -> 1.0f
    }

    var speed: Float = when {
        isPlayer -> 420f
        enemyType == EnemyType.BRAWLER -> 240f
        enemyType == EnemyType.BAT_THUG -> 265f
        enemyType == EnemyType.GUNNER -> 190f
        enemyType == EnemyType.BRUTE -> 165f
        enemyType == EnemyType.BOSS -> 245f
        else -> 220f
    }

    // Combat & Combo state
    var attackHitApplied: Boolean = false
    var comboStep: Int = 0
    var comboWindowTimer: Float = 0f
    var attackCooldown: Float = 0f
    var dashCooldown: Float = 0f
    var hurtFlashTimer: Float = 0f
    var invulnTimer: Float = 0f
    var deadTimer: Float = 0f

    // Overdrive / Rage (Player only)
    var rage: Float = 0f
    var overdriveActive: Boolean = false
    var overdriveTimer: Float = 0f

    // Weapons
    var meleeWeapon: WeaponType = if (!isPlayer && enemyType == EnemyType.BAT_THUG) WeaponType.KATANA else WeaponType.FISTS
    var rangedWeapon: WeaponType = if (!isPlayer && enemyType == EnemyType.GUNNER) WeaponType.PISTOL else WeaponType.PISTOL
    var usingRanged: Boolean = !isPlayer && enemyType == EnemyType.GUNNER
    var ammoMap: MutableMap<WeaponType, Int> = mutableMapOf(
        WeaponType.PISTOL to 24,
        WeaponType.SHOTGUN to 12,
        WeaponType.RIFLE to 45
    )

    // AI timers
    var aiThinkTimer: Float = 0f
    var aiAttackCooldown: Float = 0.5f

    val isDead: Boolean get() = state == FighterState.DEAD

    fun currentWeapon(): WeaponType = if (usingRanged) rangedWeapon else meleeWeapon

    fun currentAmmo(): Int = ammoMap[rangedWeapon] ?: 0

    fun isAttacking(): Boolean = when (state) {
        FighterState.PUNCH_1,
        FighterState.PUNCH_2,
        FighterState.UPPERCUT,
        FighterState.KICK,
        FighterState.JUMP_KICK,
        FighterState.SHOOT -> true
        else -> false
    }

    fun canAct(): Boolean {
        return !isDead && state != FighterState.HURT && state != FighterState.DASH && !isAttacking()
    }

    fun bodyBox(out: RectF) {
        val halfW = 24f * scale
        val height = 108f * scale
        out.set(x - halfW, y - height, x + halfW, y)
    }

    fun attackBox(out: RectF): Boolean {
        if (!isAttacking() || state == FighterState.SHOOT) return false
        val progress = if (stateDuration > 0f) stateTime / stateDuration else 1f
        if (progress < 0.25f || progress > 0.78f) return false

        val spec = WeaponCatalog.specFor(meleeWeapon)
        val reach = when (state) {
            FighterState.KICK, FighterState.JUMP_KICK -> spec.range * 1.15f
            FighterState.UPPERCUT -> spec.range * 1.05f
            else -> spec.range
        } * scale

        val topY = when (state) {
            FighterState.UPPERCUT -> y - 115f * scale
            FighterState.KICK, FighterState.JUMP_KICK -> y - 82f * scale
            else -> y - 92f * scale
        }
        val bottomY = y - 22f * scale

        if (facing >= 0) {
            out.set(x + 8f, topY, x + reach, bottomY)
        } else {
            out.set(x - reach, topY, x - 8f, bottomY)
        }
        return true
    }

    fun startState(newState: FighterState, duration: Float = 0f) {
        state = newState
        stateTime = 0f
        stateDuration = duration
        attackHitApplied = false
    }

    fun updatePhysics(dt: Float, groundY: Float, minX: Float, maxX: Float) {
        animTime += dt
        stateTime += dt
        if (comboWindowTimer > 0f) comboWindowTimer = (comboWindowTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (dashCooldown > 0f) dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        if (hurtFlashTimer > 0f) hurtFlashTimer = (hurtFlashTimer - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (aiAttackCooldown > 0f) aiAttackCooldown = (aiAttackCooldown - dt).coerceAtLeast(0f)

        if (overdriveActive) {
            overdriveTimer -= dt
            if (overdriveTimer <= 0f) {
                overdriveActive = false
                overdriveTimer = 0f
            }
        }

        if (isDead) {
            deadTimer += dt
            vy += 1950f * dt
            x += vx * dt
            y += vy * dt
            if (y >= groundY) {
                y = groundY
                vy = 0f
                vx *= 0.84f
            }
            x = x.coerceIn(minX, maxX)
            return
        }

        // Gravity
        if (!onGround || vy < 0f) {
            vy += 2100f * dt
        }

        x += vx * dt
        y += vy * dt

        if (y >= groundY) {
            y = groundY
            vy = 0f
            if (!onGround) {
                onGround = true
                if (state == FighterState.JUMP || state == FighterState.JUMP_KICK) {
                    startState(FighterState.IDLE)
                }
            }
        } else {
            onGround = false
        }

        x = x.coerceIn(minX, maxX)

        // Friction during non-running states
        if (state == FighterState.HURT || isAttacking()) {
            vx *= if (onGround) 0.85f else 0.96f
        } else if (state == FighterState.IDLE) {
            vx = 0f
        }

        // End timed states
        if (stateDuration > 0f && stateTime >= stateDuration) {
            when (state) {
                FighterState.PUNCH_1,
                FighterState.PUNCH_2,
                FighterState.UPPERCUT,
                FighterState.KICK,
                FighterState.SHOOT,
                FighterState.DASH,
                FighterState.HURT -> {
                    startState(if (onGround) FighterState.IDLE else FighterState.JUMP)
                }
                FighterState.JUMP_KICK -> {
                    startState(if (onGround) FighterState.IDLE else FighterState.JUMP)
                }
                else -> {}
            }
        }

        if (abs(vx) < 5f && state == FighterState.IDLE) {
            vx = 0f
        }
    }
}
