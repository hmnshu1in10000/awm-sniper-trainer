package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

val Context.dataStore by preferencesDataStore(name = "game_settings")

enum class LeftFireVisibility { ALWAYS, SCOPED_ONLY, HIDDEN }

enum class GameMode {
    MENU, SETTINGS, HUD_EDITOR, PLAYING, SUMMARY, PROGRESS
}

enum class DrillType {
    REACTION, SPOTTING, TRACKING, COMBO, PEEK, HEADSHOT, ENDLESS, GLOO_WALL, JUMP_PEEK
}

enum class HudButtonType {
    RIGHT_FIRE, LEFT_FIRE, SCOPE, GUN1, GUN2, MELEE, QUICK_SWITCH, RELOAD, JOYSTICK, GLOO_WALL, PRE_AIM_MARKER
}

enum class PreAimMarkerStyle { DOT, CIRCLE, EMOTE }

data class HudElement(
    val type: HudButtonType,
    val xPercent: Float,
    val yPercent: Float,
    val sizeDp: Float,
    val opacity: Float = 0.8f,
    val isVisible: Boolean = true
)

data class Target(
    val id: Int,
    var position: Offset,
    val baseY: Float = position.y,
    val radius: Float = 60f,
    val hasHead: Boolean = false,
    val headOffset: Offset = Offset(0f, -40f),
    val headRadius: Float = 20f,
    var visible: Boolean = true,
    var velocity: Offset = Offset.Zero,
    var peekTimer: Long = 0L,
    var isPeeking: Boolean = true,
    var isJumping: Boolean = false,
    var jumpTimer: Long = 0L,
    val spawnTime: Long = System.currentTimeMillis(),
    val distance: Float = 30f
)

data class DamageNumber(
    val id: Int,
    val value: Int,
    val position: Offset,
    val distance: Float,
    val isHeadshot: Boolean,
    val spawnTime: Long = System.currentTimeMillis()
)

data class WeaponState(
    val isScoped: Boolean = false,
    val isRechambering: Boolean = false,
    val currentGun: Int = 1,
    val lastFirePressedTime: Long = 0L,
    val lastFireReleasedTime: Long = 0L
)

data class SettingsState(
    val generalSens: Float = 50f,
    val scopedSens: Float = 50f,
    val holdToScope: Boolean = true,
    val referenceImagePath: String? = null,
    val referenceOpacity: Float = 0.8f,
    val referenceVisible: Boolean = true,
    val drillDurationMs: Long = 30000L,
    val leftFireMode: LeftFireVisibility = LeftFireVisibility.SCOPED_ONLY,
    val quickSwitchEnabled: Boolean = true,
    val preAimMarkerEnabled: Boolean = true,
    val preAimMarkerStyle: PreAimMarkerStyle = PreAimMarkerStyle.DOT
)

data class GameState(
    val mode: GameMode = GameMode.MENU,
    val currentDrill: DrillType = DrillType.SPOTTING,
    val hudElements: List<HudElement> = defaultHud(),
    val settings: SettingsState = SettingsState(),
    val weaponState: WeaponState = WeaponState(),
    val targets: List<Target> = emptyList(),
    val damageNumbers: List<DamageNumber> = emptyList(),
    val crosshairPos: Offset = Offset(1000f, 500f),
    val isCrosshairOnTarget: Boolean = false,
    val score: Int = 0,
    val shotsFired: Int = 0,
    val shotsHit: Int = 0,
    val headshots: Int = 0,
    val drillStartTime: Long = 0L,
    val timeRemaining: Long = 30000L,
    val backgroundColor: Int = 0xFF121212.toInt(),
    val selectedHudElement: HudButtonType? = null,
    val summaryData: String = "",
    val cumulativeReactionTimeMs: Long = 0L,
    val reactionCount: Int = 0,
    val awaitingGlooWallSince: Long = 0L,
    val headshotBadgeUntil: Long = 0L,
    val recentKillFeed: String = "",
    val switchFeedback: String = "",
    val switchFeedbackTime: Long = 0L
)

