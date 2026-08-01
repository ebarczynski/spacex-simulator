package com.barcz.spacexsimulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import kotlin.math.abs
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
    var useCybertruck by remember { mutableStateOf(false) }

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
            MenuScreen(
                useCybertruck = useCybertruck,
                onToggleVehicle = { useCybertruck = !useCybertruck; gameViewRef.value?.setVehicle(useCybertruck) },
                onStart = {
                    gameViewRef.value?.setVehicle(useCybertruck)
                    gameViewRef.value?.startGame()
                    gameState = 1
                }
            )
        }
        if (gameState == 2) { WinScreen(score, rank, { gameViewRef.value?.startGame(); gameState = 1 }) }
        if (gameState == 3) { CrashScreen(score, { gameViewRef.value?.startGame(); gameState = 1 }) }
        if (gameState == 4) { FuelDeathScreen(score, { gameViewRef.value?.startGame(); gameState = 1 }) }
    }
}

@Composable
fun PuppetOverlay(isTalking: Boolean, caption: String) {
    val mouthAnim = rememberInfiniteTransition(label = "anim")
    val mouthOpen by mouthAnim.animateFloat(0f, 1f,
        infiniteRepeatable(tween(100), RepeatMode.Reverse), label = "mouth")
    val headBob by mouthAnim.animateFloat(-3f, 3f,
        infiniteRepeatable(tween(200), RepeatMode.Reverse), label = "bob")
    val eyeTwitch by mouthAnim.animateFloat(0f, 1f,
        infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = "twitch")

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val scale = size.minDimension / 600f
        val cx = w * 0.5f
        val cy = size.height * 0.10f + (if (isTalking) headBob else 0f)

        drawIntoCanvas {
            drawElonPuppetBig(it.nativeCanvas, cx, cy, scale * 1.8f, isTalking, if (isTalking) mouthOpen else 0f, eyeTwitch > 0.9f)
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
        val w = size.width; val h = size.height; val padding = 20f

        drawIntoCanvas { c ->
            // Speed
            val speedPaint = android.graphics.Paint().apply {
                color = 0xFF00DDFF.toInt(); isAntiAlias = true; textSize = 52f; isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.RIGHT
            }
            speedPaint.setShadowLayer(10f, 0f, 0f, 0xFF00DDFF.toInt())
            c.nativeCanvas.drawText("${speed.toInt()}", w - padding - 80f, 50f, speedPaint)
            speedPaint.clearShadowLayer()
            speedPaint.textSize = 18f; speedPaint.color = 0xFF888888.toInt()
            c.nativeCanvas.drawText("KM/H", w - padding, 40f, speedPaint)

            // Rank
            val rankPaint = android.graphics.Paint().apply {
                color = 0xFFFFEE00.toInt(); isAntiAlias = true; textSize = 36f; isFakeBoldText = true
            }
            rankPaint.setShadowLayer(8f, 0f, 0f, 0xFFFFEE00.toInt())
            c.nativeCanvas.drawText("RANK", padding, 28f, rankPaint)
            rankPaint.textSize = 48f
            c.nativeCanvas.drawText("$rank/6", padding, 70f, rankPaint)
            rankPaint.clearShadowLayer()
        }

        // Fuel bar (vertical, left)
        val fbX = padding; val fbY = h * 0.25f; val fbW = 12f; val fbH = h * 0.3f
        drawRect(Color(0x33FFFFFF), Offset(fbX, fbY), androidx.compose.ui.geometry.Size(fbW, fbH))
        val fuelColor = if (fuel < 30f) Color(0xFFEF5350) else Color(0xFF4CAF50)
        drawRect(fuelColor, Offset(fbX, fbY + fbH - fbH * (fuel / 100f)),
            androidx.compose.ui.geometry.Size(fbW, fbH * (fuel / 100f)))

        // Progress bar
        val pbCx = w / 2f; val pbY = h - 50f; val pbW = w * 0.6f
        drawLine(Color(0x44FFFFFF), Offset(pbCx - pbW / 2, pbY), Offset(pbCx + pbW / 2, pbY), strokeWidth = 8f)
        drawLine(Color(0xFF00DDFF), Offset(pbCx - pbW / 2, pbY),
            Offset(pbCx - pbW / 2 + pbW * progress, pbY), strokeWidth = 8f)
        drawCircle(Color(0xFF2196F3), 8f, Offset(pbCx - pbW / 2, pbY))
        drawCircle(Color(0xFFE65100), 8f, Offset(pbCx + pbW / 2, pbY))
        drawCircle(Color.White, 6f, Offset(pbCx - pbW / 2 + pbW * progress, pbY))

        // Steering buttons
        drawIntoCanvas { c ->
            val btnSize = minOf(w, h) * 0.12f
            val leftCx = padding + btnSize; val rightCx = w - padding - btnSize
            val btnCy = h - padding - btnSize
            val btnPaint = android.graphics.Paint().apply { isAntiAlias = true }
            val arrowPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE; isAntiAlias = true; strokeWidth = 5f; style = android.graphics.Paint.Style.STROKE
            }

            for ((bcx, dir) in listOf(leftCx to -1, rightCx to 1)) {
                btnPaint.color = 0x44FFFFFF
                c.nativeCanvas.drawCircle(bcx, btnCy, btnSize, btnPaint)
                btnPaint.color = android.graphics.Color.WHITE; btnPaint.style = android.graphics.Paint.Style.STROKE; btnPaint.strokeWidth = 3f
                c.nativeCanvas.drawCircle(bcx, btnCy, btnSize, btnPaint)
                btnPaint.style = android.graphics.Paint.Style.FILL
                val path = android.graphics.Path().apply {
                    val sign = if (dir < 0) 1f else -1f
                    moveTo(bcx + sign * btnSize * 0.3f, btnCy - btnSize * 0.3f)
                    lineTo(bcx - sign * btnSize * 0.2f, btnCy)
                    lineTo(bcx + sign * btnSize * 0.3f, btnCy + btnSize * 0.3f)
                }
                c.nativeCanvas.drawPath(path, arrowPaint)
            }
            val hintPaint = android.graphics.Paint().apply {
                color = 0x88FFFFFF.toInt(); textSize = 14f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER
            }
            c.nativeCanvas.drawText("HOLD BOTH = BOOST", w / 2f, h - 12f, hintPaint)
        }
    }
}

