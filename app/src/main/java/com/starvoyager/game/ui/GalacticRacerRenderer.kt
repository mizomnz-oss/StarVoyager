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
import com.starvoyager.game.game.ObstacleType
import com.starvoyager.game.game.RivalRunner
import com.starvoyager.game.game.TrackTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pseudo-3D scanline/segment road renderer for Galactic Runner:
 * draws curving, hilly neon space tracks, jump/slide obstacles,
 * animated human rival runners, and the player's articulated cyber-sprinter.
 */
class GalacticRacerRenderer {
    private val quadPath = Path()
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

            // 2. Stars & Planets
            val curSeg = engine.segmentAt(engine.player.trackZ)
            val skyParallax = -curSeg.curve * 40f
            drawSkyStars(engine, skyParallax, w, h)
            drawSkyPlanets(engine, skyParallax, w, h)

            // 3. Project 3D curved & hilly road segments
            projectRoad(engine, w, h)

            // 4. Draw Track, Obstacles, Boost Pads, Gates & Rival Runners
            drawProjectedWorld(engine, theme, w, h)

            // 5. Warp Speed Lines when Sprinting / Turbo active
            if (engine.gameState == GameState.PLAYING &&
                (engine.player.isSprinting || engine.player.turboPadTimer > 0f)
            ) {
                drawWarpLines(engine, w, h)
            }

