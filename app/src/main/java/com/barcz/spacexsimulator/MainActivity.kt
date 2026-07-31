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
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )
        setContent { MarsGrandPrixApp() }
    }
}

@Composable
fun MarsGrandPrixApp() {
    var gameState by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var fuel by remember { mutableStateOf(100f) }
    var progress by remember { mutableStateOf(0f) }
    var rank by remember { mutableStateOf(6) }
    var lap by remember { mutableStateOf(1) }
    var speed by remember { mutableStateOf(0f) }
    var isVoicePlaying by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }

    val gameViewRef = remember { mutableStateOf<GameView3D?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050518))) {
        AndroidView(
            factory = { ctx ->
                GameView3D(ctx).also { gv ->
                    gv.onGameOver = { state, s ->
                        gameState = when (state) {
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.WON -> 2
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.LOST_CRASH -> 3
                            com.barcz.spacexsimulator.engine3d.GameEngine3D.GameState.LOST_FUEL -> 4
                            else -> 1
                        }
                        score = s
                    }
                    gv.onHudUpdate = { f, s, p, r, l, sp ->
                        fuel = f; score = s; progress = p; rank = r; lap = l; speed = sp
                    }
                    gv.onVoicePlaying = { playing -> isVoicePlaying = playing }
                    gv.onCaptionChanged = { cap -> caption = cap }
                    gameViewRef.value = gv
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (gameState == 1 || gameState == 2 || gameState == 3 || gameState == 4) {
            PuppetOverlay(isTalking = isVoicePlaying, caption = caption)
        }
        if (gameState == 1) {
            RacingHud(fuel, score, progress, rank, speed)
        }
        if (gameState == 0) {
            MenuScreen(onStart = { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 2) {
            WinScreen(score, rank, { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 3) {
            CrashScreen(score, { gameViewRef.value?.startGame(); gameState = 1 })
        }
        if (gameState == 4) {
            FuelDeathScreen(score, { gameViewRef.value?.startGame(); gameState = 1 })
        }
    }
}

@Composable
fun PuppetOverlay(isTalking: Boolean, caption: String) {
    val mouthAnim = rememberInfiniteTransition(label = "anim")
    val mouthOpen by mouthAnim.animateFloat(0f, 1f,
        infiniteRepeatable(tween(120), RepeatMode.Reverse), label = "mouth")
    val headBob by mouthAnim.animateFloat(-3f, 3f,
        infiniteRepeatable(tween(250), RepeatMode.Reverse), label = "bob")

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val scale = size.minDimension / 600f
        val cx = w * 0.5f
        val cy = size.height * 0.10f + (if (isTalking) headBob else 0f)

        drawIntoCanvas {
            drawElonPuppetBig(it.nativeCanvas, cx, cy, scale * 1.8f, isTalking, if (isTalking) mouthOpen else 0f)
            if (caption.isNotEmpty()) {
                drawSpeechBubble(it.nativeCanvas, w, caption, scale)
            }
        }
    }
}

private fun drawSpeechBubble(canvas: android.graphics.Canvas, screenWidth: Float, text: String, scale: Float) {
    val bubblePaint = android.graphics.Paint().apply { color = 0xEEFFFFFF.toInt(); isAntiAlias = true }
    val textPaint = android.graphics.Paint().apply {
        color = 0xFF1A1A2E.toInt(); isAntiAlias = true
        textSize = 14f * scale; isFakeBoldText = true; textAlign = android.graphics.Paint.Align.CENTER
    }
    val maxChars = (screenWidth * 0.75f / textPaint.measureText("M")).toInt().coerceAtLeast(12)
    val words = text.split(" ")
    val lines = mutableListOf<String>()
    var cur = ""
    for (word in words) {
        val test = if (cur.isEmpty()) word else "$cur $word"
        if (test.length > maxChars) { if (cur.isNotEmpty()) lines.add(cur); cur = word }
        else cur = test
    }
    if (cur.isNotEmpty()) lines.add(cur)
    val lineH = textPaint.textSize * 1.3f
    val bubbleH = lines.size * lineH + 16f * scale
    val maxW = lines.maxOf { textPaint.measureText(it) }
    val bubbleW = maxW + 36f * scale
    val bx = screenWidth / 2f - bubbleW / 2f
    val by = 48f * scale + 22f

    canvas.drawRoundRect(android.graphics.RectF(bx, by, bx + bubbleW, by + bubbleH),
        10f * scale, 10f * scale, bubblePaint)
    val tail = android.graphics.Path().apply {
        moveTo(screenWidth / 2f - 12f * scale, by)
        lineTo(screenWidth / 2f, by - 15f * scale)
        lineTo(screenWidth / 2f + 12f * scale, by); close()
    }
    canvas.drawPath(tail, bubblePaint)
    var ty = by + lineH
    for (line in lines) { canvas.drawText(line, screenWidth / 2f, ty, textPaint); ty += lineH }
}

@Composable
fun RacingHud(fuel: Float, score: Int, progress: Float, rank: Int, speed: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        val padding = 20f

        // === SPEED (top-right, big) ===
        drawIntoCanvas { c ->
            val speedPaint = android.graphics.Paint().apply {
                color = 0xFF00DDFF.toInt(); isAntiAlias = true; textSize = 52f; isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.RIGHT
            }
            speedPaint.setShadowLayer(10f, 0f, 0f, 0xFF00DDFF.toInt())
            c.nativeCanvas.drawText("${speed.toInt()}", w - padding - 80f, 50f, speedPaint)
            speedPaint.clearShadowLayer()
            speedPaint.textSize = 18f; speedPaint.color = 0xFF888888.toInt()
            c.nativeCanvas.drawText("KM/H", w - padding, 40f, speedPaint)

            // === RANK (top-left) ===
            val rankPaint = android.graphics.Paint().apply {
                color = 0xFFFFEE00.toInt(); isAntiAlias = true; textSize = 36f; isFakeBoldText = true
            }
            rankPaint.setShadowLayer(8f, 0f, 0f, 0xFFFFEE00.toInt())
            c.nativeCanvas.drawText("RANK", padding, 28f, rankPaint)
            rankPaint.textSize = 48f
            c.nativeCanvas.drawText("$rank/6", padding, 70f, rankPaint)
            rankPaint.clearShadowLayer()
        }

        // === FUEL BAR (left side, vertical) ===
        val fbX = padding; val fbY = h * 0.25f
        val fbW = 12f; val fbH = h * 0.3f
        drawRect(Color(0x33FFFFFF), Offset(fbX, fbY), androidx.compose.ui.geometry.Size(fbW, fbH))
        val fuelColor = if (fuel < 30f) Color(0xFFEF5350) else Color(0xFF4CAF50)
        val fuelFillH = fbH * (fuel / 100f)
        drawRect(fuelColor, Offset(fbX, fbY + fbH - fuelFillH), androidx.compose.ui.geometry.Size(fbW, fuelFillH))

        // === PROGRESS BAR (bottom center) ===
        val pbCx = w / 2f; val pbY = h - 50f; val pbW = w * 0.6f
        drawLine(Color(0x44FFFFFF), Offset(pbCx - pbW / 2, pbY), Offset(pbCx + pbW / 2, pbY), strokeWidth = 8f)
        drawLine(Color(0xFF00DDFF), Offset(pbCx - pbW / 2, pbY),
            Offset(pbCx - pbW / 2 + pbW * progress, pbY), strokeWidth = 8f)
        drawCircle(Color(0xFF2196F3), 8f, Offset(pbCx - pbW / 2, pbY))
        drawCircle(Color(0xFFE65100), 8f, Offset(pbCx + pbW / 2, pbY))
        drawCircle(Color.White, 6f, Offset(pbCx - pbW / 2 + pbW * progress, pbY))

        // === STEERING BUTTONS (bottom corners) ===
        drawIntoCanvas { c ->
            val btnPaint = android.graphics.Paint().apply { isAntiAlias = true }
            val btnSize = minOf(w, h) * 0.12f
            val leftCx = padding + btnSize; val rightCx = w - padding - btnSize
            val btnCy = h - padding - btnSize

            // Left button
            btnPaint.color = 0x44FFFFFF
            c.nativeCanvas.drawCircle(leftCx, btnCy, btnSize, btnPaint)
            btnPaint.color = android.graphics.Color.WHITE; btnPaint.style = android.graphics.Paint.Style.STROKE
            btnPaint.strokeWidth = 3f
            c.nativeCanvas.drawCircle(leftCx, btnCy, btnSize, btnPaint)
            btnPaint.style = android.graphics.Paint.Style.FILL; btnPaint.color = android.graphics.Color.WHITE
            // Left arrow
            val arrowPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE; isAntiAlias = true; strokeWidth = 5f; style = android.graphics.Paint.Style.STROKE
            }
            val path = android.graphics.Path().apply {
                moveTo(leftCx + btnSize * 0.3f, btnCy - btnSize * 0.3f)
                lineTo(leftCx - btnSize * 0.2f, btnCy)
                lineTo(leftCx + btnSize * 0.3f, btnCy + btnSize * 0.3f)
            }
            c.nativeCanvas.drawPath(path, arrowPaint)

            // Right button
            btnPaint.color = 0x44FFFFFF
            c.nativeCanvas.drawCircle(rightCx, btnCy, btnSize, btnPaint)
            btnPaint.color = android.graphics.Color.WHITE; btnPaint.style = android.graphics.Paint.Style.STROKE
            btnPaint.strokeWidth = 3f
            c.nativeCanvas.drawCircle(rightCx, btnCy, btnSize, btnPaint)
            val path2 = android.graphics.Path().apply {
                moveTo(rightCx - btnSize * 0.3f, btnCy - btnSize * 0.3f)
                lineTo(rightCx + btnSize * 0.2f, btnCy)
                lineTo(rightCx - btnSize * 0.3f, btnCy + btnSize * 0.3f)
            }
            c.nativeCanvas.drawPath(path2, arrowPaint)

            // Hint text
            val hintPaint = android.graphics.Paint().apply {
                color = 0x88FFFFFF.toInt(); textSize = 14f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER
            }
            c.nativeCanvas.drawText("HOLD BOTH = BOOST", w / 2f, h - 12f, hintPaint)
        }
    }
}

@Composable
fun MenuScreen(onStart: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🏁 MARS GRAND PRIX", fontSize = 38.sp, fontWeight = FontWeight.Black, color = Color(0xFF00DDFF))
            Text("SCIENTIFICALLY ACCURATE SPACE RACING", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "🏎️ Race to Mars against 5 AI competitors\n" +
                "◀️ HOLD LEFT side of screen to steer left\n" +
                "▶️ HOLD RIGHT side to steer right\n" +
                "⚡ HOLD BOTH sides = BOOST (drains fuel!)\n" +
                "🟢 Grab green fuel pods\n" +
                "🔵 Hit blue boost pads for free speed\n" +
                "🟣 Purple gravity wells = slingshot bonus\n" +
                "🟤 Avoid asteroids!\n\n" +
                "🎯 Real gravitational physics on the track\n" +
                "🎭 Elon puppet narrates your race",
                fontSize = 14.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00DDFF)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 280.dp, height = 56.dp)) {
                Text("START RACE", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun WinScreen(score: Int, rank: Int, onRestart: () -> Unit) {
    val medal = when (rank) { 1 -> "🥇 1st PLACE!"; 2 -> "🥈 2nd!"; 3 -> "🥉 3rd!"; else -> "🏁 Finished #$rank" }
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("🎉 MARS REACHED! 🎉", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFF4CAF50))
            Text(medal, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFEE00))
            Text("Score: $score", fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "🏆 Einstein was right. Newton was right.\n" +
                "Tsiolkovsky was right. Mars is ours.\n" +
                "You are now multi-planetary.",
                fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center)
            Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00DDFF)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 280.dp, height = 56.dp)) {
                Text("RACE AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun CrashScreen(score: Int, onRestart: () -> Unit) {
    val insults = remember {
        listOf(
            "Rapid Unscheduled Disassembly.\nKE = ½mv² says you had way too much v.",
            "Newton's 3rd Law: equal and opposite reaction.\nThe asteroid had more mass. Mass always wins.",
            "At that speed: ~50,000 Gs of deceleration.\nHumans survive ~9 Gs. You are a heroic paste.",
            "F = GM/r². You forgot the 'r' part.\nNow r ≈ 0. Physics bends for no one.",
            "Every action has an equal and opposite reaction.\nYour action: crash. Reaction: explode. QED."
        )
    }.random()

    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("💥 RAPID UNSCHEDULED\nDISASSEMBLY", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFEF5350), textAlign = TextAlign.Center)
            Text("Score: $score", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("📐 $insults", fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center)
            Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 280.dp, height = 56.dp)) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FuelDeathScreen(score: Int, onRestart: () -> Unit) {
    val facts = remember {
        listOf(
            "Δv = ve × ln(m₀/mₑ)\nYou ran out of Δv. The equation is undefeated.",
            "Rockets are 90% fuel, 10% everything else.\nYou found out why.",
            "Every gram of fuel must lift the fuel you haven't burned.\nIt's a recursive nightmare. You're the nightmare.",
            "Should have grabbed more fuel pods.\nThe Tsiolkovsky equation waits for no one."
        )
    }.random()

    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("⛽ OUT OF FUEL", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFEB3B))
            Text("Score: $score", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("📐 $facts", fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center)
            Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEB3B)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 280.dp, height = 56.dp)) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

