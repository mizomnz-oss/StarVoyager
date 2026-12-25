package com.starvoyager.game.ui

import androidx.compose.ui.geometry.CornerRadius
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
import com.starvoyager.game.game.GalacticRacerEngine
import com.starvoyager.game.game.GameState
import com.starvoyager.game.game.RivalCar
import com.starvoyager.game.game.TrackTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pseudo-3D scanline/segment road renderer for Galactic Racer:
 * draws curving, hilly neon space highways, overhead gates, turbo pads,
 * rival hyper-cars, warp speed FX, and the player's futuristic race car.
 */
class GalacticRacerRenderer {
    private val quadPath = Path()
    private val carPath = Path()
    private val flamePath = Path()
    private val padPath = Path()

    private val drawDistance = 90
    private val segX = FloatArray(drawDistance + 2)
    private val segY = FloatArray(drawDistance + 2)
    private val segW = FloatArray(drawDistance + 2)
    private val segIdx = IntArray(drawDistance + 2)

    fun DrawScope.render(engine: GalacticRacerEngine) {
        val w = size.width
        val h = size.height
        val theme = engine.currentTrackTheme

        val shakeX = if (engine.shakeIntensity > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f
        val shakeY = if (engine.shakeIntensity > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f

        withTransform({
            translate(shakeX, shakeY)
        }) {
            // 1. Deep-Space Skybox
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(theme.skyTop, theme.skyBottom, Color(0xFF03050C))
                )
            )

            // 2. Stars & Planets in upper space sky
            val curSeg = engine.segmentAt(engine.player.trackZ)
            val skyParallax = -curSeg.curve * 40f
            drawSkyStars(engine, skyParallax, w, h)
            drawSkyPlanets(engine, skyParallax, w, h)

            // 3. Project 3D curved & hilly road segments
            projectRoad(engine, w, h)

            // 4. Draw Road, Curbs, Boost Pads, Gates, Rivals & Missiles back-to-front
            drawProjectedWorld(engine, theme, w, h)

            // 5. Warp Speed Lines when Nitro / Turbo active
            if (engine.gameState == GameState.PLAYING &&
                (engine.player.isNitroActive || engine.player.turboPadTimer > 0f)
            ) {
                drawWarpLines(engine, w, h)
            }

            // 6. Player Hyper-Car (rear-3/4 view)
            if (engine.gameState != GameState.RACE_FINISH) {
                drawPlayerHyperCar(engine, w, h)
            }
        }
    }

    private fun DrawScope.drawSkyStars(
        engine: GalacticRacerEngine,
        parallax: Float,
        w: Float,
        h: Float
    ) {
        val stars = engine.stars
        for (i in stars.indices) {
            val s = stars[i]
            val sx = ((s.x * 0.5f + 0.5f) * w + parallax * s.z + w) % w
            val sy = s.y * h * 0.52f
            drawCircle(
                color = Color.White.copy(alpha = s.brightness * 0.85f),
                radius = 1f + s.z * 1.4f,
                center = Offset(sx, sy)
            )
        }
    }

    private fun DrawScope.drawSkyPlanets(
        engine: GalacticRacerEngine,
        parallax: Float,
        w: Float,
        h: Float
    ) {
        val planets = engine.skyPlanets
        for (i in planets.indices) {
            val p = planets[i]
            val sx = w * 0.5f + p.x * w + parallax * 0.45f
            val sy = p.y * h
            val r = p.radius * (w / 400f)

            if (p.hasRing) {
                rotate(-16f, Offset(sx, sy)) {
                    drawArc(
                        color = Color(0x88FFE082),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(sx - r * 1.8f, sy - r * 0.4f),
                        size = Size(r * 3.6f, r * 0.8f),
                        style = Stroke(width = max(2f, r * 0.16f))
                    )
                }
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.colorA, p.colorB, Color(0xFF04060D)),
                    center = Offset(sx - r * 0.3f, sy - r * 0.3f),
                    radius = r * 1.4f
                ),
                radius = r,
                center = Offset(sx, sy)
            )