            // 6. Player Human Running Character (rear-3/4 view)
            if (engine.gameState != GameState.RACE_FINISH) {
                drawPlayerHumanRunner(engine, w, h)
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

            // 2. Neon Rumble Curbs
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

            // 6. Turbo Boost Pad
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

            // 7. Credit / Energy Pickup Orb
            if (seg.hasPickup && !seg.pickupTaken) {
                val ox = x1 + seg.pickupLane * w1
                val or = max(4f, w1 * 0.085f)
                val oy = y1 - or * 1.4f
                drawCircle(color = Color(0x55FFD54F), radius = or * 1.7f, center = Offset(ox, oy))
                drawCircle(color = Color(0xFFFFD54F), radius = or, center = Offset(ox, oy))
                drawCircle(color = Color.White, radius = or * 0.45f, center = Offset(ox, oy))
            }

            // 8. Jump / Slide / Dodge Obstacles
            val obs = seg.obstacleType
            if (obs != null && !seg.obstacleHit) {
                when (obs) {
                    ObstacleType.LOW_HURDLE -> {
                        val barH = max(4f, w1 * 0.14f)
                        drawRect(
                            color = Color(0xCCFF6D00),
                            topLeft = Offset(x1 - w1 * 0.92f, y1 - barH),
                            size = Size(w1 * 1.84f, barH)
                        )
                        drawLine(
                            color = Color(0xFFFFEA00),
                            start = Offset(x1 - w1 * 0.92f, y1 - barH),
                            end = Offset(x1 + w1 * 0.92f, y1 - barH),
                            strokeWidth = max(2f, w1 * 0.03f)
                        )
                    }
                    ObstacleType.HIGH_LASER -> {
                        val beamY = y1 - w1 * 0.36f
                        val postH = w1 * 0.56f
                        drawRect(
                            color = Color(0xFF37474F),
                            topLeft = Offset(x1 - w1 * 0.98f, y1 - postH),
                            size = Size(max(3f, w1 * 0.06f), postH)
                        )
                        drawRect(
                            color = Color(0xFF37474F),
                            topLeft = Offset(x1 + w1 * 0.92f, y1 - postH),
                            size = Size(max(3f, w1 * 0.06f), postH)
                        )
                        drawRect(
                            color = Color(0xCCFF1744),
                            topLeft = Offset(x1 - w1 * 0.94f, beamY),
                            size = Size(w1 * 1.88f, max(4f, w1 * 0.11f))
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(x1 - w1 * 0.94f, beamY + w1 * 0.05f),
                            end = Offset(x1 + w1 * 0.94f, beamY + w1 * 0.05f),
                            strokeWidth = max(1.5f, w1 * 0.025f)
                        )
                    }
                    ObstacleType.FULL_BLOCKADE -> {
                        val bx = x1 + seg.obstacleLane * w1
                        val bw = w1 * 0.52f
                        val bh = w1 * 0.44f
                        drawRoundRect(
                            color = Color(0xDDAA00FF),
                            topLeft = Offset(bx - bw * 0.5f, y1 - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(max(2f, bw * 0.08f))
                        )
                        drawRoundRect(
                            color = Color(0xFFFF80AB),
                            topLeft = Offset(bx - bw * 0.5f, y1 - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(max(2f, bw * 0.08f)),
                            style = Stroke(width = max(1.5f, w1 * 0.025f))
                        )
                    }
                }
            }

            // 9. Overhead Neon Arch Gate
            if (seg.hasGate) {
                val gateH = w1 * 0.85f
                val postW = max(3f, w1 * 0.06f)
                drawRect(color = theme.railColor.copy(alpha = 0.75f), topLeft = Offset(x1 - w1 * 1.08f, y1 - gateH), size = Size(postW, gateH))
                drawRect(color = theme.railColor.copy(alpha = 0.75f), topLeft = Offset(x1 + w1 * 1.08f - postW, y1 - gateH), size = Size(postW, gateH))
                drawLine(color = Color.White.copy(alpha = 0.85f), start = Offset(x1 - w1 * 1.08f, y1 - gateH), end = Offset(x1 + w1 * 1.08f, y1 - gateH), strokeWidth = max(2f, w1 * 0.045f))
            }

            // 10. Rival Human Runners
            val sliceStartZ = ((baseZ / segLen).toInt() + (n - 1)) * segLen
            val sliceEndZ = sliceStartZ + segLen
            val rivals = engine.rivalPool.items
            for (ri in rivals.indices) {
                val r = rivals[ri]
                if (!r.active) continue
                if (r.trackZ in sliceStartZ..sliceEndZ) {
                    val rx = x1 + r.laneX * w1
                    val runnerH = w1 * 0.42f
                    if (runnerH > 5f) {
                        drawRivalHumanRunner(r, rx, y1, runnerH)
                    }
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

    private fun DrawScope.drawRivalHumanRunner(
        r: RivalRunner,
        cx: Float,
        groundY: Float,
        height: Float
    ) {
        val spin = if (r.stumbleTimer > 0f) r.stumbleTimer * 420f else 0f
        rotate(spin, Offset(cx, groundY - height * 0.5f)) {
            drawHumanCharacter(
                cx = cx,
                groundY = groundY,
                height = height,
                runPhase = r.runPhase,
                jumpOffsetPx = 0f,
                isSliding = false,
                leanAngle = 0f,
                primary = r.primaryColor,
                accent = r.accentColor,
                isSprinting = false,
                shieldActive = false
            )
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

    private fun DrawScope.drawPlayerHumanRunner(engine: GalacticRacerEngine, w: Float, h: Float) {
        val p = engine.player
        val suit = engine.currentSuitStyle
        val cx = w * 0.5f
        val groundY = h * 0.84f
        val height = h * 0.19f
        val jumpPx = p.jumpY * (h * 0.12f)
        val sprinting = p.isSprinting || p.turboPadTimer > 0f

        drawHumanCharacter(
            cx = cx,
            groundY = groundY,
            height = height,
            runPhase = p.runPhase,
            jumpOffsetPx = jumpPx,
            isSliding = p.slideTimer > 0f,
            leanAngle = p.leanAngle,
            primary = suit.primary,
            accent = suit.accent,
            isSprinting = sprinting,
            shieldActive = p.shieldTimer > 0f
        )
    }

    /**
     * Procedural 60fps articulated 3D-feel human sprinter (rear-3/4 view):
     * helmet/visor, exo-suit torso, pumping arms, striding legs, jump tuck, and low slide.
     */
    private fun DrawScope.drawHumanCharacter(
        cx: Float,
        groundY: Float,
        height: Float,
        runPhase: Float,
        jumpOffsetPx: Float,
        isSliding: Boolean,
        leanAngle: Float,
        primary: Color,
        accent: Color,
        isSprinting: Boolean,
        shieldActive: Boolean
    ) {
        val shadowScale = (1f - (jumpOffsetPx / (height * 1.4f))).coerceIn(0.35f, 1f)
        // Ground shadow
        drawOval(
            color = Color(0x88000000),
            topLeft = Offset(cx - height * 0.34f * shadowScale, groundY - height * 0.06f),
            size = Size(height * 0.68f * shadowScale, height * 0.14f * shadowScale)
        )

        val charBaseY = groundY - jumpOffsetPx
        val stride = sin(runPhase)
        val bob = if (isSliding || jumpOffsetPx > 2f) 0f else abs(cos(runPhase)) * height * 0.045f
        val effectiveLean = if (isSliding) leanAngle * 0.4f else leanAngle

        rotate(degrees = effectiveLean, pivot = Offset(cx, charBaseY - height * 0.45f)) {
            if (isSliding) {
                // Low aerodynamic slide pose
                val slideY = charBaseY - height * 0.22f
                // Legs stretched forward/side
                drawLine(Color(0xFF1A2234), Offset(cx, slideY), Offset(cx + height * 0.32f, charBaseY - height * 0.06f), strokeWidth = max(4f, height * 0.12f), cap = StrokeCap.Round)
                drawLine(primary, Offset(cx - height * 0.06f, slideY), Offset(cx + height * 0.18f, charBaseY - height * 0.04f), strokeWidth = max(3f, height * 0.09f), cap = StrokeCap.Round)
                // Torso tilted back
                drawLine(accent, Offset(cx, slideY), Offset(cx - height * 0.22f, slideY - height * 0.22f), strokeWidth = max(6f, height * 0.19f), cap = StrokeCap.Round)
                // Head/Helmet
                drawCircle(color = Color(0xFFE0F7FA), radius = height * 0.12f, center = Offset(cx - height * 0.25f, slideY - height * 0.30f))
                drawCircle(color = primary, radius = height * 0.12f, center = Offset(cx - height * 0.25f, slideY - height * 0.30f), style = Stroke(width = 2.5f))
                // Slide sparks
                drawCircle(color = primary.copy(alpha = 0.7f), radius = height * 0.08f, center = Offset(cx + height * 0.28f, charBaseY - height * 0.04f))
                return@rotate
            }

            val hipY = charBaseY - height * 0.42f - bob
            val shoulderY = charBaseY - height * 0.74f - bob
            val headY = charBaseY - height * 0.89f - bob
            val limbW = max(3.5f, height * 0.105f)

            // Sprint energy aura
            if (isSprinting) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(cx, hipY),
                        radius = height * 0.65f
                    ),
                    radius = height * 0.65f,
                    center = Offset(cx, hipY)
                )
            }

            // Left & Right Legs (alternating stride + knee bend)
            val leftLegSwing = if (jumpOffsetPx > 4f) 0.55f else stride
            val rightLegSwing = if (jumpOffsetPx > 4f) -0.45f else -stride

            drawLeg(cx - height * 0.09f, hipY, height * 0.40f, leftLegSwing, limbW, primary, isSprinting)
            drawLeg(cx + height * 0.09f, hipY, height * 0.40f, rightLegSwing, limbW, primary, isSprinting)

            // Left & Right Arms (opposite to legs)
            drawArm(cx - height * 0.17f, shoulderY, height * 0.30f, -leftLegSwing, limbW * 0.82f, accent)
            drawArm(cx + height * 0.17f, shoulderY, height * 0.30f, -rightLegSwing, limbW * 0.82f, accent)

            // Torso (Exo-suit jacket)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(primary, accent)),
                topLeft = Offset(cx - height * 0.15f, shoulderY - height * 0.03f),
                size = Size(height * 0.30f, hipY - shoulderY + height * 0.08f),
                cornerRadius = CornerRadius(height * 0.08f)
            )
            // Glowing spine core on back of suit
            drawLine(
                color = Color.White.copy(alpha = 0.9f),
                start = Offset(cx, shoulderY + height * 0.04f),
                end = Offset(cx, hipY - height * 0.04f),
                strokeWidth = max(2f, height * 0.04f),
                cap = StrokeCap.Round
            )

            // Helmet & Visor
            drawCircle(color = Color(0xFF101828), radius = height * 0.115f, center = Offset(cx, headY))
            drawCircle(color = primary, radius = height * 0.115f, center = Offset(cx, headY), style = Stroke(width = max(1.5f, height * 0.025f)))
            // Glowing visor strip
            drawLine(
                color = Color(0xFF00FFFF),
                start = Offset(cx - height * 0.08f, headY - height * 0.02f),
                end = Offset(cx + height * 0.08f, headY - height * 0.02f),
                strokeWidth = max(2f, height * 0.035f),
                cap = StrokeCap.Round
            )

            // Active Shield Dome
            if (shieldActive) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1100E5FF), Color(0x5500FFFF)),
                        center = Offset(cx, hipY),
                        radius = height * 0.65f
                    ),
                    radius = height * 0.65f,
                    center = Offset(cx, hipY)
                )
                drawCircle(
                    color = Color(0xFF00FFFF),
                    radius = height * 0.65f,
                    center = Offset(cx, hipY),
                    style = Stroke(width = 3f)
                )
            }
        }
    }

    private fun DrawScope.drawLeg(
        hipX: Float,
        hipY: Float,
        legLen: Float,
        swing: Float,
        strokeW: Float,
        shoeGlow: Color,
        isSprinting: Boolean
    ) {
        val kneeX = hipX + swing * legLen * 0.16f
        val kneeY = hipY + legLen * (0.52f - abs(swing) * 0.14f)
        val footX = kneeX - swing * legLen * 0.12f
        val footY = kneeY + legLen * (0.48f - max(0f, swing) * 0.22f)

        // Thigh
        drawLine(Color(0xFF1A2234), Offset(hipX, hipY), Offset(kneeX, kneeY), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Shin
        drawLine(Color(0xFF263248), Offset(kneeX, kneeY), Offset(footX, footY), strokeWidth = strokeW * 0.88f, cap = StrokeCap.Round)
        // Neon Jet-Boot / Sneaker
        drawCircle(color = shoeGlow, radius = strokeW * 0.62f, center = Offset(footX, footY))
        if (isSprinting && swing < -0.2f) {
            drawCircle(color = Color.White.copy(alpha = 0.7f), radius = strokeW * 0.45f, center = Offset(footX, footY + 3f))
        }
    }

    private fun DrawScope.drawArm(
        shoulderX: Float,
        shoulderY: Float,
        armLen: Float,
        swing: Float,
        strokeW: Float,
        sleeveColor: Color
    ) {
        val elbowX = shoulderX + (if (shoulderX < 0) -1f else 1f) * armLen * 0.14f + swing * armLen * 0.22f
        val elbowY = shoulderY + armLen * 0.55f
        val handX = elbowX + swing * armLen * 0.18f
        val handY = elbowY + armLen * (0.38f - max(0f, swing) * 0.18f)

        drawLine(sleeveColor, Offset(shoulderX, shoulderY), Offset(elbowX, elbowY), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color(0xFFE0F7FA), Offset(elbowX, elbowY), Offset(handX, handY), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
    }
}