fun defaultHud() = listOf(
    HudElement(HudButtonType.JOYSTICK, 0.15f, 0.7f, 150f, 0.4f),
    HudElement(HudButtonType.RIGHT_FIRE, 0.85f, 0.7f, 120f, 0.6f),
    HudElement(HudButtonType.LEFT_FIRE, 0.15f, 0.4f, 100f, 0.6f),
    HudElement(HudButtonType.SCOPE, 0.85f, 0.4f, 100f, 0.6f),
    HudElement(HudButtonType.GUN1, 0.8f, 0.1f, 80f, 0.8f),
    HudElement(HudButtonType.GUN2, 0.9f, 0.1f, 80f, 0.8f),
    HudElement(HudButtonType.MELEE, 0.7f, 0.1f, 60f, 0.8f),
    HudElement(HudButtonType.QUICK_SWITCH, 0.25f, 0.9f, 100f, 0.6f),
    HudElement(HudButtonType.RELOAD, 0.8f, 0.2f, 80f, 0.6f),
    HudElement(HudButtonType.GLOO_WALL, 0.35f, 0.8f, 100f, 0.8f),
    HudElement(HudButtonType.PRE_AIM_MARKER, 0.5f, 0.5f, 15f, 0.8f)
)

class GameViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val db = AppDatabase.getDatabase(context)
        @Suppress("UNCHECKED_CAST")
        return GameViewModel(db.drillDao()) as T
    }
}

class GameViewModel(private val drillDao: DrillDao) : ViewModel() {
    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    val drillHistory = drillDao.getAllRecords().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val RECHAMBER_TIME = 1400L
    private var rechamberJob: Job? = null
    private var nextDamageId = 0

    init {
        viewModelScope.launch {
            while (true) {
                delay(16) // ~60 FPS
                if (_state.value.mode == GameMode.PLAYING) {
                    updateGameLoop()
                }
            }
        }
    }

    private fun updateGameLoop() {
        _state.update { current ->
            val now = System.currentTimeMillis()
            val newTime = current.timeRemaining - 16
            if (newTime <= 0) {
                endDrill(current)
                return@update current
            }

            // Update targets
            val updatedTargets = current.targets.mapNotNull { t ->
                if (current.currentDrill == DrillType.TRACKING || current.currentDrill == DrillType.ENDLESS) {
                    var newX = t.position.x + t.velocity.x
                    var newY = t.position.y + t.velocity.y
                    var velX = t.velocity.x
                    var velY = t.velocity.y
                    
                    if (newX < 100f || newX > 3000f) velX *= -1
                    if (newY < 100f || newY > 1500f) velY *= -1

                    t.copy(position = Offset(newX, newY), velocity = Offset(velX, velY))
                } else if (current.currentDrill == DrillType.PEEK) {
                    if (now - t.peekTimer > 500) {
                        t.copy(isPeeking = !t.isPeeking, peekTimer = now)
                    } else t
                } else if (current.currentDrill == DrillType.JUMP_PEEK) {
                    val age = now - t.jumpTimer
                    if (age > 600) {
                        null // Remove target after 600ms
                    } else {
                        val jumpOffset = 150f * Math.sin(Math.PI * age / 600.0).toFloat()
                        t.copy(position = Offset(t.position.x, t.baseY - jumpOffset))
                    }
                } else {
                    t
                }
            }.toMutableList()

            // Reaction drill logic
            var newBg = current.backgroundColor
            if (current.currentDrill == DrillType.REACTION) {
                if (updatedTargets.isEmpty() && newBg == 0xFF121212.toInt()) {
                    if (Random.nextFloat() < 0.01f) {
                        newBg = 0xFF4CAF50.toInt()
                        updatedTargets.add(Target(Random.nextInt(), Offset.Zero, visible = false, spawnTime = now))
                    }
                }
            }

            // Spawning targets
            if (updatedTargets.isEmpty() && current.currentDrill != DrillType.REACTION) {
                spawnTarget(current.currentDrill, updatedTargets, now)
            }

            // Remove old damage numbers
            val updatedDamage = current.damageNumbers.filter { now - it.spawnTime < 600 }

            val isCrosshairOnTarget = updatedTargets.any { t ->
                if (current.currentDrill == DrillType.PEEK && !t.isPeeking) return@any false
                val dx = current.crosshairPos.x - t.position.x
                val dy = current.crosshairPos.y - t.position.y
                val distSq = dx * dx + dy * dy
                var hitHead = false
                if (t.hasHead) {
                    val hx = current.crosshairPos.x - (t.position.x + t.headOffset.x)
                    val hy = current.crosshairPos.y - (t.position.y + t.headOffset.y)
                    if (hx * hx + hy * hy <= t.headRadius * t.headRadius) {
                        hitHead = true
                    }
                }
                hitHead || (distSq <= t.radius * t.radius)
            }
            
            var newKillFeed = current.recentKillFeed
            if (now > current.headshotBadgeUntil) {
                newKillFeed = ""
            }

            current.copy(
                timeRemaining = newTime,
                targets = updatedTargets,
                backgroundColor = newBg,
                damageNumbers = updatedDamage,
                isCrosshairOnTarget = isCrosshairOnTarget,
                recentKillFeed = newKillFeed
            )
        }
    }

