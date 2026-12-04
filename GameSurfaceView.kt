package com.stickmanfury.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.stickmanfury.game.engine.GameWorld
import com.stickmanfury.game.engine.ScreenState
import com.stickmanfury.game.engine.SoundEngine
import com.stickmanfury.game.model.WeaponCatalog

class GameSurfaceView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private val sound = SoundEngine()
    private val world = GameWorld(context, sound)
    private val controls = TouchControls(world)

    private var gameThread: Thread? = null
    @Volatile private var running = false

    // UI Paints
    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 12, 16, 28) }
    private val hpBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
    private val rageBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
    private val overdriveBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00F5D4") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        isFakeBoldText = true
    }
    private val centerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val overlayPaint = Paint().apply { color = Color.argb(195, 8, 10, 18) }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#38BDF8")
    }

    // Overlay button rects
    private val primaryActionRect = RectF()
    private val secondaryActionRect = RectF()
    private val shopCloseRect = RectF()
    private val shopCardRects = Array(6) { RectF() }

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        world.onSurfaceResized(width, height)
        controls.layout(width.toFloat(), height.toFloat())
        layoutOverlayButtons(width.toFloat(), height.toFloat())
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    fun resumeGame() {
        if (holder.surface.isValid) startLoop()
    }

    fun pauseGame() {
        if (world.screenState == ScreenState.PLAYING) {
            world.screenState = ScreenState.PAUSED
        }
        stopLoop()
    }

    private fun startLoop() {
        if (running) return
        running = true
        gameThread = Thread {
            var lastNs = System.nanoTime()
            while (running) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                lastNs = nowNs

                world.update(dt)

                var canvas: Canvas? = null
                try {
                    canvas = holder.lockCanvas()
                    if (canvas != null) {
                        synchronized(holder) {
                            render(canvas)
                        }
                    }
                } finally {
                    if (canvas != null) {
                        holder.unlockCanvasAndPost(canvas)
                    }
                }

                val frameMs = (System.nanoTime() - nowNs) / 1_000_000L
                val sleepMs = (16L - frameMs).coerceAtLeast(1L)
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.also { it.start() }
    }

    private fun stopLoop() {
        running = false
        try {
            gameThread?.join(500)
        } catch (_: InterruptedException) {
        }
        gameThread = null
    }

    private fun layoutOverlayButtons(w: Float, h: Float) {
        val cx = w / 2f
        val cy = h / 2f
        primaryActionRect.set(cx - 190f, cy + 40f, cx + 190f, cy + 122f)
        secondaryActionRect.set(cx - 190f, cy + 142f, cx + 190f, cy + 216f)
        shopCloseRect.set(w - 210f, 36f, w - 42f, 102f)

        val cols = 3
        val cardW = (w - 180f) / cols
        val cardH = (h - 240f) / 2f
        for (i in 0 until 6) {
            val row = i / cols
            val col = i % cols
            val left = 60f + col * (cardW + 30f)
            val top = 140f + row * (cardH + 26f)
            shopCardRects[i].set(left, top, left + cardW, top + cardH)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (world.screenState) {
            ScreenState.PLAYING -> {
                controls.handleTouch(
                    event,
                    onPause = { world.screenState = ScreenState.PAUSED },
                    onShop = { world.screenState = ScreenState.SHOP }
                )
            }
            ScreenState.TITLE,
            ScreenState.PAUSED,
            ScreenState.STAGE_CLEAR,
            ScreenState.GAME_OVER -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handleMenuTap(event.x, event.y)
                }
            }
            ScreenState.SHOP -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handleShopTap(event.x, event.y)
                }
            }
        }
        return true
    }

    private fun handleMenuTap(x: Float, y: Float) {
        when (world.screenState) {
            ScreenState.TITLE -> {
                if (primaryActionRect.contains(x, y)) world.startNewRun(1)
                else if (secondaryActionRect.contains(x, y)) world.screenState = ScreenState.SHOP
            }
            ScreenState.PAUSED -> {
                if (primaryActionRect.contains(x, y)) world.screenState = ScreenState.PLAYING
                else if (secondaryActionRect.contains(x, y)) world.screenState = ScreenState.TITLE
            }
            ScreenState.STAGE_CLEAR -> {
                if (primaryActionRect.contains(x, y)) world.startNextStage()
                else if (secondaryActionRect.contains(x, y)) world.screenState = ScreenState.SHOP
            }
            ScreenState.GAME_OVER -> {
                if (primaryActionRect.contains(x, y)) world.startNewRun(world.stage)
                else if (secondaryActionRect.contains(x, y)) world.screenState = ScreenState.SHOP
            }
            else -> {}
        }
    }

    private fun handleShopTap(x: Float, y: Float) {
        if (shopCloseRect.contains(x, y)) {
            world.screenState = if (world.enemies.isNotEmpty() || world.player.hp > 0f && world.score > 0) {
                ScreenState.PLAYING
            } else {
                ScreenState.TITLE
            }
            return
        }
        when {
            shopCardRects[0].contains(x, y) -> world.buyHpUpgrade()
            shopCardRects[1].contains(x, y) -> world.buyAtkUpgrade()
            shopCardRects[2].contains(x, y) -> world.buyRageUpgrade()
            shopCardRects[3].contains(x, y) -> world.buyKatana()
            shopCardRects[4].contains(x, y) -> world.buyShotgun()
            shopCardRects[5].contains(x, y) -> world.buyRifle()
        }
    }

    private fun render(canvas: Canvas) {
        world.drawWorld(canvas)

        when (world.screenState) {
            ScreenState.PLAYING -> {
                drawHud(canvas)
                controls.draw(canvas, world.player.rage >= 100f && !world.player.overdriveActive)
            }
            ScreenState.TITLE -> drawTitleOverlay(canvas)
            ScreenState.PAUSED -> {
                drawHud(canvas)
                drawCenterMenu(canvas, "PAUSED", "RESUME", "MAIN MENU")
            }
            ScreenState.STAGE_CLEAR -> {
                drawHud(canvas)
                drawCenterMenu(canvas, "STAGE ${world.stage} CLEARED!", "NEXT STAGE", "UPGRADE SHOP")
            }
            ScreenState.GAME_OVER -> {
                drawHud(canvas)
                drawCenterMenu(canvas, "DEFEATED", "RETRY STAGE", "UPGRADE SHOP")
            }
            ScreenState.SHOP -> drawShopOverlay(canvas)
        }
    }

    private fun drawHud(canvas: Canvas) {
        val p = world.player
        // HP Bar
        canvas.drawRoundRect(24f, 22f, 344f, 50f, 10f, hudBgPaint)
        val hpRatio = (p.hp / p.maxHp).coerceIn(0f, 1f)
        canvas.drawRoundRect(28f, 26f, 28f + 312f * hpRatio, 46f, 8f, hpBarPaint)
        textPaint.textSize = 20f
        canvas.drawText("HP ${p.hp.toInt()}/${p.maxHp.toInt()}", 38f, 43f, textPaint)

        // Rage / Overdrive Bar
        canvas.drawRoundRect(24f, 58f, 284f, 80f, 8f, hudBgPaint)
        val rageRatio = if (p.overdriveActive) (p.overdriveTimer / 8f).coerceIn(0f, 1f) else (p.rage / 100f).coerceIn(0f, 1f)
        canvas.drawRoundRect(28f, 62f, 28f + 252f * rageRatio, 76f, 6f, if (p.overdriveActive) overdriveBarPaint else rageBarPaint)
        textPaint.textSize = 16f
        canvas.drawText(if (p.overdriveActive) "OVERDRIVE" else "RAGE ${p.rage.toInt()}%", 36f, 75f, textPaint)

        // Stage / Wave / Coins / Weapon
        textPaint.textSize = 24f
        canvas.drawText("STAGE ${world.stage}  •  WAVE ${world.wave}/${world.wavesPerStage}", 370f, 44f, textPaint)
        textPaint.color = Color.parseColor("#FFD166")
        canvas.drawText("GOLD: ${world.coins}", 370f, 74f, textPaint)
        textPaint.color = Color.parseColor("#00F5D4")
        val wSpec = WeaponCatalog.specFor(p.currentWeapon())
        val ammoStr = if (wSpec.isRanged) " (${p.currentAmmo()})" else ""
        canvas.drawText("WEAPON: ${wSpec.displayName}$ammoStr", 560f, 74f, textPaint)
        textPaint.color = Color.WHITE

        // Combo Counter
        if (world.comboCount >= 2 && world.comboDisplayTimer > 0f) {
            centerTextPaint.textSize = 48f
            centerTextPaint.color = Color.parseColor("#FFE066")
            canvas.drawText("${world.comboCount} HIT COMBO!", world.viewWidth / 2f, 145f, centerTextPaint)
            centerTextPaint.color = Color.WHITE
        }

        // Wave Banner
        world.getBanner()?.let { banner ->
            centerTextPaint.textSize = 52f
            centerTextPaint.color = Color.parseColor("#00F5D4")
            canvas.drawText(banner, world.viewWidth / 2f, world.viewHeight * 0.32f, centerTextPaint)
            centerTextPaint.color = Color.WHITE
        }
    }

    private fun drawTitleOverlay(canvas: Canvas) {
        canvas.drawRect(0f, 0f, world.viewWidth, world.viewHeight, overlayPaint)
        val cx = world.viewWidth / 2f
        val cy = world.viewHeight / 2f

        centerTextPaint.textSize = 72f
        centerTextPaint.color = Color.parseColor("#00F5D4")
        canvas.drawText("STICKMAN FURY", cx, cy - 90f, centerTextPaint)

        centerTextPaint.textSize = 30f
        centerTextPaint.color = Color.parseColor("#CBD5E1")
        canvas.drawText("SHADOW SYNDICATE  •  SIDE-SCROLLING ACTION", cx, cy - 35f, centerTextPaint)

        drawButton(canvas, primaryActionRect, "START FIGHT", Color.parseColor("#EF4444"))
        drawButton(canvas, secondaryActionRect, "UPGRADE SHOP (${world.coins}G)", Color.parseColor("#0EA5E9"))
    }

    private fun drawCenterMenu(canvas: Canvas, title: String, primaryLabel: String, secondaryLabel: String) {
        canvas.drawRect(0f, 0f, world.viewWidth, world.viewHeight, overlayPaint)
        val cx = world.viewWidth / 2f
        val cy = world.viewHeight / 2f

        centerTextPaint.textSize = 62f
        centerTextPaint.color = Color.WHITE
        canvas.drawText(title, cx, cy - 60f, centerTextPaint)

        centerTextPaint.textSize = 28f
        centerTextPaint.color = Color.parseColor("#FFD166")
        canvas.drawText("SCORE: ${world.score}   •   GOLD: ${world.coins}", cx, cy - 10f, centerTextPaint)

        drawButton(canvas, primaryActionRect, primaryLabel, Color.parseColor("#10B981"))
        drawButton(canvas, secondaryActionRect, secondaryLabel, Color.parseColor("#334155"))
    }

    private fun drawShopOverlay(canvas: Canvas) {
        canvas.drawRect(0f, 0f, world.viewWidth, world.viewHeight, overlayPaint)

        textPaint.textSize = 46f
        textPaint.color = Color.parseColor("#00F5D4")
        canvas.drawText("UPGRADE & ARSENAL SHOP", 60f, 84f, textPaint)

        textPaint.textSize = 32f
        textPaint.color = Color.parseColor("#FFD166")
        canvas.drawText("GOLD: ${world.coins}", 680f, 84f, textPaint)
        textPaint.color = Color.WHITE

        drawButton(canvas, shopCloseRect, "BACK", Color.parseColor("#EF4444"))

        val u = world.upgrades
        val items = listOf(
            Triple("MAX HP (LV ${u.hpLevel})", "+30 Max Health", "${u.hpCost()}G"),
            Triple("ATTACK POWER (LV ${u.atkLevel})", "+16% All Damage", "${u.atkCost()}G"),
            Triple("RAGE GAIN (LV ${u.rageLevel})", "+20% Overdrive Charge", "${u.rageCost()}G"),
            Triple("KATANA BLADE", "High-reach melee slash", if (u.unlockedKatana) "OWNED" else "120G"),
            Triple("SHOTGUN", "5-pellet close blast", if (u.unlockedShotgun) "OWNED" else "160G"),
            Triple("ASSAULT RIFLE", "Rapid-fire suppression", if (u.unlockedRifle) "OWNED" else "240G")
        )

        for (i in items.indices) {
            val r = shopCardRects[i]
            val (title, desc, price) = items[i]
            canvas.drawRoundRect(r, 18f, 18f, cardPaint)
            canvas.drawRoundRect(r, 18f, 18f, strokePaint)

            centerTextPaint.textSize = 26f
            centerTextPaint.color = Color.WHITE
            canvas.drawText(title, r.centerX(), r.top + 54f, centerTextPaint)

            centerTextPaint.textSize = 20f
            centerTextPaint.color = Color.parseColor("#94A3B8")
            canvas.drawText(desc, r.centerX(), r.centerY() + 6f, centerTextPaint)

            centerTextPaint.textSize = 28f
            centerTextPaint.color = if (price == "OWNED") Color.parseColor("#10B981") else Color.parseColor("#FFD166")
            canvas.drawText(price, r.centerX(), r.bottom - 34f, centerTextPaint)
        }
    }

    private fun drawButton(canvas: Canvas, rect: RectF, label: String, color: Int) {
        btnPaint.color = color
        canvas.drawRoundRect(rect, 18f, 18f, btnPaint)
        canvas.drawRoundRect(rect, 18f, 18f, strokePaint)
        centerTextPaint.textSize = 28f
        centerTextPaint.color = Color.WHITE
        canvas.drawText(label, rect.centerX(), rect.centerY() + 10f, centerTextPaint)
    }
}
