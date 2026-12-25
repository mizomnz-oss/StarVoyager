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
    var selectedPaintIndex by mutableIntStateOf(highScoreManager.getSelectedPaintIndex())
        private set

    val currentTrackTheme: TrackTheme
        get() = TrackTheme.entries[selectedTrackIndex % TrackTheme.entries.size]
    val currentCarPaint: CarPaint
        get() = CarPaint.entries[selectedPaintIndex % CarPaint.entries.size]

    // Race HUD State
    var displayKmh by mutableIntStateOf(0)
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

    var hudNitro by mutableFloatStateOf(100f)
        private set
    var hudMaxNitro by mutableFloatStateOf(100f)
        private set
    var hudMissiles by mutableIntStateOf(3)
        private set
    var hudShieldReady by mutableStateOf(true)
        private set
    var hudShieldActive by mutableStateOf(false)
        private set
    var hudShieldCooldown by mutableFloatStateOf(0f)
        private set

    // Career / Garage State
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
    var handlingLevel by mutableIntStateOf(highScoreManager.getHandlingLevel())
        private set
    var nitroLevel by mutableIntStateOf(highScoreManager.getNitroLevel())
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
    val player = PlayerCar()
    val segments = Array(LAP_SEGMENTS) { TrackSegment().apply { index = it } }
    val rivalPool = ObjectPool(RIVAL_COUNT) { RivalCar() }
    val missilePool = ObjectPool(12) { RaceMissile() }
    val particlePool = ObjectPool(140) { SpeedParticle() }
    val stars = Array(110) { SpaceStar() }
    val skyPlanets = Array(3) { SkyPlanet() }

    // Inputs
    var isSteerLeft: Boolean = false
    var isSteerRight: Boolean = false
    var dragSteerDelta: Float = 0f
    var isNitroInput: Boolean = false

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

            // Design thrilling turns & elevation hills
            s.curve = when {
                i in 0..35 -> 0f // Launch straight
                i in 36..105 -> 0.58f * sin(((i - 36) / 70f) * Math.PI).toFloat() // Sweeping right
                i in 106..145 -> 0f // Straight
                i in 146..225 -> -0.78f * sin(((i - 146) / 80f) * Math.PI).toFloat() // Sharp left
                i in 226..300 -> 0.65f * sin(((i - 226) / 37f) * Math.PI).toFloat() // S-chicane
                i in 301..350 -> 0f // Speed straight
                i in 351..445 -> (-0.85f + offset * 0.05f) * sin(((i - 351) / 95f) * Math.PI).toFloat() // Long banked hairpin
                i in 446..495 -> 0.50f * sin(((i - 446) / 50f) * Math.PI).toFloat() // Final right bend
                else -> 0f // Final sprint to finish line
            }

            s.hill = when {
                i in 40..120 -> 0.38f * sin(((i - 40) / 80f) * Math.PI).toFloat() // Climb
                i in 160..240 -> -0.45f * sin(((i - 160) / 80f) * Math.PI).toFloat() // Plunge
                i in 300..380 -> 0.42f * sin(((i - 300) / 80f) * Math.PI).toFloat() // Crest
                i in 410..480 -> -0.35f * sin(((i - 410) / 70f) * Math.PI).toFloat() // Dip into final straight
                else -> 0f
            }

            // Place Turbo Pads on key straights & corner exits
            if (i % 48 == 28 && i > 20) {
                s.hasTurboPad = true
                s.turboPadLane = ((i / 48) % 3 - 1) * 0.48f
            }
            // Place Energy / Missile Pickups
            if (i % 72 == 42 && i > 30) {
                s.hasPickup = true
                s.pickupLane = (((i / 72) % 3) - 1) * -0.45f
            }
        }
    }

    fun selectTrack(index: Int) {
        soundEngine.playBeep()
        selectedTrackIndex = index % TrackTheme.entries.size
        highScoreManager.setSelectedTrackIndex(selectedTrackIndex)
        buildTrack(currentTrackTheme)
    }

    fun selectPaint(index: Int) {
        soundEngine.playBeep()
        selectedPaintIndex = index % CarPaint.entries.size
        highScoreManager.setSelectedPaintIndex(selectedPaintIndex)
    }

    fun startRace() {
        soundEngine.playBeep()
        buildTrack(currentTrackTheme)
        val maxNitroCap = 100f + (nitroLevel - 1) * 25f
        player.reset(maxNitroCap)

        rivalPool.clearAll()
        missilePool.clearAll()
        particlePool.clearAll()

        // Spawn 11 rival hyper-cars ahead on the starting grid
        for (i in 0 until RIVAL_COUNT) {
            val r = rivalPool.acquire() ?: break
            r.name = rivalNames[i % rivalNames.size]
            val cPair = rivalColors[i % rivalColors.size]
            r.primaryColor = cPair.first
            r.accentColor = cPair.second
            r.trackZ = 14f + i * 11f
            r.laneX = if (i % 2 == 0) -0.42f else 0.42f
            r.targetLaneX = r.laneX
            r.baseSpeed = 72f + i * 3.8f + (selectedTrackIndex * 4f)
            r.speed = 0f
            r.spinOutTimer = 0f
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
        isNitroInput = false

        countdownTimer = 3.2f
        lastCountdownBeep = 4
        countdownText = "3"
        syncHud()
        gameState = GameState.COUNTDOWN
    }

    fun fireMissile() {
        if (gameState != GameState.PLAYING) return
        if (player.missileAmmo <= 0 || player.missileCooldown > 0f) return
        val m = missilePool.acquire() ?: return
        m.trackZ = player.trackZ + 4f
        m.laneX = player.laneX
        m.speed = max(210f, player.speed + 95f)
        player.missileAmmo--
        player.missileCooldown = 0.45f
        soundEngine.playMissile()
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
            isNitroInput = false
            gameState = GameState.PAUSED
        }
    }

    fun resumeGame() {
        if (gameState == GameState.PAUSED) {
            soundEngine.playBeep()
            gameState = GameState.PLAYING
        }
    }

    fun openGarage() {
        soundEngine.playBeep()
        gameState = GameState.GARAGE
    }

    fun closeGarage() {
        soundEngine.playBeep()
        gameState = GameState.START
    }

    fun returnToStart() {
        soundEngine.playBeep()
        isSteerLeft = false
        isSteerRight = false
        isNitroInput = false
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

    fun upgradeHandling() {
        val c = upgradeCost(handlingLevel)
        if (handlingLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            handlingLevel++; highScoreManager.setHandlingLevel(handlingLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeNitro() {
        val c = upgradeCost(nitroLevel)
        if (nitroLevel < 5 && totalCredits >= c) {
            totalCredits -= c; highScoreManager.setCredits(totalCredits)
            nitroLevel++; highScoreManager.setNitroLevel(nitroLevel)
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

        if (gameState == GameState.START || gameState == GameState.GARAGE) {
            idleTrackZ += 65f * dt
            player.trackZ = idleTrackZ
            player.speed = 65f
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
                    countdownText = "GO!"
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
        updateMissiles(dt)
        updateParticles(dt)
        updateRankAndLaps()
        syncHud()

        frameTick++
    }

    private fun updatePlayer(dt: Float) {
        if (player.turboPadTimer > 0f) player.turboPadTimer = max(0f, player.turboPadTimer - dt)
        if (player.shieldTimer > 0f) player.shieldTimer = max(0f, player.shieldTimer - dt)
        if (player.shieldCooldown > 0f) player.shieldCooldown = max(0f, player.shieldCooldown - dt)
        if (player.missileCooldown > 0f) player.missileCooldown = max(0f, player.missileCooldown - dt)
        if (player.hitStunTimer > 0f) player.hitStunTimer = max(0f, player.hitStunTimer - dt)

        // Nitro
        if (isNitroInput && player.nitro > 1f) {
            player.isNitroActive = true
            player.nitro = max(0f, player.nitro - 28f * dt)
        } else {
            player.isNitroActive = false
            val regen = 10f + (nitroLevel - 1) * 2.5f
            player.nitro = min(player.maxNitro, player.nitro + regen * dt)
        }

        // Top speed & acceleration
        val baseMaxSpeed = 112f + (speedLevel - 1) * 10f
        val targetMaxSpeed = when {
            player.hitStunTimer > 0f -> baseMaxSpeed * 0.55f
            player.isNitroActive && player.turboPadTimer > 0f -> baseMaxSpeed * 1.55f
            player.isNitroActive || player.turboPadTimer > 0f -> baseMaxSpeed * 1.34f
            else -> baseMaxSpeed
        }
        val accel = if (player.isNitroActive || player.turboPadTimer > 0f) 95f else 54f
        if (player.speed < targetMaxSpeed) {
            player.speed = min(targetMaxSpeed, player.speed + accel * dt)
        } else {
            player.speed = max(targetMaxSpeed, player.speed - 45f * dt)
        }

        player.trackZ += player.speed * dt
        player.exhaustPhase += dt * (if (player.isNitroActive || player.turboPadTimer > 0f) 38f else 22f)
        displayKmh = (player.speed * 4.1f).toInt()

        // Steering (buttons + smooth drag)
        var steer = 0f
        if (isSteerLeft) steer -= 1f
        if (isSteerRight) steer += 1f
        steer += dragSteerDelta
        dragSteerDelta *= 0.65f
        steer = steer.coerceIn(-1.2f, 1.2f)
        player.steerInput = steer

        val handlingFactor = 1.55f + (handlingLevel - 1) * 0.16f
        val seg = segmentAt(player.trackZ)

        // Centrifugal push outward on curves -> makes turns feel real!
        val centrifugal = seg.curve * (player.speed / baseMaxSpeed) * 0.72f
        player.laneX += (steer * handlingFactor - centrifugal) * dt

        // Wall scrape / guard rail bounce
        if (abs(player.laneX) > 0.94f) {
            player.laneX = player.laneX.coerceIn(-0.94f, 0.94f)
            if (player.shieldTimer <= 0f) {
                player.speed *= 0.96f
                shakeIntensity = max(shakeIntensity, 4f)
            }
        }

        // Visual body tilt / drift angle
        val desiredAngle = (steer * 22f - seg.curve * 12f).coerceIn(-26f, 26f)
        player.steerAngle += (desiredAngle - player.steerAngle) * min(1f, dt * 12f)

        // Check Track Turbo Pads & Pickups
        if (seg.hasTurboPad && abs(player.laneX - seg.turboPadLane) < 0.28f && player.turboPadTimer < 0.9f) {
            player.turboPadTimer = 1.35f
            player.nitro = min(player.maxNitro, player.nitro + 18f)
            soundEngine.playPickup()
            bannerText = "TURBO BOOST!"
            bannerTimer = 1.0f
        }
        if (seg.hasPickup && !seg.pickupTaken && abs(player.laneX - seg.pickupLane) < 0.26f) {
            seg.pickupTaken = true
            player.missileAmmo = min(player.maxMissileAmmo, player.missileAmmo + 1)
            player.nitro = min(player.maxNitro, player.nitro + 30f)
            soundEngine.playPickup()
            bannerText = "+1 MISSILE & NITRO"
            bannerTimer = 1.2f
        }

        // Spawn high-speed exhaust/warp particles when boosting
        if (player.isNitroActive || player.turboPadTimer > 0f) {
            spawnSpeedParticle()
        }
    }

    private fun updateRivals(dt: Float) {
        val items = rivalPool.items
        for (i in items.indices) {
            val r = items[i]
            if (!r.active) continue

            if (r.spinOutTimer > 0f) {
                r.spinOutTimer -= dt
                r.speed = max(25f, r.speed - 90f * dt)
            } else {
                // Rubber-banding so races stay exciting & close
                val distDiff = r.trackZ - player.trackZ
                val targetSpd = when {
                    distDiff > 160f -> r.baseSpeed * 0.82f
                    distDiff < -80f -> r.baseSpeed * 1.18f
                    else -> r.baseSpeed
                }
                r.speed += (targetSpd - r.speed) * min(1f, dt * 2.5f)
            }

            r.trackZ += r.speed * dt

            r.laneChangeTimer -= dt
            if (r.laneChangeTimer <= 0f) {
                r.targetLaneX = (Random.nextFloat() * 2f - 1f) * 0.72f
                r.laneChangeTimer = 1.8f + Random.nextFloat() * 2.2f
            }
            r.laneX += (r.targetLaneX - r.laneX) * min(1f, dt * 1.8f)

            // Collision with player car
            if (abs(r.trackZ - player.trackZ) < 3.6f && abs(r.laneX - player.laneX) < 0.25f) {
                if (player.shieldTimer > 0f) {
                    // Shield rams rival out of the way!
                    r.spinOutTimer = 1.4f
                    r.laneX += if (r.laneX >= player.laneX) 0.35f else -0.35f
                    soundEngine.playExplosion()
                    shakeIntensity = 7f
                } else if (player.hitStunTimer <= 0f) {
                    player.hitStunTimer = 0.55f
                    player.speed *= 0.78f
                    val push = if (player.laneX >= r.laneX) 0.18f else -0.18f
                    player.laneX = (player.laneX + push).coerceIn(-0.9f, 0.9f)
                    soundEngine.playHit()
                    shakeIntensity = 10f
                }
            }
        }
    }

    private fun updateMissiles(dt: Float) {
        val missiles = missilePool.items
        val rivals = rivalPool.items
        for (mi in missiles.indices) {
            val m = missiles[mi]
            if (!m.active) continue
            m.trackZ += m.speed * dt

            // Steer toward closest rival ahead
            var bestDz = 120f
            var target: RivalCar? = null
            for (ri in rivals.indices) {
                val r = rivals[ri]
                if (!r.active) continue
                val dz = r.trackZ - m.trackZ
                if (dz in -2f..bestDz) {
                    bestDz = dz
                    target = r
                }
            }
            if (target != null) {
                m.laneX += (target.laneX - m.laneX) * min(1f, dt * 7f)
                if (abs(target.trackZ - m.trackZ) < 4.5f && abs(target.laneX - m.laneX) < 0.28f) {
                    m.active = false
                    target.spinOutTimer = 2.0f
                    earnedCredits += 25
                    soundEngine.playExplosion()
                    shakeIntensity = 8f
                    bannerText = "TAKEDOWN ${target.name} +25 CR"
                    bannerTimer = 1.5f
                }
            }

            if (m.trackZ - player.trackZ > 150f) m.active = false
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
        isNitroInput = false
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
        hudNitro = player.nitro
        hudMaxNitro = player.maxNitro
        hudMissiles = player.missileAmmo
        hudShieldActive = player.shieldTimer > 0f
        hudShieldCooldown = player.shieldCooldown
        hudShieldReady = player.shieldCooldown <= 0f && player.shieldTimer <= 0f
    }
}
