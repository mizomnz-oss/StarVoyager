package com.starvoyager.game

import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.starvoyager.game.audio.SoundEngine
import com.starvoyager.game.data.HighScoreManager
import com.starvoyager.game.game.GameState
import com.starvoyager.game.game.StarVoyagerEngine
import com.starvoyager.game.ui.GameCanvasRenderer
import com.starvoyager.game.ui.GameOverOverlay
import com.starvoyager.game.ui.HangarOverlay
import com.starvoyager.game.ui.PauseOverlay
import com.starvoyager.game.ui.PlayingHud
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
            StarVoyagerScreen(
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
fun StarVoyagerScreen(
    soundEngine: SoundEngine,
    highScoreManager: HighScoreManager
) {
    val context = LocalContext.current
    val shipBitmap = remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.valkyrie_ship).asImageBitmap()
    }
    val engine = remember { StarVoyagerEngine(soundEngine, highScoreManager) }
    val renderer = remember(shipBitmap) { GameCanvasRenderer(shipBitmap) }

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
                        val dxNorm = (dragAmount.x / size.width) * 0.56f
                        val dyNorm = (dragAmount.y / size.width) * 0.56f
                        engine.movePlayerByScreenDelta(dxNorm, dyNorm)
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
            GameState.HANGAR -> HangarOverlay(engine)
            GameState.PLAYING -> PlayingHud(engine)
            GameState.PAUSED -> {
                PlayingHud(engine)
                PauseOverlay(engine)
            }
            GameState.GAME_OVER -> GameOverOverlay(engine)
        }
    }
}
