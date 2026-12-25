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
import com.starvoyager.game.game.GalacticRacerEngine
import com.starvoyager.game.game.SuitStyle
import com.starvoyager.game.game.TrackTheme

@Composable
fun RacingHud(engine: GalacticRacerEngine) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        // Top Runner HUD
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
                Column(
                    modifier = Modifier
                        .background(Color(0x99060E1E), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "POS ${engine.currentRank} / 12",
                        color = Color(0xFFFFD54F),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "LAP ${engine.currentLap} / ${GalacticRacerEngine.TOTAL_LAPS}",
                        color = Color(0xFF00E5FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color(0x99060E1E), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${engine.displaySpeed} KM/H",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = formatRaceTime(engine.raceTimeMs),
                        color = Color(0xFFB0BEC5),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val sprintRatio = (engine.hudSprint / engine.hudMaxSprint.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .width(90.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(sprintRatio)
                                .height(6.dp)
                                .background(Color(0xFF00E5FF))
                        )
                    }
                }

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

            engine.bannerText?.let { banner ->
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .background(Color(0xBB06182E), RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = banner,
                        color = Color(0xFFE0F7FA),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // Bottom Left: LEFT / RIGHT Steering + SHIELD
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 10.dp)
        ) {
            val shieldLabel = when {
                engine.hudShieldActive -> "SHIELD ON"
                engine.hudShieldReady -> "SHIELD"
                else -> "${engine.hudShieldCooldown.toInt() + 1}s"
            }
            val shieldColor = when {
                engine.hudShieldActive -> Color(0xFF00FFFF)
                engine.hudShieldReady -> Color(0xFF00BFA5)
                else -> Color(0xFF455A64)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(shieldColor.copy(alpha = 0.45f))
                    .border(1.5.dp, shieldColor, RoundedCornerShape(19.dp))
                    .clickable(enabled = engine.hudShieldReady) { engine.activateShield() }
                    .padding(horizontal = 14.dp)
            ) {
                Text(text = shieldLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HoldActionButton(
                    label = "◀",
                    baseColor = Color(0xFF1565C0),
                    activeColor = Color(0xFF00E5FF),
                    sizeDp = 70,
                    onPressChanged = { pressed -> engine.isSteerLeft = pressed }
                )
                HoldActionButton(
                    label = "▶",
                    baseColor = Color(0xFF1565C0),
                    activeColor = Color(0xFF00E5FF),
                    sizeDp = 70,
                    onPressChanged = { pressed -> engine.isSteerRight = pressed }
                )
            }
        }

        // Bottom Right: JUMP, SLIDE, SPRINT
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0x88FF6D00))
                        .border(2.dp, Color(0xFFFFAB00), CircleShape)
                        .clickable { engine.slide() }
                ) {
                    Text(text = "SLIDE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0x8800BFA5))
                        .border(2.dp, Color(0xFF00FFAA), CircleShape)
                        .clickable { engine.jump() }
                ) {
                    Text(text = "JUMP", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            HoldActionButton(
                label = "SPRINT",
                baseColor = Color(0xFF0091EA),
                activeColor = Color(0xFF00FFAA),
                sizeDp = 74,
                onPressChanged = { pressed -> engine.isSprintInput = pressed }
            )
        }
    }
}

