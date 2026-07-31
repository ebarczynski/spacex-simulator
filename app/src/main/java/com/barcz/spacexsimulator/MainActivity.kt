package com.barcz.spacexsimulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.barcz.spacexsimulator.engine3d.GameView3D
import kotlinx.coroutines.delay
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SpaceXGame3DApp()
        }
    }
}

@Composable
fun SpaceXGame3DApp() {
    var gameState by remember { mutableStateOf(0) } // 0=menu, 1=playing, 2=won, 3=crash, 4=fuel
    var score by remember { mutableStateOf(0) }
    var fuel by remember { mutableStateOf(100f) }
    var progress by remember { mutableStateOf(0f) }
    var isVoicePlaying by remember { mutableStateOf(false) }

    val gameViewRef = remember { mutableStateOf<GameView3D?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // 3D Game View
        AndroidView(
            factory = { ctx ->
                GameView3D(ctx).also { gv ->
                    gv.onGameOver = { state, finalScore ->
                        gameState = when (state) {
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.WON -> 2
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.LOST_CRASH -> 3
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.LOST_FUEL -> 4
                            else -> 1
                        }
                        score = finalScore
                    }
                    gv.onHudUpdate = { f, s, p ->
                        fuel = f; score = s; progress = p
                    }
                    gv.onVoicePlaying = { playing ->
                        isVoicePlaying = playing
                    }
                    gameViewRef.value = gv
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Elon Puppet Head overlay (bottom-left, Compose Canvas)
        if (gameState == 1 || gameState == 2 || gameState == 3 || gameState == 4) {
            ElonHeadOverlay(isTalking = isVoicePlaying)
        }

        // HUD overlay (during play)
        if (gameState == 1) {
            HudOverlay(fuel, score, progress)
        }

        // Menu screen
        if (gameState == 0) {
            MenuOverlay3D(onStart = {
                gameViewRef.value?.startGame()
                gameState = 1
            })
        }

        // Game over screens
        if (gameState == 2) {
            GameOverOverlay3D(
                title = "🎉 MARS REACHED!",
                subtitle = "Score: $score",
                isWin = true,
                onRestart = {
                    gameViewRef.value?.startGame()
                    gameState = 1
                }
            )
        }
        if (gameState == 3) {
            GameOverOverlay3D(
                title = "💥 CRASHED!",
                subtitle = "Rapid unscheduled disassembly.\nScore: $score",
                isWin = false,
                onRestart = {
                    gameViewRef.value?.startGame()
                    gameState = 1
                }
            )
        }
        if (gameState == 4) {
            GameOverOverlay3D(
                title = "⛽ OUT OF FUEL!",
                subtitle = "Mars will wait.\nScore: $score",
                isWin = false,
                onRestart = {
                    gameViewRef.value?.startGame()
                    gameState = 1
                }
            )
        }
    }
}

@Composable
fun ElonHeadOverlay(isTalking: Boolean) {
    // Animate the puppet mouth with an infinite transition
    val mouthAnim = rememberInfiniteTransition(label = "mouth")
    val mouthOpen by mouthAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(150, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouthOpen"
    )
    val headBob by mouthAnim.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "headBob"
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
    ) {
        val scale = size.minDimension / 600f
        val cx = size.width * 0.13f
        val cy = size.height * 0.75f + (if (isTalking) headBob else 0f)
        drawIntoCanvas {
            drawElonPuppet(it.nativeCanvas, cx, cy, scale * 1.5f, isTalking, if (isTalking) mouthOpen else 0f)
        }
    }
}

@Composable
fun HudOverlay(fuel: Float, score: Int, progress: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val padding = 24f

        // Fuel bar (top-left)
        val fbX = padding
        val fbY = padding
        val fbW = w * 0.25f
        val fbH = 16f
        drawRect(Color(0x33FFFFFF), topLeft = Offset(fbX, fbY), size = androidx.compose.ui.geometry.Size(fbW, fbH))
        val fuelColor = if (fuel < 30f) Color(0xFFEF5350) else Color(0xFFFFEB3B)
        drawRect(fuelColor, topLeft = Offset(fbX, fbY), size = androidx.compose.ui.geometry.Size(fbW * (fuel / 100f), fbH))
        // Fuel label
        drawIntoCanvas { c ->
            c.nativeCanvas.drawText(
                "FUEL ${(fuel).toInt()}%",
                fbX,
                fbY + fbH + 28f,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 28f
                    isAntiAlias = true
                }
            )

            // Score (top-right)
            c.nativeCanvas.drawText(
                "SCORE $score",
                w - padding,
                padding + 28f,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 36f
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.RIGHT
                    isFakeBoldText = true
                }
            )
        }

        // Progress bar (top-center)
        val pbCx = w / 2f
        val pbY = padding + 8f
        val pbW = w * 0.35f
        drawLine(Color(0x44FFFFFF), Offset(pbCx - pbW / 2, pbY), Offset(pbCx + pbW / 2, pbY), strokeWidth = 8f)
        val pColor = when {
            progress > 0.9f -> Color(0xFF4CAF50)
            progress > 0.5f -> Color(0xFFFFEB3B)
            else -> Color(0xFFFF5722)
        }
        drawLine(pColor, Offset(pbCx - pbW / 2, pbY), Offset(pbCx - pbW / 2 + pbW * progress, pbY), strokeWidth = 8f)
        // Earth marker
        drawCircle(Color(0xFF2196F3), radius = 7f, center = Offset(pbCx - pbW / 2, pbY))
        // Mars marker
        drawCircle(Color(0xFFE65100), radius = 7f, center = Offset(pbCx + pbW / 2, pbY))
        // Ship marker
        drawCircle(Color.White, radius = 5f, center = Offset(pbCx - pbW / 2 + pbW * progress, pbY))
    }
}

