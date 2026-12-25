package com.starvoyager.game.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.starvoyager.game.audio.SoundEngine
import com.starvoyager.game.data.HighScoreManager
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class StarVoyagerEngine(
    private val soundEngine: SoundEngine,
    private val highScoreManager: HighScoreManager
) {
    // Reactive UI state for HUD & Screens
    var gameState by mutableStateOf(GameState.START)
        private set
    var score by mutableIntStateOf(0)
        private set
    var highScore by mutableIntStateOf(highScoreManager.getHighScore())
        private set
    var isNewHighScore by mutableStateOf(false)
        private set
    var distanceKm by mutableIntStateOf(0)
        private set
    var planetsCrossed by mutableIntStateOf(0)
        private set
    var runCredits by mutableIntStateOf(0)
        private set
    var totalCredits by mutableIntStateOf(highScoreManager.getCredits())
        private set

    // Hangar upgrade levels (1..5)
    var engineLevel by mutableIntStateOf(highScoreManager.getEngineLevel())
        private set
    var shieldLevel by mutableIntStateOf(highScoreManager.getShieldLevel())
        private set
    var weaponLevel by mutableIntStateOf(highScoreManager.getWeaponLevel())
        private set
    var boostLevel by mutableIntStateOf(highScoreManager.getBoostLevel())
        private set

    var currentPlanetName by mutableStateOf("SOL SECTOR")
        private set
    var planetBannerText by mutableStateOf<String?>(null)
        private set
    var statusBannerText by mutableStateOf<String?>(null)
        private set
    var displaySpeed by mutableIntStateOf(1400)
        private set

    // HUD snapshots synced each frame
    var hudHealth by mutableFloatStateOf(100f)
        private set
    var hudShield by mutableFloatStateOf(45f)
        private set
    var hudMaxShield by mutableFloatStateOf(100f)
        private set
    var hudBoostEnergy by mutableFloatStateOf(100f)
        private set
    var hudMaxBoostEnergy by mutableFloatStateOf(100f)
        private set
    var hudShieldReady by mutableStateOf(true)
        private set
    var hudShieldCooldown by mutableFloatStateOf(0f)
        private set
    var hudActiveShield by mutableStateOf(false)
        private set
    var hudWeaponType by mutableStateOf(WeaponType.SINGLE_LASER)
        private set
    var hudWeaponTimeLeft by mutableFloatStateOf(0f)
        private set
    var isMuted by mutableStateOf(soundEngine.isMuted)
        private set

    // Boss HUD state
    var bossActive by mutableStateOf(false)
        private set
    var bossHealth by mutableFloatStateOf(0f)
        private set
    var bossMaxHealth by mutableFloatStateOf(1f)
        private set
    var bossName by mutableStateOf("DREADNOUGHT")
        private set

    // 3D Space Track animation state (Space Racing 3D feel)
    var trackScrollZ: Float = 0f
        private set
    var trackCurve: Float = 0f
        private set
    private var trackPhase: Float = 0f

    // Frame tick to trigger Canvas redraws at 60fps
    var frameTick by mutableIntStateOf(0)
        private set

    // World & Entities (zero-GC pools)
    val player = PlayerShip()
    val stars = Array(150) { Star() }
    val bulletPool = ObjectPool(160) { Bullet() }
    val particlePool = ObjectPool(280) { Particle() }
    val enemyPool = ObjectPool(24) { Enemy() }
    val asteroidPool = ObjectPool(24) { Asteroid() }
    val planetPool = ObjectPool(6) { Planet() }
    val pickupPool = ObjectPool(12) { Pickup() }
    val trackPadPool = ObjectPool(12) { TrackPad() }

    // Input flags
    var isFiringInput: Boolean = false
    var isBoostInput: Boolean = false

    // Screen shake & nebula
    var shakeIntensity: Float = 0f
        private set
    var nebulaPrimary: Color = Color(0xFF0D1B3E)
        private set
    var nebulaSecondary: Color = Color(0xFF1A0B2E)
        private set

    private var distanceFloat: Float = 0f
    private var planetSpawnTimer: Float = 1.2f
    private var enemySpawnTimer: Float = 1.7f
    private var asteroidSpawnTimer: Float = 1.3f
    private var pickupSpawnTimer: Float = 7.0f
    private var trackPadSpawnTimer: Float = 1.8f
    private var planetBannerTimer: Float = 0f
    private var statusBannerTimer: Float = 0f
    private var nextPlanetSide: Float = -1f
    private var planetIndex: Int = 0
    private var lastBossPlanetCount: Int = 0
    private var targetNebulaPrimary = Color(0xFF0D1B3E)
    private var targetNebulaSecondary = Color(0xFF1A0B2E)

    private val planetCatalog = listOf(
        Triple("TERRA NOVA", PlanetType.EARTH_LIKE, Triple(Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFF81D4FA))),
        Triple("ARES PRIME", PlanetType.MARS_LIKE, Triple(Color(0xFFD84315), Color(0xFF8D3318), Color(0xFFFFAB91))),
        Triple("KRONOS IX", PlanetType.RINGED, Triple(Color(0xFFE0B060), Color(0xFFB28038), Color(0xFFFFE082))),
        Triple("JOVIAN MAJOR", PlanetType.GAS_GIANT, Triple(Color(0xFFD48850), Color(0xFF9E4F28), Color(0xFFFFCC80))),
        Triple("GLACIUS IV", PlanetType.ICE_PLANET, Triple(Color(0xFF80DEEA), Color(0xFF26C6DA), Color(0xFFE0F7FA))),
        Triple("VERIDIA", PlanetType.EARTH_LIKE, Triple(Color(0xFF00897B), Color(0xFF66BB6A), Color(0xFF80CBC4))),
        Triple("VULCANUS", PlanetType.MARS_LIKE, Triple(Color(0xFFC62828), Color(0xFF4E1A1A), Color(0xFFFF8A65))),
        Triple("AURELIA", PlanetType.RINGED, Triple(Color(0xFF9575CD), Color(0xFF5E35B1), Color(0xFFD1C4E9))),
        Triple("TEMPESTUS", PlanetType.GAS_GIANT, Triple(Color(0xFF5C6BC0), Color(0xFF283593), Color(0xFF9FA8DA))),
        Triple("BOREALIS", PlanetType.ICE_PLANET, Triple(Color(0xFF90CAF9), Color(0xFF42A5F5), Color(0xFFE3F2FD)))
    )

    private val nebulaZones = listOf(
        Color(0xFF0D1B3E) to Color(0xFF1A0B2E),
        Color(0xFF2A0D2E) to Color(0xFF0D1B2A),
        Color(0xFF09262B) to Color(0xFF101835),
        Color(0xFF2E150B) to Color(0xFF1B0B28),
        Color(0xFF0C223B) to Color(0xFF071224)
    )

    init {
        initStars()
    }

    private fun initStars() {
        val starColors = arrayOf(
            Color.White,
            Color(0xFFCAE9FF),
            Color(0xFFFFE5B4),
            Color(0xFFB8C0FF)
        )
        for (i in stars.indices) {
            resetStar(stars[i], randomZ = true, color = starColors[i % starColors.size])
        }
    }

    private fun resetStar(star: Star, randomZ: Boolean, color: Color? = null) {
        star.x = (Random.nextFloat() * 2f - 1f) * 1.15f
        star.y = (Random.nextFloat() * 2f - 1f) * 1.35f
        star.z = if (randomZ) 0.08f + Random.nextFloat() * 1.6f else 1.65f
        star.prevZ = star.z
        star.brightness = 0.45f + Random.nextFloat() * 0.55f
        if (color != null) star.color = color
    }

    fun startNewGame() {
        soundEngine.playBeep()
        val shieldCap = 100f + (shieldLevel - 1) * 25f
        val boostCap = 100f + (boostLevel - 1) * 25f
        player.reset(shieldCap, boostCap)

        bulletPool.clearAll()
        particlePool.clearAll()
        enemyPool.clearAll()
        asteroidPool.clearAll()
        planetPool.clearAll()
        pickupPool.clearAll()
        trackPadPool.clearAll()

        score = 0
        runCredits = 0
        isNewHighScore = false
        distanceKm = 0
        distanceFloat = 0f
        planetsCrossed = 0
        currentPlanetName = "SOL SECTOR"
        planetBannerText = "VALKYRIE-4 LAUNCH • SOL SECTOR"
        planetBannerTimer = 2.6f
        statusBannerText = null
        statusBannerTimer = 0f

        planetSpawnTimer = 1.0f
        enemySpawnTimer = 1.5f
        asteroidSpawnTimer = 1.2f
        pickupSpawnTimer = 6.0f
        trackPadSpawnTimer = 1.5f
        planetIndex = 0
        lastBossPlanetCount = 0
        shakeIntensity = 0f
        bossActive = false
        isFiringInput = false
        isBoostInput = false
        trackScrollZ = 0f
        trackCurve = 0f
        trackPhase = 0f

        nebulaPrimary = nebulaZones[0].first
        nebulaSecondary = nebulaZones[0].second
        targetNebulaPrimary = nebulaPrimary
        targetNebulaSecondary = nebulaSecondary

        syncHud()
        gameState = GameState.PLAYING
    }

    fun openHangar() {
        soundEngine.playBeep()
        gameState = GameState.HANGAR
    }

    fun closeHangar() {
        soundEngine.playBeep()
        gameState = GameState.START
    }

    fun upgradeCost(level: Int): Int = level * 150

    fun upgradeEngine() {
        val cost = upgradeCost(engineLevel)
        if (engineLevel < 5 && totalCredits >= cost) {
            totalCredits -= cost
            highScoreManager.setCredits(totalCredits)
            engineLevel++
            highScoreManager.setEngineLevel(engineLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeShield() {
        val cost = upgradeCost(shieldLevel)
        if (shieldLevel < 5 && totalCredits >= cost) {
            totalCredits -= cost
            highScoreManager.setCredits(totalCredits)
            shieldLevel++
            highScoreManager.setShieldLevel(shieldLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeWeapon() {
        val cost = upgradeCost(weaponLevel)
        if (weaponLevel < 5 && totalCredits >= cost) {
            totalCredits -= cost
            highScoreManager.setCredits(totalCredits)
            weaponLevel++
            highScoreManager.setWeaponLevel(weaponLevel)
            soundEngine.playPickup()
        }
    }

    fun upgradeBoost() {
        val cost = upgradeCost(boostLevel)
        if (boostLevel < 5 && totalCredits >= cost) {
            totalCredits -= cost
            highScoreManager.setCredits(totalCredits)
            boostLevel++
            highScoreManager.setBoostLevel(boostLevel)
            soundEngine.playPickup()
        }
    }

    fun activateShield() {
        if (gameState != GameState.PLAYING) return
        if (player.shieldCooldown <= 0f && player.activeShieldTimer <= 0f) {
            player.activeShieldTimer = 3.2f + (shieldLevel - 1) * 0.4f
            player.shieldCooldown = max(6f, 12f - (shieldLevel - 1) * 1.1f)
            soundEngine.playPickup()
            statusBannerText = "ENERGY SHIELD ACTIVE"
            statusBannerTimer = 1.8f
        }
    }

    fun pauseGame() {
        if (gameState == GameState.PLAYING) {
            soundEngine.playBeep()
            isFiringInput = false
            isBoostInput = false
            gameState = GameState.PAUSED
        }
    }

    fun resumeGame() {
        if (gameState == GameState.PAUSED) {
            soundEngine.playBeep()
            gameState = GameState.PLAYING
        }
    }

    fun returnToStart() {
        soundEngine.playBeep()
        isFiringInput = false
        isBoostInput = false
        gameState = GameState.START
    }

    fun toggleMute() {
        isMuted = soundEngine.toggleMute()
    }

    fun movePlayerByScreenDelta(dxNorm: Float, dyNorm: Float) {
        if (gameState != GameState.PLAYING) return
        player.targetX = (player.targetX + dxNorm).coerceIn(-0.24f, 0.24f)
        player.targetY = (player.targetY + dyNorm).coerceIn(-0.18f, 0.26f)
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        // Animate starfield & track on START / HANGAR screens
        if (gameState == GameState.START || gameState == GameState.HANGAR) {
            trackScrollZ = (trackScrollZ + 0.35f * dt) % 1f
            trackPhase += dt * 0.5f
            trackCurve = sin(trackPhase) * 0.08f
            updateStars(dt, 0.28f)
            frameTick++
            return
        }

        if (gameState != GameState.PLAYING) {
            return
        }

        val difficulty = 1f + (planetsCrossed * 0.14f) + (distanceKm / 12000f)

        // Boost & forward speed (boosted by engineLevel & padBoostTimer)
        if (player.padBoostTimer > 0f) player.padBoostTimer -= dt
        if (isBoostInput && player.boostEnergy > 1f) {
            player.isBoosting = true
            player.boostEnergy = max(0f, player.boostEnergy - 26f * dt)
        } else {
            player.isBoosting = false
            val regenRate = 13f + (boostLevel - 1) * 3f
            player.boostEnergy = min(player.maxBoostEnergy, player.boostEnergy + regenRate * dt)
        }

        val engineBonus = 1f + (engineLevel - 1) * 0.08f
        val baseSpeed = (0.38f + min(0.28f, difficulty * 0.025f)) * engineBonus
        val boostMult = when {
            player.isBoosting && player.padBoostTimer > 0f -> 2.3f
            player.isBoosting || player.padBoostTimer > 0f -> 1.9f
            else -> 1.0f
        }
        val forwardSpeed = baseSpeed * boostMult
        displaySpeed = ((forwardSpeed / 0.38f) * 1420f).toInt()

        // 3D Track scroll & gentle curve
        trackScrollZ = (trackScrollZ + forwardSpeed * 2.4f * dt) % 1f
        trackPhase += dt * 0.45f
        trackCurve = sin(trackPhase) * 0.12f

        // Distance & passive score
        distanceFloat += forwardSpeed * dt * 440f
        val newDist = distanceFloat.toInt()
        if (newDist > distanceKm) {
            score += (newDist - distanceKm) / 4
            distanceKm = newDist
        }

        // Timers
        if (planetBannerTimer > 0f) {
            planetBannerTimer -= dt
            if (planetBannerTimer <= 0f) planetBannerText = null
        }
        if (statusBannerTimer > 0f) {
            statusBannerTimer -= dt
            if (statusBannerTimer <= 0f) statusBannerText = null
        }
        if (shakeIntensity > 0f) {
            shakeIntensity = max(0f, shakeIntensity - dt * 28f)
        }

        nebulaPrimary = lerpColor(nebulaPrimary, targetNebulaPrimary, dt * 0.8f)
        nebulaSecondary = lerpColor(nebulaSecondary, targetNebulaSecondary, dt * 0.8f)

        updatePlayer(dt)
        updateStars(dt, forwardSpeed)
        updateTrackPads(dt, forwardSpeed)
        updatePlanets(dt, forwardSpeed)
        updateSpawners(dt, difficulty)
        updateEnemies(dt, forwardSpeed, difficulty)
        updateAsteroids(dt, forwardSpeed)
        updatePickups(dt, forwardSpeed)
        updateBullets(dt, forwardSpeed)
        updateParticles(dt, forwardSpeed)
        checkCollisions()

        syncHud()
        frameTick++
    }

    private fun updatePlayer(dt: Float) {
        val prevX = player.x
        val prevY = player.y
        val lerpFactor = min(1f, dt * 15f)
        player.x += (player.targetX - player.x) * lerpFactor
        player.y += (player.targetY - player.y) * lerpFactor

        player.vx = (player.x - prevX) / dt
        player.vy = (player.y - prevY) / dt

        val desiredTilt = (-player.vx * 36f).coerceIn(-34f, 34f)
        player.tiltAngle += (desiredTilt - player.tiltAngle) * min(1f, dt * 12f)
        val desiredPitch = (player.vy * 14f).coerceIn(-10f, 10f)
        player.pitchOffset += (desiredPitch - player.pitchOffset) * min(1f, dt * 10f)

        player.enginePhase += dt * (if (player.isBoosting || player.padBoostTimer > 0f) 34f else 18f)
        if (player.invulnerableTimer > 0f) player.invulnerableTimer -= dt
        if (player.hitFlashTimer > 0f) player.hitFlashTimer -= dt
        if (player.activeShieldTimer > 0f) player.activeShieldTimer = max(0f, player.activeShieldTimer - dt)
        if (player.shieldCooldown > 0f) player.shieldCooldown = max(0f, player.shieldCooldown - dt)

        if (player.weaponType != WeaponType.SINGLE_LASER) {
            player.weaponTimer -= dt
            if (player.weaponTimer <= 0f) {
                player.weaponType = WeaponType.SINGLE_LASER
                player.weaponTimer = 0f
            }
        }

        if (player.fireCooldown > 0f) player.fireCooldown -= dt
        if (isFiringInput && player.fireCooldown <= 0f) {
            firePlayerWeapon()
        }
    }

    private fun firePlayerWeapon() {
        val spawnZ = player.z + 0.04f
        val dmgMult = 1f + (weaponLevel - 1) * 0.18f
        when (player.weaponType) {
            WeaponType.SINGLE_LASER -> {
                player.fireCooldown = 0.14f
                spawnBullet(player.x, player.y, spawnZ, 0f, 0f, 1.9f, true, false, 16f * dmgMult, Color(0xFF00F0FF))
                soundEngine.playLaser()
            }
            WeaponType.DOUBLE_LASER -> {
                player.fireCooldown = 0.13f
                spawnBullet(player.x - 0.024f, player.y, spawnZ, 0f, 0f, 1.95f, true, false, 14f * dmgMult, Color(0xFF00FFAA))
                spawnBullet(player.x + 0.024f, player.y, spawnZ, 0f, 0f, 1.95f, true, false, 14f * dmgMult, Color(0xFF00FFAA))
                soundEngine.playLaser()
            }
            WeaponType.TRIPLE_LASER -> {
                player.fireCooldown = 0.13f
                spawnBullet(player.x, player.y, spawnZ, 0f, 0f, 2.0f, true, false, 14f * dmgMult, Color(0xFF39FF14))
                spawnBullet(player.x - 0.022f, player.y, spawnZ, -0.14f, 0f, 1.95f, true, false, 12f * dmgMult, Color(0xFF00E5FF))
                spawnBullet(player.x + 0.022f, player.y, spawnZ, 0.14f, 0f, 1.95f, true, false, 12f * dmgMult, Color(0xFF00E5FF))
                soundEngine.playLaser()
            }
            WeaponType.MISSILES -> {
                player.fireCooldown = 0.22f
                spawnBullet(player.x - 0.026f, player.y + 0.01f, spawnZ, -0.05f, 0f, 1.65f, true, true, 34f * dmgMult, Color(0xFFFFAB00))
                spawnBullet(player.x + 0.026f, player.y + 0.01f, spawnZ, 0.05f, 0f, 1.65f, true, true, 34f * dmgMult, Color(0xFFFFAB00))
                soundEngine.playMissile()
            }
        }
    }

    private fun spawnBullet(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        isPlayer: Boolean, isMissile: Boolean,
        damage: Float, color: Color
    ) {
        val b = bulletPool.acquire() ?: return
        b.x = x; b.y = y; b.z = z
        b.vx = vx; b.vy = vy; b.vz = vz
        b.isPlayer = isPlayer
        b.isMissile = isMissile
        b.damage = damage
        b.color = color
        b.radius = if (isMissile) 0.032f else if (isPlayer) 0.024f else 0.026f
    }

    private fun updateStars(dt: Float, forwardSpeed: Float) {
        val starSpeed = forwardSpeed * 1.45f
        for (i in stars.indices) {
            val s = stars[i]
            s.prevZ = s.z
            s.z -= starSpeed * dt
            if (s.z <= 0.04f) {
                resetStar(s, randomZ = false)
            }
        }
    }

    private fun updateTrackPads(dt: Float, forwardSpeed: Float) {
        trackPadSpawnTimer -= dt
        if (trackPadSpawnTimer <= 0f) {
            val pad = trackPadPool.acquire()
            if (pad != null) {
                pad.x = (Random.nextInt(3) - 1) * 0.11f // Left, Center, or Right lane
                pad.z = 1.65f
                pad.isGate = Random.nextFloat() < 0.38f
                pad.triggered = false
            }
            trackPadSpawnTimer = 2.0f + Random.nextFloat() * 1.6f
        }

        val items = trackPadPool.items
        for (i in items.indices) {
            val pad = items[i]
            if (!pad.active) continue
            pad.z -= forwardSpeed * 1.0f * dt
            if (!pad.triggered && abs(pad.z - player.z) < 0.06f && abs(pad.x - player.x) < 0.08f) {
                pad.triggered = true
                player.padBoostTimer = 1.4f
                player.boostEnergy = min(player.maxBoostEnergy, player.boostEnergy + 18f)
                score += 75
                runCredits += 15
                soundEngine.playPickup()
                statusBannerText = if (pad.isGate) "WARP GATE +15 CR" else "TURBO PAD +15 CR"
                statusBannerTimer = 1.4f
            }
            if (pad.z <= 0.03f) pad.active = false
        }
    }

    private fun updatePlanets(dt: Float, forwardSpeed: Float) {
        planetSpawnTimer -= dt * (forwardSpeed / 0.38f)
        if (planetSpawnTimer <= 0f) {
            spawnPlanet()
            planetSpawnTimer = 4.5f + Random.nextFloat() * 2.2f
        }

        val items = planetPool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            p.z -= forwardSpeed * 0.65f * dt
            p.rotation += dt * 0.08f
            if (!p.crossed && p.z <= player.z + 0.05f) {
                p.crossed = true
                planetsCrossed++
                score += 150
                runCredits += 35
                currentPlanetName = p.name
                planetBannerText = "${p.name} • ${formatPlanetType(p.type)} (+35 CR)"
                planetBannerTimer = 3.0f

                val zoneIdx = (planetsCrossed / 3) % nebulaZones.size
                targetNebulaPrimary = nebulaZones[zoneIdx].first
                targetNebulaSecondary = nebulaZones[zoneIdx].second

                if (planetsCrossed > 0 && planetsCrossed % 5 == 0 && planetsCrossed != lastBossPlanetCount && !bossActive) {
                    lastBossPlanetCount = planetsCrossed
                    spawnBoss()
                }
            }
            if (p.z <= 0.03f) p.active = false
        }
    }

    private fun formatPlanetType(type: PlanetType): String = when (type) {
        PlanetType.EARTH_LIKE -> "TERRAN WORLD"
        PlanetType.MARS_LIKE -> "RED DESERT"
        PlanetType.RINGED -> "RINGED GIANT"
        PlanetType.GAS_GIANT -> "GAS GIANT"
        PlanetType.ICE_PLANET -> "ICE WORLD"
    }

    private fun spawnPlanet() {
        val p = planetPool.acquire() ?: return
        val entry = planetCatalog[planetIndex % planetCatalog.size]
        planetIndex++
        p.name = entry.first
        p.type = entry.second
        p.primaryColor = entry.third.first
        p.secondaryColor = entry.third.second
        p.atmosphereColor = entry.third.third
        p.x = nextPlanetSide * (0.48f + Random.nextFloat() * 0.24f)
        p.y = (Random.nextFloat() * 2f - 1f) * 0.22f
        p.z = 1.75f
        p.radius = if (p.type == PlanetType.GAS_GIANT || p.type == PlanetType.RINGED) {
            0.22f + Random.nextFloat() * 0.07f
        } else {
            0.16f + Random.nextFloat() * 0.06f
        }
        p.crossed = false
        p.rotation = Random.nextFloat() * 6.28f
        nextPlanetSide = -nextPlanetSide
    }

    private fun updateSpawners(dt: Float, difficulty: Float) {
        if (!bossActive) {
            enemySpawnTimer -= dt
            if (enemySpawnTimer <= 0f) {
                spawnEnemy(difficulty)
                val minInterval = max(0.65f, 1.95f - difficulty * 0.18f)
                enemySpawnTimer = minInterval + Random.nextFloat() * 0.9f
            }
        }

        asteroidSpawnTimer -= dt
        if (asteroidSpawnTimer <= 0f) {
            spawnAsteroid(difficulty)
            val minAst = max(0.55f, 1.55f - difficulty * 0.12f)
            asteroidSpawnTimer = minAst + Random.nextFloat() * 0.8f
        }

        pickupSpawnTimer -= dt
        if (pickupSpawnTimer <= 0f) {
            spawnPickup(
                x = (Random.nextFloat() * 2f - 1f) * 0.19f,
                y = (Random.nextFloat() * 2f - 1f) * 0.16f,
                z = 1.55f
            )
            pickupSpawnTimer = 8.5f + Random.nextFloat() * 4.5f
        }
    }

    private fun spawnEnemy(difficulty: Float) {
        val e = enemyPool.acquire() ?: return
        val roll = Random.nextFloat()
        e.type = when {
            roll < 0.50f -> EnemyType.FIGHTER
            roll < 0.78f -> EnemyType.KAMIKAZE
            else -> EnemyType.HEAVY
        }
        e.x = (Random.nextFloat() * 2f - 1f) * 0.22f
        e.y = (Random.nextFloat() * 2f - 1f) * 0.17f
        e.z = 1.55f
        e.phase = Random.nextFloat() * 6.28f
        e.hitFlashTimer = 0f

        when (e.type) {
            EnemyType.FIGHTER -> {
                e.maxHealth = 28f + difficulty * 6f
                e.health = e.maxHealth
                e.radius = 0.055f
                e.targetZ = 0.42f + Random.nextFloat() * 0.24f
                e.shootTimer = 0.9f + Random.nextFloat() * 0.7f
                e.vx = (Random.nextFloat() * 2f - 1f) * 0.12f
                e.vy = 0f; e.vz = 0f
            }
            EnemyType.HEAVY -> {
                e.maxHealth = 75f + difficulty * 16f
                e.health = e.maxHealth
                e.radius = 0.085f
                e.targetZ = 0.52f + Random.nextFloat() * 0.22f
                e.shootTimer = 1.2f + Random.nextFloat() * 0.6f
                e.vx = (Random.nextFloat() * 2f - 1f) * 0.06f
                e.vy = 0f; e.vz = 0f
            }
            EnemyType.KAMIKAZE -> {
                e.maxHealth = 20f + difficulty * 4f
                e.health = e.maxHealth
                e.radius = 0.05f
                e.targetZ = 0.01f
                e.shootTimer = 99f
                e.vx = 0f; e.vy = 0f; e.vz = 0f
            }
            EnemyType.BOSS -> Unit
        }
    }

    private fun spawnBoss() {
        val e = enemyPool.acquire() ?: return
        val bossTier = max(1, planetsCrossed / 5)
        e.type = EnemyType.BOSS
        e.x = 0f; e.y = -0.04f; e.z = 1.55f
        e.targetZ = 0.62f
        e.maxHealth = 420f + bossTier * 180f
        e.health = e.maxHealth
        e.radius = 0.145f
        e.shootTimer = 1.0f
        e.phase = 0f
        e.hitFlashTimer = 0f

        bossActive = true
        bossHealth = e.health
        bossMaxHealth = e.maxHealth
        bossName = "VOID DREADNOUGHT MK-$bossTier"
        planetBannerText = "WARNING: $bossName"
        planetBannerTimer = 3.2f
        soundEngine.playBossAlert()
    }

    private fun spawnAsteroid(difficulty: Float) {
        val a = asteroidPool.acquire() ?: return
        a.x = (Random.nextFloat() * 2f - 1f) * 0.26f
        a.y = (Random.nextFloat() * 2f - 1f) * 0.20f
        a.z = 1.6f
        a.vx = (Random.nextFloat() * 2f - 1f) * 0.04f
        a.vy = (Random.nextFloat() * 2f - 1f) * 0.04f
        a.vz = 0.08f + Random.nextFloat() * 0.12f
        a.rotation = Random.nextFloat() * 6.28f
        a.rotSpeed = (Random.nextFloat() * 2f - 1f) * 2.5f
        a.radius = 0.048f + Random.nextFloat() * 0.036f
        a.maxHealth = 26f + difficulty * 5f
        a.health = a.maxHealth
        a.hitFlashTimer = 0f
        for (i in a.vertexOffsets.indices) {
            a.vertexOffsets[i] = 0.72f + Random.nextFloat() * 0.45f
        }
    }

    private fun spawnPickup(x: Float, y: Float, z: Float) {
        val p = pickupPool.acquire() ?: return
        val roll = Random.nextFloat()
        p.type = when {
            roll < 0.25f -> PickupType.HEALTH
            roll < 0.50f -> PickupType.SHIELD
            roll < 0.68f -> PickupType.DOUBLE_LASER
            roll < 0.85f -> PickupType.TRIPLE_LASER
            else -> PickupType.MISSILES
        }
        p.x = x.coerceIn(-0.21f, 0.21f)
        p.y = y.coerceIn(-0.16f, 0.22f)
        p.z = z
        p.pulsePhase = 0f
        p.radius = 0.055f
    }

    private fun updateEnemies(dt: Float, forwardSpeed: Float, difficulty: Float) {
        var foundBoss = false
        val items = enemyPool.items
        for (i in items.indices) {
            val e = items[i]
            if (!e.active) continue
            e.phase += dt * 2.4f
            if (e.hitFlashTimer > 0f) e.hitFlashTimer -= dt

            when (e.type) {
                EnemyType.FIGHTER -> {
                    if (e.z > e.targetZ) e.z -= forwardSpeed * 1.15f * dt else e.z -= forwardSpeed * 0.22f * dt
                    e.x = (e.x + sin(e.phase) * 0.16f * dt + e.vx * dt * 0.3f).coerceIn(-0.24f, 0.24f)
                    e.y = (e.y + cos(e.phase * 0.8f) * 0.08f * dt).coerceIn(-0.18f, 0.22f)
                    e.shootTimer -= dt
                    if (e.shootTimer <= 0f && e.z > player.z + 0.12f) {
                        fireEnemyBullet(e, 0.95f + difficulty * 0.05f, Color(0xFFFF3D71), 11f)
                        e.shootTimer = max(0.85f, 1.7f - difficulty * 0.08f)
                    }
                }
                EnemyType.HEAVY -> {
                    if (e.z > e.targetZ) e.z -= forwardSpeed * 0.85f * dt else e.z -= forwardSpeed * 0.15f * dt
                    e.x = (e.x + sin(e.phase * 0.6f) * 0.09f * dt).coerceIn(-0.21f, 0.21f)
                    e.shootTimer -= dt
                    if (e.shootTimer <= 0f && e.z > player.z + 0.15f) {
                        fireEnemyBullet(e, 0.9f, Color(0xFFFF6D00), 14f, offsetX = -0.025f)
                        fireEnemyBullet(e, 0.9f, Color(0xFFFF6D00), 14f, offsetX = 0.025f)
                        e.shootTimer = max(1.1f, 2.0f - difficulty * 0.08f)
                    }
                }
                EnemyType.KAMIKAZE -> {
                    e.z -= forwardSpeed * 1.95f * dt
                    e.x += (player.x - e.x) * min(1f, dt * 2.8f)
                    e.y += (player.y - e.y) * min(1f, dt * 2.8f)
                }
                EnemyType.BOSS -> {
                    foundBoss = true
                    if (e.z > e.targetZ) e.z -= forwardSpeed * 0.7f * dt
                    e.x = sin(e.phase * 0.55f) * 0.17f
                    e.y = -0.03f + cos(e.phase * 0.9f) * 0.06f
                    bossHealth = e.health
                    bossMaxHealth = e.maxHealth
                    e.shootTimer -= dt
                    if (e.shootTimer <= 0f) {
                        for (s in -1..1) {
                            fireEnemyBullet(e, 0.95f + difficulty * 0.04f, Color(0xFFFF1744), 15f, offsetX = s * 0.045f, spreadVx = s * 0.11f)
                        }
                        e.shootTimer = max(0.75f, 1.35f - difficulty * 0.05f)
                    }
                }
            }

            if (e.z <= 0.03f) e.active = false
        }
        bossActive = foundBoss
    }

    private fun fireEnemyBullet(
        enemy: Enemy, speed: Float, color: Color, damage: Float,
        offsetX: Float = 0f, spreadVx: Float = 0f
    ) {
        val sx = enemy.x + offsetX
        val sy = enemy.y
        val sz = enemy.z - 0.03f
        val dz = max(0.1f, sz - player.z)
        val timeToPlayer = dz / speed
        val vx = ((player.x - sx) / timeToPlayer).coerceIn(-0.45f, 0.45f) + spreadVx
        val vy = ((player.y - sy) / timeToPlayer).coerceIn(-0.45f, 0.45f)
        spawnBullet(sx, sy, sz, vx, vy, -speed, isPlayer = false, isMissile = false, damage = damage, color = color)
    }

    private fun updateAsteroids(dt: Float, forwardSpeed: Float) {
        val items = asteroidPool.items
        for (i in items.indices) {
            val a = items[i]
            if (!a.active) continue
            a.z -= (forwardSpeed + a.vz) * dt
            a.x += a.vx * dt
            a.y += a.vy * dt
            a.rotation += a.rotSpeed * dt
            if (a.hitFlashTimer > 0f) a.hitFlashTimer -= dt
            if (a.z <= 0.03f) a.active = false
        }
    }

    private fun updatePickups(dt: Float, forwardSpeed: Float) {
        val items = pickupPool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            p.z -= forwardSpeed * 0.9f * dt
            p.pulsePhase += dt * 6f
            if (p.z <= 0.03f) p.active = false
        }
    }

    private fun updateBullets(dt: Float, forwardSpeed: Float) {
        val items = bulletPool.items
        for (i in items.indices) {
            val b = items[i]
            if (!b.active) continue
            if (b.isPlayer && b.isMissile) {
                val target = findNearestTarget(b.x, b.y, b.z)
                if (target != null) {
                    b.vx += (target.first - b.x) * dt * 8f
                    b.vy += (target.second - b.y) * dt * 8f
                }
                if (Random.nextFloat() < 0.55f) {
                    spawnParticle(b.x, b.y, b.z, 0f, 0f, -0.1f, 0.18f, 4f, Color(0xFFFFAB00))
                }
            }
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.z += (b.vz - (if (b.isPlayer) 0f else forwardSpeed * 0.4f)) * dt
            if (b.z > 1.75f || b.z < 0.02f || abs(b.x) > 0.8f || abs(b.y) > 0.8f) {
                b.active = false
            }
        }
    }

    private fun findNearestTarget(bx: Float, by: Float, bz: Float): Pair<Float, Float>? {
        var bestDist = Float.MAX_VALUE
        var bestX = 0f; var bestY = 0f; var found = false
        val enemies = enemyPool.items
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active || e.z < bz) continue
            val d = abs(e.x - bx) + abs(e.y - by) + (e.z - bz)
            if (d < bestDist) {
                bestDist = d; bestX = e.x; bestY = e.y; found = true
            }
        }
        return if (found) bestX to bestY else null
    }

    private fun updateParticles(dt: Float, forwardSpeed: Float) {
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
            p.z += (p.vz - forwardSpeed * 0.45f) * dt
            if (p.z <= 0.03f) p.active = false
        }
    }

    private fun checkCollisions() {
        val bullets = bulletPool.items
        val enemies = enemyPool.items
        val asteroids = asteroidPool.items
        val pickups = pickupPool.items

        for (bi in bullets.indices) {
            val b = bullets[bi]
            if (!b.active) continue
            if (b.isPlayer) {
                var hit = false
                for (ei in enemies.indices) {
                    val e = enemies[ei]
                    if (!e.active) continue
                    val hitR = e.radius + b.radius
                    if (abs(b.z - e.z) < 0.09f && abs(b.x - e.x) < hitR && abs(b.y - e.y) < hitR) {
                        b.active = false; hit = true
                        e.health -= b.damage; e.hitFlashTimer = 0.08f
                        spawnExplosion(b.x, b.y, b.z, count = 6, color = b.color, size = 5f)
                        if (e.health <= 0f) destroyEnemy(e) else soundEngine.playHit()
                        break
                    }
                }
                if (hit) continue
                for (ai in asteroids.indices) {
                    val a = asteroids[ai]
                    if (!a.active) continue
                    val hitR = a.radius + b.radius
                    if (abs(b.z - a.z) < 0.08f && abs(b.x - a.x) < hitR && abs(b.y - a.y) < hitR) {
                        b.active = false
                        a.health -= b.damage; a.hitFlashTimer = 0.08f
                        spawnExplosion(b.x, b.y, b.z, count = 5, color = Color(0xFFFFD54F), size = 4f)
                        if (a.health <= 0f) {
                            a.active = false
                            score += 40; runCredits += 5
                            soundEngine.playExplosion()
                            spawnExplosion(a.x, a.y, a.z, count = 18, color = Color(0xFFFF8F00), size = 8f)
                            if (Random.nextFloat() < 0.22f) spawnPickup(a.x, a.y, a.z)
                        } else soundEngine.playHit()
                        break
                    }
                }
            } else {
                if (abs(b.z - player.z) < 0.06f && abs(b.x - player.x) < 0.045f && abs(b.y - player.y) < 0.042f) {
                    b.active = false
                    damagePlayer(b.damage)
                }
            }
        }

        for (ei in enemies.indices) {
            val e = enemies[ei]
            if (!e.active) continue
            if (abs(e.z - player.z) < 0.07f && abs(e.x - player.x) < e.radius + 0.04f && abs(e.y - player.y) < e.radius + 0.04f) {
                val dmg = if (e.type == EnemyType.KAMIKAZE) 28f else 22f
                if (e.type != EnemyType.BOSS) destroyEnemy(e)
                damagePlayer(dmg)
            }
        }

        for (ai in asteroids.indices) {
            val a = asteroids[ai]
            if (!a.active) continue
            if (abs(a.z - player.z) < 0.07f && abs(a.x - player.x) < a.radius + 0.036f && abs(a.y - player.y) < a.radius + 0.036f) {
                a.active = false
                spawnExplosion(a.x, a.y, a.z, count = 18, color = Color(0xFFFF8F00), size = 7f)
                damagePlayer(20f)
            }
        }

        for (pi in pickups.indices) {
            val p = pickups[pi]
            if (!p.active) continue
            if (abs(p.z - player.z) < 0.08f && abs(p.x - player.x) < p.radius + 0.055f && abs(p.y - player.y) < p.radius + 0.055f) {
                p.active = false
                applyPickup(p.type)
            }
        }
    }

    private fun destroyEnemy(e: Enemy) {
        e.active = false
        soundEngine.playExplosion()
        val (pts, cr) = when (e.type) {
            EnemyType.FIGHTER -> 100 to 15
            EnemyType.KAMIKAZE -> 130 to 20
            EnemyType.HEAVY -> 260 to 35
            EnemyType.BOSS -> 1500 to 200
        }
        score += pts
        runCredits += cr

        val count = if (e.type == EnemyType.BOSS) 65 else 24
        val color = when (e.type) {
            EnemyType.FIGHTER -> Color(0xFFFF5252)
            EnemyType.KAMIKAZE -> Color(0xFFFF1744)
            EnemyType.HEAVY -> Color(0xFFFFAB00)
            EnemyType.BOSS -> Color(0xFFFF4081)
        }
        spawnExplosion(e.x, e.y, e.z, count = count, color = color, size = if (e.type == EnemyType.BOSS) 12f else 8f)

        if (e.type == EnemyType.BOSS) {
            bossActive = false
            shakeIntensity = 18f
            statusBannerText = "BOSS DEFEATED +1500 • +200 CR"
            statusBannerTimer = 2.8f
            spawnPickup(e.x, e.y, e.z)
        } else if (Random.nextFloat() < 0.25f) {
            spawnPickup(e.x, e.y, e.z)
        }
    }

    private fun applyPickup(type: PickupType) {
        soundEngine.playPickup()
        score += 50
        runCredits += 10
        statusBannerText = type.label
        statusBannerTimer = 2.0f

        when (type) {
            PickupType.HEALTH -> player.health = min(player.maxHealth, player.health + 30f)
            PickupType.SHIELD -> player.shield = min(player.maxShield, player.shield + 50f)
            PickupType.DOUBLE_LASER -> { player.weaponType = WeaponType.DOUBLE_LASER; player.weaponTimer = 18f }
            PickupType.TRIPLE_LASER -> { player.weaponType = WeaponType.TRIPLE_LASER; player.weaponTimer = 18f }
            PickupType.MISSILES -> { player.weaponType = WeaponType.MISSILES; player.weaponTimer = 16f }
        }
        spawnExplosion(player.x, player.y, player.z, count = 14, color = Color(0xFF00E5FF), size = 6f)
    }

    private fun damagePlayer(amount: Float) {
        if (player.invulnerableTimer > 0f || player.activeShieldTimer > 0f) {
            if (player.activeShieldTimer > 0f) {
                soundEngine.playHit()
                spawnExplosion(player.x, player.y, player.z, count = 10, color = Color(0xFF00E5FF), size = 6f)
            }
            return
        }
        soundEngine.playHit()
        player.invulnerableTimer = 0.35f
        player.hitFlashTimer = 0.2f
        shakeIntensity = 14f

        var remaining = amount
        if (player.shield > 0f) {
            val absorbed = min(player.shield, remaining)
            player.shield -= absorbed
            remaining -= absorbed
        }
        if (remaining > 0f) {
            player.health = max(0f, player.health - remaining)
        }

        spawnExplosion(player.x, player.y, player.z, count = 12, color = Color(0xFFFF5252), size = 6f)
        if (player.health <= 0f) triggerGameOver()
    }

    private fun triggerGameOver() {
        soundEngine.playExplosion()
        spawnExplosion(player.x, player.y, player.z, count = 50, color = Color(0xFFFF6D00), size = 11f)
        isFiringInput = false
        isBoostInput = false
        isNewHighScore = highScoreManager.saveRunStats(score, distanceKm, planetsCrossed, runCredits)
        highScore = highScoreManager.getHighScore()
        totalCredits = highScoreManager.getCredits()
        gameState = GameState.GAME_OVER
    }

    private fun spawnExplosion(x: Float, y: Float, z: Float, count: Int, color: Color, size: Float) {
        val ring = particlePool.acquire()
        if (ring != null) {
            ring.x = x; ring.y = y; ring.z = z
            ring.vx = 0f; ring.vy = 0f; ring.vz = 0f
            ring.maxLife = 0.42f; ring.life = 0.42f
            ring.size = size * 3f
            ring.color = color
            ring.isRing = true
        }
        for (i in 0 until count) {
            val p = particlePool.acquire() ?: break
            val angle = Random.nextFloat() * 6.283f
            val speed = 0.12f + Random.nextFloat() * 0.42f
            p.x = x; p.y = y; p.z = z
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed
            p.vz = (Random.nextFloat() * 2f - 1f) * 0.2f
            p.maxLife = 0.28f + Random.nextFloat() * 0.35f
            p.life = p.maxLife
            p.size = size * (0.5f + Random.nextFloat() * 0.8f)
            p.color = if (i % 3 == 0) Color.White else color
            p.isRing = false
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float,
        life: Float, size: Float, color: Color
    ) {
        val p = particlePool.acquire() ?: return
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.maxLife = life; p.life = life
        p.size = size; p.color = color; p.isRing = false
    }

    private fun syncHud() {
        hudHealth = player.health
        hudShield = player.shield
        hudMaxShield = player.maxShield
        hudBoostEnergy = player.boostEnergy
        hudMaxBoostEnergy = player.maxBoostEnergy
        hudShieldReady = player.shieldCooldown <= 0f && player.activeShieldTimer <= 0f
        hudShieldCooldown = player.shieldCooldown
        hudActiveShield = player.activeShieldTimer > 0f
        hudWeaponType = player.weaponType
        hudWeaponTimeLeft = player.weaponTimer
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val clamped = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * clamped,
            green = a.green + (b.green - a.green) * clamped,
            blue = a.blue + (b.blue - a.blue) * clamped,
            alpha = 1f
        )
    }
}
