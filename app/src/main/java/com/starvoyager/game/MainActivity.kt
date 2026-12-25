package com.starvoyager.game

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.starvoyager.game.audio.SoundEngine
import com.starvoyager.game.data.HighScoreManager
import com.starvoyager.game.game.GalacticRacerEngine
import com.starvoyager.game.game.GameState
import com.starvoyager.game.ui.CountdownOverlay
import com.starvoyager.game.ui.GalacticRacerRenderer
import com.starvoyager.game.ui.LockerOverlay
import com.starvoyager.game.ui.PauseOverlay
import com.starvoyager.game.ui.RaceFinishOverlay
import com.starvoyager.game.ui.RacingHud
import com.starvoyager.game.ui.StartOverlay

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var highScoreManager: HighScoreManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        soundEngine = SoundEngine(applicationContext)
        highScoreManager = HighScoreManager(applicationContext)

        setContent {
            GalacticRunnerScreen(
                soundEngine = soundEngine,
                highScoreManager = highScoreManager
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        soundEngine.release()
    }
}

@Composable
fun GalacticRunnerScreen(
    soundEngine: SoundEngine,
    highScoreManager: HighScoreManager
) {
    val engine = remember { GalacticRacerEngine(soundEngine, highScoreManager) }
    val renderer = remember { GalacticRacerRenderer() }

    LaunchedEffect(Unit) {
        var lastFrameMs = withFrameMillis { it }
        while (true) {
            withFrameMillis { nowMs ->
                val dt = (nowMs - lastFrameMs) / 1000f
                lastFrameMs = nowMs
                engine.update(dt)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        engine.dragSteerDelta += (dragAmount.x / size.width) * 14f
                        if (dragAmount.y < -28f) {
                            engine.jump()
                        } else if (dragAmount.y > 28f) {
                            engine.slide()
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = engine.frameTick
            with(renderer) {
                render(engine)
            }
        }

        when (engine.gameState) {
            GameState.START -> StartOverlay(engine)
            GameState.LOCKER -> LockerOverlay(engine)
            GameState.COUNTDOWN -> {
                RacingHud(engine)
                CountdownOverlay(engine)
            }
            GameState.PLAYING -> RacingHud(engine)
            GameState.PAUSED -> {
                RacingHud(engine)
                PauseOverlay(engine)
            }
            GameState.RACE_FINISH -> RaceFinishOverlay(engine)
        }
    }
}
