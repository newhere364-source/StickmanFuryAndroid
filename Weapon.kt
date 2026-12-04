package com.stickmanfury.game.model

import com.stickmanfury.game.engine.WeaponType

data class WeaponSpec(
    val type: WeaponType,
    val displayName: String,
    val isRanged: Boolean,
    val damage: Float,
    val range: Float,
    val cooldownSec: Float,
    val maxAmmo: Int,
    val pellets: Int = 1,
    val spreadRad: Float = 0f,
    val bulletSpeed: Float = 1550f,
    val knockback: Float = 280f
)

object WeaponCatalog {
    val FISTS = WeaponSpec(
        type = WeaponType.FISTS,
        displayName = "FISTS",
        isRanged = false,
        damage = 18f,
        range = 92f,
        cooldownSec = 0.22f,
        maxAmmo = -1,
        knockback = 240f
    )

    val KATANA = WeaponSpec(
        type = WeaponType.KATANA,
        displayName = "KATANA",
        isRanged = false,
        damage = 34f,
        range = 138f,
        cooldownSec = 0.25f,
        maxAmmo = -1,
        knockback = 360f
    )

    val PISTOL = WeaponSpec(
        type = WeaponType.PISTOL,
        displayName = "PISTOL",
        isRanged = true,
        damage = 28f,
        range = 950f,
        cooldownSec = 0.28f,
        maxAmmo = 24,
        pellets = 1,
        spreadRad = 0.03f,
        bulletSpeed = 1650f,
        knockback = 220f
    )

    val SHOTGUN = WeaponSpec(
        type = WeaponType.SHOTGUN,
        displayName = "SHOTGUN",
        isRanged = true,
        damage = 19f,
        range = 620f,
        cooldownSec = 0.58f,
        maxAmmo = 12,
        pellets = 5,
        spreadRad = 0.22f,
        bulletSpeed = 1480f,
        knockback = 420f
    )

    val RIFLE = WeaponSpec(
        type = WeaponType.RIFLE,
        displayName = "RIFLE",
        isRanged = true,
        damage = 22f,
        range = 1050f,
        cooldownSec = 0.13f,
        maxAmmo = 45,
        pellets = 1,
        spreadRad = 0.06f,
        bulletSpeed = 1850f,
        knockback = 180f
    )

    fun specFor(type: WeaponType): WeaponSpec = when (type) {
        WeaponType.FISTS -> FISTS
        WeaponType.KATANA -> KATANA
        WeaponType.PISTOL -> PISTOL
        WeaponType.SHOTGUN -> SHOTGUN
        WeaponType.RIFLE -> RIFLE
    }
}