// === Puppet drawing ===
private fun drawElonPuppetBig(
    canvas: android.graphics.Canvas, cx: Float, cy: Float, scale: Float,
    isTalking: Boolean, mouthOpen: Float
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(scale, scale)

    val stringPaint = android.graphics.Paint().apply { color = 0x88CCCCCC.toInt(); isAntiAlias = true; strokeWidth = 1.5f }
    canvas.drawLine(-35f, -40f, -60f, -160f, stringPaint)
    canvas.drawLine(35f, -40f, 60f, -160f, stringPaint)
    canvas.drawLine(0f, -45f, 0f, -160f, stringPaint)
    canvas.drawRect(android.graphics.RectF(-75f, -165f, 75f, -155f),
        android.graphics.Paint().apply { color = 0xFF8D6E63.toInt() })

    val skinPaint = android.graphics.Paint().apply { color = 0xFFF5DEB3.toInt(); isAntiAlias = true }
    canvas.drawOval(android.graphics.RectF(-40f, -50f, 40f, 50f), skinPaint)

    val hairPath = android.graphics.Path().apply {
        moveTo(-38f, -20f); cubicTo(-42f, -55f, -25f, -72f, 0f, -68f)
        cubicTo(25f, -72f, 42f, -55f, 38f, -20f)
        cubicTo(30f, -28f, 20f, -22f, 15f, -30f)
        cubicTo(5f, -25f, -5f, -32f, -15f, -28f)
        cubicTo(-25f, -22f, -30f, -30f, -38f, -20f); close()
    }
    canvas.drawPath(hairPath, android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); isAntiAlias = true })

    val eyeWhite = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val iris = android.graphics.Paint().apply { color = 0xFF2E5B8A.toInt(); isAntiAlias = true }
    val pupil = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true }
    for (ex in listOf(-15f, 15f)) {
        canvas.drawOval(android.graphics.RectF(ex - 9f, -10f, ex + 9f, 4f), eyeWhite)
        canvas.drawCircle(ex, -3f, 4.5f, iris)
        canvas.drawCircle(ex, -3f, 2.5f, pupil)
        canvas.drawCircle(ex + 1.5f, -4.5f, 1.2f, eyeWhite)
    }

    val browPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); strokeWidth = 3.5f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE }
    canvas.drawLine(-25f, -18f, -8f, -22f, browPaint)
    canvas.drawLine(8f, -22f, 25f, -18f, browPaint)

    val nosePath = android.graphics.Path().apply { moveTo(-3f, -2f); lineTo(3f, -2f); lineTo(5f, 14f); quadTo(0f, 18f, -5f, 14f); close() }
    canvas.drawPath(nosePath, android.graphics.Paint().apply { color = 0xFFE0B080.toInt(); isAntiAlias = true })

    val mouthCY = 28f; val mouthW = 24f
    if (isTalking && mouthOpen > 0.1f) {
        val mh = 8f + mouthOpen * 18f
        canvas.drawOval(android.graphics.RectF(-mouthW / 2, mouthCY - mh / 2, mouthW / 2, mouthCY + mh / 2),
            android.graphics.Paint().apply { color = 0xFF4A0E0E.toInt(); isAntiAlias = true })
        canvas.drawRect(android.graphics.RectF(-mouthW / 2 + 2, mouthCY - mh / 2 + 1, mouthW / 2 - 2, mouthCY - mh / 2 + 7f),
            android.graphics.Paint().apply { color = 0xFFFFF8E1.toInt(); isAntiAlias = true })
        canvas.drawOval(android.graphics.RectF(-mouthW / 4, mouthCY + mh / 4, mouthW / 4, mouthCY + mh / 2 - 1f),
            android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); isAntiAlias = true })
    } else {
        val smirk = android.graphics.Path().apply { moveTo(-mouthW / 2, mouthCY); quadTo(0f, mouthCY + 5f, mouthW / 2, mouthCY - 2f) }
        canvas.drawPath(smirk, android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); strokeWidth = 3f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE })
    }

    val cheekPaint = android.graphics.Paint().apply { color = 0x44E91E63; isAntiAlias = true }
    canvas.drawCircle(-25f, 12f, 9f, cheekPaint)
    canvas.drawCircle(25f, 12f, 9f, cheekPaint)
    canvas.restore()
}
