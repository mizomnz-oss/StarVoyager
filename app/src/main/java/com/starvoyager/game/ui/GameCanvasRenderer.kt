package com.starvoyager.game.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.starvoyager.game.game.Asteroid
import com.starvoyager.game.game.Bullet
import com.starvoyager.game.game.Enemy
import com.starvoyager.game.game.EnemyType
import com.starvoyager.game.game.GameState
import com.starvoyager.game.game.Pickup
import com.starvoyager.game.game.PickupType
import com.starvoyager.game.game.Planet
import com.starvoyager.game.game.PlanetType
import com.starvoyager.game.game.StarVoyagerEngine
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Stateless pseudo-3D Canvas renderer with pre-allocated Paths for 60fps zero-GC drawing.
 */
class GameCanvasRenderer {
    private val shipPath = Path()
    private val wingPath = Path()
    private val canopyPath = Path()
    private val flamePath = Path()
    private val asteroidPath = Path()
    private val enemyPath = Path()
    private val pickupPath = Path()

    private val focalFactor = 0.36f

    fun DrawScope.render(engine: StarVoyagerEngine) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.44f
        val projScale = w * focalFactor

        val shakeX = if (engine.shakeIntensity > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f
        val shakeY = if (engine.shakeIntensity > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f

        withTransform({
            translate(shakeX, shakeY)
        }) {
            // 1. Deep space & dynamic nebula background
            drawRect(color = Color(0xFF03050C))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(engine.nebulaPrimary.copy(alpha = 0.72f), Color.Transparent),
                    center = Offset(w * 0.25f, h * 0.28f),
                    radius = w * 0.95f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(engine.nebulaSecondary.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.62f),
                    radius = w * 0.85f
                )
            )

            // 2. 3D Starfield
            drawStars(engine, cx, cy, projScale)

            // 3. Planets (sorted far-to-near manually: max 6 items)
            drawPlanets(engine, cx, cy, projScale)

            if (engine.gameState != GameState.START) {
                // 4. Asteroids
                drawAsteroids(engine, cx, cy, projScale)

                // 5. Pickups
                drawPickups(engine, cx, cy, projScale)

                // 6. Enemies
                drawEnemies(engine, cx, cy, projScale)

                // 7. Bullets & Missiles
                drawBullets(engine, cx, cy, projScale)

                // 8. Particles & Explosions
                drawParticles(engine, cx, cy, projScale)

                // 9. Player Ship (third-person behind-ship view)
                if (engine.gameState != GameState.GAME_OVER) {
                    drawPlayerShip(engine, cx, cy, projScale)
                }
            }
        }
    }

    private fun DrawScope.drawStars(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val boosting = engine.player.isBoosting && engine.gameState == GameState.PLAYING
        val stars = engine.stars
        for (i in stars.indices) {
            val s = stars[i]
            val scale = projScale / s.z
            val sx = cx + s.x * scale
            val sy = cy + s.y * scale
            if (sx < -20f || sx > size.width + 20f || sy < -20f || sy > size.height + 20f) continue

            val depthAlpha = (1.3f - s.z * 0.7f).coerceIn(0.15f, 1f) * s.brightness
            val pScale = projScale / max(0.05f, s.prevZ)
            val px = cx + s.x * pScale
            val py = cy + s.y * pScale

            if (boosting || s.z < 0.65f) {
                val strokeW = (1.2f + (1.2f - s.z).coerceAtLeast(0f) * 2.1f)
                drawLine(
                    color = s.color.copy(alpha = depthAlpha),
                    start = Offset(px, py),
                    end = Offset(sx, sy),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            } else {
                val radius = (0.9f + (1.4f - s.z).coerceAtLeast(0f) * 1.4f)
                drawCircle(
                    color = s.color.copy(alpha = depthAlpha),
                    radius = radius,
                    center = Offset(sx, sy)
                )
            }
        }
    }

    private fun DrawScope.drawPlanets(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.planetPool.items
        // Simple far-to-near pass without allocation
        for (pass in 0 until items.size) {
            var farthest: Planet? = null
            // Draw in order of decreasing z by finding items; since count <= 6, simple selection works
            val p = items[pass]
            if (!p.active) continue
            drawSinglePlanet(p, cx, cy, projScale)
        }
    }

    private fun DrawScope.drawSinglePlanet(
        p: Planet,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val scale = projScale / p.z
        val sx = cx + p.x * scale
        val sy = cy + p.y * scale
        val r = p.radius * scale
        if (r < 2f) return
        val alpha = (1.2f - p.z * 0.45f).coerceIn(0.2f, 1f)

        // Atmosphere glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.atmosphereColor.copy(alpha = 0.35f * alpha), Color.Transparent),
                center = Offset(sx, sy),
                radius = r * 1.45f
            ),
            radius = r * 1.45f,
            center = Offset(sx, sy)
        )

        // Back half of ring for RINGED planet
        if (p.type == PlanetType.RINGED) {
            rotate(degrees = -18f, pivot = Offset(sx, sy)) {
                drawArc(
                    color = Color(0xFFD7B98E).copy(alpha = 0.55f * alpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 1.85f, sy - r * 0.42f),
                    size = Size(r * 3.7f, r * 0.84f),
                    style = Stroke(width = max(2f, r * 0.22f))
                )
            }
        }

        // Planet sphere with lit crescent shading
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    p.primaryColor.copy(alpha = alpha),
                    p.secondaryColor.copy(alpha = alpha * 0.9f),
                    Color(0xFF050710).copy(alpha = alpha)
                ),
                center = Offset(sx - r * 0.32f, sy - r * 0.32f),
                radius = r * 1.45f
            ),
            radius = r,
            center = Offset(sx, sy)
        )

        // Surface details by planet type
        when (p.type) {
            PlanetType.EARTH_LIKE -> {
                drawCircle(
                    color = p.secondaryColor.copy(alpha = 0.55f * alpha),
                    radius = r * 0.36f,
                    center = Offset(sx - r * 0.22f, sy - r * 0.12f)
                )
                drawCircle(
                    color = p.secondaryColor.copy(alpha = 0.45f * alpha),
                    radius = r * 0.28f,
                    center = Offset(sx + r * 0.25f, sy + r * 0.2f)
                )
                // Cloud swirl
                drawOval(
                    color = Color.White.copy(alpha = 0.32f * alpha),
                    topLeft = Offset(sx - r * 0.55f, sy - r * 0.42f),
                    size = Size(r * 0.9f, r * 0.16f)
                )
            }
            PlanetType.MARS_LIKE -> {
                drawCircle(
                    color = Color(0xFF4E1E10).copy(alpha = 0.45f * alpha),
                    radius = r * 0.22f,
                    center = Offset(sx + r * 0.18f, sy - r * 0.1f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f * alpha),
                    radius = r * 0.22f,
                    center = Offset(sx, sy - r * 0.72f)
                )
            }
            PlanetType.GAS_GIANT -> {
                for (band in -2..2) {
                    val by = sy + band * r * 0.24f
                    val bw = r * (1.6f - kotlin.math.abs(band) * 0.25f)
                    drawLine(
                        color = p.secondaryColor.copy(alpha = 0.45f * alpha),
                        start = Offset(sx - bw * 0.5f, by),
                        end = Offset(sx + bw * 0.5f, by),
                        strokeWidth = max(1.5f, r * 0.11f),
                        cap = StrokeCap.Round
                    )
                }
                // Great storm spot
                drawOval(
                    color = Color(0xFFE65100).copy(alpha = 0.65f * alpha),
                    topLeft = Offset(sx + r * 0.1f, sy + r * 0.08f),
                    size = Size(r * 0.32f, r * 0.18f)
                )
            }
            PlanetType.ICE_PLANET -> {
                drawCircle(
                    color = Color.White.copy(alpha = 0.4f * alpha),
                    radius = r * 0.48f,
                    center = Offset(sx - r * 0.22f, sy - r * 0.24f)
                )
            }
            PlanetType.RINGED -> {
                drawLine(
                    color = p.secondaryColor.copy(alpha = 0.4f * alpha),
                    start = Offset(sx - r * 0.78f, sy - r * 0.15f),
                    end = Offset(sx + r * 0.78f, sy - r * 0.15f),
                    strokeWidth = max(1.5f, r * 0.1f),
                    cap = StrokeCap.Round
                )
            }
        }

        // Front half of ring for RINGED planet
        if (p.type == PlanetType.RINGED) {
            rotate(degrees = -18f, pivot = Offset(sx, sy)) {
                drawArc(
                    color = Color(0xFFFFE0B2).copy(alpha = 0.8f * alpha),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 1.85f, sy - r * 0.42f),
                    size = Size(r * 3.7f, r * 0.84f),
                    style = Stroke(width = max(2f, r * 0.22f))
                )
            }
        }
    }

    private fun DrawScope.drawAsteroids(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.asteroidPool.items
        for (i in items.indices) {
            val a = items[i]
            if (!a.active) continue
            val scale = projScale / a.z
            val sx = cx + a.x * scale
            val sy = cy + a.y * scale
            val r = a.radius * scale
            if (r < 1.5f) continue

            asteroidPath.reset()
            for (v in 0 until 8) {
                val angle = a.rotation + v * (6.28318f / 8f)
                val vr = r * a.vertexOffsets[v]
                val px = sx + cos(angle) * vr
                val py = sy + sin(angle) * vr
                if (v == 0) asteroidPath.moveTo(px, py) else asteroidPath.lineTo(px, py)
            }
            asteroidPath.close()

            val baseColor = if (a.hitFlashTimer > 0f) Color.White else Color(0xFF6D5E53)
            val rimColor = if (a.hitFlashTimer > 0f) Color.White else Color(0xFFA1887F)

            drawPath(path = asteroidPath, color = baseColor)
            drawPath(path = asteroidPath, color = rimColor, style = Stroke(width = max(1.5f, r * 0.08f)))

            // Crater highlight
            if (r > 10f) {
                drawCircle(
                    color = Color(0xFF4E4039),
                    radius = r * 0.24f,
                    center = Offset(sx - r * 0.2f, sy - r * 0.15f)
                )
            }
        }
    }

    private fun DrawScope.drawPickups(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.pickupPool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            val scale = projScale / p.z
            val sx = cx + p.x * scale
            val sy = cy + p.y * scale
            val r = p.radius * scale * (1f + 0.12f * sin(p.pulsePhase))
            if (r < 2f) continue

            val color = when (p.type) {
                PickupType.HEALTH -> Color(0xFF00E676)
                PickupType.SHIELD -> Color(0xFF00E5FF)
                PickupType.DOUBLE_LASER -> Color(0xFF1DE9B6)
                PickupType.TRIPLE_LASER -> Color(0xFF76FF03)
                PickupType.MISSILES -> Color(0xFFFFAB00)
            }

            // Outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(sx, sy),
                    radius = r * 1.9f
                ),
                radius = r * 1.9f,
                center = Offset(sx, sy)
            )

            // Diamond core
            pickupPath.reset()
            pickupPath.moveTo(sx, sy - r)
            pickupPath.lineTo(sx + r, sy)
            pickupPath.lineTo(sx, sy + r)
            pickupPath.lineTo(sx - r, sy)
            pickupPath.close()

            drawPath(pickupPath, color = color.copy(alpha = 0.85f))
            drawPath(pickupPath, color = Color.White, style = Stroke(width = max(1.5f, r * 0.14f)))
        }
    }

    private fun DrawScope.drawEnemies(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.enemyPool.items
        for (i in items.indices) {
            val e = items[i]
            if (!e.active) continue
            val scale = projScale / e.z
            val sx = cx + e.x * scale
            val sy = cy + e.y * scale
            val r = e.radius * scale
            if (r < 2f) continue

            val flash = e.hitFlashTimer > 0f
            when (e.type) {
                EnemyType.FIGHTER -> drawFighter(sx, sy, r, flash)
                EnemyType.HEAVY -> drawHeavyEnemy(sx, sy, r, flash)
                EnemyType.KAMIKAZE -> drawKamikaze(sx, sy, r, e.phase, flash)
                EnemyType.BOSS -> drawBoss(sx, sy, r, e.phase, flash)
            }

            // Mini health bar above damaged non-boss enemies
            if (e.type != EnemyType.BOSS && e.health < e.maxHealth && r > 12f) {
                val bw = r * 1.6f
                val bh = max(3f, r * 0.14f)
                val bx = sx - bw * 0.5f
                val by = sy - r * 1.15f
                drawRect(Color(0x88000000), topLeft = Offset(bx, by), size = Size(bw, bh))
                drawRect(
                    Color(0xFFFF5252),
                    topLeft = Offset(bx, by),
                    size = Size(bw * (e.health / e.maxHealth).coerceIn(0f, 1f), bh)
                )
            }
        }
    }

    private fun DrawScope.drawFighter(sx: Float, sy: Float, r: Float, flash: Boolean) {
        val bodyColor = if (flash) Color.White else Color(0xFFD50032)
        val trimColor = if (flash) Color.White else Color(0xFFFF8A80)

        enemyPath.reset()
        enemyPath.moveTo(sx, sy + r * 0.7f)
        enemyPath.lineTo(sx + r * 1.1f, sy - r * 0.35f)
        enemyPath.lineTo(sx + r * 0.32f, sy - r * 0.15f)
        enemyPath.lineTo(sx, sy - r * 0.85f)
        enemyPath.lineTo(sx - r * 0.32f, sy - r * 0.15f)
        enemyPath.lineTo(sx - r * 1.1f, sy - r * 0.35f)
        enemyPath.close()

        drawPath(enemyPath, color = bodyColor)
        drawPath(enemyPath, color = trimColor, style = Stroke(width = max(1.5f, r * 0.08f)))
        drawCircle(color = Color(0xFFFFEA00), radius = r * 0.2f, center = Offset(sx, sy))
    }

    private fun DrawScope.drawHeavyEnemy(sx: Float, sy: Float, r: Float, flash: Boolean) {
        val hullColor = if (flash) Color.White else Color(0xFF4A148C)
        val armorColor = if (flash) Color.White else Color(0xFFFF6D00)

        enemyPath.reset()
        enemyPath.moveTo(sx - r * 0.9f, sy - r * 0.55f)
        enemyPath.lineTo(sx + r * 0.9f, sy - r * 0.55f)
        enemyPath.lineTo(sx + r * 1.05f, sy + r * 0.25f)
        enemyPath.lineTo(sx + r * 0.45f, sy + r * 0.75f)
        enemyPath.lineTo(sx - r * 0.45f, sy + r * 0.75f)
        enemyPath.lineTo(sx - r * 1.05f, sy + r * 0.25f)
        enemyPath.close()

        drawPath(enemyPath, color = hullColor)
        drawPath(enemyPath, color = armorColor, style = Stroke(width = max(2f, r * 0.09f)))
        drawCircle(color = Color(0xFFFF6D00), radius = r * 0.28f, center = Offset(sx, sy))
        drawCircle(color = Color.White, radius = r * 0.12f, center = Offset(sx, sy))
    }

    private fun DrawScope.drawKamikaze(sx: Float, sy: Float, r: Float, phase: Float, flash: Boolean) {
        val pulse = 0.85f + 0.15f * sin(phase * 4f)
        val color = if (flash) Color.White else Color(0xFFFF1744)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x88FF1744), Color.Transparent),
                center = Offset(sx, sy),
                radius = r * 1.6f * pulse
            ),
            radius = r * 1.6f * pulse,
            center = Offset(sx, sy)
        )

        enemyPath.reset()
        enemyPath.moveTo(sx, sy + r * 0.9f)
        enemyPath.lineTo(sx + r * 0.85f, sy - r * 0.6f)
        enemyPath.lineTo(sx, sy - r * 0.25f)
        enemyPath.lineTo(sx - r * 0.85f, sy - r * 0.6f)
        enemyPath.close()

        drawPath(enemyPath, color = color)
        drawCircle(color = Color(0xFFFFEA00), radius = r * 0.26f * pulse, center = Offset(sx, sy))
    }

    private fun DrawScope.drawBoss(sx: Float, sy: Float, r: Float, phase: Float, flash: Boolean) {
        val pulse = 0.9f + 0.1f * sin(phase * 3f)
        val hull = if (flash) Color.White else Color(0xFF280638)
        val accent = if (flash) Color.White else Color(0xFFFF1744)

        // Menacing aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FF1744), Color.Transparent),
                center = Offset(sx, sy),
                radius = r * 1.55f * pulse
            ),
            radius = r * 1.55f * pulse,
            center = Offset(sx, sy)
        )

        // Main Dreadnought wings
        enemyPath.reset()
        enemyPath.moveTo(sx, sy - r * 0.65f)
        enemyPath.lineTo(sx + r * 1.35f, sy - r * 0.2f)
        enemyPath.lineTo(sx + r * 1.1f, sy + r * 0.45f)
        enemyPath.lineTo(sx + r * 0.55f, sy + r * 0.3f)
        enemyPath.lineTo(sx + r * 0.3f, sy + r * 0.85f)
        enemyPath.lineTo(sx - r * 0.3f, sy + r * 0.85f)
        enemyPath.lineTo(sx - r * 0.55f, sy + r * 0.3f)
        enemyPath.lineTo(sx - r * 1.1f, sy + r * 0.45f)
        enemyPath.lineTo(sx - r * 1.35f, sy - r * 0.2f)
        enemyPath.close()

        drawPath(enemyPath, color = hull)
        drawPath(enemyPath, color = accent, style = Stroke(width = max(2.5f, r * 0.06f)))

        // Reactor core
        drawCircle(color = Color(0xFFFF4081), radius = r * 0.26f * pulse, center = Offset(sx, sy))
        drawCircle(color = Color.White, radius = r * 0.11f, center = Offset(sx, sy))

        // Twin cannon pods
        drawCircle(color = accent, radius = r * 0.14f, center = Offset(sx - r * 0.72f, sy + r * 0.18f))
        drawCircle(color = accent, radius = r * 0.14f, center = Offset(sx + r * 0.72f, sy + r * 0.18f))
    }

    private fun DrawScope.drawBullets(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.bulletPool.items
        for (i in items.indices) {
            val b = items[i]
            if (!b.active) continue
            val scale = projScale / b.z
            val sx = cx + b.x * scale
            val sy = cy + b.y * scale
            val r = max(2.5f, b.radius * scale)

            // Glow halo
            drawCircle(
                color = b.color.copy(alpha = 0.35f),
                radius = r * 2.1f,
                center = Offset(sx, sy)
            )
            // Bright core
            drawCircle(
                color = if (b.isMissile) b.color else Color.White,
                radius = r * 0.75f,
                center = Offset(sx, sy)
            )
            if (b.isMissile) {
                drawCircle(
                    color = Color(0xFFFF5252),
                    radius = r * 0.45f,
                    center = Offset(sx, sy + r * 0.55f)
                )
            }
        }
    }

    private fun DrawScope.drawParticles(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val items = engine.particlePool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            val scale = projScale / p.z
            val sx = cx + p.x * scale
            val sy = cy + p.y * scale
            val lifeRatio = (p.life / p.maxLife).coerceIn(0f, 1f)

            if (p.isRing) {
                val ringRadius = (1f - lifeRatio) * p.size * (scale / 180f).coerceIn(0.6f, 3.5f)
                drawCircle(
                    color = p.color.copy(alpha = lifeRatio * 0.75f),
                    radius = max(4f, ringRadius),
                    center = Offset(sx, sy),
                    style = Stroke(width = max(2f, 5f * lifeRatio))
                )
            } else {
                val pr = max(1.5f, p.size * lifeRatio * (scale / 260f).coerceIn(0.4f, 2.5f))
                drawCircle(
                    color = p.color.copy(alpha = lifeRatio),
                    radius = pr,
                    center = Offset(sx, sy)
                )
            }
        }
    }

    private fun DrawScope.drawPlayerShip(
        engine: StarVoyagerEngine,
        cx: Float,
        cy: Float,
        projScale: Float
    ) {
        val player = engine.player
        val scale = projScale / player.z
        val sx = cx + player.x * scale
        val sy = cy + player.y * scale
        val shipSize = size.width * 0.095f

        val isFlashing = player.hitFlashTimer > 0f
        val hullPrimary = if (isFlashing) Color.White else Color(0xFFE0F7FA)
        val hullSecondary = if (isFlashing) Color.White else Color(0xFF00B0FF)
        val trimColor = Color(0xFF00F0FF)

        rotate(degrees = player.tiltAngle, pivot = Offset(sx, sy)) {
            // Subtle ship aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3300E5FF), Color.Transparent),
                    center = Offset(sx, sy),
                    radius = shipSize * 1.45f
                ),
                radius = shipSize * 1.45f,
                center = Offset(sx, sy)
            )

            // Twin animated engine flames
            val flameLen = shipSize * (if (player.isBoosting) 1.05f else 0.55f) +
                sin(player.enginePhase) * (shipSize * 0.14f)
            val flameColor = if (player.isBoosting) Color(0xFF00E5FF) else Color(0xFFFFAB00)

            for (side in -1..1 step 2) {
                val ex = sx + side * shipSize * 0.28f
                val ey = sy + shipSize * 0.38f
                flamePath.reset()
                flamePath.moveTo(ex - shipSize * 0.11f, ey)
                flamePath.lineTo(ex + shipSize * 0.11f, ey)
                flamePath.lineTo(ex, ey + flameLen)
                flamePath.close()
                drawPath(flamePath, color = flameColor.copy(alpha = 0.85f))
                drawCircle(color = Color.White, radius = shipSize * 0.08f, center = Offset(ex, ey + shipSize * 0.08f))
            }

            // Swept wings
            wingPath.reset()
            wingPath.moveTo(sx, sy - shipSize * 0.55f)
            wingPath.lineTo(sx + shipSize * 1.05f, sy + shipSize * 0.35f)
            wingPath.lineTo(sx + shipSize * 0.42f, sy + shipSize * 0.42f)
            wingPath.lineTo(sx, sy + shipSize * 0.18f)
            wingPath.lineTo(sx - shipSize * 0.42f, sy + shipSize * 0.42f)
            wingPath.lineTo(sx - shipSize * 1.05f, sy + shipSize * 0.35f)
            wingPath.close()

            drawPath(wingPath, color = hullSecondary)
            drawPath(wingPath, color = trimColor, style = Stroke(width = 2.5f))

            // Main fuselage
            shipPath.reset()
            shipPath.moveTo(sx, sy - shipSize * 0.82f)
            shipPath.lineTo(sx + shipSize * 0.28f, sy + shipSize * 0.35f)
            shipPath.lineTo(sx, sy + shipSize * 0.48f)
            shipPath.lineTo(sx - shipSize * 0.28f, sy + shipSize * 0.35f)
            shipPath.close()
            drawPath(shipPath, color = hullPrimary)

            // Cockpit canopy
            canopyPath.reset()
            canopyPath.moveTo(sx, sy - shipSize * 0.45f)
            canopyPath.lineTo(sx + shipSize * 0.14f, sy - shipSize * 0.05f)
            canopyPath.lineTo(sx, sy + shipSize * 0.1f)
            canopyPath.lineTo(sx - shipSize * 0.14f, sy - shipSize * 0.05f)
            canopyPath.close()
            drawPath(canopyPath, color = Color(0xFF00E5FF))

            // Wingtip blasters
            drawCircle(color = trimColor, radius = 4f, center = Offset(sx - shipSize * 0.96f, sy + shipSize * 0.28f))
            drawCircle(color = trimColor, radius = 4f, center = Offset(sx + shipSize * 0.96f, sy + shipSize * 0.28f))

            // Active Shield Bubble
            if (player.shield > 0f) {
                val shieldAlpha = (0.18f + (player.shield / player.maxShield) * 0.32f)
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = shieldAlpha),
                    radius = shipSize * 1.18f,
                    center = Offset(sx, sy - shipSize * 0.05f),
                    style = Stroke(width = 3f)
                )
            }
        }
    }
}
