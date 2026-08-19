package com.example

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.media.ToneGenerator
import android.media.AudioManager
import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels { GameViewModelFactory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.loadHud(this)

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GameApp(viewModel)
                }
            }
        }
    }
}

@Composable
fun GameApp(viewModel: GameViewModel) {
    val state by viewModel.state.collectAsState()

    when (state.mode) {
        GameMode.MENU -> MainMenu(viewModel)
        GameMode.SETTINGS -> SettingsScreen(viewModel, state)
        GameMode.HUD_EDITOR -> HudEditorScreen(viewModel)
        GameMode.PLAYING -> PlayingScreen(viewModel, state)
        GameMode.SUMMARY -> SummaryScreen(viewModel, state)
        GameMode.PROGRESS -> ProgressScreen(viewModel)
    }
}

@Composable
fun MainMenu(viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A1D))) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "AWM SNIPER TRAINER",
                color = Color(0xFFFF4500),
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(32.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { viewModel.startDrill(DrillType.REACTION) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Reaction") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.SPOTTING) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Spotting") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.TRACKING) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Tracking") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.PEEK) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Peek & Cover") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { viewModel.startDrill(DrillType.COMBO) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Combo") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.HEADSHOT) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Headshot") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.GLOO_WALL) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("AWM+Gloo Wall") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.JUMP_PEEK) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Jump Peek") }
                Button(
                    onClick = { viewModel.startDrill(DrillType.ENDLESS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Endless") }
            }
            Spacer(modifier = Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { viewModel.setMode(GameMode.HUD_EDITOR) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                ) { Text("HUD Editor") }
                Button(
                    onClick = { viewModel.setMode(GameMode.SETTINGS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                ) { Text("Settings") }
                Button(
                    onClick = { viewModel.setMode(GameMode.PROGRESS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) { Text("My Progress") }
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: GameViewModel, state: GameState) {
    val context = LocalContext.current
    var genSens by remember { mutableFloatStateOf(state.settings.generalSens) }
    var scopeSens by remember { mutableFloatStateOf(state.settings.scopedSens) }
    var holdToScope by remember { mutableStateOf(state.settings.holdToScope) }
    var drillDuration by remember { mutableFloatStateOf(state.settings.drillDurationMs / 1000f) }
    var leftFireMode by remember { mutableStateOf(state.settings.leftFireMode) }
    var qsEnabled by remember { mutableStateOf(state.settings.quickSwitchEnabled) }
    var preAimEnabled by remember { mutableStateOf(state.settings.preAimMarkerEnabled) }
    var preAimStyle by remember { mutableStateOf(state.settings.preAimMarkerStyle) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A1D))) {
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.8f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 32.dp)
        ) {
            Text("SETTINGS", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(24.dp))
            
            Text("General Sensitivity: ${genSens.toInt()}", color = Color.White)
            Slider(value = genSens, onValueChange = { genSens = it }, valueRange = 0f..100f)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Sniper Scope Sensitivity: ${scopeSens.toInt()}", color = Color.White)
            Slider(value = scopeSens, onValueChange = { scopeSens = it }, valueRange = 0f..100f)

            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Drill Duration: ${drillDuration.toInt()}s", color = Color.White)
            Slider(value = drillDuration, onValueChange = { drillDuration = it }, valueRange = 15f..120f)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hold Fire to Scope", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = holdToScope, onCheckedChange = { holdToScope = it })
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Quick Weapon Switch", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = qsEnabled, onCheckedChange = { qsEnabled = it })
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Center Pre-Aim Marker", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = preAimEnabled, onCheckedChange = { preAimEnabled = it })
            }
            
            if (preAimEnabled) {
                Text("Pre-Aim Marker Style", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    PreAimMarkerStyle.values().forEach { style ->
                        Button(
                            onClick = { preAimStyle = style },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (preAimStyle == style) Color(0xFF1976D2) else Color(0xFF555555)
                            )
                        ) {
                            Text(style.name)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Left Fire Button Mode", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                LeftFireVisibility.values().forEach { mode ->
                    Button(
                        onClick = { leftFireMode = mode },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (leftFireMode == mode) Color(0xFF1976D2) else Color(0xFF555555)
                        )
                    ) {
                        Text(mode.name.replace("_", " "))
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = {
                        val newSettings = state.settings.copy(
                            generalSens = genSens,
                            scopedSens = scopeSens,
                            holdToScope = holdToScope,
                            drillDurationMs = (drillDuration * 1000).toLong(),
                            leftFireMode = leftFireMode,
                            quickSwitchEnabled = qsEnabled,
                            preAimMarkerEnabled = preAimEnabled,
                            preAimMarkerStyle = preAimStyle
                        )
                        viewModel.saveSettings(context, newSettings)
                        viewModel.setMode(GameMode.MENU)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) { Text("Save & Back") }
                Button(
                    onClick = { viewModel.setMode(GameMode.MENU) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                ) { Text("Cancel") }
            }
        }
    }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawParallaxBackground(camX: Float, camY: Float, screenW: Float, screenH: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))
        )
    )
    
    val skyX = (-camX * 0.05f) % 1500f
    val skyY = (-camY * 0.05f)
    for (i in -2..2) {
        val ox = skyX + i * 1500f
        val oy = screenH * 0.5f + skyY
        drawPath(
            Path().apply {
                moveTo(ox, oy + 200f)
                lineTo(ox + 400f, oy - 200f)
                lineTo(ox + 800f, oy + 50f)
                lineTo(ox + 1100f, oy - 100f)
                lineTo(ox + 1500f, oy + 200f)
                close()
            },
            color = Color(0xFF1E293B)
        )
    }

    val midX = (-camX * 0.2f) % 1600f
    val midY = -camY * 0.2f
    for (i in -2..2) {
        val ox = midX + i * 1600f
        val oy = screenH * 0.6f + midY
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(ox + 200f, oy - 150f),
            size = androidx.compose.ui.geometry.Size(150f, 150f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
        )
        drawRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(ox + 600f, oy - 400f),
            size = androidx.compose.ui.geometry.Size(80f, 400f)
        )
    }

    val floorY = screenH * 0.6f + (-camY * 0.5f)
    if (floorY < screenH) {
        drawRect(
            color = Color(0xFF0B131E),
            topLeft = Offset(0f, floorY.coerceAtLeast(0f)),
            size = androidx.compose.ui.geometry.Size(screenW, screenH)
        )
        val fgX = (-camX * 0.8f) % 300f
        val vanishingY = floorY
        for (i in -15..15) {
            val lineX = fgX + i * 300f
            drawLine(
                color = Color(0xFF00FF00).copy(alpha = 0.15f),
                start = Offset(screenW / 2 + (lineX - screenW / 2) * 0.2f, vanishingY),
                end = Offset(screenW / 2 + (lineX - screenW / 2) * 4f, screenH),
                strokeWidth = 2f
            )
        }
        for (i in 1..25) {
            val dist = i * 100f
            val yOffset = dist * dist * 0.0015f
            if (vanishingY + yOffset < screenH && vanishingY + yOffset >= vanishingY) {
                drawLine(
                    color = Color(0xFF00FF00).copy(alpha = 0.15f),
                    start = Offset(0f, vanishingY + yOffset),
                    end = Offset(screenW, vanishingY + yOffset),
                    strokeWidth = 2f
                )
            }
        }
        drawLine(
            color = Color(0xFF00FF00).copy(alpha = 0.4f),
            start = Offset(0f, floorY),
            end = Offset(screenW, floorY),
            strokeWidth = 4f
        )
    }
}

