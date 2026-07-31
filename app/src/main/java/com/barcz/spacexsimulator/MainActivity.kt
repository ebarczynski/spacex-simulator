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
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Fullscreen immersive — hide status bar so it doesn't overlap HUD
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )
        setContent {
            SpaceXGame3DApp()
        }
    }
}

@Composable
fun SpaceXGame3DApp() {
    var gameState by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var fuel by remember { mutableStateOf(100f) }
    var progress by remember { mutableStateOf(0f) }
    var isVoicePlaying by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }

    val gameViewRef = remember { mutableStateOf<GameView3D?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050518))) {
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
                    gv.onHudUpdate = { f, s, p -> fuel = f; score = s; progress = p }
                    gv.onVoicePlaying = { playing -> isVoicePlaying = playing }
                    gv.onCaptionChanged = { cap -> caption = cap }
                    gameViewRef.value = gv
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Puppet + speech bubble overlay — BIG, top-center, the star of the show
        if (gameState == 1 || gameState == 2 || gameState == 3 || gameState == 4) {
            PuppetOverlay(isTalking = isVoicePlaying, caption = caption)
        }

        // HUD
        if (gameState == 1) {
            HudOverlay(fuel, score, progress)
        }

        if (gameState == 0) {
            MenuOverlay3D(onStart = { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 2) {
            GameOverOverlay3D("🎉 MARS REACHED!", "Score: $score", true,
                { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 3) {
            GameOverOverlay3D("💥 CRASHED!", "Score: $score", false,
                { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 4) {
            GameOverOverlay3D("⛽ OUT OF FUEL!", "Score: $score", false,
                { gameViewRef.value?.startGame(); gameState = 1 })
        }
    }
}

@Composable
fun PuppetOverlay(isTalking: Boolean, caption: String) {
    val mouthAnim = rememberInfiniteTransition(label = "anim")
    val mouthOpen by mouthAnim.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(120), repeatMode = RepeatMode.Reverse),
        label = "mouth"
    )
    val headBob by mouthAnim.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(animation = tween(250), repeatMode = RepeatMode.Reverse),
        label = "bob"
    )
    val bodySway by mouthAnim.animateFloat(
        initialValue = -2f, targetValue = 2f,
        animationSpec = infiniteRepeatable(animation = tween(400), repeatMode = RepeatMode.Reverse),
        label = "sway"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val scale = size.minDimension / 500f
        // Puppet positioned at top-center — BIG and prominent
        val cx = w * 0.5f + bodySway
        val cy = size.height * 0.15f + (if (isTalking) headBob else 0f)

        drawIntoCanvas {
            drawElonPuppetBig(it.nativeCanvas, cx, cy, scale * 2.5f, isTalking, if (isTalking) mouthOpen else 0f)

            // Speech bubble
            if (caption.isNotEmpty()) {
                drawSpeechBubble(it.nativeCanvas, w, caption, scale)
            }
        }
    }
}

private fun drawSpeechBubble(
    canvas: android.graphics.Canvas,
    screenWidth: Float,
    text: String,
    scale: Float
) {
    val bubblePaint = android.graphics.Paint().apply {
        color = 0xEEFFFFFF.toInt(); isAntiAlias = true
    }
    val textPaint = android.graphics.Paint().apply {
        color = 0xFF1A1A2E.toInt(); isAntiAlias = true
        textSize = 16f * scale; isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
    }

    // Word-wrap the caption
    val maxChars = (screenWidth * 0.7f / textPaint.measureText("M")).toInt().coerceAtLeast(15)
    val words = text.split(" ")
    val lines = mutableListOf<String>()
    var currentLine = ""
    for (word in words) {
        val test = if (currentLine.isEmpty()) word else "$currentLine $word"
        if (test.length > maxChars) {
            if (currentLine.isNotEmpty()) lines.add(currentLine)
            currentLine = word
        } else {
            currentLine = test
        }
    }
    if (currentLine.isNotEmpty()) lines.add(currentLine)

    val lineH = textPaint.textSize * 1.3f
    val bubbleH = lines.size * lineH + 20f * scale
    val maxLineWidth = lines.maxOf { textPaint.measureText(it) }
    val bubbleW = maxLineWidth + 40f * scale
    val bx = screenWidth / 2f - bubbleW / 2f
    val by = 60f * scale + 30f

    // Bubble
    val rect = android.graphics.RectF(bx, by, bx + bubbleW, by + bubbleH)
    canvas.drawRoundRect(rect, 12f * scale, 12f * scale, bubblePaint)

    // Tail pointing up to puppet
    val tailPath = android.graphics.Path().apply {
        moveTo(screenWidth / 2f - 15f * scale, by)
        lineTo(screenWidth / 2f, by - 20f * scale)
        lineTo(screenWidth / 2f + 15f * scale, by)
        close()
    }
    canvas.drawPath(tailPath, bubblePaint)

    // Text
    var ty = by + lineH
    for (line in lines) {
        canvas.drawText(line, screenWidth / 2f, ty, textPaint)
        ty += lineH
    }
}

@Composable
fun HudOverlay(fuel: Float, score: Int, progress: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val padding = 24f

        // Fuel bar (top-left, moved down to avoid status bar)
        val fbX = padding; val fbY = h * 0.22f
        val fbW = w * 0.22f; val fbH = 14f
        drawRect(Color(0x33FFFFFF), Offset(fbX, fbY), androidx.compose.ui.geometry.Size(fbW, fbH))
        val fuelColor = if (fuel < 30f) Color(0xFFEF5350) else Color(0xFFFFEB3B)
        drawRect(fuelColor, Offset(fbX, fbY), androidx.compose.ui.geometry.Size(fbW * (fuel / 100f), fbH))

        drawIntoCanvas { c ->
            c.nativeCanvas.drawText("FUEL ${fuel.toInt()}%", fbX, fbY + fbH + 22f,
                android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 24f; isAntiAlias = true; isFakeBoldText = true })
            c.nativeCanvas.drawText("SCORE $score", w - padding, h * 0.22f + 24f,
                android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 30f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.RIGHT; isFakeBoldText = true })
        }

        // Progress bar (bottom-center)
        val pbCx = w / 2f; val pbY = h - 60f; val pbW = w * 0.5f
        drawLine(Color(0x44FFFFFF), Offset(pbCx - pbW / 2, pbY), Offset(pbCx + pbW / 2, pbY), strokeWidth = 6f)
        val pColor = when { progress > 0.9f -> Color(0xFF4CAF50); progress > 0.5f -> Color(0xFFFFEB3B); else -> Color(0xFFFF5722) }
        drawLine(pColor, Offset(pbCx - pbW / 2, pbY), Offset(pbCx - pbW / 2 + pbW * progress, pbY), strokeWidth = 6f)
        drawCircle(Color(0xFF2196F3), 6f, Offset(pbCx - pbW / 2, pbY))
        drawCircle(Color(0xFFE65100), 6f, Offset(pbCx + pbW / 2, pbY))
        drawCircle(Color.White, 4f, Offset(pbCx - pbW / 2 + pbW * progress, pbY))
    }
}

