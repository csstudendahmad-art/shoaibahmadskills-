package com.example.ui.screens

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletTertiary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private enum class GameMode { TITLE, PLAYING, PAUSED, GAME_OVER }

private data class PrismShard(
    var x: Float,
    var y: Float,
    var vy: Float,
    var radius: Float,
    var color: Color,
    var active: Boolean = true
)

private data class ObsidianHazard(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var active: Boolean = true
)

private data class LaserTelegraph(
    var y: Float,
    var timer: Float,
    var isFiring: Boolean = false,
    var hitApplied: Boolean = false
)

private data class SparkParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var color: Color = CyanSecondary
)

private class SynthAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile var muted: Boolean = false

    fun playChime(freqHz: Float) {
        if (muted) return
        playTone(freqHz, durationMs = 75, volume = 0.25f, sweepToHz = freqHz * 1.35f)
    }

    fun playPulse() {
        if (muted) return
        playTone(220f, durationMs = 150, volume = 0.35f, sweepToHz = 680f)
    }

    fun playHit() {
        if (muted) return
        playTone(145f, durationMs = 190, volume = 0.42f, sweepToHz = 55f)
    }

    private fun playTone(startHz: Float, durationMs: Int, volume: Float, sweepToHz: Float) {
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val count = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toFloat() / count
                    val freq = startHz + (sweepToHz - startHz) * t
                    val env = (1f - t) * (1f - t)
                    phase += 2.0 * PI * freq / sampleRate
                    buffer[i] = (sin(phase) * Short.MAX_VALUE * volume * env).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                val track = AudioTrack(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                    buffer.size * 2,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(buffer, 0, buffer.size)
                track.play()
                kotlinx.coroutines.delay(durationMs.toLong() + 40L)
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}

private class PrismGameEngine(private val sfx: SynthAudioPlayer) {
    var width = 1080f
    var height = 1920f

    var playerX = 540f
    var playerY = 1400f
    val playerRadius = 26f
    val trail = ArrayDeque<Offset>(14)

    var score = 0
    var shields = 3
    var combo = 1
    var wave = 1
    var elapsed = 0f
    var pulseCooldown = 0f
    var pulseRingRadius = -1f
    var invulnTimer = 0f
    var hitstopTimer = 0f
    var shakeTimer = 0f

    private var shardSpawnTimer = 0.35f
    private var hazardSpawnTimer = 0.7f
    private var laserSpawnTimer = 6.5f

    val shards = mutableListOf<PrismShard>()
    val hazards = mutableListOf<ObsidianHazard>()
    val lasers = mutableListOf<LaserTelegraph>()
    val particles = List(72) { SparkParticle() }
    private var particleCursor = 0

    fun reset(w: Float, h: Float) {
        if (w > 0f) width = w
        if (h > 0f) height = h
        playerX = width * 0.5f
        playerY = height * 0.76f
        trail.clear()
        score = 0
        shields = 3
        combo = 1
        wave = 1
        elapsed = 0f
        pulseCooldown = 0f
        pulseRingRadius = -1f
        invulnTimer = 0f
        hitstopTimer = 0f
        shakeTimer = 0f
        shardSpawnTimer = 0.25f
        hazardSpawnTimer = 0.7f
        laserSpawnTimer = 6.0f
        shards.clear()
        hazards.clear()
        lasers.clear()
        particles.forEach { it.life = 0f }
    }

    fun steerBy(dx: Float, dy: Float) {
        playerX = (playerX + dx).coerceIn(playerRadius + 16f, width - playerRadius - 16f)
        playerY = (playerY + dy).coerceIn(130f, height - playerRadius - 24f)
    }

    fun triggerPulse(): Boolean {
        if (pulseCooldown > 0f) return false
        pulseCooldown = 3.0f
        pulseRingRadius = playerRadius
        sfx.playPulse()
        spawnBurst(playerX, playerY, CyanSecondary, 14)
        return true
    }

    fun step(rawDt: Float): Boolean {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (hitstopTimer > 0f) {
            hitstopTimer -= dt
            return false
        }

        elapsed += dt
        wave = 1 + (elapsed / 18f).toInt()
        val speedScale = 1f + (wave - 1) * 0.16f

        if (pulseCooldown > 0f) pulseCooldown = (pulseCooldown - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)

        trail.addFirst(Offset(playerX, playerY))
        if (trail.size > 12) trail.removeLast()

        // Expanding shockwave pulse
        if (pulseRingRadius >= 0f) {
            pulseRingRadius += 920f * dt
            hazards.forEach { h ->
                if (h.active && hypot(h.x - playerX, h.y - playerY) <= pulseRingRadius + h.radius) {
                    h.active = false
                    score += 35 * combo
                    spawnBurst(h.x, h.y, CoralPrimary, 10)
                }
            }
            if (pulseRingRadius > width * 0.48f) {
                pulseRingRadius = -1f
            }
        }

        // Spawn shards
        shardSpawnTimer -= dt
        if (shardSpawnTimer <= 0f) {
            shardSpawnTimer = (0.72f - wave * 0.04f).coerceAtLeast(0.32f)
            val colors = listOf(CyanSecondary, CoralPrimary, AmberWarning, EmeraldVerified)
            shards.add(
                PrismShard(
                    x = Random.nextFloat() * (width - 100f) + 50f,
                    y = -30f,
                    vy = (250f + Random.nextFloat() * 140f) * speedScale,
                    radius = 20f,
                    color = colors[Random.nextInt(colors.size)]
                )
            )
        }

        // Spawn hazards
        hazardSpawnTimer -= dt
        if (hazardSpawnTimer <= 0f) {
            hazardSpawnTimer = (0.95f - wave * 0.07f).coerceAtLeast(0.32f)
            val vx = (Random.nextFloat() - 0.5f) * 140f * speedScale
            hazards.add(
                ObsidianHazard(
                    x = Random.nextFloat() * (width - 90f) + 45f,
                    y = -40f,
                    vx = vx,
                    vy = (320f + Random.nextFloat() * 170f) * speedScale,
                    radius = 24f + Random.nextFloat() * 10f
                )
            )
        }

        // Spawn laser telegraphs starting Wave 2
        if (wave >= 2) {
            laserSpawnTimer -= dt
            if (laserSpawnTimer <= 0f) {
                laserSpawnTimer = (6.5f - wave * 0.35f).coerceAtLeast(2.8f)
                lasers.add(
                    LaserTelegraph(
                        y = (playerY + (Random.nextFloat() - 0.5f) * 260f)
                            .coerceIn(180f, height - 120f),
                        timer = 1.1f
                    )
                )
            }
        }

        // Move & collide shards
        shards.forEach { s ->
            s.y += s.vy * dt
            if (s.active && hypot(s.x - playerX, s.y - playerY) <= s.radius + playerRadius + 10f) {
                s.active = false
                score += 50 * combo
                combo = (combo + 1).coerceAtMost(8)
                sfx.playChime(520f + combo * 65f)
                spawnBurst(s.x, s.y, s.color, 10)
            }
            if (s.y > height + 50f) {
                if (s.active) combo = 1
                s.active = false
            }
        }
        shards.removeAll { !it.active }

        // Move & collide hazards
        hazards.forEach { h ->
            h.x += h.vx * dt
            h.y += h.vy * dt
            if (h.x < h.radius || h.x > width - h.radius) h.vx = -h.vx

            if (h.active && invulnTimer <= 0f &&
                hypot(h.x - playerX, h.y - playerY) <= h.radius + playerRadius - 4f
            ) {
                h.active = false
                onPlayerDamaged(h.x, h.y)
            }
            if (h.y > height + 60f) h.active = false
        }
        hazards.removeAll { !it.active }

        // Update lasers
        val laserIterator = lasers.iterator()
        while (laserIterator.hasNext()) {
            val l = laserIterator.next()
            l.timer -= dt
            if (!l.isFiring && l.timer <= 0f) {
                l.isFiring = true
                l.timer = 0.42f
                sfx.playToneCheck()
            } else if (l.isFiring) {
                if (!l.hitApplied && invulnTimer <= 0f && kotlin.math.abs(playerY - l.y) <= playerRadius + 14f) {
                    l.hitApplied = true
                    onPlayerDamaged(playerX, l.y)
                }
                if (l.timer <= 0f) laserIterator.remove()
            }
        }

        // Update particles
        particles.forEach { p ->
            if (p.life > 0f) {
                p.life -= dt
                p.x += p.vx * dt
                p.y += p.vy * dt
            }
        }

        return shields <= 0
    }

    private fun SynthAudioPlayer.playToneCheck() {
        playChime(310f)
    }

    private fun onPlayerDamaged(hx: Float, hy: Float) {
        shields = (shields - 1).coerceAtLeast(0)
        combo = 1
        invulnTimer = 1.35f
        hitstopTimer = 0.045f
        shakeTimer = 0.25f
        sfx.playHit()
        spawnBurst(hx, hy, CrimsonError, 18)
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
        repeat(count) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val speed = 120f + Random.nextFloat() * 340f
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed
            p.maxLife = 0.35f + Random.nextFloat() * 0.25f
            p.life = p.maxLife
            p.color = color
        }
    }
}