@Composable
fun CountdownOverlay(engine: GalacticRacerEngine) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Text(
            text = engine.countdownText,
            color = if (engine.countdownText == "RUN!") Color(0xFF00FFAA) else Color(0xFFFFD54F),
            fontSize = 72.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp
        )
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
                        (if (pressed) activeColor else baseColor).copy(alpha = 0.7f),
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
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun StartOverlay(engine: GalacticRacerEngine) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x6602040A))
            .padding(22.dp)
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
                    text = "${engine.totalCredits} CR • WINS: ${engine.totalWins}",
                    color = Color(0xFFFFD54F),
                    fontSize = 12.sp,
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
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color(0xFF00E5FF), CircleShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.valkyrie_logo),
                    contentDescription = "Galactic Runner Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "GALACTIC RUNNER",
                color = Color(0xFF00E5FF),
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.5.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "3D CYBER-SPACE SPRINT",
                color = Color(0xFFFFAB00),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "SELECT CIRCUIT", color = Color(0xFFB0BEC5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TrackTheme.entries.forEachIndexed { idx, theme ->
                    val selected = idx == engine.selectedTrackIndex
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) theme.railColor.copy(alpha = 0.28f) else Color(0xAA081224))
                            .border(1.5.dp, if (selected) theme.railColor else Color(0x44FFFFFF), RoundedCornerShape(10.dp))
                            .clickable { engine.selectTrack(idx) }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = theme.title.replace(" ", "\n"),
                            color = if (selected) Color.White else Color(0xFFB0BEC5),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { engine.startRace() },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color(0xFF030A14)),
                modifier = Modifier.width(230.dp).height(52.dp)
            ) {
                Text(text = "START RUN", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { engine.openLocker() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A2744), contentColor = Color(0xFFFFD54F)),
                modifier = Modifier
                    .width(230.dp)
                    .height(46.dp)
                    .border(1.dp, Color(0xAAFFD54F), RoundedCornerShape(24.dp))
            ) {
                Text(text = "RUNNER LOCKER & SUITS", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LockerOverlay(engine: GalacticRacerEngine) {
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
                Text(text = "RUNNER LOCKER", color = Color(0xFF00E5FF), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(text = "${engine.totalCredits} CR", color = Color(0xFFFFD54F), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "SELECT EXO-SUIT", color = Color(0xFFB0BEC5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SuitStyle.entries.forEachIndexed { idx, suit ->
                    val selected = idx == engine.selectedSuitIndex
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(suit.primary.copy(alpha = if (selected) 0.45f else 0.16f))
                            .border(2.dp, if (selected) Color.White else suit.primary, RoundedCornerShape(10.dp))
                            .clickable { engine.selectSuit(idx) }
                    ) {
                        Text(
                            text = suit.label.split(" ").last(),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            UpgradeRow("SPRINT SPEED", "Faster running pace", engine.speedLevel, engine.upgradeCost(engine.speedLevel), engine.totalCredits) { engine.upgradeSpeed() }
            UpgradeRow("AGILITY & JUMP", "Higher jumps & sharper turns", engine.agilityLevel, engine.upgradeCost(engine.agilityLevel), engine.totalCredits) { engine.upgradeAgility() }
            UpgradeRow("SPRINT STAMINA", "Longer turbo sprint & regen", engine.sprintLevel, engine.upgradeCost(engine.sprintLevel), engine.totalCredits) { engine.upgradeSprint() }
            UpgradeRow("ENERGY SHIELD", "Longer shield & cooldown", engine.armorLevel, engine.upgradeCost(engine.armorLevel), engine.totalCredits) { engine.upgradeArmor() }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = { engine.closeLocker() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(48.dp)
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
            Text(text = if (isMax) "MAX" else "$cost CR", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun PauseOverlay(engine: GalacticRacerEngine) {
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
            Text(text = "RUN PAUSED", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = { engine.resumeGame() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("RESUME", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.startRace() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("RESTART RUN", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.toggleMute() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text(if (engine.isMuted) "SOUND: OFF" else "SOUND: ON", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { engine.returnToStart() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("MAIN MENU", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun RaceFinishOverlay(engine: GalacticRacerEngine) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB040814))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0C162C), RoundedCornerShape(18.dp))
                .border(1.5.dp, Color(0xFF00E5FF), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            val rankSuffix = when (engine.currentRank) {
                1 -> "1ST PLACE!"
                2 -> "2ND PLACE!"
                3 -> "3RD PLACE!"
                else -> "${engine.currentRank}TH PLACE"
            }
            Text(
                text = rankSuffix,
                color = if (engine.currentRank <= 3) Color(0xFFFFD54F) else Color(0xFF00E5FF),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )

            if (engine.isNewRecord) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "NEW TRACK RECORD!", color = Color(0xFF00FFAA), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(18.dp))

            StatRow("CIRCUIT", engine.currentTrackTheme.title, Color.White)
            StatRow("RUN TIME", formatRaceTime(engine.raceTimeMs), Color(0xFF80DEEA))
            StatRow("CREDITS EARNED", "+${engine.earnedCredits} CR", Color(0xFFFFD54F))
            StatRow("TOTAL CREDITS", "${engine.totalCredits} CR", Color(0xFF69F0AE))

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { engine.startRace() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color(0xFF040810)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("RUN AGAIN", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { engine.openLocker() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A2744), contentColor = Color(0xFFFFD54F)),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("RUNNER LOCKER", fontWeight = FontWeight.Bold)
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
        Text(text = value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private fun formatRaceTime(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val tenths = (ms % 1000) / 100
    return String.format("%02d:%02d.%d", min, sec, tenths)
}