@Composable
fun MenuOverlay3D(onStart: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCC000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("🚀 SPACEX SIMULATOR", fontSize = 42.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("3D EDITION", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF5722))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Pilot your rocket from Earth to Mars across a 3D gravity field!\n" +
                "Planets pull your ship in with real gravitational physics.\n" +
                "Watch the blue vector field arrows to see the gravity direction.\n" +
                "Drag anywhere on screen to thrust your ship.\n" +
                "Collect ⛽ fuel pods. Avoid asteroids and planets.\n" +
                "Listen to Elon babble about Mars!",
                fontSize = 16.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(width = 260.dp, height = 56.dp)
            ) {
                Text("LAUNCH TO MARS", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GameOverOverlay3D(
    title: String,
    subtitle: String,
    isWin: Boolean,
    onRestart: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCC000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(title, fontSize = 36.sp, fontWeight = FontWeight.Black,
                color = if (isWin) Color(0xFF4CAF50) else Color(0xFFEF5350))
            Text(subtitle, fontSize = 18.sp, color = Color.White, textAlign = TextAlign.Center)
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(width = 260.dp, height = 56.dp)
            ) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Draws the Elon puppet head using Compose Canvas (via nativeCanvas).
 */
private fun drawElonPuppet(
    canvas: android.graphics.Canvas,
    cx: Float, cy: Float, scale: Float,
    isTalking: Boolean, mouthOpen: Float
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(scale, scale)

    // Puppet strings
    val stringPaint = android.graphics.Paint().apply {
        color = 0x66FFFFFF; isAntiAlias = true; strokeWidth = 1f
    }
    canvas.drawLine(-25f, -50f, -25f, -150f, stringPaint)
    canvas.drawLine(25f, -50f, 25f, -150f, stringPaint)
    canvas.drawLine(0f, -55f, 0f, -150f, stringPaint)

    // Head
    val skinPaint = android.graphics.Paint().apply { color = 0xFFF5DEB3.toInt(); isAntiAlias = true }
    canvas.drawOval(android.graphics.RectF(-30f, -55f, 30f, 40f), skinPaint)

    // Hair
    val hairPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); isAntiAlias = true }
    val hairPath = android.graphics.Path().apply {
        moveTo(-28f, -25f)
        cubicTo(-32f, -55f, -18f, -65f, 0f, -62f)
        cubicTo(18f, -65f, 32f, -55f, 28f, -25f)
        cubicTo(22f, -32f, 10f, -28f, 0f, -32f)
        cubicTo(-10f, -30f, -20f, -34f, -28f, -30f)
        close()
    }
    canvas.drawPath(hairPath, hairPaint)

    // Eyes
    val eyeWhite = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val iris = android.graphics.Paint().apply { color = 0xFF4A6FA5.toInt(); isAntiAlias = true }
    val pupil = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true }
    for (ex in listOf(-12f, 12f)) {
        canvas.drawOval(android.graphics.RectF(ex - 6f, -10f, ex + 6f, 2f), eyeWhite)
        canvas.drawCircle(ex, -4f, 3f, iris)
        canvas.drawCircle(ex, -4f, 1.5f, pupil)
        canvas.drawCircle(ex + 1f, -5f, 0.8f, eyeWhite)
    }

    // Eyebrows
    val browPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); strokeWidth = 3f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE }
    canvas.drawLine(-20f, -20f, -6f, -22f, browPaint)
    canvas.drawLine(6f, -22f, 20f, -20f, browPaint)

    // Nose
    val nosePaint = android.graphics.Paint().apply { color = 0xFFE0B080.toInt(); isAntiAlias = true }
    val nosePath = android.graphics.Path().apply {
        moveTo(-2f, -3f); lineTo(2f, -3f); lineTo(4f, 10f); quadTo(0f, 13f, -4f, 10f); close()
    }
    canvas.drawPath(nosePath, nosePaint)

    // Mouth — animated when talking
    val mouthCY = 22f
    val mouthW = 16f
    if (isTalking && mouthOpen > 0.1f) {
        val mh = 6f + mouthOpen * 14f
        val mouthPaint = android.graphics.Paint().apply { color = 0xFF5D1A1A.toInt(); isAntiAlias = true }
        canvas.drawOval(android.graphics.RectF(-mouthW / 2, mouthCY - mh / 2, mouthW / 2, mouthCY + mh / 2), mouthPaint)
        // Teeth
        val teeth = android.graphics.Paint().apply { color = 0xFFFFF8E1.toInt(); isAntiAlias = true }
        canvas.drawRect(android.graphics.RectF(-mouthW / 2 + 1, mouthCY - mh / 2 + 1, mouthW / 2 - 1, mouthCY - mh / 2 + 5f), teeth)
    } else {
        // Smirk
        val smirk = android.graphics.Path().apply {
            moveTo(-mouthW / 2, mouthCY)
            quadTo(0f, mouthCY + 3f, mouthW / 2, mouthCY - 1f)
        }
        val mouthPaint = android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); strokeWidth = 2.5f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE }
        canvas.drawPath(smirk, mouthPaint)
    }

    // Puppet cross bar
    val barPaint = android.graphics.Paint().apply { color = 0xFF8D6E63.toInt(); isAntiAlias = true }
    canvas.drawRect(android.graphics.RectF(-45f, -153f, 45f, -147f), barPaint)

    // Cheeks
    val cheekPaint = android.graphics.Paint().apply { color = 0x33E91E63; isAntiAlias = true }
    canvas.drawCircle(-18f, 5f, 7f, cheekPaint)
    canvas.drawCircle(18f, 5f, 7f, cheekPaint)

    canvas.restore()
}