@Composable
fun MenuScreen(useCybertruck: Boolean, onToggleVehicle: () -> Unit, onStart: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🏁 MARS GRAND PRIX", fontSize = 38.sp, fontWeight = FontWeight.Black, color = Color(0xFF00DDFF))
            Text("SCIENTIFICALLY ACCURATE SPACE RACING", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))

            // Vehicle selector
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A2E)),
                modifier = Modifier.padding(horizontal = 24.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).clickable { onToggleVehicle() },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (useCybertruck) "🚙" else "🚀", fontSize = 32.sp)
                    Column {
                        Text("VEHICLE", fontSize = 12.sp, color = Color(0xFF888888))
                        Text(if (useCybertruck) "Cybertruck" else "Rocket Ship", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Tap to switch", fontSize = 11.sp, color = Color(0xFF666666))
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "◀️ HOLD LEFT / ▶️ HOLD RIGHT to steer\n" +
                "⚡ HOLD BOTH = BOOST (drains fuel!)\n" +
                "🪐 Planets create big gravity wells — dodge!\n" +
                "🟣 Purple gravity wells = slingshot bonus\n" +
                "🟢 Grab fuel pods • 🟤 Avoid asteroids\n" +
                "🎵 Coconuts theme plays in background\n" +
                "🎭 Elon puppet narrates your race",
                fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center,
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
            Text("🏆 Einstein was right. Newton was right. Mars is ours.", fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center)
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
            "Newton's 3rd Law: equal and opposite reaction.\nThe planet had more mass. Mass always wins.",
            "At that speed: ~50,000 Gs of deceleration.\nHumans survive ~9 Gs. You are a heroic paste.",
            "F = GM/r². You forgot the 'r' part.\nNow r ≈ 0. Physics bends for no one.",
            "Every action has an equal and opposite reaction.\nYour action: crash. Reaction: explode. QED."
        )
    }.random()
    Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("💥 RAPID UNSCHEDULED\nDISASSEMBLY", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFEF5350), textAlign = TextAlign.Center)
            Text("Score: $score", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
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
            Text("📐 $facts", fontSize = 13.sp, color = Color(0xCCFFFFFF), textAlign = TextAlign.Center)
            Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEB3B)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.size(width = 280.dp, height = 56.dp)) {
                Text("TRY AGAIN", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

// === Funnier Elon puppet ===
private fun drawElonPuppetBig(
    canvas: android.graphics.Canvas, cx: Float, cy: Float, scale: Float,
    isTalking: Boolean, mouthOpen: Float, eyeTwitch: Boolean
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

    // Messy hair — more wild/funny
    val hairPath = android.graphics.Path().apply {
        moveTo(-38f, -20f)
        cubicTo(-45f, -58f, -30f, -78f, -10f, -72f)  // left tuft sticking up
        cubicTo(-5f, -78f, 0f, -80f, 5f, -72f)        // middle tuft
        cubicTo(10f, -78f, 30f, -75f, 38f, -20f)      // right tuft
        cubicTo(30f, -28f, 20f, -22f, 15f, -30f)
        cubicTo(5f, -25f, -5f, -32f, -15f, -28f)
        cubicTo(-25f, -22f, -30f, -30f, -38f, -20f); close()
    }
    canvas.drawPath(hairPath, android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); isAntiAlias = true })

    // Eyes — wide crazy eyes, occasional twitch
    val eyeWhite = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val iris = android.graphics.Paint().apply { color = 0xFF2E5B8A.toInt(); isAntiAlias = true }
    val pupil = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true }
    val eyeSize = if (eyeTwitch) 12f else 9f  // twitch = wider eyes
    for (ex in listOf(-15f, 15f)) {
        canvas.drawOval(android.graphics.RectF(ex - eyeSize, -10f, ex + eyeSize, 4f), eyeWhite)
        canvas.drawCircle(ex + if (eyeTwitch) 1f else 0f, -3f, 4.5f, iris)
        canvas.drawCircle(ex + if (eyeTwitch) 1f else 0f, -3f, 2.5f, pupil)
        // Bigger shine
        canvas.drawCircle(ex + 2f, -5f, 1.5f, eyeWhite)
    }

    // Raised crazy eyebrows
    val browPaint = android.graphics.Paint().apply { color = 0xFF3E2723.toInt(); strokeWidth = 4f; isAntiAlias = true; style = android.graphics.Paint.Style.STROKE }
    canvas.drawLine(-25f, if (eyeTwitch) -22f else -18f, -8f, -26f, browPaint)  // raised higher when twitching
    canvas.drawLine(8f, -26f, 25f, if (eyeTwitch) -22f else -18f, browPaint)

    // Nose
    val nosePath = android.graphics.Path().apply { moveTo(-3f, -2f); lineTo(3f, -2f); lineTo(5f, 14f); quadTo(0f, 18f, -5f, 14f); close() }
    canvas.drawPath(nosePath, android.graphics.Paint().apply { color = 0xFFE0B080.toInt(); isAntiAlias = true })

    // Mouth — big animated, exaggerated expressions
    val mouthCY = 28f; val mouthW = 28f  // wider mouth = funnier
    if (isTalking && mouthOpen > 0.1f) {
        val mh = 10f + mouthOpen * 22f  // bigger mouth opening
        canvas.drawOval(android.graphics.RectF(-mouthW / 2, mouthCY - mh / 2, mouthW / 2, mouthCY + mh / 2),
            android.graphics.Paint().apply { color = 0xFF4A0E0E.toInt(); isAntiAlias = true })
        // Teeth
        canvas.drawRect(android.graphics.RectF(-mouthW / 2 + 2, mouthCY - mh / 2 + 1, mouthW / 2 - 2, mouthCY - mh / 2 + 8f),
            android.graphics.Paint().apply { color = 0xFFFFF8E1.toInt(); isAntiAlias = true })
        // Tongue
        canvas.drawOval(android.graphics.RectF(-mouthW / 4, mouthCY + mh / 4, mouthW / 4, mouthCY + mh / 2 - 1f),
            android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); isAntiAlias = true })
    } else {
        // Big toothy grin
        val grin = android.graphics.Path().apply {
            moveTo(-mouthW / 2, mouthCY)
            quadTo(0f, mouthCY + 8f, mouthW / 2, mouthCY - 1f)
            quadTo(0f, mouthCY + 3f, -mouthW / 2, mouthCY)
            close()
        }
        canvas.drawPath(grin, android.graphics.Paint().apply { color = 0xFFB71C1C.toInt(); isAntiAlias = true })
    }

    // Rosy cheeks
    val cheekPaint = android.graphics.Paint().apply { color = 0x44E91E63; isAntiAlias = true }
    canvas.drawCircle(-25f, 12f, 10f, cheekPaint)
    canvas.drawCircle(25f, 12f, 10f, cheekPaint)

    canvas.restore()
}