@Composable
fun MenuOverlay3D(onStart: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("🚀 SPACEX SIMULATOR", fontSize = 38.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("PILOTED BY ELON PUPPET", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF5722))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Drag UP to thrust forward toward Mars\n" +
                "Drag LEFT/RIGHT to steer\n" +
                "Collect ⛽ fuel pods • Avoid asteroids\n" +
                "Watch the blue gravity field arrows\n" +
                "Listen to Elon babble MARS I COOOME!",
                fontSize = 15.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 260.dp, height = 56.dp)) {
                Text("LAUNCH TO MARS", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GameOverOverlay3D(title: String, subtitle: String, isWin: Boolean, onRestart: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, fontSize = 34.sp, fontWeight = FontWeight.Black, color = if (isWin) Color(0xFF4CAF50) else Color(0xFFEF5350))
            Text(subtitle, fontSize = 16.sp, color = Color.White, textAlign = TextAlign.Center)
            Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 260.dp, height = 56.dp)) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Big version of the Elon puppet head — the star of the show.
 * Draws a marionette head with strings, animated mouth, big eyes.
 */
private fun drawElonPuppetBig(
    canvas: android.graphics.Canvas, cx: Float, cy: Float, scale: Float,
    isTalking: Boolean, mouthOpen: Float
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(scale, scale)

    // Strings
    val stringPaint = android.graphics.Paint().apply { color = 0x88CCCCCC.toInt(); isAntiAlias = true; strokeWidth = 1.5f }
    canvas.drawLine(-35f, -40f, -60f, -160f, stringPaint)
    canvas.drawLine(35f, -40f, 60f, -160f, stringPaint)
    canvas.drawLine(0f, -45f, 0f, -160f, stringPaint)

    // Control bar (wooden)
    val barPaint = android.graphics.Paint().apply { color = 0xFF8D6E63.toInt(); isAntiAlias = true }
    canvas.drawRect(android.graphics.RectF(-75f, -165f, 75f, -155f), barPaint)

    // Head — skin
    val skinPaint = android.graphics.Paint().apply { color = 0xFFF5DEB3.toInt(); isAntiAlias = true }
    canvas.drawOval(android.graphics.RectF(-40f, -50f, 40f, 50f), skinPaint)

    // Hair — messy Elon-style
    val hairPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); isAntiAlias = true }
    val hairPath = android.graphics.Path().apply {
        moveTo(-38f, -20f)
        cubicTo(-42f, -55f, -25f, -72f, 0f, -68f)
        cubicTo(25f, -72f, 42f, -55f, 38f, -20f)
        // Uneven bottom edge — messy hair
        cubicTo(30f, -28f, 20f, -22f, 15f, -30f)
        cubicTo(5f, -25f, -5f, -32f, -15f, -28f)
        cubicTo(-25f, -22f, -30f, -30f, -38f, -20f)
        close()
    }
    canvas.drawPath(hairPath, hairPaint)

    // Eyes — big cartoon eyes
    val eyeWhite = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val iris = android.graphics.Paint().apply { color = 0xFF2E5B8A.toInt(); isAntiAlias = true }
    val pupil = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true }
    for (ex in listOf(-15f, 15f)) {
        canvas.drawOval(android.graphics.RectF(ex - 9f, -10f, ex + 9f, 4f), eyeWhite)
        canvas.drawCircle(ex, -3f, 4.5f, iris)
        canvas.drawCircle(ex, -3f, 2.5f, pupil)
        canvas.drawCircle(ex + 1.5f, -4.5f, 1.2f, eyeWhite) // shine
    }

    // Eyebrows — raised, expressive
    val browPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); strokeWidth = 3.5f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE }
    canvas.drawLine(-25f, -18f, -8f, -22f, browPaint)
    canvas.drawLine(8f, -22f, 25f, -18f, browPaint)

    // Nose
    val nosePaint = android.graphics.Paint().apply { color = 0xFFE0B080.toInt(); isAntiAlias = true }
    val nosePath = android.graphics.Path().apply {
        moveTo(-3f, -2f); lineTo(3f, -2f); lineTo(5f, 14f)
        quadTo(0f, 18f, -5f, 14f); close()
    }
    canvas.drawPath(nosePath, nosePaint)

    // Mouth — animated, big and expressive
    val mouthCY = 28f
    val mouthW = 24f
    if (isTalking && mouthOpen > 0.1f) {
        val mh = 8f + mouthOpen * 18f
        val mouthPaint = android.graphics.Paint().apply { color = 0xFF4A0E0E.toInt(); isAntiAlias = true }
        canvas.drawOval(android.graphics.RectF(-mouthW / 2, mouthCY - mh / 2, mouthW / 2, mouthCY + mh / 2), mouthPaint)
        // Teeth (top)
        val teeth = android.graphics.Paint().apply { color = 0xFFFFF8E1.toInt(); isAntiAlias = true }
        canvas.drawRect(android.graphics.RectF(-mouthW / 2 + 2, mouthCY - mh / 2 + 1, mouthW / 2 - 2, mouthCY - mh / 2 + 7f), teeth)
        // Tongue hint
        val tongue = android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); isAntiAlias = true }
        canvas.drawOval(android.graphics.RectF(-mouthW / 4, mouthCY + mh / 4, mouthW / 4, mouthCY + mh / 2 - 1f), tongue)
    } else {
        val smirk = android.graphics.Path().apply {
            moveTo(-mouthW / 2, mouthCY)
            quadTo(0f, mouthCY + 5f, mouthW / 2, mouthCY - 2f)
        }
        canvas.drawPath(smirk, android.graphics.Paint().apply {
            color = 0xFFB71C1C.toInt(); strokeWidth = 3f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE
        })
    }

    // Cheeks — rosy
    val cheekPaint = android.graphics.Paint().apply { color = 0x44E91E63; isAntiAlias = true }
    canvas.drawCircle(-25f, 12f, 9f, cheekPaint)
    canvas.drawCircle(25f, 12f, 9f, cheekPaint)

    // Puppet string attachment points on head
    canvas.drawCircle(-35f, -40f, 2f, android.graphics.Paint().apply { color = 0xFF8D6E63.toInt() })
    canvas.drawCircle(35f, -40f, 2f, android.graphics.Paint().apply { color = 0xFF8D6E63.toInt() })
    canvas.drawCircle(0f, -45f, 2f, android.graphics.Paint().apply { color = 0xFF8D6E63.toInt() })

    canvas.restore()
}
