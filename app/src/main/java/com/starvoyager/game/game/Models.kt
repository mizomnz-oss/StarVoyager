package com.starvoyager.game.game

import androidx.compose.ui.graphics.Color

enum class GameState {
    START,
    LOCKER,
    COUNTDOWN,
    PLAYING,
    PAUSED,
    RACE_FINISH
}

enum class SuitStyle(val label: String, val primary: Color, val accent: Color) {
    CYBER_CYAN("CYBER CYAN", Color(0xFF00E5FF), Color(0xFF0091EA)),
    CRIMSON_FLARE("CRIMSON", Color(0xFFFF1744), Color(0xFFFF6D00)),
    SOLAR_GOLD("SOLAR GOLD", Color(0xFFFFD54F), Color(0xFFFF8F00)),
    PLASMA_VIOLET("VIOLET", Color(0xFFD500F9), Color(0xFF651FFF))
}

enum class TrackTheme(
    val title: String,
    val skyTop: Color,
    val skyBottom: Color,
    val roadDark: Color,
    val roadLight: Color,
    val railColor: Color,
    val curbA: Color,
    val curbB: Color
) {
    NEBULA_CIRCUIT(
        "NEBULA CIRCUIT",
        Color(0xFF040818), Color(0xFF14183E),
        Color(0xFF141B2D), Color(0xFF1B243B),
        Color(0xFF00E5FF), Color(0xFF00E5FF), Color(0xFF0D253F)
    ),
    KRONOS_RINGWAY(
        "KRONOS RINGWAY",
        Color(0xFF120618), Color(0xFF2B1033),
        Color(0xFF1D1528), Color(0xFF271C36),
        Color(0xFFFFAB00), Color(0xFFFFAB00), Color(0xFF331B3F)
    ),
    HYPERION_SPEEDWAY(
        "HYPERION SPEEDWAY",
        Color(0xFF041418), Color(0xFF0A2E36),
        Color(0xFF112228), Color(0xFF172E36),
        Color(0xFF00FFAA), Color(0xFF00FFAA), Color(0xFF103838)
    )
}

enum class ObstacleType {
    LOW_HURDLE,     // Jump over
    HIGH_LASER,     // Slide under
    FULL_BLOCKADE   // Dodge left/right
}

class TrackSegment {
    var index: Int = 0
    var curve: Float = 0f
    var hill: Float = 0f
    var hasTurboPad: Boolean = false
    var turboPadLane: Float = 0f
    var hasGate: Boolean = false
    var hasFinishLine: Boolean = false
    var hasPickup: Boolean = false
    var pickupLane: Float = 0f
    var pickupTaken: Boolean = false
    var obstacleType: ObstacleType? = null
    var obstacleLane: Float = 0f
    var obstacleHit: Boolean = false
}

class PlayerRunner {
    var trackZ: Float = 0f
    var laneX: Float = 0f       // -0.92 .. +0.92
    var speed: Float = 0f
    var steerInput: Float = 0f
    var leanAngle: Float = 0f

    // Running, Jumping & Sliding animation state
    var runPhase: Float = 0f
    var jumpY: Float = 0f       // 0 = on ground, >0 = in air
    var jumpVy: Float = 0f
    var isGrounded: Boolean = true
    var slideTimer: Float = 0f  // >0 = sliding under obstacles

    var sprintEnergy: Float = 100f
    var maxSprintEnergy: Float = 100f
    var isSprinting: Boolean = false
    var turboPadTimer: Float = 0f

    var shieldTimer: Float = 0f
    var shieldCooldown: Float = 0f
    var hitStunTimer: Float = 0f

    fun reset(maxSprintCap: Float) {
        trackZ = 0f
        laneX = 0f
        speed = 0f
        steerInput = 0f
        leanAngle = 0f
        runPhase = 0f
        jumpY = 0f
        jumpVy = 0f
        isGrounded = true
        slideTimer = 0f
        maxSprintEnergy = maxSprintCap
        sprintEnergy = maxSprintCap
        isSprinting = false
        turboPadTimer = 0f
        shieldTimer = 0f
        shieldCooldown = 0f
        hitStunTimer = 0f
    }
}

class RivalRunner : Poolable {
    override var active: Boolean = false
    var name: String = "NOVA"
    var trackZ: Float = 0f
    var laneX: Float = 0f
    var targetLaneX: Float = 0f
    var speed: Float = 0f
    var baseSpeed: Float = 60f
    var runPhase: Float = 0f
    var primaryColor: Color = Color(0xFFFF5252)
    var accentColor: Color = Color(0xFFFFAB00)
    var stumbleTimer: Float = 0f
    var laneChangeTimer: Float = 1f
}

class SpeedParticle : Poolable {
    override var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 0.4f
    var size: Float = 5f
    var color: Color = Color(0xFF00E5FF)
}

class SpaceStar {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 1f
    var brightness: Float = 1f
}

class SkyPlanet {
    var name: String = "KRONOS"
    var x: Float = 0f
    var y: Float = 0.2f
    var radius: Float = 48f
    var colorA: Color = Color(0xFF1E88E5)
    var colorB: Color = Color(0xFF0D47A1)
    var hasRing: Boolean = false
}