@Composable
fun PrismArcadeGameScreen(
    highScore: Int,
    onScoreSubmitted: (Int) -> Unit,
    onExitGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(GameMode.TITLE) }
    var isMuted by remember { mutableStateOf(false) }
    var hudScore by remember { mutableIntStateOf(0) }
    var hudShields by remember { mutableIntStateOf(3) }
    var hudCombo by remember { mutableIntStateOf(1) }
    var hudWave by remember { mutableIntStateOf(1) }
    var pulseReady by remember { mutableStateOf(true) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val sfx = remember { SynthAudioPlayer() }
    val engine = remember { PrismGameEngine(sfx) }

    DisposableEffect(Unit) {
        onDispose { sfx.release() }
    }

    LaunchedEffect(isMuted) {
        sfx.muted = isMuted
    }

    LaunchedEffect(mode) {
        if (mode == GameMode.PLAYING) {
            var lastNanos = 0L
            while (mode == GameMode.PLAYING) {
                withFrameNanos { now ->
                    if (lastNanos != 0L) {
                        val dt = (now - lastNanos) / 1_000_000_000f
                        val dead = engine.step(dt)
                        hudScore = engine.score
                        hudShields = engine.shields
                        hudCombo = engine.combo
                        hudWave = engine.wave
                        pulseReady = engine.pulseCooldown <= 0f
                        frameTick = now
                        if (dead) {
                            onScoreSubmitted(engine.score)
                            mode = GameMode.GAME_OVER
                        }
                    }
                    lastNanos = now
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07090F))
            .onSizeChanged { size ->
                engine.width = size.width.toFloat().coerceAtLeast(300f)
                engine.height = size.height.toFloat().coerceAtLeast(500f)
            }
    ) {
        // Active Play Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(mode) {
                    if (mode == GameMode.PLAYING) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            engine.steerBy(dragAmount.x, dragAmount.y)
                        }
                    }
                }
                .pointerInput(mode) {
                    if (mode == GameMode.PLAYING) {
                        detectTapGestures {
                            engine.triggerPulse()
                        }
                    }
                }
        ) {
            // Read frameTick so Canvas invalidates each frame
            val tick = frameTick
            val shakeOffset = if (engine.shakeTimer > 0f && tick >= 0L) {
                Offset(
                    (Random.nextFloat() - 0.5f) * 18f,
                    (Random.nextFloat() - 0.5f) * 18f
                )
            } else {
                Offset.Zero
            }

            drawBackdropGrid(size, engine.elapsed, shakeOffset)

            if (mode == GameMode.PLAYING || mode == GameMode.PAUSED || mode == GameMode.GAME_OVER) {
                // Lasers
                engine.lasers.forEach { l ->
                    val y = l.y + shakeOffset.y
                    if (!l.isFiring) {
                        drawLine(
                            color = AmberWarning.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3f
                        )
                    } else {
                        drawRect(
                            color = CrimsonError.copy(alpha = 0.88f),
                            topLeft = Offset(0f, y - 12f),
                            size = Size(size.width, 24f)
                        )
                    }
                }

                // Shards
                engine.shards.forEach { s ->
                    val cx = s.x + shakeOffset.x
                    val cy = s.y + shakeOffset.y
                    drawDiamond(cx, cy, s.radius, s.color)
                }

                // Obsidian hazards
                engine.hazards.forEach { h ->
                    val cx = h.x + shakeOffset.x
                    val cy = h.y + shakeOffset.y
                    drawCircle(
                        color = Color(0xFF1F1624),
                        radius = h.radius,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = CrimsonError,
                        radius = h.radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 4f)
                    )
                }

                // Shockwave ring
                if (engine.pulseRingRadius > 0f) {
                    drawCircle(
                        color = CyanSecondary.copy(alpha = 0.7f),
                        radius = engine.pulseRingRadius,
                        center = Offset(engine.playerX, engine.playerY),
                        style = Stroke(width = 6f)
                    )
                }

                // Player ribbon trail
                engine.trail.forEachIndexed { idx, pt ->
                    val alpha = (1f - idx.toFloat() / 12f) * 0.32f
                    drawCircle(
                        color = CyanSecondary.copy(alpha = alpha),
                        radius = engine.playerRadius * (1f - idx * 0.05f),
                        center = pt + shakeOffset
                    )
                }

                // Player prism
                val visible = engine.invulnTimer <= 0f || ((engine.invulnTimer * 16).toInt() % 2 == 0)
                if (visible) {
                    drawDiamond(
                        engine.playerX + shakeOffset.x,
                        engine.playerY + shakeOffset.y,
                        engine.playerRadius,
                        Color.White
                    )
                    drawDiamond(
                        engine.playerX + shakeOffset.x,
                        engine.playerY + shakeOffset.y,
                        engine.playerRadius * 0.58f,
                        CyanSecondary
                    )
                }

                // Particles
                engine.particles.forEach { p ->
                    if (p.life > 0f) {
                        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                        drawCircle(
                            color = p.color.copy(alpha = alpha),
                            radius = 6f * alpha + 2f,
                            center = Offset(p.x, p.y) + shakeOffset
                        )
                    }
                }
            }
        }

        // Top HUD Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onExitGame,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xAA151922), CircleShape)
                    .testTag("game_exit_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Exit game",
                    tint = Color.White
                )
            }

            if (mode == GameMode.PLAYING || mode == GameMode.PAUSED) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC151922),
                    border = BorderStroke(1.dp, Color(0xFF2F374A))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$hudScore",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White
                        )
                        Text(
                            text = "x$hudCombo",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = AmberWarning
                        )
                        Text(
                            text = "W$hudWave",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletTertiary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(3) { idx ->
                                Icon(
                                    imageVector = Icons.Outlined.Favorite,
                                    contentDescription = null,
                                    tint = if (idx < hudShields) CoralPrimary else Color(0xFF3A4154),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mode == GameMode.PLAYING || mode == GameMode.PAUSED) {
                    IconButton(
                        onClick = {
                            mode = if (mode == GameMode.PLAYING) GameMode.PAUSED else GameMode.PLAYING
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xAA151922), CircleShape)
                            .testTag("game_pause_button")
                    ) {
                        Icon(
                            imageVector = if (mode == GameMode.PLAYING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Pause or resume",
                            tint = Color.White
                        )
                    }
                }
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xAA151922), CircleShape)
                        .testTag("game_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                        contentDescription = "Toggle audio",
                        tint = Color.White
                    )
                }
            }
        }

        // Pulse readiness pill during play
        if (mode == GameMode.PLAYING) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (pulseReady) CyanSecondary.copy(alpha = 0.2f) else Color(0x99151922),
                border = BorderStroke(1.dp, if (pulseReady) CyanSecondary else Color(0xFF2F374A)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
            ) {
                Text(
                    text = if (pulseReady) "PULSE READY · TAP TO SHATTER" else "RECHARGING PULSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pulseReady) CyanSecondary else Color(0xFF94A3B8),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Title Screen Overlay
        if (mode == GameMode.TITLE) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797341819443),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x9907090F),
                                    Color(0xE607090F)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 360.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "LUMEN PRISM",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AmberWarning.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "BEST SCORE: $highScore",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = AmberWarning,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            engine.reset(engine.width, engine.height)
                            hudScore = 0
                            hudShields = 3
                            hudCombo = 1
                            hudWave = 1
                            mode = GameMode.PLAYING
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("game_start_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Arcade Run")
                    }
                    Text(
                        text = "Drag to steer · Tap to pulse shockwave",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // Pause / Game Over Modal
        if (mode == GameMode.PAUSED || mode == GameMode.GAME_OVER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA07090F)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (mode == GameMode.PAUSED) "Game Paused" else "Run Complete",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Score: $hudScore · Best: ${maxOf(highScore, hudScore)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = AmberWarning
                        )
                        if (mode == GameMode.PAUSED) {
                            Button(
                                onClick = { mode = GameMode.PLAYING },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("game_resume_button")
                            ) {
                                Text("Resume")
                            }
                        }
                        Button(
                            onClick = {
                                engine.reset(engine.width, engine.height)
                                hudScore = 0
                                hudShields = 3
                                hudCombo = 1
                                hudWave = 1
                                mode = GameMode.PLAYING
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanSecondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("game_restart_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Again")
                        }
                        OutlinedButton(
                            onClick = onExitGame,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("game_modal_exit_button")
                        ) {
                            Text("Back to AI Lab")
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBackdropGrid(size: Size, elapsed: Float, shakeOffset: Offset) {
    val spacing = 88f
    val yOffset = (elapsed * 140f) % spacing
    val lineColor = Color(0xFF172033)
    var x = 0f
    while (x < size.width) {
        drawLine(lineColor, Offset(x + shakeOffset.x, 0f), Offset(x + shakeOffset.x, size.height), 1.5f)
        x += spacing
    }
    var y = yOffset
    while (y < size.height) {
        drawLine(lineColor, Offset(0f, y + shakeOffset.y), Offset(size.width, y + shakeOffset.y), 1.5f)
        y += spacing
    }
}

private fun DrawScope.drawDiamond(cx: Float, cy: Float, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(cx, cy - radius)
        lineTo(cx + radius * 0.82f, cy)
        lineTo(cx, cy + radius)
        lineTo(cx - radius * 0.82f, cy)
        close()
    }
    drawPath(path, color = color)
}
