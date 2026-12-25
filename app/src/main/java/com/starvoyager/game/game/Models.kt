package com.starvoyager.game.game

import androidx.compose.ui.graphics.Color

enum class GameState {
    START,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class WeaponType(val label: String) {
    SINGLE_LASER("LASER"),
    DOUBLE_LASER("2X LASER"),
    TRIPLE_LASER("3X LASER"),
    MISSILES("MISSILES")
}

enum class EnemyType {
    FIGHTER,
    HEAVY,
    KAMIKAZE,
    BOSS
}

enum class PlanetType {
    EARTH_LIKE,
    MARS_LIKE,
    RINGED,
    GAS_GIANT,
    ICE_PLANET
}

enum class PickupType(val label: String) {
    HEALTH("REPAIR +30"),
    SHIELD("SHIELD +50"),
    DOUBLE_LASER("DOUBLE LASER"),
    TRIPLE_LASER("TRIPLE LASER"),
    MISSILES("HOMING MISSILES")
}

class PlayerShip {
    var x: Float = 0f
    var y: Float = 0.22f
    val z: Float = 0.16f // Camera sits at z=0 looking forward toward +z

    var targetX: Float = 0f
    var targetY: Float = 0.22f

    var vx: Float = 0f
    var vy: Float = 0f
    var tiltAngle: Float = 0f // Roll angle in degrees when banking left/right
    var pitchOffset: Float = 0f

    var health: Float = 100f
    var maxHealth: Float = 100f
    var shield: Float = 35f
    var maxShield: Float = 100f

    var boostEnergy: Float = 100f
    var maxBoostEnergy: Float = 100f
    var isBoosting: Boolean = false

    var weaponType: WeaponType = WeaponType.SINGLE_LASER
    var weaponTimer: Float = 0f
    var fireCooldown: Float = 0f
    var invulnerableTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var enginePhase: Float = 0f

    fun reset() {
        x = 0f
        y = 0.22f
        targetX = 0f
        targetY = 0.22f
        vx = 0f
        vy = 0f
        tiltAngle = 0f
        pitchOffset = 0f
        health = 100f
        maxHealth = 100f
        shield = 35f
        maxShield = 100f
        boostEnergy = 100f
        maxBoostEnergy = 100f
        isBoosting = false
        weaponType = WeaponType.SINGLE_LASER
        weaponTimer = 0f
        fireCooldown = 0f
        invulnerableTimer = 0f
        hitFlashTimer = 0f
        enginePhase = 0f
    }
}

class Bullet : Poolable {
    override var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var isPlayer: Boolean = true
    var isMissile: Boolean = false
    var damage: Float = 15f
    var color: Color = Color(0xFF00F0FF)
    var radius: Float = 0.03f
}

class Particle : Poolable {
    override var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 0.5f
    var size: Float = 6f
    var color: Color = Color.White
    var isRing: Boolean = false
}

class Star {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1f
    var prevZ: Float = 1f
    var brightness: Float = 1f
    var color: Color = Color.White
}

class Enemy : Poolable {
    override var active: Boolean = false
    var type: EnemyType = EnemyType.FIGHTER
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var health: Float = 30f
    var maxHealth: Float = 30f
    var shootTimer: Float = 1f
    var phase: Float = 0f
    var hitFlashTimer: Float = 0f
    var radius: Float = 0.08f
    var targetZ: Float = 0.48f
}

class Asteroid : Poolable {
    override var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var rotation: Float = 0f
    var rotSpeed: Float = 1f
    var radius: Float = 0.09f
    var health: Float = 30f
    var maxHealth: Float = 30f
    var hitFlashTimer: Float = 0f
    val vertexOffsets: FloatArray = FloatArray(8) { 1f }
}

class Planet : Poolable {
    override var active: Boolean = false
    var name: String = "Terra Nova"
    var type: PlanetType = PlanetType.EARTH_LIKE
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1.6f
    var radius: Float = 0.35f
    var crossed: Boolean = false
    var rotation: Float = 0f
    var primaryColor: Color = Color(0xFF1E88E5)
    var secondaryColor: Color = Color(0xFF43A047)
    var atmosphereColor: Color = Color(0xFF64B5F6)
}

class Pickup : Poolable {
    override var active: Boolean = false
    var type: PickupType = PickupType.HEALTH
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1f
    var pulsePhase: Float = 0f
    var radius: Float = 0.065f
}