    private fun spawnTarget(drill: DrillType, list: MutableList<Target>, now: Long) {
        val x = Random.nextFloat() * 2000f + 500f
        val y = Random.nextFloat() * 600f + 200f
        val d = Random.nextFloat() * 80f + 40f // 40m to 120m long distance
        
        when (drill) {
            DrillType.SPOTTING -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, distance = d))
            }
            DrillType.TRACKING -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, velocity = Offset(Random.nextFloat()*10-5, Random.nextFloat()*10-5), distance = d))
            }
            DrillType.HEADSHOT -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, hasHead = true, distance = d))
            }
            DrillType.PEEK -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, peekTimer = now, isPeeking = true, distance = d))
            }
            DrillType.COMBO -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, distance = d))
                list.add(Target(Random.nextInt(), Offset(x + 200f, y), baseY = y, distance = d))
            }
            DrillType.GLOO_WALL -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, hasHead = true, distance = d))
            }
            DrillType.JUMP_PEEK -> {
                val baseY = y + 150f
                list.add(Target(Random.nextInt(), Offset(x, baseY), baseY = baseY, hasHead = true, distance = d, isJumping = true, jumpTimer = now))
            }
            else -> {
                list.add(Target(Random.nextInt(), Offset(x, y), baseY = y, distance = d))
            }
        }
    }

    fun startDrill(drill: DrillType) {
        _state.update {
            it.copy(
                mode = GameMode.PLAYING,
                currentDrill = drill,
                targets = emptyList(),
                damageNumbers = emptyList(),
                score = 0,
                shotsFired = 0,
                shotsHit = 0,
                headshots = 0,
                cumulativeReactionTimeMs = 0L,
                reactionCount = 0,
                awaitingGlooWallSince = 0L,
                headshotBadgeUntil = 0L,
                recentKillFeed = "",
                timeRemaining = it.settings.drillDurationMs,
                backgroundColor = 0xFF121212.toInt(),
                drillStartTime = System.currentTimeMillis(),
                weaponState = WeaponState()
            )
        }
        rechamberJob?.cancel()
    }

    private fun endDrill(current: GameState) {
        val accuracy = if (current.shotsFired > 0) (current.shotsHit.toFloat() / current.shotsFired * 100).toInt() else 0
        val hsRate = if (current.shotsHit > 0) (current.headshots.toFloat() / current.shotsHit * 100).toInt() else 0
        val summary = """
            Score: ${current.score}
            Accuracy: $accuracy%
            Headshots: $hsRate%
            Total Shots: ${current.shotsFired}
        """.trimIndent()
        
        val avgReact = if (current.reactionCount > 0) current.cumulativeReactionTimeMs / current.reactionCount else 0L
        
        val record = DrillRecord(
            drillType = current.currentDrill.name,
            score = current.score,
            totalShots = current.shotsFired,
            shotsHit = current.shotsHit,
            headshots = current.headshots,
            accuracy = accuracy.toFloat(),
            headshotRate = hsRate.toFloat(),
            avgReactionTimeMs = avgReact
        )
        
        viewModelScope.launch {
            drillDao.insertRecord(record)
        }

        _state.update { it.copy(mode = GameMode.SUMMARY, summaryData = summary) }
    }

    fun setMode(mode: GameMode) {
        _state.update { it.copy(mode = mode, selectedHudElement = null) }
        rechamberJob?.cancel()
    }

    fun handleFirePressed(onPlayHaptic: () -> Unit, onPlaySound: () -> Unit) {
        _state.update { s ->
            if (s.weaponState.isRechambering) return@update s
            var w = s.weaponState.copy(lastFirePressedTime = System.currentTimeMillis())
            if (s.settings.holdToScope) {
                w = w.copy(isScoped = true)
            }
            s.copy(weaponState = w)
        }
    }

    fun handleFireReleased(onPlayHaptic: () -> Unit, onPlaySound: () -> Unit, onPlayHitSound: (Boolean) -> Unit) {
        var s = _state.value
        if (s.weaponState.isRechambering) {
            _state.update { it.copy(weaponState = it.weaponState.copy(isScoped = false, lastFireReleasedTime = System.currentTimeMillis())) }
            return
        }

        onPlaySound()
        onPlayHaptic()

        var hit = false
        var hs = false
        var newScore = s.score
        var newCumReact = s.cumulativeReactionTimeMs
        var newReactCount = s.reactionCount

        val updatedTargets = s.targets.toMutableList()
        val toRemove = mutableListOf<Target>()
        val newDamageNumbers = s.damageNumbers.toMutableList()

        var newKillFeed = s.recentKillFeed
        var newHsBadge = s.headshotBadgeUntil
        var newAwaitingGlooWallSince = s.awaitingGlooWallSince

        if (s.currentDrill == DrillType.REACTION) {
            if (s.backgroundColor == 0xFF4CAF50.toInt()) {
                val target = updatedTargets.firstOrNull()
                if (target != null) {
                    val reactTime = System.currentTimeMillis() - target.spawnTime
                    newScore += (2000 - reactTime).toInt().coerceAtLeast(10)
                    toRemove.add(target)
                    hit = true
                    newCumReact += reactTime
                    newReactCount += 1
                }
            } else {
                newScore -= 50
            }
        } else {
            for (t in updatedTargets) {
                if (s.currentDrill == DrillType.PEEK && !t.isPeeking) continue

                val dx = s.crosshairPos.x - t.position.x
                val dy = s.crosshairPos.y - t.position.y
                val distSq = dx * dx + dy * dy
                
                var hitHead = false
                if (t.hasHead) {
                    val hx = s.crosshairPos.x - (t.position.x + t.headOffset.x)
                    val hy = s.crosshairPos.y - (t.position.y + t.headOffset.y)
                    if (hx * hx + hy * hy <= t.headRadius * t.headRadius) {
                        hitHead = true
                    }
                }

                if (hitHead) {
                    hit = true
                    hs = true
                    val distBonus = (t.distance - 30f).coerceAtLeast(0f) * 2
                    val dmg = 300 + distBonus.toInt()
                    newScore += dmg
                    toRemove.add(t)
                    newDamageNumbers.add(DamageNumber(nextDamageId++, dmg, Offset(t.position.x, t.position.y + t.headOffset.y), t.distance, true))
                    
                    newCumReact += System.currentTimeMillis() - t.spawnTime
                    newReactCount += 1
                    
                    newHsBadge = System.currentTimeMillis() + 1500L
                    newKillFeed = "Eliminated Target [Sniper Headshot]"
                    break
                } else if (distSq <= t.radius * t.radius) {
                    hit = true
                    val distBonus = (t.distance - 30f).coerceAtLeast(0f)
                    val dmg = 150 + distBonus.toInt()
                    newScore += dmg
                    newDamageNumbers.add(DamageNumber(nextDamageId++, dmg, Offset(t.position.x, t.position.y), t.distance, false))
                    if (s.currentDrill != DrillType.HEADSHOT) {
                        toRemove.add(t)
                    }
                    
                    newCumReact += System.currentTimeMillis() - t.spawnTime
                    newReactCount += 1
                    break
                }
            }
        }

        updatedTargets.removeAll(toRemove)
        
        if (s.currentDrill == DrillType.GLOO_WALL && hit) {
            newAwaitingGlooWallSince = System.currentTimeMillis()
        }

        _state.update {
            it.copy(
                targets = updatedTargets,
                damageNumbers = newDamageNumbers,
                score = newScore,
                shotsFired = it.shotsFired + 1,
                shotsHit = it.shotsHit + (if (hit) 1 else 0),
                headshots = it.headshots + (if (hs) 1 else 0),
                cumulativeReactionTimeMs = newCumReact,
                reactionCount = newReactCount,
                awaitingGlooWallSince = newAwaitingGlooWallSince,
                headshotBadgeUntil = newHsBadge,
                recentKillFeed = newKillFeed,
                backgroundColor = 0xFF121212.toInt(),
                weaponState = it.weaponState.copy(isScoped = false, isRechambering = true)
            )
        }

        rechamberJob?.cancel()
        rechamberJob = viewModelScope.launch {
            delay(RECHAMBER_TIME)
            _state.update { 
                it.copy(weaponState = it.weaponState.copy(isRechambering = false))
            }
        }
    }

    fun handleScopeToggle() {
        _state.update { s ->
            if (s.weaponState.isRechambering) return@update s
            s.copy(weaponState = s.weaponState.copy(isScoped = !s.weaponState.isScoped))
        }
    }

    fun handleWeaponSwitch(slot: Int, onPlaySound: () -> Unit) {
        val s = _state.value
        if (s.weaponState.currentGun == slot) return
        
        onPlaySound()
        rechamberJob?.cancel()
        
        val now = System.currentTimeMillis()
        var feedback = ""
        val diff = now - s.weaponState.lastFireReleasedTime
        
        if (s.weaponState.lastFirePressedTime > s.weaponState.lastFireReleasedTime) {
            feedback = "MISFIRE! Switched before firing"
        } else if (diff in 30..150) {
            feedback = "PERFECT SWITCH!"
        } else if (diff > 400 && s.weaponState.isRechambering) {
            feedback = "LATE SWITCH! Bolt locked"
        }
        
        _state.update { current ->
            current.copy(
                weaponState = current.weaponState.copy(
                    currentGun = slot,
                    isRechambering = false,
                    isScoped = false,
                    lastFirePressedTime = 0L,
                    lastFireReleasedTime = 0L
                ),
                switchFeedback = feedback,
                switchFeedbackTime = if (feedback.isNotEmpty()) now else current.switchFeedbackTime
            )
        }
    }

    fun handleQuickSwitch(onPlaySound: () -> Unit) {
        val s = _state.value
        onPlaySound()
        rechamberJob?.cancel()
        
        val now = System.currentTimeMillis()
        var feedback = ""
        val diff = now - s.weaponState.lastFireReleasedTime
        
        if (s.weaponState.lastFirePressedTime > s.weaponState.lastFireReleasedTime) {
            feedback = "MISFIRE! Switched before firing"
        } else if (diff in 30..150) {
            feedback = "PERFECT SWITCH!"
        } else if (diff > 400 && s.weaponState.isRechambering) {
            feedback = "LATE SWITCH! Bolt locked"
        }
        
        _state.update { current ->
            val nextGun = if (current.weaponState.currentGun == 1) 2 else 1
            current.copy(
                weaponState = current.weaponState.copy(
                    currentGun = nextGun,
                    isRechambering = false,
                    isScoped = false,
                    lastFirePressedTime = 0L,
                    lastFireReleasedTime = 0L
                ),
                switchFeedback = feedback,
                switchFeedbackTime = if (feedback.isNotEmpty()) now else current.switchFeedbackTime
            )
        }
    }

    fun handleGlooWallPressed() {
        val s = _state.value
        if (s.currentDrill == DrillType.GLOO_WALL && s.awaitingGlooWallSince > 0) {
            val reaction = System.currentTimeMillis() - s.awaitingGlooWallSince
            if (reaction <= 500) {
                _state.update { it.copy(score = it.score + 500, awaitingGlooWallSince = 0L) }
            } else {
                _state.update { it.copy(awaitingGlooWallSince = 0L) }
            }
        }
    }

    fun moveCrosshairDelta(dx: Float, dy: Float) {
        _state.update { s ->
            val isScoped = s.weaponState.isScoped
            val sens = if (isScoped) s.settings.scopedSens else s.settings.generalSens
            // Scale sensitivity: 50 -> 1.0f, 100 -> 2.0f, 0 -> 0.1f
            val mult = (sens / 50f).coerceAtLeast(0.1f)
            
            val current = s.crosshairPos
            val newX = (current.x + dx * mult).coerceIn(-1000f, 4000f)
            val newY = (current.y + dy * mult).coerceIn(-500f, 2500f)
            s.copy(crosshairPos = Offset(newX, newY))
        }
    }

    // HUD Editor
    fun selectHudElement(type: HudButtonType?) {
        _state.update { it.copy(selectedHudElement = type) }
    }

    fun updateSelectedHudPosition(dxPercent: Float, dyPercent: Float) {
        _state.update { s ->
            val sel = s.selectedHudElement ?: return@update s
            val elements = s.hudElements.map {
                if (it.type == sel) {
                    it.copy(
                        xPercent = (it.xPercent + dxPercent).coerceIn(0f, 1f),
                        yPercent = (it.yPercent + dyPercent).coerceIn(0f, 1f)
                    )
                } else it
            }
            s.copy(hudElements = elements)
        }
    }

    fun updateSelectedHudSize(sizeDp: Float) {
        _state.update { s ->
            val sel = s.selectedHudElement ?: return@update s
            val elements = s.hudElements.map {
                if (it.type == sel) it.copy(sizeDp = sizeDp) else it
            }
            s.copy(hudElements = elements)
        }
    }

    fun updateSelectedHudOpacity(opacity: Float) {
        _state.update { s ->
            val sel = s.selectedHudElement ?: return@update s
            val elements = s.hudElements.map {
                if (it.type == sel) it.copy(opacity = opacity) else it
            }
            s.copy(hudElements = elements)
        }
    }

    fun updateSelectedHudVisibility(isVisible: Boolean) {
        _state.update { s ->
            val sel = s.selectedHudElement ?: return@update s
            val elements = s.hudElements.map {
                if (it.type == sel) it.copy(isVisible = isVisible) else it
            }
            s.copy(hudElements = elements)
        }
    }

    fun resetHud() {
        _state.update { it.copy(hudElements = defaultHud(), selectedHudElement = null) }
    }

    // Storage
    fun loadHud(context: Context) {
        viewModelScope.launch {
            context.dataStore.data.collect { prefs ->
                val str = prefs[stringPreferencesKey("hud_layout_v2")]
                if (str != null) {
                    try {
                        val arr = JSONArray(str)
                        val list = mutableListOf<HudElement>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            list.add(HudElement(
                                HudButtonType.valueOf(obj.getString("type")),
                                obj.getDouble("xPercent").toFloat(),
                                obj.getDouble("yPercent").toFloat(),
                                obj.getDouble("sizeDp").toFloat(),
                                obj.getDouble("opacity").toFloat(),
                                obj.optBoolean("isVisible", true)
                            ))
                        }
                        _state.update { it.copy(hudElements = list) }
                    } catch (e: Exception) { e.printStackTrace() }
                }
                
                val genSens = prefs[floatPreferencesKey("general_sens")] ?: 50f
                val scopeSens = prefs[floatPreferencesKey("scoped_sens")] ?: 50f
                val hts = prefs[booleanPreferencesKey("hold_to_scope")] ?: true
                val refPath = prefs[stringPreferencesKey("ref_image_path")]
                val refOp = prefs[floatPreferencesKey("ref_opacity")] ?: 0.8f
                val refVis = prefs[booleanPreferencesKey("ref_visible")] ?: true
                val drillDur = prefs[androidx.datastore.preferences.core.longPreferencesKey("drill_duration")] ?: 30000L
                val leftFire = prefs[stringPreferencesKey("left_fire_mode")]?.let { LeftFireVisibility.valueOf(it) } ?: LeftFireVisibility.SCOPED_ONLY
                val qsEnabled = prefs[booleanPreferencesKey("quick_switch_enabled")] ?: true
                val preAimEnabled = prefs[booleanPreferencesKey("pre_aim_enabled")] ?: true
                val preAimStyle = prefs[stringPreferencesKey("pre_aim_style")]?.let { PreAimMarkerStyle.valueOf(it) } ?: PreAimMarkerStyle.DOT
                _state.update { it.copy(settings = SettingsState(genSens, scopeSens, hts, refPath, refOp, refVis, drillDur, leftFire, qsEnabled, preAimEnabled, preAimStyle)) }
            }
        }
    }

    fun saveHud(context: Context) {
        viewModelScope.launch {
            val arr = JSONArray()
            _state.value.hudElements.forEach {
                val obj = JSONObject()
                obj.put("type", it.type.name)
                obj.put("xPercent", it.xPercent.toDouble())
                obj.put("yPercent", it.yPercent.toDouble())
                obj.put("sizeDp", it.sizeDp.toDouble())
                obj.put("opacity", it.opacity.toDouble())
                obj.put("isVisible", it.isVisible)
                arr.put(obj)
            }
            context.dataStore.edit { prefs ->
                prefs[stringPreferencesKey("hud_layout_v2")] = arr.toString()
            }
        }
    }

    fun saveSettings(context: Context, newSettings: SettingsState) {
        _state.update { it.copy(settings = newSettings) }
        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                prefs[floatPreferencesKey("general_sens")] = newSettings.generalSens
                prefs[floatPreferencesKey("scoped_sens")] = newSettings.scopedSens
                prefs[booleanPreferencesKey("hold_to_scope")] = newSettings.holdToScope
                if (newSettings.referenceImagePath != null) {
                    prefs[stringPreferencesKey("ref_image_path")] = newSettings.referenceImagePath
                } else {
                    prefs.remove(stringPreferencesKey("ref_image_path"))
                }
                prefs[floatPreferencesKey("ref_opacity")] = newSettings.referenceOpacity
                prefs[booleanPreferencesKey("ref_visible")] = newSettings.referenceVisible
                prefs[androidx.datastore.preferences.core.longPreferencesKey("drill_duration")] = newSettings.drillDurationMs
                prefs[stringPreferencesKey("left_fire_mode")] = newSettings.leftFireMode.name
                prefs[booleanPreferencesKey("quick_switch_enabled")] = newSettings.quickSwitchEnabled
                prefs[booleanPreferencesKey("pre_aim_enabled")] = newSettings.preAimMarkerEnabled
                prefs[stringPreferencesKey("pre_aim_style")] = newSettings.preAimMarkerStyle.name
            }
        }
    }

    fun setReferenceImage(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val file = java.io.File(context.filesDir, "hud_reference.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                val newSettings = _state.value.settings.copy(referenceImagePath = file.absolutePath, referenceVisible = true)
                saveSettings(context, newSettings)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateReferenceOpacity(context: Context, opacity: Float) {
        val newSettings = _state.value.settings.copy(referenceOpacity = opacity)
        saveSettings(context, newSettings)
    }

    fun toggleReferenceVisibility(context: Context) {
        val newSettings = _state.value.settings.copy(referenceVisible = !_state.value.settings.referenceVisible)
        saveSettings(context, newSettings)
    }

    fun removeReferenceImage(context: Context) {
        viewModelScope.launch {
            try {
                val file = java.io.File(context.filesDir, "hud_reference.png")
                if (file.exists()) file.delete()
            } catch (e: Exception) {}
            val newSettings = _state.value.settings.copy(referenceImagePath = null)
            saveSettings(context, newSettings)
        }
    }
}
