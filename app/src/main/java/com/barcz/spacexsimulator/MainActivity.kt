package com.barcz.spacexsimulator

import android.content.Context
import android.graphics.Canvas
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SpaceXGameApp()
        }
    }
}

@Composable
fun SpaceXGameApp() {
    val context = LocalContext.current
    var gameState by remember { mutableStateOf(GameEngine.GameState.MENU) }
    var score by remember { mutableStateOf(0) }
    var triggerTick by remember { mutableStateOf(0) }

    // The game view holds engine, renderer, puppet, babbler
    val gameViewRef = remember { mutableStateOf<GameView?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0a0a1a))) {
        AndroidView(
            factory = { ctx ->
                GameView(ctx).also { gv ->
                    gv.onGameOver = { state, finalScore ->
                        gameState = state
                        score = finalScore
                    }
                    gameViewRef.value = gv
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Overlay screens
        when (gameState) {
            GameEngine.GameState.MENU -> {
                MenuOverlay(onStart = {
                    gameViewRef.value?.startGame()
                    gameState = GameEngine.GameState.PLAYING
                })
            }
            GameEngine.GameState.WON -> {
                GameOverOverlay(
                    title = "🎉 MARS REACHED!",
                    subtitle = "Score: $score",
                    isWin = true,
                    onRestart = {
                        gameViewRef.value?.startGame()
                        gameState = GameEngine.GameState.PLAYING
                    }
                )
            }
            GameEngine.GameState.LOST_CRASH -> {
                GameOverOverlay(
                    title = "💥 CRASHED!",
                    subtitle = "Rapid unscheduled disassembly. Score: $score",
                    isWin = false,
                    onRestart = {
                        gameViewRef.value?.startGame()
                        gameState = GameEngine.GameState.PLAYING
                    }
                )
            }
            GameEngine.GameState.LOST_FUEL -> {
                GameOverOverlay(
                    title = "⛽ OUT OF FUEL!",
                    subtitle = "Mars is patient. Score: $score",
                    isWin = false,
                    onRestart = {
                        gameViewRef.value?.startGame()
                        gameState = GameEngine.GameState.PLAYING
                    }
                )
            }
            else -> {}
        }
    }
}

@Composable
fun MenuOverlay(onStart: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = "🚀 SPACEX SIMULATOR",
                fontSize = 48.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = "Featuring Elon Musk Puppet",
                fontSize = 20.sp,
                color = Color(0xFFFF5722),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Steer your rocket across the asteroid field to Mars!\n" +
                       "Drag anywhere on screen to thrust in that direction.\n" +
                       "Collect ⛽ fuel pods. Avoid asteroids.\n" +
                       "Listen for Elon's wisdom.",
                fontSize = 16.sp,
                color = Color(0xAAFFFFFF),
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(width = 240.dp, height = 56.dp)
            ) {
                Text("LAUNCH TO MARS", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    title: String,
    subtitle: String,
    isWin: Boolean,
    onRestart: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                color = if (isWin) Color(0xFF4CAF50) else Color(0xFFEF5350)
            )
            Text(
                text = subtitle,
                fontSize = 18.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(width = 240.dp, height = 56.dp)
            ) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