            if (p.hasRing) {
                rotate(-16f, Offset(sx, sy)) {
                    drawArc(
                        color = Color(0xCCFFE082),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(sx - r * 1.8f, sy - r * 0.4f),
                        size = Size(r * 3.6f, r * 0.8f),
                        style = Stroke(width = max(2f, r * 0.16f))
                    )
                }
            }
        }
    }

    private fun projectRoad(engine: GalacticRacerEngine, w: Float, h: Float) {
        val segLen = GalacticRacerEngine.SEGMENT_LENGTH
        val baseIndex = (engine.player.trackZ / segLen).toInt()
        val frac = (engine.player.trackZ % segLen) / segLen
        val horizonY = h * 0.43f
        val cameraHeight = 1.35f
        val fov = w * 0.72f

        var curveAccum = 0f
        var dx = -engine.segmentAt(engine.player.trackZ).curve * frac * 0.08f
        var hillAccum = 0f
        var dy = 0f

        for (n in 1..drawDistance + 1) {
            val idx = ((baseIndex + n) % GalacticRacerEngine.LAP_SEGMENTS + GalacticRacerEngine.LAP_SEGMENTS) %
                GalacticRacerEngine.LAP_SEGMENTS
            val seg = engine.segments[idx]
            segIdx[n] = idx

            val z = (n - frac).coerceAtLeast(0.25f) * segLen
            val scale = fov / z

            curveAccum += dx
            dx += seg.curve * 0.095f

            hillAccum += dy
            dy += seg.hill * 0.055f

            val worldX = curveAccum - engine.player.laneX * 1.55f
            val worldY = cameraHeight + hillAccum

            segX[n] = w * 0.5f + worldX * scale * 0.38f
            segY[n] = horizonY + worldY * scale * 0.42f
            segW[n] = scale * 1.28f
        }
    }

    private fun DrawScope.drawProjectedWorld(
        engine: GalacticRacerEngine,
        theme: TrackTheme,
        w: Float,
        h: Float
    ) {
        val segLen = GalacticRacerEngine.SEGMENT_LENGTH
        val baseZ = engine.player.trackZ

        // Draw far-to-near (painter's algorithm)
        for (n in drawDistance downTo 2) {
            val x1 = segX[n - 1]; val y1 = segY[n - 1]; val w1 = segW[n - 1]
            val x2 = segX[n]; val y2 = segY[n]; val w2 = segW[n]

            if (y2 >= y1 || y1 < 0f || y2 > h) continue

            val sIdx = segIdx[n]
            val seg = engine.segments[sIdx]
            val alt = (sIdx / 3) % 2 == 0

            // 1. Road Surface
            val roadColor = if (alt) theme.roadDark else theme.roadLight
            drawTrapezoid(x1, y1, w1, x2, y2, w2, roadColor)

            // 2. Neon Rumble Curbs on sides
            val curbW1 = w1 * 0.11f
            val curbW2 = w2 * 0.11f
            val curbColor = if (alt) theme.curbA else theme.curbB
            drawTrapezoid(x1 - w1 - curbW1 * 0.5f, y1, curbW1 * 0.5f, x2 - w2 - curbW2 * 0.5f, y2, curbW2 * 0.5f, curbColor)
            drawTrapezoid(x1 + w1 + curbW1 * 0.5f, y1, curbW1 * 0.5f, x2 + w2 + curbW2 * 0.5f, y2, curbW2 * 0.5f, curbColor)

            // 3. Outer Neon Guardrails
            drawLine(
                color = theme.railColor.copy(alpha = 0.85f),
                start = Offset(x1 - w1 * 1.12f, y1),
                end = Offset(x2 - w2 * 1.12f, y2),
                strokeWidth = max(2f, w1 * 0.025f)
            )
            drawLine(
                color = theme.railColor.copy(alpha = 0.85f),
                start = Offset(x1 + w1 * 1.12f, y1),
                end = Offset(x2 + w2 * 1.12f, y2),
                strokeWidth = max(2f, w1 * 0.025f)
            )

            // 4. Center & Lane Stripes
            if (alt) {
                drawTrapezoid(x1, y1, w1 * 0.025f, x2, y2, w2 * 0.025f, Color(0x88FFFFFF))
                drawTrapezoid(x1 - w1 * 0.45f, y1, w1 * 0.015f, x2 - w2 * 0.45f, y2, w2 * 0.015f, Color(0x4400E5FF))
                drawTrapezoid(x1 + w1 * 0.45f, y1, w1 * 0.015f, x2 + w2 * 0.45f, y2, w2 * 0.015f, Color(0x4400E5FF))
            }

            // 5. Finish Line Checkered Strip
            if (seg.hasFinishLine) {
                val squares = 8
                val sqW1 = (w1 * 2f) / squares
                val sqW2 = (w2 * 2f) / squares
                for (q in 0 until squares) {
                    val col = if ((q + (sIdx % 2)) % 2 == 0) Color.White else Color(0xFF111111)
                    val cx1 = (x1 - w1) + sqW1 * (q + 0.5f)
                    val cx2 = (x2 - w2) + sqW2 * (q + 0.5f)
                    drawTrapezoid(cx1, y1, sqW1 * 0.5f, cx2, y2, sqW2 * 0.5f, col)
                }
            }

            // 6. Turbo Boost Pad on track
            if (seg.hasTurboPad) {
                val px = x1 + seg.turboPadLane * w1
                val pw = w1 * 0.22f
                val ph = max(4f, (y1 - y2) * 1.4f)
                padPath.reset()
                padPath.moveTo(px, y1 - ph)
                padPath.lineTo(px + pw, y1)
                padPath.lineTo(px, y1 - ph * 0.25f)
                padPath.lineTo(px - pw, y1)
                padPath.close()
                drawPath(padPath, color = Color(0xFF00FFAA))
                drawPath(padPath, color = Color.White, style = Stroke(width = 2f))
            }

            // 7. Energy / Missile Pickup Orb
            if (seg.hasPickup && !seg.pickupTaken) {
                val ox = x1 + seg.pickupLane * w1
                val or = max(4f, w1 * 0.09f)
                val oy = y1 - or * 1.4f
                drawCircle(color = Color(0x55FFAB00), radius = or * 1.7f, center = Offset(ox, oy))
                drawCircle(color = Color(0xFFFFAB00), radius = or, center = Offset(ox, oy))
                drawCircle(color = Color.White, radius = or * 0.45f, center = Offset(ox, oy))
            }

            // 8. Overhead Neon Arch Gate (intense speed reference!)
            if (seg.hasGate) {
                val gateH = w1 * 0.85f
                val postW = max(3f, w1 * 0.06f)
                drawRect(
                    color = theme.railColor.copy(alpha = 0.75f),
                    topLeft = Offset(x1 - w1 * 1.08f, y1 - gateH),
                    size = Size(postW, gateH)
                )
                drawRect(
                    color = theme.railColor.copy(alpha = 0.75f),
                    topLeft = Offset(x1 + w1 * 1.08f - postW, y1 - gateH),
                    size = Size(postW, gateH)
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(x1 - w1 * 1.08f, y1 - gateH),
                    end = Offset(x1 + w1 * 1.08f, y1 - gateH),
                    strokeWidth = max(2f, w1 * 0.045f)
                )
            }

            // 9. Draw Rival Hyper-Cars in this segment slice
            val sliceStartZ = ((baseZ / segLen).toInt() + (n - 1)) * segLen
            val sliceEndZ = sliceStartZ + segLen
            val rivals = engine.rivalPool.items
            for (ri in rivals.indices) {
                val r = rivals[ri]
                if (!r.active) continue
                if (r.trackZ in sliceStartZ..sliceEndZ) {
                    val rx = x1 + r.laneX * w1
                    val rw = w1 * 0.28f
                    if (rw > 4f) {
                        drawRivalHyperCar(r, rx, y1, rw)
                    }
                }
            }

            // 10. Draw Missiles in this segment slice
            val missiles = engine.missilePool.items
            for (mi in missiles.indices) {
                val m = missiles[mi]
                if (!m.active) continue
                if (m.trackZ in sliceStartZ..sliceEndZ) {
                    val mx = x1 + m.laneX * w1
                    val mr = max(3f, w1 * 0.055f)
                    drawCircle(color = Color(0x66FFAB00), radius = mr * 2f, center = Offset(mx, y1 - mr))
                    drawCircle(color = Color(0xFFFFEA00), radius = mr, center = Offset(mx, y1 - mr))
                }
            }
        }
    }

    private fun DrawScope.drawTrapezoid(
        x1: Float, y1: Float, w1: Float,
        x2: Float, y2: Float, w2: Float,
        color: Color
    ) {
        quadPath.reset()
        quadPath.moveTo(x1 - w1, y1)
        quadPath.lineTo(x1 + w1, y1)
        quadPath.lineTo(x2 + w2, y2)
        quadPath.lineTo(x2 - w2, y2)
        quadPath.close()
        drawPath(quadPath, color = color)
    }

    private fun DrawScope.drawRivalHyperCar(
        r: RivalCar,
        cx: Float,
        bottomY: Float,
        halfW: Float
    ) {
        val h = halfW * 0.68f
        val spinAngle = if (r.spinOutTimer > 0f) r.spinOutTimer * 540f else 0f

        rotate(spinAngle, Offset(cx, bottomY - h * 0.5f)) {
            // Ground shadow
            drawOval(
                color = Color(0x88000000),
                topLeft = Offset(cx - halfW * 1.05f, bottomY - h * 0.22f),
                size = Size(halfW * 2.1f, h * 0.35f)
            )
            // Rear hover wheels / pods
            drawRoundRect(
                color = Color(0xFF1A1F2B),
                topLeft = Offset(cx - halfW * 1.02f, bottomY - h * 0.62f),
                size = Size(halfW * 0.36f, h * 0.55f),
                cornerRadius = CornerRadius(halfW * 0.12f)
            )
            drawRoundRect(
                color = Color(0xFF1A1F2B),
                topLeft = Offset(cx + halfW * 0.66f, bottomY - h * 0.62f),
                size = Size(halfW * 0.36f, h * 0.55f),
                cornerRadius = CornerRadius(halfW * 0.12f)
            )
            // Main aerodynamic body
            carPath.reset()
            carPath.moveTo(cx - halfW * 0.85f, bottomY - h * 0.15f)
            carPath.lineTo(cx - halfW * 0.68f, bottomY - h * 0.85f)
            carPath.lineTo(cx + halfW * 0.68f, bottomY - h * 0.85f)
            carPath.lineTo(cx + halfW * 0.85f, bottomY - h * 0.15f)
            carPath.close()
            drawPath(carPath, color = r.primaryColor)
            drawPath(carPath, color = r.accentColor, style = Stroke(width = max(1.5f, halfW * 0.06f)))

            // Rear Spoiler
            drawRect(
                color = Color(0xFF101624),
                topLeft = Offset(cx - halfW * 0.88f, bottomY - h * 1.02f),
                size = Size(halfW * 1.76f, h * 0.16f)
            )

            // Twin glowing tail-lights & thrusters
            drawCircle(color = Color(0xFFFF1744), radius = halfW * 0.11f, center = Offset(cx - halfW * 0.45f, bottomY - h * 0.36f))
            drawCircle(color = Color(0xFFFF1744), radius = halfW * 0.11f, center = Offset(cx + halfW * 0.45f, bottomY - h * 0.36f))
            drawCircle(color = Color(0xFF00E5FF), radius = halfW * 0.09f, center = Offset(cx - halfW * 0.2f, bottomY - h * 0.24f))
            drawCircle(color = Color(0xFF00E5FF), radius = halfW * 0.09f, center = Offset(cx + halfW * 0.2f, bottomY - h * 0.24f))
        }
    }

    private fun DrawScope.drawWarpLines(engine: GalacticRacerEngine, w: Float, h: Float) {
        val items = engine.particlePool.items
        for (i in items.indices) {
            val p = items[i]
            if (!p.active) continue
            val sx = p.x * w
            val sy = p.y * h
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawLine(
                color = p.color.copy(alpha = alpha * 0.75f),
                start = Offset(sx, sy),
                end = Offset(sx + (sx - w * 0.5f) * 0.25f, sy + (sy - h * 0.42f) * 0.25f),
                strokeWidth = p.size,
                cap = StrokeCap.Round
            )
        }
    }

    private fun DrawScope.drawPlayerHyperCar(engine: GalacticRacerEngine, w: Float, h: Float) {
        val p = engine.player
        val paint = engine.currentCarPaint
        val cx = w * 0.5f
        val cy = h * 0.80f
        val halfW = w * 0.145f
        val carH = halfW * 0.72f
        val boosting = p.isNitroActive || p.turboPadTimer > 0f

        rotate(degrees = p.steerAngle, pivot = Offset(cx, cy)) {
            // Underglow shadow
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(paint.primary.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(cx, cy + carH * 0.25f),
                    radius = halfW * 1.45f
                ),
                topLeft = Offset(cx - halfW * 1.35f, cy - carH * 0.1f),
                size = Size(halfW * 2.7f, carH * 0.75f)
            )

            // Wide rear hover-tires / turbine pods
            drawRoundRect(
                color = Color(0xFF101520),
                topLeft = Offset(cx - halfW * 1.06f, cy - carH * 0.42f),
                size = Size(halfW * 0.38f, carH * 0.68f),
                cornerRadius = CornerRadius(halfW * 0.12f)
            )
            drawRoundRect(
                color = Color(0xFF101520),
                topLeft = Offset(cx + halfW * 0.68f, cy - carH * 0.42f),
                size = Size(halfW * 0.38f, carH * 0.68f),
                cornerRadius = CornerRadius(halfW * 0.12f)
            )
            // Glowing rim accents
            drawLine(paint.primary, Offset(cx - halfW * 0.88f, cy - carH * 0.32f), Offset(cx - halfW * 0.88f, cy + carH * 0.16f), strokeWidth = 3f)
            drawLine(paint.primary, Offset(cx + halfW * 0.88f, cy - carH * 0.32f), Offset(cx + halfW * 0.88f, cy + carH * 0.16f), strokeWidth = 3f)

            // Lower chassis
            carPath.reset()
            carPath.moveTo(cx - halfW * 0.92f, cy + carH * 0.24f)
            carPath.lineTo(cx - halfW * 0.76f, cy - carH * 0.56f)
            carPath.lineTo(cx + halfW * 0.76f, cy - carH * 0.56f)
            carPath.lineTo(cx + halfW * 0.92f, cy + carH * 0.24f)
            carPath.close()
            drawPath(
                carPath,
                brush = Brush.verticalGradient(listOf(paint.primary, paint.accent))
            )
            drawPath(carPath, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 2.5f))

            // Sculpted canopy / roof
            carPath.reset()
            carPath.moveTo(cx - halfW * 0.45f, cy - carH * 0.2f)
            carPath.lineTo(cx - halfW * 0.32f, cy - carH * 0.72f)
            carPath.lineTo(cx + halfW * 0.32f, cy - carH * 0.72f)
            carPath.lineTo(cx + halfW * 0.45f, cy - carH * 0.2f)
            carPath.close()
            drawPath(carPath, color = Color(0xFF0B1626))
            drawPath(carPath, color = paint.primary, style = Stroke(width = 2f))

            // Aggressive GT Rear Spoiler Wing
            drawRoundRect(
                color = Color(0xFF0E131E),
                topLeft = Offset(cx - halfW * 0.98f, cy - carH * 0.84f),
                size = Size(halfW * 1.96f, carH * 0.16f),
                cornerRadius = CornerRadius(4f)
            )
            drawLine(
                color = paint.primary,
                start = Offset(cx - halfW * 0.98f, cy - carH * 0.84f),
                end = Offset(cx + halfW * 0.98f, cy - carH * 0.84f),
                strokeWidth = 2.5f
            )

            // Twin glowing tail-lights
            drawRoundRect(
                color = Color(0xFFFF1744),
                topLeft = Offset(cx - halfW * 0.76f, cy - carH * 0.08f),
                size = Size(halfW * 0.32f, carH * 0.12f),
                cornerRadius = CornerRadius(3f)
            )
            drawRoundRect(
                color = Color(0xFFFF1744),
                topLeft = Offset(cx + halfW * 0.44f, cy - carH * 0.08f),
                size = Size(halfW * 0.32f, carH * 0.12f),
                cornerRadius = CornerRadius(3f)
            )

            // Twin Nitro Exhaust Flames
            val flameLen = carH * (if (boosting) 0.95f else 0.42f) +
                sin(p.exhaustPhase) * (carH * 0.14f)
            val flameCol = if (p.turboPadTimer > 0f) Color(0xFF00FFAA) else Color(0xFF00E5FF)
            for (side in -1..1 step 2) {
                val ex = cx + side * halfW * 0.24f
                val ey = cy + carH * 0.22f
                flamePath.reset()
                flamePath.moveTo(ex - halfW * 0.1f, ey)
                flamePath.lineTo(ex + halfW * 0.1f, ey)
                flamePath.lineTo(ex, ey + flameLen)
                flamePath.close()
                drawPath(flamePath, color = flameCol.copy(alpha = 0.9f))
                drawCircle(color = Color.White, radius = halfW * 0.06f, center = Offset(ex, ey + 4f))
            }

            // Active Energy Shield Dome
            if (p.shieldTimer > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1100E5FF), Color(0x5500FFFF)),
                        center = Offset(cx, cy - carH * 0.2f),
                        radius = halfW * 1.32f
                    ),
                    radius = halfW * 1.32f,
                    center = Offset(cx, cy - carH * 0.2f)
                )
                drawCircle(
                    color = Color(0xFF00FFFF),
                    radius = halfW * 1.32f,
                    center = Offset(cx, cy - carH * 0.2f),
                    style = Stroke(width = 3.5f)
                )
            }
        }
    }
}
