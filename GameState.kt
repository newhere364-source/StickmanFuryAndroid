package com.stickmanfury.game.engine

enum class ScreenState {
    TITLE,
    PLAYING,
    PAUSED,
    SHOP,
    STAGE_CLEAR,
    GAME_OVER
}

enum class FighterState {
    IDLE,
    RUN,
    JUMP,
    DASH,
    PUNCH_1,
    PUNCH_2,
    UPPERCUT,
    KICK,
    JUMP_KICK,
    SHOOT,
    HURT,
    DEAD
}

enum class EnemyType {
    BRAWLER,
    BAT_THUG,
    GUNNER,
    BRUTE,
    BOSS
}

enum class WeaponType {
    FISTS,
    KATANA,
    PISTOL,
    SHOTGUN,
    RIFLE
}

data class Vec2(var x: Float = 0f, var y: Float = 0f)

data class UpgradeState(
    var hpLevel: Int = 1,
    var atkLevel: Int = 1,
    var rageLevel: Int = 1,
    var unlockedKatana: Boolean = false,
    var unlockedPistol: Boolean = true,
    var unlockedShotgun: Boolean = false,
    var unlockedRifle: Boolean = false
) {
    fun hpCost(): Int = 40 + (hpLevel - 1) * 35
    fun atkCost(): Int = 45 + (atkLevel - 1) * 40
    fun rageCost(): Int = 50 + (rageLevel - 1) * 45

    fun maxHp(): Float = 120f + (hpLevel - 1) * 30f
    fun atkMultiplier(): Float = 1f + (atkLevel - 1) * 0.16f
    fun rageGainMultiplier(): Float = 1f + (rageLevel - 1) * 0.2f
}
