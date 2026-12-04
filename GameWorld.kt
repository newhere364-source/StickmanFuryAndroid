package com.stickmanfury.game.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.stickmanfury.game.model.Bullet
import com.stickmanfury.game.model.EffectsRenderer
import com.stickmanfury.game.model.Fighter
import com.stickmanfury.game.model.FloatingText
import com.stickmanfury.game.model.Particle
import com.stickmanfury.game.model.PickupItem
import com.stickmanfury.game.model.PickupKind
import com.stickmanfury.game.model.StickmanRenderer
import com.stickmanfury.game.model.WeaponCatalog
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameWorld(
    context: Context,
    private val sound: SoundEngine
) {
    private val prefs = context.getSharedPreferences("stickman_fury_save", Context.MODE_PRIVATE)

    var viewWidth: Float = 1920f
    var viewHeight: Float = 1080f
    val groundY: Float get() = viewHeight * 0.77f
    val arenaWidth: Float = 3400f

    var screenState: ScreenState = ScreenState.TITLE
    var stage: Int = 1
    var wave: Int = 1
    val wavesPerStage: Int = 3

    var coins: Int = 0
    var score: Int = 0
    var comboCount: Int = 0
    var comboDisplayTimer: Float = 0f

    val upgrades = UpgradeState()
    var player: Fighter = Fighter(isPlayer = true, x = 350f, y = 600f, maxHp = 120f)

    val enemies = mutableListOf<Fighter>()
    val bullets = mutableListOf<Bullet>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()
    val pickups = mutableListOf<PickupItem>()

    var camX: Float = 0f
    var shakeTimer: Float = 0f
    var shakeIntensity: Float = 0f
    private var waveTransitionTimer: Float = 0f
    private var bannerText: String = ""
    private var bannerTimer: Float = 0f

    private val tempAttackRect = RectF()
    private val tempBodyRect = RectF()

    // Background paints
    private var skyShader: Shader? = null
    private val skyPaint = Paint()
    private val buildingFarPaint = Paint().apply { color = Color.parseColor("#161B2E") }
    private val buildingNearPaint = Paint().apply { color = Color.parseColor("#1F2640") }
    private val windowPaint = Paint().apply { color = Color.argb(120, 255, 209, 102) }
    private val groundPaint = Paint().apply { color = Color.parseColor("#11131C") }
    private val groundLinePaint = Paint().apply {
        color = Color.parseColor("#00F5D4")
        strokeWidth = 4f
    }

    init {
        loadProgress()
    }

    fun onSurfaceResized(w: Int, h: Int) {
        viewWidth = w.toFloat().coerceAtLeast(640f)
        viewHeight = h.toFloat().coerceAtLeast(360f)
        skyShader = LinearGradient(
            0f, 0f, 0f, groundY,
            intArrayOf(
                Color.parseColor("#0B0E1A"),
                Color.parseColor("#1A1F38"),
                Color.parseColor("#2B193D")
            ),
            null,
            Shader.TileMode.CLAMP
        )
        skyPaint.shader = skyShader
        if (player.y > groundY || player.y == 0f) {
            player.y = groundY
        }
    }

    fun startNewRun(startStage: Int = 1) {
        stage = startStage
        wave = 1
        score = 0
        comboCount = 0
        comboDisplayTimer = 0f
        enemies.clear()
        bullets.clear()
        particles.clear()
        floatingTexts.clear()
        pickups.clear()

        player = Fighter(isPlayer = true, x = 420f, y = groundY, maxHp = upgrades.maxHp()).apply {
            meleeWeapon = if (upgrades.unlockedKatana) WeaponType.KATANA else WeaponType.FISTS
            rangedWeapon = when {
                upgrades.unlockedRifle -> WeaponType.RIFLE
                upgrades.unlockedShotgun -> WeaponType.SHOTGUN
                else -> WeaponType.PISTOL
            }
            ammoMap[WeaponType.PISTOL] = WeaponCatalog.PISTOL.maxAmmo
            ammoMap[WeaponType.SHOTGUN] = WeaponCatalog.SHOTGUN.maxAmmo
            ammoMap[WeaponType.RIFLE] = WeaponCatalog.RIFLE.maxAmmo
        }

        camX = (player.x - viewWidth * 0.35f).coerceIn(0f, (arenaWidth - viewWidth).coerceAtLeast(0f))
        spawnWave()
        screenState = ScreenState.PLAYING
    }

    fun startNextStage() {
        stage += 1
        wave = 1
        enemies.clear()
        bullets.clear()
        pickups.clear()
        player.x = 420f
        player.y = groundY
        player.hp = (player.hp + player.maxHp * 0.45f).coerceAtMost(upgrades.maxHp())
        player.maxHp = upgrades.maxHp()
        spawnWave()
        screenState = ScreenState.PLAYING
    }

    private fun spawnWave() {
        bannerText = if (wave == wavesPerStage) "STAGE $stage - BOSS WAVE!" else "STAGE $stage - WAVE $wave"
        bannerTimer = 2.0f

        val baseCount = 3 + stage + wave
        for (i in 0 until baseCount) {
            val roll = Random.nextFloat()
            val type = when {
                stage >= 2 && roll < 0.18f -> EnemyType.BRUTE
                roll < 0.42f -> EnemyType.GUNNER
                roll < 0.72f -> EnemyType.BAT_THUG
                else -> EnemyType.BRAWLER
            }
            val side = if (i % 2 == 0) 1f else -1f
            val spawnX = (player.x + side * (520f + i * 110f)).coerceIn(120f, arenaWidth - 120f)
            val hp = when (type) {
                EnemyType.BRAWLER -> 65f + stage * 18f
                EnemyType.BAT_THUG -> 80f + stage * 22f
                EnemyType.GUNNER -> 60f + stage * 15f
                EnemyType.BRUTE -> 145f + stage * 35f
                EnemyType.BOSS -> 380f + stage * 95f
            }
            enemies.add(Fighter(isPlayer = false, enemyType = type, x = spawnX, y = groundY, maxHp = hp))
        }

        if (wave == wavesPerStage) {
            val bossX = (player.x + 680f).coerceIn(200f, arenaWidth - 160f)
            val bossHp = 360f + stage * 110f
            enemies.add(Fighter(isPlayer = false, enemyType = EnemyType.BOSS, x = bossX, y = groundY, maxHp = bossHp))
        }
    }

    // --- Player Input Actions ---

    fun setMoveInput(moveDir: Int) {
        if (screenState != ScreenState.PLAYING || !player.canAct()) return
        if (moveDir != 0) {
            player.facing = moveDir
            val moveSpeed = player.speed * (if (player.overdriveActive) 1.25f else 1f)
            player.vx = moveDir * moveSpeed
            if (player.onGround && player.state != FighterState.RUN) {
                player.startState(FighterState.RUN)
            }
        } else {
            player.vx = 0f
            if (player.onGround && player.state == FighterState.RUN) {
                player.startState(FighterState.IDLE)
            }
        }
    }

    fun triggerJump() {
        if (screenState != ScreenState.PLAYING || player.isDead) return
        if (player.onGround && (player.canAct() || player.state == FighterState.RUN)) {
            player.vy = -860f
            player.onGround = false
            player.startState(FighterState.JUMP)
            sound.playJump()
            spawnDust(player.x, groundY, 6)
        }
    }

    fun triggerDash() {
        if (screenState != ScreenState.PLAYING || player.isDead || player.dashCooldown > 0f) return
        if (player.state == FighterState.HURT) return
        player.dashCooldown = 0.75f
        player.invulnTimer = 0.25f
        player.vx = player.facing * 980f
        player.startState(FighterState.DASH, 0.20f)
        sound.playDash()
        spawnDust(player.x, player.y, 8)
    }

    fun triggerPunch() {
        if (screenState != ScreenState.PLAYING || player.isDead || player.attackCooldown > 0f) return
        if (player.state == FighterState.HURT || player.state == FighterState.DASH) return

        player.usingRanged = false
        val speedMul = if (player.overdriveActive) 0.78f else 1f
        val spec = WeaponCatalog.specFor(player.meleeWeapon)

        if (!player.onGround) {
            player.startState(FighterState.JUMP_KICK, 0.30f * speedMul)
            player.attackCooldown = 0.28f * speedMul
            sound.playPunch()
            return
        }

        val nextState = when {
            player.comboWindowTimer > 0f && player.comboStep == 1 -> {
                player.comboStep = 2
                FighterState.PUNCH_2
            }
            player.comboWindowTimer > 0f && player.comboStep == 2 -> {
                player.comboStep = 0
                FighterState.UPPERCUT
            }
            else -> {
                player.comboStep = 1
                FighterState.PUNCH_1
            }
        }
        player.comboWindowTimer = 0.55f
        player.vx = player.facing * 180f
        player.startState(nextState, 0.23f * speedMul)
        player.attackCooldown = spec.cooldownSec * speedMul
        if (player.meleeWeapon == WeaponType.KATANA) sound.playSlash() else sound.playPunch()
    }

    fun triggerKick() {
        if (screenState != ScreenState.PLAYING || player.isDead || player.attackCooldown > 0f) return
        if (player.state == FighterState.HURT || player.state == FighterState.DASH) return

        player.usingRanged = false
        val speedMul = if (player.overdriveActive) 0.8f else 1f
        if (!player.onGround) {
            player.startState(FighterState.JUMP_KICK, 0.32f * speedMul)
        } else {
            player.vx = player.facing * 220f
            player.startState(FighterState.KICK, 0.28f * speedMul)
        }
        player.attackCooldown = 0.30f * speedMul
        sound.playPunch()
    }

    fun triggerShoot() {
        if (screenState != ScreenState.PLAYING || player.isDead || player.attackCooldown > 0f) return
        if (player.state == FighterState.HURT || player.state == FighterState.DASH) return

        val ammo = player.currentAmmo()
        if (ammo <= 0) {
            floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "NO AMMO!", color = Color.parseColor("#FF6B6B"), textSize = 26f))
            player.usingRanged = false
            return
        }

        player.usingRanged = true
        player.ammoMap[player.rangedWeapon] = ammo - 1
        val spec = WeaponCatalog.specFor(player.rangedWeapon)
        val speedMul = if (player.overdriveActive) 0.78f else 1f
        player.startState(FighterState.SHOOT, 0.16f * speedMul)
        player.attackCooldown = spec.cooldownSec * speedMul

        fireWeaponBullets(player, spec)
    }

    fun swapWeapon() {
        if (screenState != ScreenState.PLAYING || player.isDead) return
        val unlockedRanged = mutableListOf<WeaponType>()
        if (upgrades.unlockedPistol) unlockedRanged.add(WeaponType.PISTOL)
        if (upgrades.unlockedShotgun) unlockedRanged.add(WeaponType.SHOTGUN)
        if (upgrades.unlockedRifle) unlockedRanged.add(WeaponType.RIFLE)
        if (unlockedRanged.isEmpty()) return

        if (!player.usingRanged) {
            player.usingRanged = true
        } else {
            val idx = unlockedRanged.indexOf(player.rangedWeapon)
            val nextIdx = (idx + 1) % unlockedRanged.size
            player.rangedWeapon = unlockedRanged[nextIdx]
        }
        floatingTexts.add(
            FloatingText(
                player.x,
                player.y - 125f,
                text = WeaponCatalog.specFor(player.rangedWeapon).displayName,
                color = Color.parseColor("#00F5D4"),
                textSize = 26f
            )
        )
    }

    fun triggerOverdrive() {
        if (screenState != ScreenState.PLAYING || player.isDead) return
        if (player.rage < 100f || player.overdriveActive) return
        player.rage = 0f
        player.overdriveActive = true
        player.overdriveTimer = 8.0f
        player.invulnTimer = 0.6f
        sound.playRage()
        triggerShake(0.25f, 12f)
        floatingTexts.add(FloatingText(player.x, player.y - 140f, text = "OVERDRIVE!", color = Color.parseColor("#FFE066"), textSize = 36f))
        spawnSparks(player.x, player.y - 55f, Color.parseColor("#FF9F1C"), 22)
    }

    private fun fireWeaponBullets(shooter: Fighter, spec: com.stickmanfury.game.model.WeaponSpec) {
        val muzzleX = shooter.x + shooter.facing * 42f * shooter.scale
        val muzzleY = shooter.y - 78f * shooter.scale
        val dmgMul = if (shooter.isPlayer) {
            upgrades.atkMultiplier() * (if (shooter.overdriveActive) 1.45f else 1f)
        } else {
            1f + (stage - 1) * 0.15f
        }

        if (spec.type == WeaponType.SHOTGUN) sound.playShotgun() else sound.playPistol()

        for (i in 0 until spec.pellets) {
            val angle = (Random.nextFloat() * 2f - 1f) * spec.spreadRad
            val vx = shooter.facing * cos(angle) * spec.bulletSpeed
            val vy = sin(angle) * spec.bulletSpeed
            bullets.add(
                Bullet(
                    x = muzzleX,
                    y = muzzleY,
                    vx = vx,
                    vy = vy,
                    damage = spec.damage * dmgMul,
                    knockback = spec.knockback,
                    fromPlayer = shooter.isPlayer,
                    lifeSec = spec.range / spec.bulletSpeed,
                    color = if (shooter.isPlayer) Color.parseColor("#FFE066") else Color.parseColor("#FF4D6D")
                )
            )
        }
        spawnSparks(muzzleX, muzzleY, Color.parseColor("#FFE066"), 5)
    }

    // --- Main Update Loop ---

    fun update(dt: Float) {
        if (screenState != ScreenState.PLAYING) return

        if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
        if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
        if (comboDisplayTimer > 0f) {
            comboDisplayTimer -= dt
            if (comboDisplayTimer <= 0f) comboCount = 0
        }

        // Update player
        player.updatePhysics(dt, groundY, 45f, arenaWidth - 45f)
        checkMeleeHits(player, enemies)

        // Update enemies & AI
        val enemyIter = enemies.iterator()
        while (enemyIter.hasNext()) {
            val e = enemyIter.next()
            if (!e.isDead) {
                updateEnemyAI(e, dt)
            }
            e.updatePhysics(dt, groundY, 45f, arenaWidth - 45f)
            if (!e.isDead) {
                checkMeleeHits(e, listOf(player))
            } else if (e.deadTimer >= 1.4f) {
                enemyIter.remove()
            }
        }

        // Update bullets
        updateBullets(dt)

        // Update pickups
        updatePickups(dt)

        // Update particles & floating texts
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.lifeSec -= dt
            if (p.lifeSec <= 0f) {
                pIter.remove()
            } else {
                p.vy += p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                if (p.y > groundY) {
                    p.y = groundY
                    p.vy *= -0.35f
                    p.vx *= 0.7f
                }
            }
        }

        val ftIter = floatingTexts.iterator()
        while (ftIter.hasNext()) {
            val ft = ftIter.next()
            ft.lifeSec -= dt
            if (ft.lifeSec <= 0f) ftIter.remove()
            else ft.y += ft.vy * dt
        }

        // Smooth camera follow
        val targetCam = (player.x - viewWidth * 0.36f).coerceIn(0f, (arenaWidth - viewWidth).coerceAtLeast(0f))
        camX += (targetCam - camX) * (dt * 7.5f).coerceAtMost(1f)

        // Check Game Over
        if (player.isDead && player.deadTimer >= 1.1f) {
            saveProgress()
            screenState = ScreenState.GAME_OVER
            return
        }

        // Check Wave / Stage Clear
        if (enemies.isEmpty() && !player.isDead) {
            waveTransitionTimer += dt
            if (waveTransitionTimer >= 1.0f) {
                waveTransitionTimer = 0f
                if (wave < wavesPerStage) {
                    wave += 1
                    spawnWave()
                } else {
                    coins += 35 + stage * 15
                    saveProgress()
                    screenState = ScreenState.STAGE_CLEAR
                }
            }
        } else {
            waveTransitionTimer = 0f
        }
    }

    private fun updateEnemyAI(e: Fighter, dt: Float) {
        if (!e.canAct()) return
        e.aiThinkTimer -= dt
        val dx = player.x - e.x
        val dist = abs(dx)
        e.facing = if (dx >= 0f) 1 else -1

        if (e.enemyType == EnemyType.GUNNER) {
            val preferredMin = 280f
            val preferredMax = 520f
            if (dist < preferredMin) {
                e.vx = -e.facing * e.speed
                if (e.state != FighterState.RUN) e.startState(FighterState.RUN)
            } else if (dist > preferredMax) {
                e.vx = e.facing * e.speed
                if (e.state != FighterState.RUN) e.startState(FighterState.RUN)
            } else {
                e.vx = 0f
                if (e.state == FighterState.RUN) e.startState(FighterState.IDLE)
                if (e.aiAttackCooldown <= 0f && !player.isDead) {
                    e.aiAttackCooldown = (1.55f - stage * 0.08f).coerceAtLeast(0.85f)
                    e.startState(FighterState.SHOOT, 0.22f)
                    fireWeaponBullets(e, WeaponCatalog.PISTOL)
                }
            }
            return
        }

        val attackReach = if (e.enemyType == EnemyType.BOSS) 128f else 95f
        if (dist > attackReach) {
            e.vx = e.facing * e.speed
            if (e.state != FighterState.RUN) e.startState(FighterState.RUN)
        } else {
            e.vx = 0f
            if (e.state == FighterState.RUN) e.startState(FighterState.IDLE)
            if (e.aiAttackCooldown <= 0f && !player.isDead) {
                e.aiAttackCooldown = when (e.enemyType) {
                    EnemyType.BOSS -> 0.85f
                    EnemyType.BRUTE -> 1.35f
                    else -> 1.05f
                }
                val atkState = if (Random.nextFloat() < 0.35f) FighterState.KICK else FighterState.PUNCH_1
                e.startState(atkState, 0.32f)
            }
        }
    }

    private fun checkMeleeHits(attacker: Fighter, targets: List<Fighter>) {
        if (attacker.attackHitApplied) return
        if (!attacker.attackBox(tempAttackRect)) return

        val spec = WeaponCatalog.specFor(attacker.meleeWeapon)
        val baseDmg = when (attacker.state) {
            FighterState.UPPERCUT -> spec.damage * 1.45f
            FighterState.KICK, FighterState.JUMP_KICK -> spec.damage * 1.25f
            else -> spec.damage
        }
        val finalDmg = if (attacker.isPlayer) {
            baseDmg * upgrades.atkMultiplier() * (if (attacker.overdriveActive) 1.55f else 1f)
        } else {
            val enemyScale = when (attacker.enemyType) {
                EnemyType.BRUTE -> 1.45f
                EnemyType.BOSS -> 1.75f
                else -> 0.85f
            }
            12f * enemyScale * (1f + (stage - 1) * 0.14f)
        }

        var hitAny = false
        for (target in targets) {
            if (target.isDead || target.invulnTimer > 0f) continue
            target.bodyBox(tempBodyRect)
            if (RectF.intersects(tempAttackRect, tempBodyRect)) {
                hitAny = true
                val isUppercut = attacker.state == FighterState.UPPERCUT
                applyDamage(
                    target = target,
                    damage = finalDmg,
                    knockbackX = attacker.facing * spec.knockback * (if (isUppercut) 0.7f else 1f),
                    knockbackY = if (isUppercut) -560f else -140f,
                    fromPlayer = attacker.isPlayer
                )
            }
        }

        if (hitAny) {
            attacker.attackHitApplied = true
            sound.playHeavyHit()
            triggerShake(0.11f, if (attacker.isPlayer) 7f else 5f)
        }
    }

    private fun updateBullets(dt: Float) {
        val bIter = bullets.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            b.lifeSec -= dt
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.lifeSec <= 0f || b.x < 0f || b.x > arenaWidth) {
                bIter.remove()
                continue
            }

            val targets = if (b.fromPlayer) enemies else listOf(player)
            var hit = false
            for (t in targets) {
                if (t.isDead || t.invulnTimer > 0f) continue
                t.bodyBox(tempBodyRect)
                if (tempBodyRect.contains(b.x, b.y)) {
                    applyDamage(
                        target = t,
                        damage = b.damage,
                        knockbackX = (if (b.vx >= 0f) 1f else -1f) * b.knockback,
                        knockbackY = -90f,
                        fromPlayer = b.fromPlayer
                    )
                    hit = true
                    break
                }
            }
            if (hit) bIter.remove()
        }
    }

    private fun applyDamage(
        target: Fighter,
        damage: Float,
        knockbackX: Float,
        knockbackY: Float,
        fromPlayer: Boolean
    ) {
        val crit = fromPlayer && Random.nextFloat() < 0.18f
        val actualDmg = if (crit) damage * 1.5f else damage
        target.hp = (target.hp - actualDmg).coerceAtLeast(0f)
        target.hurtFlashTimer = 0.14f
        target.vx = knockbackX
        if (knockbackY < -100f || !target.onGround) {
            target.vy = knockbackY
            target.onGround = false
        }

        spawnSparks(
            target.x,
            target.y - 60f * target.scale,
            if (crit) Color.parseColor("#FFE066") else Color.parseColor("#FF4D6D"),
            if (crit) 12 else 7
        )

        floatingTexts.add(
            FloatingText(
                x = target.x,
                y = target.y - 115f * target.scale,
                text = if (crit) "CRIT ${actualDmg.toInt()}!" else "${actualDmg.toInt()}",
                color = if (crit) Color.parseColor("#FFE066") else if (fromPlayer) Color.WHITE else Color.parseColor("#FF4D6D"),
                textSize = if (crit) 34f else 28f
            )
        )

        if (fromPlayer) {
            comboCount += 1
            comboDisplayTimer = 2.2f
            score += actualDmg.toInt() * (1 + comboCount / 5)
            if (!player.overdriveActive) {
                player.rage = (player.rage + 9f * upgrades.rageGainMultiplier()).coerceAtMost(100f)
            }
        } else {
            target.invulnTimer = 0.35f
        }

        if (target.hp <= 0f) {
            target.startState(FighterState.DEAD)
            target.vx = knockbackX * 1.2f
            target.vy = -420f
            target.onGround = false
            if (!target.isPlayer) {
                score += if (target.enemyType == EnemyType.BOSS) 500 else 100
                spawnDropsForEnemy(target)
            }
        } else if (!target.isPlayer || target.state != FighterState.DASH) {
            target.startState(FighterState.HURT, 0.22f)
        }
    }

    private fun spawnDropsForEnemy(e: Fighter) {
        val coinCount = if (e.enemyType == EnemyType.BOSS) 6 else 2
        for (i in 0 until coinCount) {
            pickups.add(
                PickupItem(
                    x = e.x + (Random.nextFloat() - 0.5f) * 50f,
                    y = e.y - 24f,
                    vy = -260f - Random.nextFloat() * 140f,
                    kind = PickupKind.COIN,
                    value = if (e.enemyType == EnemyType.BOSS) 20 else 10
                )
            )
        }

        val roll = Random.nextFloat()
        when {
            roll < 0.20f -> pickups.add(PickupItem(e.x, e.y - 24f, -240f, PickupKind.HEALTH, 35))
            roll < 0.38f -> pickups.add(PickupItem(e.x, e.y - 24f, -240f, PickupKind.AMMO, 12))
            roll < 0.45f -> pickups.add(PickupItem(e.x, e.y - 24f, -240f, PickupKind.WEAPON_KATANA, 1))
            roll < 0.50f -> pickups.add(PickupItem(e.x, e.y - 24f, -240f, PickupKind.WEAPON_SHOTGUN, 1))
        }
    }

    private fun updatePickups(dt: Float) {
        player.bodyBox(tempBodyRect)
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            item.lifeSec -= dt
            item.bobPhase += dt * 5f
            if (item.y < groundY - 22f || item.vy < 0f) {
                item.vy += 1200f * dt
                item.y += item.vy * dt
                if (item.y >= groundY - 22f) {
                    item.y = groundY - 22f
                    item.vy = 0f
                }
            }

            if (item.lifeSec <= 0f) {
                iter.remove()
                continue
            }

            if (tempBodyRect.contains(item.x, item.y) || abs(item.x - player.x) < 42f && abs(item.y - (player.y - 45f)) < 55f) {
                collectPickup(item)
                iter.remove()
            }
        }
    }

    private fun collectPickup(item: PickupItem) {
        sound.playCoin()
        when (item.kind) {
            PickupKind.COIN -> {
                coins += item.value
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "+${item.value}G", color = Color.parseColor("#FFD166"), textSize = 26f))
            }
            PickupKind.HEALTH -> {
                player.hp = (player.hp + item.value).coerceAtMost(player.maxHp)
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "+${item.value} HP", color = Color.parseColor("#2EC4B6"), textSize = 26f))
            }
            PickupKind.AMMO -> {
                val w = player.rangedWeapon
                player.ammoMap[w] = (player.ammoMap[w] ?: 0) + item.value
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "+${item.value} AMMO", color = Color.parseColor("#FF9F1C"), textSize = 26f))
            }
            PickupKind.WEAPON_KATANA -> {
                player.meleeWeapon = WeaponType.KATANA
                player.usingRanged = false
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "KATANA!", color = Color.parseColor("#72EFDD"), textSize = 28f))
            }
            PickupKind.WEAPON_SHOTGUN -> {
                player.rangedWeapon = WeaponType.SHOTGUN
                player.ammoMap[WeaponType.SHOTGUN] = (player.ammoMap[WeaponType.SHOTGUN] ?: 0) + 10
                player.usingRanged = true
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "SHOTGUN!", color = Color.parseColor("#FF6B6B"), textSize = 28f))
            }
            PickupKind.WEAPON_RIFLE -> {
                player.rangedWeapon = WeaponType.RIFLE
                player.ammoMap[WeaponType.RIFLE] = (player.ammoMap[WeaponType.RIFLE] ?: 0) + 25
                player.usingRanged = true
                floatingTexts.add(FloatingText(player.x, player.y - 125f, text = "RIFLE!", color = Color.parseColor("#A78BFA"), textSize = 28f))
            }
        }
    }

    // --- Rendering ---

    fun drawWorld(canvas: Canvas) {
        val sxOffset = if (shakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * shakeIntensity else 0f
        val syOffset = if (shakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * shakeIntensity else 0f

        canvas.save()
        canvas.translate(sxOffset, syOffset)

        // Sky
        canvas.drawRect(0f, 0f, viewWidth, groundY, skyPaint)

        // Parallax city silhouettes
        drawParallaxBuildings(canvas, 0.25f, 220f, 170f, buildingFarPaint, drawWindows = false)
        drawParallaxBuildings(canvas, 0.55f, 180f, 135f, buildingNearPaint, drawWindows = true)

        // Ground & Neon trim
        canvas.drawRect(0f, groundY, viewWidth, viewHeight, groundPaint)
        canvas.drawLine(0f, groundY, viewWidth, groundY, groundLinePaint)

        // Pickups
        for (item in pickups) {
            EffectsRenderer.drawPickup(canvas, item, camX)
        }

        // Fighters
        for (e in enemies) {
            StickmanRenderer.draw(canvas, e, camX, groundY)
        }
        StickmanRenderer.draw(canvas, player, camX, groundY)

        // Bullets & Particles & Floating Text
        for (b in bullets) {
            EffectsRenderer.drawBullet(canvas, b, camX)
        }
        for (p in particles) {
            EffectsRenderer.drawParticle(canvas, p, camX)
        }
        for (ft in floatingTexts) {
            EffectsRenderer.drawFloatingText(canvas, ft, camX)
        }

        canvas.restore()
    }

    private fun drawParallaxBuildings(
        canvas: Canvas,
        parallax: Float,
        spacing: Float,
        baseWidth: Float,
        paint: Paint,
        drawWindows: Boolean
    ) {
        val startIdx = ((camX * parallax) / spacing).toInt() - 1
        val endIdx = startIdx + (viewWidth / spacing).toInt() + 3
        for (i in startIdx..endIdx) {
            val h = 140f + ((abs(i * 73 + stage * 19) % 5) * 58f)
            val bx = i * spacing - camX * parallax
            val by = groundY - h
            canvas.drawRect(bx, by, bx + baseWidth, groundY, paint)
            if (drawWindows && i % 2 == 0) {
                var wy = by + 22f
                while (wy < groundY - 35f) {
                    canvas.drawRect(bx + 20f, wy, bx + 42f, wy + 18f, windowPaint)
                    canvas.drawRect(bx + 72f, wy, bx + 94f, wy + 18f, windowPaint)
                    wy += 42f
                }
            }
        }
    }

    private fun spawnSparks(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            val ang = Random.nextFloat() * 6.283f
            val spd = 140f + Random.nextFloat() * 340f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 90f,
                    lifeSec = 0.25f + Random.nextFloat() * 0.22f,
                    maxLifeSec = 0.45f,
                    size = 4f + Random.nextFloat() * 4f,
                    color = color
                )
            )
        }
    }

    private fun spawnDust(x: Float, y: Float, count: Int) {
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = x + (Random.nextFloat() - 0.5f) * 30f,
                    y = y - 4f,
                    vx = (Random.nextFloat() - 0.5f) * 180f,
                    vy = -40f - Random.nextFloat() * 90f,
                    lifeSec = 0.28f,
                    maxLifeSec = 0.28f,
                    size = 6f,
                    color = Color.argb(140, 180, 195, 220),
                    gravity = 220f
                )
            )
        }
    }

    private fun triggerShake(duration: Float, intensity: Float) {
        shakeTimer = duration
        shakeIntensity = intensity
    }

    fun getBanner(): String? = if (bannerTimer > 0f) bannerText else null

    // --- Persistence & Shop ---

    fun buyHpUpgrade(): Boolean {
        val cost = upgrades.hpCost()
        if (coins < cost) return false
        coins -= cost
        upgrades.hpLevel += 1
        player.maxHp = upgrades.maxHp()
        player.hp = player.maxHp
        sound.playCoin()
        saveProgress()
        return true
    }

    fun buyAtkUpgrade(): Boolean {
        val cost = upgrades.atkCost()
        if (coins < cost) return false
        coins -= cost
        upgrades.atkLevel += 1
        sound.playCoin()
        saveProgress()
        return true
    }

    fun buyRageUpgrade(): Boolean {
        val cost = upgrades.rageCost()
        if (coins < cost) return false
        coins -= cost
        upgrades.rageLevel += 1
        sound.playCoin()
        saveProgress()
        return true
    }

    fun buyKatana(): Boolean {
        if (upgrades.unlockedKatana || coins < 120) return false
        coins -= 120
        upgrades.unlockedKatana = true
        player.meleeWeapon = WeaponType.KATANA
        sound.playCoin()
        saveProgress()
        return true
    }

    fun buyShotgun(): Boolean {
        if (upgrades.unlockedShotgun || coins < 160) return false
        coins -= 160
        upgrades.unlockedShotgun = true
        player.rangedWeapon = WeaponType.SHOTGUN
        player.ammoMap[WeaponType.SHOTGUN] = WeaponCatalog.SHOTGUN.maxAmmo
        sound.playCoin()
        saveProgress()
        return true
    }

    fun buyRifle(): Boolean {
        if (upgrades.unlockedRifle || coins < 240) return false
        coins -= 240
        upgrades.unlockedRifle = true
        player.rangedWeapon = WeaponType.RIFLE
        player.ammoMap[WeaponType.RIFLE] = WeaponCatalog.RIFLE.maxAmmo
        sound.playCoin()
        saveProgress()
        return true
    }

    fun saveProgress() {
        prefs.edit()
            .putInt("coins", coins)
            .putInt("hpLevel", upgrades.hpLevel)
            .putInt("atkLevel", upgrades.atkLevel)
            .putInt("rageLevel", upgrades.rageLevel)
            .putBoolean("katana", upgrades.unlockedKatana)
            .putBoolean("shotgun", upgrades.unlockedShotgun)
            .putBoolean("rifle", upgrades.unlockedRifle)
            .apply()
    }

    private fun loadProgress() {
        coins = prefs.getInt("coins", 80)
        upgrades.hpLevel = prefs.getInt("hpLevel", 1)
        upgrades.atkLevel = prefs.getInt("atkLevel", 1)
        upgrades.rageLevel = prefs.getInt("rageLevel", 1)
        upgrades.unlockedKatana = prefs.getBoolean("katana", false)
        upgrades.unlockedShotgun = prefs.getBoolean("shotgun", false)
        upgrades.unlockedRifle = prefs.getBoolean("rifle", false)
    }
}