@Composable
fun PlayingScreen(viewModel: GameViewModel, state: GameState) {
    val view = LocalView.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    val playFireSound = { toneGen.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 50); Unit }
    val playSwitchSound = { toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 30); Unit }
    val playHitSound = { isHs: Boolean -> 
        if (isHs) toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 100) 
        else toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 50) 
        Unit
    }
    
    val screenW = with(density) { config.screenWidthDp.dp.toPx() }
    val screenH = with(density) { config.screenHeightDp.dp.toPx() }

    Box(modifier = Modifier
        .fillMaxSize()
        .background(Color(state.backgroundColor))
        .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                viewModel.moveCrosshairDelta(dragAmount.x, dragAmount.y)
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (state.currentDrill != DrillType.REACTION) {
                drawParallaxBackground(state.crosshairPos.x, state.crosshairPos.y, screenW, screenH)
            }

            state.targets.forEach { t ->
                if (t.visible && (state.currentDrill != DrillType.PEEK || t.isPeeking)) {
                    val scale = 30f / t.distance
                    val drawX = (t.position.x - state.crosshairPos.x) * scale + screenW / 2
                    val drawY = (t.position.y - state.crosshairPos.y) * scale + screenH / 2
                    
                    if (state.currentDrill != DrillType.REACTION) {
                        if (t.hasHead) {
                            val headRadius = t.headRadius * scale
                            val bodyWidth = headRadius * 2.5f
                            val bodyHeight = t.radius * scale * 2f
                            drawRoundRect(
                                color = Color(0xFFFF5252).copy(alpha = 0.8f),
                                topLeft = Offset(drawX - bodyWidth / 2, drawY),
                                size = androidx.compose.ui.geometry.Size(bodyWidth, bodyHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                            )
                            drawCircle(
                                color = Color(0xFFFF5252),
                                radius = headRadius,
                                center = Offset(drawX + t.headOffset.x * scale, drawY + t.headOffset.y * scale)
                            )
                        } else {
                            drawCircle(
                                color = Color(0xFFFF5252),
                                radius = t.radius * scale,
                                center = Offset(drawX, drawY)
                            )
                        }
                    }
                }
                
                if (state.currentDrill == DrillType.JUMP_PEEK) {
                    val scale = 30f / t.distance
                    val coverX = (t.position.x - state.crosshairPos.x) * scale + screenW / 2
                    val coverY = (t.baseY - 20f - state.crosshairPos.y) * scale + screenH / 2
                    drawRect(
                        Color(0xFF88CCFF).copy(alpha = 0.8f),
                        topLeft = Offset(coverX - 80f * scale, coverY),
                        size = androidx.compose.ui.geometry.Size(160f * scale, 120f * scale)
                    )
                }
            }

            // Damage Numbers
            state.damageNumbers.forEach { dn ->
                val scale = 30f / dn.distance
                val drawX = (dn.position.x - state.crosshairPos.x) * scale + screenW / 2
                val drawY = (dn.position.y - state.crosshairPos.y) * scale + screenH / 2
                val age = System.currentTimeMillis() - dn.spawnTime
                val progress = (age / 600f).coerceIn(0f, 1f)
                val alpha = 1f - progress
                val yOff = progress * 100f * scale
                val color = if (dn.isHeadshot) android.graphics.Color.RED else android.graphics.Color.YELLOW

                val paint = android.graphics.Paint().apply {
                    this.color = color
                    textSize = (if (dn.isHeadshot) 60f else 40f) * scale
                    isFakeBoldText = true
                    this.alpha = (alpha * 255).toInt()
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                drawContext.canvas.nativeCanvas.drawText(dn.value.toString(), drawX, drawY - yOff, paint)
            }

            val cx = screenW / 2
            val cy = screenH / 2
            
            val reticleColor = if (state.isCrosshairOnTarget) Color.Red else Color.White
            
            // Scope overlay
            if (state.weaponState.isScoped) {
                drawCircle(Color.Black.copy(alpha = 0.05f), radius = screenH * 0.45f, center = Offset(cx, cy), style = Stroke(width = screenW))
                
                // Thin red crosshair with hash marks
                drawLine(Color.Red, Offset(cx - screenW/4, cy), Offset(cx + screenW/4, cy), strokeWidth = 1f)
                drawLine(Color.Red, Offset(cx, cy - screenH/4), Offset(cx, cy + screenH/4), strokeWidth = 1f)
                
                // Hash marks
                for (i in 1..4) {
                    val gap = 40f
                    // Horizontal hashes
                    drawLine(Color.Red, Offset(cx + i * gap, cy - 5f), Offset(cx + i * gap, cy + 5f), strokeWidth = 1f)
                    drawLine(Color.Red, Offset(cx - i * gap, cy - 5f), Offset(cx - i * gap, cy + 5f), strokeWidth = 1f)
                    // Vertical hashes
                    drawLine(Color.Red, Offset(cx - 5f, cy + i * gap), Offset(cx + 5f, cy + i * gap), strokeWidth = 1f)
                    drawLine(Color.Red, Offset(cx - 5f, cy - i * gap), Offset(cx + 5f, cy - i * gap), strokeWidth = 1f)
                }
                
                drawCircle(reticleColor, radius = 3f, center = Offset(cx, cy))
            } else {
                drawLine(reticleColor, Offset(cx - 20f, cy), Offset(cx - 5f, cy), strokeWidth = 4f)
                drawLine(reticleColor, Offset(cx + 5f, cy), Offset(cx + 20f, cy), strokeWidth = 4f)
                drawLine(reticleColor, Offset(cx, cy - 20f), Offset(cx, cy - 5f), strokeWidth = 4f)
                drawLine(reticleColor, Offset(cx, cy + 5f), Offset(cx, cy + 20f), strokeWidth = 4f)
                drawCircle(reticleColor, radius = 3f, center = Offset(cx, cy))
            }
        }
        
        if (state.switchFeedback.isNotEmpty() && System.currentTimeMillis() - state.switchFeedbackTime < 1000) {
            val fColor = if (state.switchFeedback.startsWith("MISFIRE")) Color.Red else if (state.switchFeedback.startsWith("PERFECT")) Color.Green else Color.Yellow
            Text(
                state.switchFeedback,
                color = fColor,
                modifier = Modifier.align(Alignment.Center).padding(top = 100.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        
        if (System.currentTimeMillis() < state.headshotBadgeUntil) {
            Box(modifier = Modifier.align(Alignment.Center).padding(bottom = 120.dp)) {
                Text("💀", fontSize = 64.sp)
            }
        }
        
        if (state.recentKillFeed.isNotEmpty()) {
            Text(
                state.recentKillFeed,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(32.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        val activeElements = state.hudElements.filter { el ->
            if (!el.isVisible) return@filter false
            if (el.type == HudButtonType.LEFT_FIRE) {
                when (state.settings.leftFireMode) {
                    LeftFireVisibility.HIDDEN -> false
                    LeftFireVisibility.SCOPED_ONLY -> state.weaponState.isScoped
                    LeftFireVisibility.ALWAYS -> true
                }
            } else if (el.type == HudButtonType.PRE_AIM_MARKER) {
                state.settings.preAimMarkerEnabled && !state.weaponState.isScoped
            } else if (el.type == HudButtonType.QUICK_SWITCH) {
                state.settings.quickSwitchEnabled
            } else {
                true
            }
        }

        HudLayer(
            elements = activeElements,
            weaponState = state.weaponState,
            holdToScope = state.settings.holdToScope,
            preAimStyle = state.settings.preAimMarkerStyle,
            screenW = screenW,
            screenH = screenH,
            onFireDown = {
                viewModel.handleFirePressed(
                    onPlayHaptic = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                    onPlaySound = { playFireSound() }
                )
            },
            onFireUp = {
                viewModel.handleFireReleased(
                    onPlayHaptic = { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) },
                    onPlaySound = { },
                    onPlayHitSound = playHitSound
                )
            },
            onWeaponSwitch = { slot ->
                viewModel.handleWeaponSwitch(slot, onPlaySound = { playSwitchSound() })
            },
            onQuickSwitch = { viewModel.handleQuickSwitch(onPlaySound = { playSwitchSound() }) },
            onScopeToggle = { viewModel.handleScopeToggle() },
            onMoveCrosshair = { dx, dy -> viewModel.moveCrosshairDelta(dx, dy) },
            onGlooWall = { viewModel.handleGlooWallPressed() }
        )
        
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Score: ${state.score}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Time: ${state.timeRemaining / 1000}s", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { viewModel.setMode(GameMode.MENU) }) { Text("Quit") }
        }
    }
}

@Composable
fun HudLayer(
    elements: List<HudElement>,
    weaponState: WeaponState,
    holdToScope: Boolean,
    preAimStyle: PreAimMarkerStyle = PreAimMarkerStyle.DOT,
    screenW: Float,
    screenH: Float,
    onFireDown: () -> Unit,
    onFireUp: () -> Unit,
    onWeaponSwitch: (Int) -> Unit,
    onQuickSwitch: () -> Unit,
    onScopeToggle: () -> Unit,
    onMoveCrosshair: (Float, Float) -> Unit,
    onGlooWall: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        elements.forEach { el ->
            val isRechambering = weaponState.isRechambering && (el.type == HudButtonType.RIGHT_FIRE || el.type == HudButtonType.LEFT_FIRE || el.type == HudButtonType.SCOPE)
            val alpha = if (isRechambering) 0.2f else el.opacity
            
            Box(
                modifier = Modifier
                    .offset(
                        x = with(LocalDensity.current) { (el.xPercent * screenW).toDp() },
                        y = with(LocalDensity.current) { (el.yPercent * screenH).toDp() }
                    )
                    .size(el.sizeDp.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(if (el.type != HudButtonType.PRE_AIM_MARKER) Color.White.copy(alpha = 0.3f) else Color.Transparent)
                    .pointerInput(el.type, holdToScope) {
                        if (el.type == HudButtonType.RIGHT_FIRE) {
                            awaitPointerEventScope {
                                while(true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.pressed && !it.previousPressed }) {
                                        onFireDown()
                                    }
                                    
                                    val downChange = event.changes.firstOrNull { it.pressed }
                                    if (downChange != null) {
                                        val drag = downChange.positionChange()
                                        if (drag != Offset.Zero) {
                                            onMoveCrosshair(drag.x, drag.y)
                                            downChange.consume()
                                        }
                                    }
                                    
                                    if (event.changes.any { !it.pressed && it.previousPressed }) {
                                        onFireUp()
                                    }
                                }
                            }
                        } else if (el.type == HudButtonType.LEFT_FIRE) {
                            awaitPointerEventScope {
                                while(true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.pressed && !it.previousPressed }) {
                                        onFireDown()
                                    }
                                    if (event.changes.any { !it.pressed && it.previousPressed }) {
                                        onFireUp()
                                    }
                                }
                            }
                        } else if (el.type == HudButtonType.QUICK_SWITCH) {
                            detectTapGestures(onTap = { onQuickSwitch() })
                        } else if (el.type == HudButtonType.GUN1) {
                            detectTapGestures(onTap = { onWeaponSwitch(1) })
                        } else if (el.type == HudButtonType.GUN2) {
                            detectTapGestures(onTap = { onWeaponSwitch(2) })
                        } else if (el.type == HudButtonType.MELEE) {
                            detectTapGestures(onTap = { onWeaponSwitch(3) })
                        } else if (el.type == HudButtonType.SCOPE) {
                            detectTapGestures(onTap = { onScopeToggle() })
                        } else if (el.type == HudButtonType.GLOO_WALL) {
                            detectTapGestures(onTap = { onGlooWall() })
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (el.type == HudButtonType.PRE_AIM_MARKER) {
                    when (preAimStyle) {
                        PreAimMarkerStyle.DOT -> Box(Modifier.size(el.sizeDp.dp * 0.5f).clip(CircleShape).background(Color.White))
                        PreAimMarkerStyle.CIRCLE -> Box(Modifier.size(el.sizeDp.dp * 0.8f).border(2.dp, Color.White, CircleShape))
                        PreAimMarkerStyle.EMOTE -> Text("😸", fontSize = (el.sizeDp * 0.8f).sp)
                    }
                } else {
                    Text(el.type.name.take(3), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SummaryScreen(viewModel: GameViewModel, state: GameState) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A1D))) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("DRILL COMPLETE", color = Color(0xFFFFD700), fontSize = 36.sp, fontWeight = FontWeight.Black)
            Spacer(modifier = Modifier.height(24.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF333333))) {
                Text(
                    text = state.summaryData,
                    modifier = Modifier.padding(24.dp),
                    color = Color.White,
                    fontSize = 20.sp,
                    lineHeight = 30.sp
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { viewModel.startDrill(state.currentDrill) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                ) { Text("Retry Drill") }
                Button(
                    onClick = { viewModel.setMode(GameMode.MENU) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4500))
                ) { Text("Back to Menu") }
                Button(
                    onClick = { viewModel.setMode(GameMode.PROGRESS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) { Text("View Progress") }
            }
        }
    }
}

@Composable
fun ProgressScreen(viewModel: GameViewModel) {
    val history by viewModel.drillHistory.collectAsState()
    var selectedFilter by remember { mutableStateOf("ALL") }
    
    val filters = listOf("ALL") + DrillType.values().map { it.name }
    val filtered = if (selectedFilter == "ALL") history else history.filter { it.drillType == selectedFilter }
    
    val bestScore = history.maxOfOrNull { it.score } ?: 0
    val bestAcc = history.maxOfOrNull { it.accuracy }?.toInt() ?: 0
    val bestReact = history.filter { it.avgReactionTimeMs > 0 }.minOfOrNull { it.avgReactionTimeMs } ?: 0L
    
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A1D))) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PROGRESS & ANALYTICS", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { viewModel.setMode(GameMode.MENU) }) { Text("Back") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard("Highest Score", "$bestScore", Modifier.weight(1f))
                StatCard("Peak Accuracy", "${bestAcc}%", Modifier.weight(1f))
                StatCard("Fastest Reaction", "${bestReact}ms", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            ScrollableTabRow(
                selectedTabIndex = filters.indexOf(selectedFilter),
                containerColor = Color.Transparent,
                contentColor = Color.White,
                edgePadding = 0.dp
            ) {
                filters.forEach { title ->
                    Tab(
                        selected = selectedFilter == title,
                        onClick = { selectedFilter = title },
                        text = { Text(title) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            Box(modifier = Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF222222), RoundedCornerShape(8.dp)).padding(16.dp)) {
                if (filtered.size >= 2) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val maxAcc = 100f
                        val pts = filtered.take(20).reversed()
                        val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
                        
                        val accPath = Path()
                        val hsPath = Path()
                        
                        pts.forEachIndexed { i, record ->
                            val x = i * stepX
                            val yAcc = size.height - (record.accuracy / maxAcc * size.height)
                            val yHs = size.height - (record.headshotRate / maxAcc * size.height)
                            
                            if (i == 0) {
                                accPath.moveTo(x, yAcc)
                                hsPath.moveTo(x, yHs)
                            } else {
                                accPath.lineTo(x, yAcc)
                                hsPath.lineTo(x, yHs)
                            }
                            drawCircle(Color(0xFF00E676), 4f, Offset(x, yAcc))
                            drawCircle(Color(0xFFFF5252), 4f, Offset(x, yHs))
                        }
                        
                        drawPath(accPath, Color(0xFF00E676), style = Stroke(3f))
                        drawPath(hsPath, Color(0xFFFF5252), style = Stroke(3f))
                    }
                } else {
                    Text("Need more data to show trend.", color = Color.Gray, modifier = Modifier.align(Alignment.Center))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered.size) { i ->
                    val item = filtered[i]
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFF333333), RoundedCornerShape(8.dp)).padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(item.drillType, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Score: ${item.score} | Shots: ${item.shotsHit}/${item.totalShots}", color = Color.LightGray, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Acc: ${item.accuracy.toInt()}%", color = Color(0xFF00E676))
                            Text("HS: ${item.headshotRate.toInt()}%", color = Color(0xFFFF5252))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Color(0xFF222222), RoundedCornerShape(8.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HudEditorScreen(viewModel: GameViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    
    val screenW = with(density) { config.screenWidthDp.dp.toPx() }
    val screenH = with(density) { config.screenHeightDp.dp.toPx() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.setReferenceImage(context, uri)
            }
        }
    )
    
    var controlsVisible by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF222222))) {
        val refPath = state.settings.referenceImagePath
        if (state.settings.referenceVisible && refPath != null && java.io.File(refPath).exists()) {
            coil.compose.AsyncImage(
                model = java.io.File(refPath),
                contentDescription = "HUD Reference",
                modifier = Modifier.fillMaxSize().alpha(state.settings.referenceOpacity),
                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawParallaxBackground(state.crosshairPos.x, state.crosshairPos.y, screenW, screenH)
            }
        }
        
        state.hudElements.forEach { el ->
            val isSelected = state.selectedHudElement == el.type
            Box(
                modifier = Modifier
                    .offset(
                        x = with(LocalDensity.current) { (el.xPercent * screenW).toDp() },
                        y = with(LocalDensity.current) { (el.yPercent * screenH).toDp() }
                    )
                    .size(el.sizeDp.dp)
                    .alpha(if (el.isVisible) el.opacity else 0.3f)
                    .clip(CircleShape)
                    .background(if (el.isVisible) Color.White.copy(alpha=0.5f) else Color.Red.copy(alpha=0.3f))
                    .border(if (isSelected) 4.dp else 0.dp, if (isSelected) Color.Yellow else Color.Transparent, CircleShape)
                    .pointerInput(el.type) {
                        detectDragGestures(
                            onDragStart = { viewModel.selectHudElement(el.type) }
                        ) { change, dragAmount ->
                            change.consume()
                            viewModel.updateSelectedHudPosition(dragAmount.x / screenW, dragAmount.y / screenH)
                        }
                    }
                    .clickable { viewModel.selectHudElement(el.type) },
                contentAlignment = Alignment.Center
            ) {
                Text(el.type.name.take(3), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        
        if (controlsVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha=0.8f), RoundedCornerShape(8.dp))
                    .padding(16.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controlsVisible = false }) {
                    Text("⬇️", color = Color.White, fontSize = 20.sp)
                }
                
                val selType = state.selectedHudElement
                val selEl = state.hudElements.find { it.type == selType }
                
                Button(onClick = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))) {
                    Text("Upload BG")
                }

                if (state.settings.referenceImagePath != null) {
                    IconButton(onClick = { viewModel.toggleReferenceVisibility(context) }) {
                        Text(if (state.settings.referenceVisible) "👁" else "🙈", color = Color.White, fontSize = 24.sp)
                    }
                    Column(modifier = Modifier.width(100.dp)) {
                        Text("BG Opacity", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = state.settings.referenceOpacity,
                            onValueChange = { viewModel.updateReferenceOpacity(context, it) },
                            valueRange = 0.1f..1.0f
                        )
                    }
                    IconButton(onClick = { viewModel.removeReferenceImage(context) }) {
                        Text("🗑", color = Color.Red, fontSize = 20.sp)
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))
                
                if (selEl != null) {
                    Column(modifier = Modifier.width(120.dp)) {
                        Text("${selType?.name} Size", color = Color.Yellow, fontSize = 12.sp)
                        Slider(
                            value = selEl.sizeDp,
                            onValueChange = { viewModel.updateSelectedHudSize(it) },
                            valueRange = 40f..140f
                        )
                    }
                    Column(modifier = Modifier.width(120.dp)) {
                        Text("${selType?.name} Opacity", color = Color.Yellow, fontSize = 12.sp)
                        Slider(
                            value = selEl.opacity,
                            onValueChange = { viewModel.updateSelectedHudOpacity(it) },
                            valueRange = 0.1f..1.0f
                        )
                    }
                    IconButton(onClick = { viewModel.updateSelectedHudVisibility(!selEl.isVisible) }) {
                        Text(if (selEl.isVisible) "👁" else "🙈", color = Color.Yellow, fontSize = 24.sp)
                    }
                } else {
                    Text("Select to edit", color = Color.LightGray)
                }
                
                Spacer(modifier = Modifier.width(16.dp))

                Button(onClick = { viewModel.resetHud() }, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) {
                    Text("Reset")
                }
                Button(onClick = { viewModel.saveHud(context); viewModel.setMode(GameMode.MENU) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))) {
                    Text("Save & Exit")
                }
            }
        } else {
            Button(
                onClick = { controlsVisible = true },
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.5f))
            ) {
                Text("⬆️ Show Controls", color = Color.White)
            }
        }
    }
}
