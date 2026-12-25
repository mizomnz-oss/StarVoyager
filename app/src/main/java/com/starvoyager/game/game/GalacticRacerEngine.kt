package com.starvoyager.game.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.starvoyager.game.audio.SoundEngine
import com.starvoyager.game.data.HighScoreManager
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GalacticRacerEngine(
    private val soundEngine: SoundEngine,
    private val highScoreManager: HighScoreManager
) {
    companion object {
        const val SEGMENT_LENGTH = 2.2f
        const val LAP_SEGMENTS = 540
        const val TOTAL_LAPS = 3
        const val RIVAL_COUNT = 11
    }

    val lapLength: Float = LAP_SEGMENTS * SEGMENT_LENGTH
    val totalRaceLength: Float = lapLength * TOTAL_LAPS

    // Reactive UI State
    var gameState by mutableStateOf(GameState.START)
        private set
    var selectedTrackIndex by mutableIntStateOf(highScoreManager.getSelectedTrackIndex())
        private set
    var selectedSuitIndex by mutableIntStateOf(highScoreManager.getSelectedPaintIndex())
        private set

    val currentTrackTheme: TrackTheme
        get() = TrackTheme.entries[selectedTrackIndex % TrackTheme.entries.size]
    val currentSuitStyle: SuitStyle
        get() = SuitStyle.entries[selectedSuitIndex % SuitStyle.entries.size]

    // Race HUD State
    var displaySpeed by mutableIntStateOf(0)
        private set
    var currentRank by mutableIntStateOf(12)
        private set
    var currentLap by mutableIntStateOf(1)
        private set
    var raceTimeMs by mutableLongStateOf(0L)
        private set
    var countdownText by mutableStateOf("3")
        private set
    var bannerText by mutableStateOf<String?>(null)
        private set

    var hudSprint by mutableFloatStateOf(100f)
        private set
    var hudMaxSprint by mutableFloatStateOf(100f)
        private set
    var hudShieldReady by mutableStateOf(true)
        private set
    var hudShieldActive by mutableStateOf(false)
        private set
    var hudShieldCooldown by mutableFloatStateOf(0f)
        private set

    // Career / Locker State
    var totalCredits by mutableIntStateOf(highScoreManager.getCredits())
        private set
    var bestRank by mutableIntStateOf(highScoreManager.getBestRank())
        private set
    var totalWins by mutableIntStateOf(highScoreManager.getTotalWins())
        private set
    var earnedCredits by mutableIntStateOf(0)
        private set
    var isNewRecord by mutableStateOf(false)
        private set

    var speedLevel by mutableIntStateOf(highScoreManager.getSpeedLevel())
        private set
    var agilityLevel by mutableIntStateOf(highScoreManager.getHandlingLevel())
        private set
    var sprintLevel by mutableIntStateOf(highScoreManager.getNitroLevel())
        private set
    var armorLevel by mutableIntStateOf(highScoreManager.getArmorLevel())
        private set

    var isMuted by mutableStateOf(soundEngine.isMuted)
        private set
    var shakeIntensity by mutableFloatStateOf(0f)
        private set
    var frameTick by mutableIntStateOf(0)
        private set

    // World & Entities
    val player = PlayerRunner()
    val segments = Array(LAP_SEGMENTS) { TrackSegment().apply { index = it } }
    val rivalPool = ObjectPool(RIVAL_COUNT) { RivalRunner() }
    val particlePool = ObjectPool(140) { SpeedParticle() }
    val stars = Array(110) { SpaceStar() }
    val skyPlanets = Array(3) { SkyPlanet() }

    // Inputs
    var isSteerLeft: Boolean = false
    var isSteerRight: Boolean = false
    var dragSteerDelta: Float = 0f
    var isSprintInput: Boolean = false

    private var countdownTimer: Float = 3.2f
    private var lastCountdownBeep: Int = 4
    private var bannerTimer: Float = 0f
    private var idleTrackZ: Float = 0f

    private val rivalNames = arrayOf(
        "NOVA", "BLITZ", "APEX", "VORTEX", "STRIKER",
        "PHANTOM", "HYPERION", "COMET", "VIPER", "SOLARIS", "TITAN"
    )
    private val rivalColors = arrayOf(
        Color(0xFFFF1744) to Color(0xFFFF8A80),
        Color(0xFFFFAB00) to Color(0xFFFFE57F),
        Color(0xFF00E676) to Color(0xFF69F0AE),
        Color(0xFFD500F9) to Color(0xFFEA80FC),
        Color(0xFFFF6D00) to Color(0xFFFFD180),
        Color(0xFF2979FF) to Color(0xFF82B1FF)
    )

    init {
        initSky()
        buildTrack(currentTrackTheme)
    }

    private fun initSky() {
        for (i in stars.indices) {
            stars[i].x = Random.nextFloat() * 2f - 1f
            stars[i].y = Random.nextFloat()
            stars[i].z = 0.2f + Random.nextFloat() * 0.8f
            stars[i].brightness = 0.4f + Random.nextFloat() * 0.6f
        }
        skyPlanets[0].apply {
            name = "KRONOS"; x = -0.38f; y = 0.16f; radius = 56f
            colorA = Color(0xFFE0B060); colorB = Color(0xFF8D5B20); hasRing = true
        }
        skyPlanets[1].apply {
            name = "TERRA"; x = 0.42f; y = 0.12f; radius = 42f
            colorA = Color(0xFF1E88E5); colorB = Color(0xFF0D47A1); hasRing = false
        }
        skyPlanets[2].apply {
            name = "ARES"; x = 0.08f; y = 0.24f; radius = 26f
            colorA = Color(0xFFD84315); colorB = Color(0xFF5D1906); hasRing = false
        }
    }

    private fun buildTrack(theme: TrackTheme) {
        val offset = theme.ordinal * 0.7f
        for (i in 0 until LAP_SEGMENTS) {
            val s = segments[i]
            s.index = i
            s.hasFinishLine = (i == 3 || i == 4)
            s.hasGate = (i % 65 == 20)
            s.hasTurboPad = false
            s.hasPickup = false
            s.pickupTaken = false
            s.obstacleType = null
            s.obstacleHit = false

            s.curve = when {
                i in 0..35 -> 0f
                i in 36..105 -> 0.56f * sin(((i - 36) / 70f) * Math.PI).toFloat()
                i in 106..145 -> 0f
                i in 146..225 -> -0.74f * sin(((i - 146) / 80f) * Math.PI).toFloat()
                i in 226..300 -> 0.62f * sin(((i - 226) / 37f) * Math.PI).toFloat()
                i in 301..350 -> 0f
                i in 351..445 -> (-0.80f + offset * 0.05f) * sin(((i - 351) / 95f) * Math.PI).toFloat()
                i in 446..495 -> 0.48f * sin(((i - 446) / 50f) * Math.PI).toFloat()
                else -> 0f
            }

            s.hill = when {
                i in 40..120 -> 0.36f * sin(((i - 40) / 80f) * Math.PI).toFloat()
                i in 160..240 -> -0.42f * sin(((i - 160) / 80f) * Math.PI).toFloat()
                i in 300..380 -> 0.40f * sin(((i - 300) / 80f) * Math.PI).toFloat()
                i in 410..480 -> -0.34f * sin(((i - 410) / 70f) * Math.PI).toFloat()
                else -> 0f
            }

            if (i % 48 == 28 && i > 20) {
                s.hasTurboPad = true
                s.turboPadLane = ((i / 48) % 3 - 1) * 0.48f
            }
            if (i % 66 == 40 && i > 30) {
                s.hasPickup = true
                s.pickupLane = (((i / 66) % 3) - 1) * -0.45f
            }
            // Place rhythmic Jump/Slide/Dodge obstacles
            if (i > 25 && i % 34 == 16 && !s.hasTurboPad) {
                val kind = (i / 34) % 3
                s.obstacleType = when (kind) {
                    0 -> ObstacleType.LOW_HURDLE
                    1 -> ObstacleType.HIGH_LASER
                    else -> ObstacleType.FULL_BLOCKADE
                }
                s.obstacleLane = if (s.obstacleType == ObstacleType.FULL_BLOCKADE) {
                    ((i / 34) % 3 - 1) * 0.52f
                } else {
                    0f // Spans track center so jump or slide clears it
                }
            }
        }
    }

    fun selectTrack(index: Int) {
        soundEngine.playBeep()
        selectedTrackIndex = index % TrackTheme.entries.size
        highScoreManager.setSelectedTrackIndex(selectedTrackIndex)
        buildTrack(currentTrackTheme)
    }

    fun selectSuit(index: Int) {
        soundEngine.playBeep()
        selectedSuitIndex = index % SuitStyle.entries.size
        highScoreManager.setSelectedPaintIndex(selectedSuitIndex)
    }

    fun startRace() {
        soundEngine.playBeep()
        buildTrack(currentTrackTheme)
        val maxSprintCap = 100f + (sprintLevel - 1) * 25f
        player.reset(maxSprintCap)

        rivalPool.clearAll()
        particlePool.clearAll()

        for (i in 0 until RIVAL_COUNT) {
            val r = rivalPool.acquire() ?: break
            r.name = rivalNames[i % rivalNames.size]
            val cPair = rivalColors[i % rivalColors.size]
            r.primaryColor = cPair.first
            r.accentColor = cPair.second
            r.trackZ = 14f + i * 10f
            r.laneX = if (i % 2 == 0) -0.42f else 0.42f
            r.targetLaneX = r.laneX
            r.baseSpeed = 58f + i * 3.0f + (selectedTrackIndex * 3f)
            r.speed = 0f
            r.runPhase = Random.nextFloat() * 6.28f
            r.stumbleTimer = 0f
            r.laneChangeTimer = 1f + Random.nextFloat() * 2f
        }

        currentRank = RIVAL_COUNT + 1
        currentLap = 1
        raceTimeMs = 0L
        earnedCredits = 0
        isNewRecord = false
        shakeIntensity = 0f
        bannerText = currentTrackTheme.title
        bannerTimer = 2.5f

        isSteerLeft = false
        isSteerRight = false
        dragSteerDelta = 0f
        isSprintInput = false

        countdownTimer = 3.2f
        lastCountdownBeep = 4
        countdownText = "3"
        syncHud()
        gameState = GameState.COUNTDOWN
    }

    fun jump() {
        if (gameState != GameState.PLAYING) return
        if (player.isGrounded) {
            player.isGrounded = false
            player.slideTimer = 0f
            player.jumpVy = 3.5f + (agilityLevel - 1) * 0.15f
            soundEngine.playLaser()
        }
    }

    fun slide() {
        if (gameState != GameState.PLAYING) return
        if (!player.isGrounded) {
            // Quick drop into slide!
            player.jumpVy = min(player.jumpVy, -4.5f)
        }
        player.slideTimer = 0.68f
        soundEngine.playBeep()
    }

    fun activateShield() {
        if (gameState != GameState.PLAYING) return
        if (player.shieldCooldown <= 0f && player.shieldTimer <= 0f) {
            player.shieldTimer = 3.5f + (armorLevel - 1) * 0.45f
            player.shieldCooldown = max(6f, 11f - (armorLevel - 1) * 1.0f)
            soundEngine.playPickup()
            bannerText = "ENERGY SHIELD ACTIVE"
            bannerTimer = 1.6f
        }
    }

    fun pauseGame() {
        if (gameState == GameState.PLAYING) {
            soundEngine.playBeep()
            isSteerLeft = false
            isSteerRight = false
            isSprintInput = false
            gameState = GameState.PAUSED
        }
    }

    fun resumeGame() {
        if (gameState == GameState.PAUSED) {
            soundEngine.playBeep()
            gameState = GameState.PLAYING
        }
    }

    fun openLocker() {
        soundEngine.playBeep()
        gameState = GameState.LOCKER
    }

    fun closeLocker() {
        soundEngine.playBeep()
        gameState = GameState.START
    }

    fun returnToStart() {
        soundEngine.playBeep()
        isSteerLeft = false
        isSteerRight = false
        isSprintInput = false
        gameState = GameState.START
    }

    fun toggleMute() {
        isMuted = soundEngine.toggleMute()
    }

    fun upgradeCost(lv: Int): Int = lv * 150

    fun upgradeSpeed() {
        val c = upgradeCost(speedLevel)
        if (speedLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            speedLevel++; highScoreManager.setSpeedLevel(speedLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeAgility() {
        val c = upgradeCost(agilityLevel)
        if (agilityLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            agilityLevel++; highScoreManager.setHandlingLevel(agilityLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeSprint() {
        val c = upgradeCost(sprintLevel)
        if (sprintLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            sprintLevel++; highScoreManager.setNitroLevel(sprintLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeArmor() {
        val c = upgradeCost(armorLevel)
        if (armorLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            armorLevel++; highScoreManager.setArmorLevel(armorLevel)
            soundEngine.playPickup()
        }
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        if (gameState == GameState.START || gameState == GameState.LOCKER) {
            idleTrackZ += 55f * dt
            player.trackZ = idleTrackZ
            player.speed = 55f
            player.runPhase += dt * 11f
            frameTick++
            return
        }

        if (gameState == GameState.COUNTDOWN) {
            countdownTimer -= dt
            val step = when {
                countdownTimer > 2.2f -> 3
                countdownTimer > 1.2f -> 2
                countdownTimer > 0.25f -> 1
                else -> 0
            }
            if (step != lastCountdownBeep) {
                lastCountdownBeep = step
                if (step > 0) {
                    countdownText = "$step"
                    soundEngine.playBeep()
                } else {
                    countdownText = "RUN!"
                    soundEngine.playPickup()
                }
            }
            if (countdownTimer <= 0f) {
                gameState = GameState.PLAYING
                bannerText = "LAP 1 / $TOTAL_LAPS"
                bannerTimer = 1.8f
            }
            frameTick++
            return
        }

        if (gameState != GameState.PLAYING) return

        raceTimeMs += (dt * 1000f).toLong()
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
        if (shakeIntensity > 0f) {
            shakeIntensity = max(0f, shakeIntensity - dt * 26f)
        }

        updatePlayer(dt)
        updateRivals(dt)
        updateParticles(dt)
        updateRankAndLaps()
        syncHud()

        frameTick++
    }

    private fun updatePlayer(dt: Float) {
        if (player.turboPadTimer > 0f) player.turboPadTimer = max(0f, player.turboPadTimer - dt)
        if (player.shieldTimer > 0f) player.shieldTimer = max(0f, player.shieldTimer - dt)
        if (player.shieldCooldown > 0f) player.shieldCooldown = max(0f, player.shieldCooldown - dt)
        if (player.hitStunTimer > 0f) player.hitStunTimer = max(0f, player.hitStunTimer - dt)
        if (player.slideTimer > 0f) player.slideTimer = max(0f, player.slideTimer - dt)

        // Sprint Energy
        if (isSprintInput && player.sprintEnergy > 1f) {
            player.isSprinting = true
            player.sprintEnergy = max(0f, player.sprintEnergy - 26f * dt)
        } else {
            player.isSprinting = false
            val regen = 12f + (sprintLevel - 1) * 3f
            player.sprintEnergy = min(player.maxSprintEnergy, player.sprintEnergy + regen * dt)
        }

        val baseMaxSpeed = 92f + (speedLevel - 1) * 8f
        val targetMaxSpeed = when {
            player.hitStunTimer > 0f -> baseMaxSpeed * 0.52f
            player.isSprinting && player.turboPadTimer > 0f -> baseMaxSpeed * 1.55f
            player.isSprinting || player.turboPadTimer > 0f -> baseMaxSpeed * 1.35f
            else -> baseMaxSpeed
        }
        val accel = if (player.isSprinting || player.turboPadTimer > 0f) 85f else 52f
        if (player.speed < targetMaxSpeed) {
            player.speed = min(targetMaxSpeed, player.speed + accel * dt)
        } else {
            player.speed = max(targetMaxSpeed, player.speed - 45f * dt)
        }

        player.trackZ += player.speed * dt
        player.runPhase += dt * (player.speed * 0.16f)
        displaySpeed = (player.speed * 1.4f).toInt() // Realistic cyber-sprint speed (120–210+ km/h)

        // Jump physics
        if (!player.isGrounded) {
            player.jumpY += player.jumpVy * dt
            player.jumpVy -= 10.5f * dt
            if (player.jumpY <= 0f) {
                player.jumpY = 0f
                player.jumpVy = 0f
                player.isGrounded = true
            }
        }

        // Steering
        var steer = 0f
        if (isSteerLeft) steer -= 1f
        if (isSteerRight) steer += 1f
        steer += dragSteerDelta
        dragSteerDelta *= 0.65f
        steer = steer.coerceIn(-1.2f, 1.2f)
        player.steerInput = steer

        val agilityFactor = 1.75f + (agilityLevel - 1) * 0.18f
        val seg = segmentAt(player.trackZ)
        val centrifugal = seg.curve * (player.speed / baseMaxSpeed) * 0.55f
        player.laneX = (player.laneX + (steer * agilityFactor - centrifugal) * dt).coerceIn(-0.92f, 0.92f)

        val desiredLean = (steer * 20f - seg.curve * 10f).coerceIn(-24f, 24f)
        player.leanAngle += (desiredLean - player.leanAngle) * min(1f, dt * 12f)

        // Turbo Pads & Pickups
        if (seg.hasTurboPad && abs(player.laneX - seg.turboPadLane) < 0.28f && player.turboPadTimer < 0.9f) {
            player.turboPadTimer = 1.4f
            player.sprintEnergy = min(player.maxSprintEnergy, player.sprintEnergy + 20f)
            soundEngine.playPickup()
            bannerText = "HYPER SPRINT!"
            bannerTimer = 1.0f
        }
        if (seg.hasPickup && !seg.pickupTaken && abs(player.laneX - seg.pickupLane) < 0.28f) {
            seg.pickupTaken = true
            player.sprintEnergy = min(player.maxSprintEnergy, player.sprintEnergy + 35f)
            earnedCredits += 15
            soundEngine.playPickup()
            bannerText = "+15 CR & SPRINT"
            bannerTimer = 1.1f
        }

        // Obstacle Collisions (Jump over LOW_HURDLE, Slide under HIGH_LASER, Dodge FULL_BLOCKADE)
        val obs = seg.obstacleType
        if (obs != null && !seg.obstacleHit) {
            val hit = when (obs) {
                ObstacleType.LOW_HURDLE -> player.jumpY < 0.35f
                ObstacleType.HIGH_LASER -> player.slideTimer <= 0f && player.jumpY < 0.85f
                ObstacleType.FULL_BLOCKADE -> abs(player.laneX - seg.obstacleLane) < 0.34f && player.jumpY < 0.7f
            }
            if (hit) {
                seg.obstacleHit = true
                if (player.shieldTimer > 0f) {
                    soundEngine.playExplosion()
                    shakeIntensity = 6f
                } else {
                    player.hitStunTimer = 0.65f
                    player.speed *= 0.62f
                    soundEngine.playHit()
                    shakeIntensity = 12f
                    bannerText = when (obs) {
                        ObstacleType.LOW_HURDLE -> "JUMP OVER HURDLES!"
                        ObstacleType.HIGH_LASER -> "SLIDE UNDER LASERS!"
                        ObstacleType.FULL_BLOCKADE -> "DODGE BARRIERS!"
                    }
                    bannerTimer = 1.2f
                }
            }
        }

        if (player.isSprinting || player.turboPadTimer > 0f) {
            spawnSpeedParticle()
        }
    }

    private fun updateRivals(dt: Float) {
        val items = rivalPool.items
        for (i in items.indices) {
            val r = items[i]
            if (!r.active) continue

            if (r.stumbleTimer > 0f) {
                r.stumbleTimer -= dt
                r.speed = max(25f, r.speed - 75f * dt)
            } else {
                val distDiff = r.trackZ - player.trackZ
                val targetSpd = when {
                    distDiff > 140f -> r.baseSpeed * 0.82f
                    distDiff < -70f -> r.baseSpeed * 1.18f
                    else -> r.baseSpeed
                }
                r.speed += (targetSpd - r.speed) * min(1f, dt * 2.5f)
            }

            r.trackZ += r.speed * dt
            r.runPhase += dt * (r.speed * 0.16f)

            r.laneChangeTimer -= dt
            if (r.laneChangeTimer <= 0f) {
                r.targetLaneX = (Random.nextFloat() * 2f - 1f) * 0.72f
                r.laneChangeTimer = 1.8f + Random.nextFloat() * 2.2f
            }
            r.laneX += (r.targetLaneX - r.laneX) * min(1f, dt * 1.8f)

            // Shoulder-bump with rival runner
            if (abs(r.trackZ - player.trackZ) < 2.8f && abs(r.laneX - player.laneX) < 0.22f && player.jumpY < 0.4f) {
                if (player.shieldTimer > 0f) {
                    r.stumbleTimer = 1.3f
                    r.laneX += if (r.laneX >= player.laneX) 0.3f else -0.3f
                    soundEngine.playExplosion()
                    shakeIntensity = 6f
                } else {
                    val push = if (player.laneX >= r.laneX) 0.16f else -0.16f
                    player.laneX = (player.laneX + push).coerceIn(-0.9f, 0.9f)
                    soundEngine.playHit()
                    shakeIntensity = 6f
                }
            }
        }
    }

    private fun spawnSpeedParticle() {
        val p = particlePool.acquire() ?: return
        p.x = if (Random.nextBoolean()) Random.nextFloat() * 0.22f else 1f - Random.nextFloat() * 0.22f
        p.y = 0.2f + Random.nextFloat() * 0.7f
        p.vx = (p.x - 0.5f) * 1.8f
        p.vy = (p.y - 0.4f) * 1.8f
        p.maxLife = 0.25f + Random.nextFloat() * 0.2f
        p.life = p.maxLife
        p.size = 3f + Random.nextFloat() * 3f
        p.color = if (player.turboPadTimer > 0f) Color(0xFF00FFAA) else Color(0xFF00E5FF)
    }

    private fun updateParticles(dt: Float) {
        val items = particlePool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false; continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }

    private fun updateRankAndLaps() {
        var ahead = 0
        val rivals = rivalPool.items
        for (i in rivals.indices) {
            if (rivals[i].active && rivals[i].trackZ > player.trackZ) ahead++
        }
        currentRank = ahead + 1

        val lap = (player.trackZ / lapLength).toInt() + 1
        if (lap > currentLap && lap <= TOTAL_LAPS) {
            currentLap = lap
            soundEngine.playPickup()
            bannerText = if (lap == TOTAL_LAPS) "FINAL LAP!" else "LAP $lap / $TOTAL_LAPS"
            bannerTimer = 2.2f
        }

        if (player.trackZ >= totalRaceLength) {
            finishRace()
        }
    }

    private fun finishRace() {
        isSteerLeft = false
        isSteerRight = false
        isSprintInput = false
        soundEngine.playPickup()

        val rankBonus = max(50, (13 - currentRank) * 45)
        earnedCredits += rankBonus
        isNewRecord = highScoreManager.saveRaceResult(currentRank, raceTimeMs, earnedCredits)
        totalCredits = highScoreManager.getCredits()
        bestRank = highScoreManager.getBestRank()
        totalWins = highScoreManager.getTotalWins()
        gameState = GameState.RACE_FINISH
    }

    fun segmentAt(z: Float): TrackSegment {
        val idx = ((z / SEGMENT_LENGTH).toInt() % LAP_SEGMENTS + LAP_SEGMENTS) % LAP_SEGMENTS
        return segments[idx]
    }

    private fun syncHud() {
        hudSprint = player.sprintEnergy
        hudMaxSprint = player.maxSprintEnergy
        hudShieldActive = player.shieldTimer > 0f
        hudShieldCooldown = player.shieldCooldown
        hudShieldReady = player.shieldCooldown <= 0f && player.shieldTimer <= 0f
    }
}
