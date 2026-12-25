package com.starvoyager.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starvoyager.game.R
import com.starvoyager.game.game.StarVoyagerEngine
import com.starvoyager.game.game.WeaponType

@Composable
fun PlayingHud(engine: StarVoyagerEngine) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left: Hull, Shield, Weapon
                Column(
                    modifier = Modifier
                        .width(138.dp)
                        .background(Color(0x88081020), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "HULL ${engine.hudHealth.toInt()}%",
                        color = Color(0xFFE0F7FA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val hpRatio = (engine.hudHealth / 100f).coerceIn(0f, 1f)
                    val hpColor = when {
                        hpRatio > 0.55f -> Color(0xFF00E676)
                        hpRatio > 0.25f -> Color(0xFFFFAB00)
                        else -> Color(0xFFFF1744)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hpRatio)
                                .height(7.dp)
                                .background(hpColor)
                        )
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                    val shieldRatio = (engine.hudShield / engine.hudMaxShield.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    Text(
                        text = "SHIELD ${engine.hudShield.toInt()}",
                        color = Color(0xFF80DEEA),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0x33FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(shieldRatio)
                                .height(5.dp)
                                .background(Color(0xFF00E5FF))
                        )
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                    val weaponText = if (engine.hudWeaponType == WeaponType.SINGLE_LASER) {
                        engine.hudWeaponType.label
                    } else {
                        "${engine.hudWeaponType.label} (${engine.hudWeaponTimeLeft.toInt()}s)"
                    }
                    Text(
                        text = weaponText,
                        color = Color(0xFFFFD54F),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Center: Score, Planet, Speed, Credits
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color(0x88081020), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${engine.score}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = engine.currentPlanetName,
                        color = Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${engine.displaySpeed} km/s • +${engine.runCredits} CR",
                        color = Color(0xFFFFD54F),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Right: Mute + Pause buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallHudButton(
                        label = if (engine.isMuted) "MUTE" else "SFX",
                        accent = if (engine.isMuted) Color(0xFFFF5252) else Color(0xFF00E5FF),
                        onClick = { engine.toggleMute() }
                    )
                    SmallHudButton(
                        label = "II",
                        accent = Color.White,
                        onClick = { engine.pauseGame() }
                    )
                }
            }

            if (engine.bossActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xAA1A0414), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFFF1744), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = engine.bossName,
                        color = Color(0xFFFF80AB),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val bossRatio = (engine.bossHealth / engine.bossMaxHealth).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(bossRatio)
                                .height(8.dp)
                                .background(Color(0xFFFF1744))
                        )
                    }
                }
            }

            engine.planetBannerText?.let { banner ->
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .background(Color(0xAA06182E), RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = banner,
                        color = Color(0xFFE0F7FA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            engine.statusBannerText?.let { status ->
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .background(Color(0xAA102A1A), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF00E676), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = status,
                        color = Color(0xFF69F0AE),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom Left: BOOST + Active SHIELD buttons (Space Racing 3D style)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val boostRatio = (engine.hudBoostEnergy / engine.hudMaxBoostEnergy.coerceAtLeast(1f)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x44FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(boostRatio)
                            .height(7.dp)
                            .background(Color(0xFF00E5FF))
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                HoldActionButton(
                    label = "BOOST",
                    baseColor = Color(0xFF0091EA),
                    activeColor = Color(0xFF00E5FF),
                    sizeDp = 76,
                    onPressChanged = { pressed -> engine.isBoostInput = pressed }
                )
            }

            // Active Shield Button
            val shieldLabel = when {
                engine.hudActiveShield -> "ON"
                engine.hudShieldReady -> "SHIELD"
                else -> "${engine.hudShieldCooldown.toInt() + 1}s"
            }
            val shieldColor = when {
                engine.hudActiveShield -> Color(0xFF00FFFF)
                engine.hudShieldReady -> Color(0xFF00BFA5)
                else -> Color(0xFF455A64)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(shieldColor.copy(alpha = 0.45f))
                    .border(2.dp, shieldColor, CircleShape)
                    .clickable(enabled = engine.hudShieldReady) { engine.activateShield() }
            ) {
                Text(
                    text = shieldLabel,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Bottom Right: FIRE button (tap or hold auto-fire)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 10.dp)
        ) {
            HoldActionButton(
                label = "FIRE",
                baseColor = Color(0xFFD50000),
                activeColor = Color(0xFFFF5252),
                sizeDp = 88,
                onPressChanged = { pressed -> engine.isFiringInput = pressed }
            )
        }
    }
}

@Composable
private fun SmallHudButton(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xAA081020),
            contentColor = accent
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
            .height(38.dp)
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
    ) {
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    baseColor: Color,
    activeColor: Color,
    sizeDp: Int,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (pressed) activeColor else baseColor).copy(alpha = 0.65f),
                        Color(0x88040812)
                    )
                )
            )
            .border(
                width = if (pressed) 3.dp else 2.dp,
                color = if (pressed) Color.White else activeColor,
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun StartOverlay(engine: StarVoyagerEngine) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x5502040A))
            .padding(24.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .background(Color(0xAA081224), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0x66FFD54F), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${engine.totalCredits} CR",
                    color = Color(0xFFFFD54F),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            SmallHudButton(
                label = if (engine.isMuted) "MUTE" else "SFX ON",
                accent = if (engine.isMuted) Color(0xFFFF5252) else Color(0xFF00E5FF),
                onClick = { engine.toggleMute() }
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            // Valkyrie-4 Logo Badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(142.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color(0xFF00E5FF), CircleShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.valkyrie_logo),
                    contentDescription = "Star Voyager Valkyrie-4 Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "STAR VOYAGER",
                color = Color(0xFF00E5FF),
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "VALKYRIE-4 • SPACE RACE & COMBAT",
                color = Color(0xFFFFAB00),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA081224), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "HIGH SCORE: ${engine.highScore}",
                    color = Color(0xFFFFD54F),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Drag to steer • Hit Turbo Pads & Warp Gates\nHold FIRE to shoot • BOOST & SHIELD buttons",
                    color = Color(0xFFCFD8DC),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { engine.startNewGame() },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00E5FF),
                    contentColor = Color(0xFF030A14)
                ),
                modifier = Modifier
                    .width(220.dp)
                    .height(52.dp)
            ) {
                Text(
                    text = "PLAY",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { engine.openHangar() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1A2744),
                    contentColor = Color(0xFFFFD54F)
                ),
                modifier = Modifier
                    .width(220.dp)
                    .height(46.dp)
                    .border(1.dp, Color(0xAAFFD54F), RoundedCornerShape(24.dp))
            ) {
                Text(
                    text = "HANGAR & UPGRADES",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun HangarOverlay(engine: StarVoyagerEngine) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD040814))
            .padding(20.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "VALKYRIE-4 HANGAR",
                    color = Color(0xFF00E5FF),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${engine.totalCredits} CR",
                    color = Color(0xFFFFD54F),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Image(
                painter = painterResource(id = R.drawable.valkyrie_ship),
                contentDescription = "Valkyrie-4 Ship",
                modifier = Modifier.size(110.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            UpgradeRow(
                title = "ENGINE THRUST",
                subtitle = "Top speed & acceleration",
                level = engine.engineLevel,
                cost = engine.upgradeCost(engine.engineLevel),
                credits = engine.totalCredits,
                onUpgrade = { engine.upgradeEngine() }
            )
            UpgradeRow(
                title = "ENERGY SHIELD",
                subtitle = "Max shield & faster recharge",
                level = engine.shieldLevel,
                cost = engine.upgradeCost(engine.shieldLevel),
                credits = engine.totalCredits,
                onUpgrade = { engine.upgradeShield() }
            )
            UpgradeRow(
                title = "WEAPON CORE",
                subtitle = "Laser & missile damage",
                level = engine.weaponLevel,
                cost = engine.upgradeCost(engine.weaponLevel),
                credits = engine.totalCredits,
                onUpgrade = { engine.upgradeWeapon() }
            )
            UpgradeRow(
                title = "BOOST TANK",
                subtitle = "Boost capacity & regen",
                level = engine.boostLevel,
                cost = engine.upgradeCost(engine.boostLevel),
                credits = engine.totalCredits,
                onUpgrade = { engine.upgradeBoost() }
            )

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = { engine.closeHangar() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("BACK TO MENU", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun UpgradeRow(
    title: String,
    subtitle: String,
    level: Int,
    cost: Int,
    credits: Int,
    onUpgrade: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(Color(0xAA0C1830), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "$title (LV $level/5)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(text = subtitle, color = Color(0xFFB0BEC5), fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        val isMax = level >= 5
        val canAfford = credits >= cost && !isMax
        Button(
            onClick = onUpgrade,
            enabled = canAfford,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMax) Color(0xFF2E7D32) else Color(0xFFFFAB00),
                contentColor = Color.Black,
                disabledContainerColor = Color(0xFF37474F),
                disabledContentColor = Color(0xFFB0BEC5)
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.height(36.dp)
        ) {
            Text(
                text = if (isMax) "MAX" else "$cost CR",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun PauseOverlay(engine: StarVoyagerEngine) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA02040A))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0A1428), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                .padding(24.dp)
        ) {
            Text(
                text = "PAUSED",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = { engine.resumeGame() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("RESUME", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.startNewGame() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("RESTART", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.toggleMute() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text(if (engine.isMuted) "SOUND: OFF" else "SOUND: ON", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.returnToStart() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("MAIN MENU", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GameOverOverlay(engine: StarVoyagerEngine) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB050208))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE120A1E), RoundedCornerShape(18.dp))
                .border(1.dp, Color(0xFFFF5252), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            Text(
                text = "GAME OVER",
                color = Color(0xFFFF5252),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )

            if (engine.isNewHighScore) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "NEW HIGH SCORE!",
                    color = Color(0xFFFFD54F),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            StatRow("SCORE", "${engine.score}", Color.White)
            StatRow("HIGH SCORE", "${engine.highScore}", Color(0xFFFFD54F))
            StatRow("DISTANCE", "${engine.distanceKm} km", Color(0xFF80DEEA))
            StatRow("PLANETS CROSSED", "${engine.planetsCrossed}", Color(0xFF69F0AE))
            StatRow("CREDITS EARNED", "+${engine.runCredits} CR", Color(0xFFFFAB00))

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { engine.startNewGame() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color(0xFF040810)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("RESTART", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { engine.openHangar() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A2744), contentColor = Color(0xFFFFD54F)),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("HANGAR & UPGRADES", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { engine.returnToStart() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("MAIN MENU", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color(0xFFB0BEC5), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(text = value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}
