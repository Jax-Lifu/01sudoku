package com.flytech.sudoku.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val FestivePalette = listOf(
    Color(0xFFF59E0B), // Gold
    Color(0xFFFF5A5F), // Coral Red
    Color(0xFF10B981), // Emerald
    Color(0xFF38BDF8), // Sky Blue
    Color(0xFFA855F7), // Violet
    Color(0xFFFBBF24), // Amber
    Color(0xFFF472B6)  // Rose Pink
)

private data class FireworkBurstSpec(
    val centerXFrac: Float,
    val centerYFrac: Float,
    val startProgress: Float,
    val durationProgress: Float,
    val primaryColor: Color,
    val secondaryColor: Color,
    val radiusFrac: Float,
    val sparkCount: Int = 28
)

private data class FireworkSpark(
    val angleRad: Double,
    val speedScale: Float,
    val sizeScale: Float,
    val phaseOffset: Float,
    val useSecondary: Boolean
)

private data class ConfettiParticle(
    val launchFromLeft: Boolean,
    val startDelay: Float,
    val angleRad: Double,
    val speedFrac: Float,
    val widthDp: Float,
    val heightDp: Float,
    val spinSpeed: Float,
    val initialSpin: Float,
    val swayPhase: Float,
    val swayAmpDp: Float,
    val color: Color,
    val isStreamer: Boolean
)

@Composable
fun ScreenErrorOverlay(
    triggerKey: Long,
    isGameOver: Boolean,
    modifier: Modifier = Modifier
) {
    if (triggerKey <= 0L) return

    val progress = remember { Animatable(1f) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey) {
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (isGameOver) 780 else 480,
                easing = LinearEasing
            )
        )
        visible = false
    }

    if (!visible) return

    val errorColor = MaterialTheme.colorScheme.error
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value.coerceIn(0f, 1f)
        val envelope = if (isGameOver) {
            val pulse1 = sin((t / 0.52f).coerceIn(0f, 1f) * PI).toFloat()
            val pulse2 = if (t > 0.35f) {
                sin(((t - 0.35f) / 0.65f).coerceIn(0f, 1f) * PI).toFloat() * 0.9f
            } else {
                0f
            }
            maxOf(pulse1, pulse2)
        } else {
            val attack = (t / 0.14f).coerceIn(0f, 1f)
            val decay = (1f - ((t - 0.14f) / 0.86f).coerceIn(0f, 1f))
            attack * decay * decay
        }
        if (envelope <= 0.005f) return@Canvas

        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = hypot(size.width, size.height) * 0.62f
        val edgeAlpha = (if (isGameOver) 0.50f else 0.36f) * envelope
        val midAlpha = (if (isGameOver) 0.16f else 0.09f) * envelope

        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.56f to errorColor.copy(alpha = midAlpha * 0.25f),
                    0.82f to errorColor.copy(alpha = midAlpha),
                    1.0f to errorColor.copy(alpha = edgeAlpha)
                ),
                center = center,
                radius = outerRadius
            ),
            size = size
        )

        val borderStroke = (if (isGameOver) 8.dp else 5.dp).toPx()
        drawRect(
            color = errorColor.copy(alpha = (if (isGameOver) 0.78f else 0.60f) * envelope),
            topLeft = Offset(borderStroke / 2f, borderStroke / 2f),
            size = Size(size.width - borderStroke, size.height - borderStroke),
            style = Stroke(width = borderStroke)
        )
    }
}

@Composable
fun VictoryCelebrationOverlay(
    celebrationKey: Long,
    praiseText: String,
    isPerfect: Boolean,
    modifier: Modifier = Modifier
) {
    if (celebrationKey <= 0L) return

    val progress = remember { Animatable(0f) }
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(celebrationKey) {
        active = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2800, easing = LinearEasing)
        )
        active = false
    }

    if (!active) return

    val bursts = remember(celebrationKey, isPerfect) {
        val specs = listOf(
            FireworkBurstSpec(0.22f, 0.24f, 0.00f, 0.44f, FestivePalette[0], FestivePalette[1], 0.24f),
            FireworkBurstSpec(0.78f, 0.22f, 0.10f, 0.44f, FestivePalette[2], FestivePalette[3], 0.24f),
            FireworkBurstSpec(0.50f, 0.18f, 0.20f, 0.46f, FestivePalette[4], FestivePalette[5], 0.28f, sparkCount = 32),
            FireworkBurstSpec(0.30f, 0.36f, 0.32f, 0.44f, FestivePalette[3], FestivePalette[6], 0.22f),
            FireworkBurstSpec(0.72f, 0.34f, 0.44f, 0.46f, FestivePalette[1], FestivePalette[0], 0.25f)
        )
        specs.mapIndexed { burstIdx, spec ->
            val sparks = List(spec.sparkCount) { idx ->
                val hash = ((burstIdx * 131 + idx * 977 + celebrationKey.toInt() * 37) and 0x7FFFFFFF)
                val angle = (idx.toDouble() / spec.sparkCount) * 2.0 * PI + ((hash % 17) - 8) * 0.015
                val speed = 0.52f + ((hash / 17) % 100) / 100f * 0.56f
                val sizeScale = 0.7f + ((hash / 1700) % 100) / 100f * 0.65f
                val phase = ((hash / 7) % 628) / 100f
                FireworkSpark(
                    angleRad = angle,
                    speedScale = speed,
                    sizeScale = sizeScale,
                    phaseOffset = phase,
                    useSecondary = idx % 3 == 0
                )
            }
            spec to sparks
        }
    }

    val confetti = remember(celebrationKey) {
        List(85) { i ->
            val seed = (i * 2654435761L + celebrationKey * 97L).toInt() and 0x7FFFFFFF
            val fromLeft = i % 2 == 0
            val baseAngle = if (fromLeft) -0.95 else -(PI - 0.95)
            val spread = (((seed % 100) / 100f) - 0.5f) * 0.95
            ConfettiParticle(
                launchFromLeft = fromLeft,
                startDelay = ((seed / 100) % 18) / 100f,
                angleRad = baseAngle + spread,
                speedFrac = 0.55f + ((seed / 1800) % 100) / 100f * 0.55f,
                widthDp = 5f + ((seed / 29) % 5),
                heightDp = if (i % 5 == 0) 15f else 8f + ((seed / 43) % 5),
                spinSpeed = 420f + ((seed / 71) % 480),
                initialSpin = (seed % 360).toFloat(),
                swayPhase = ((seed / 13) % 628) / 100f,
                swayAmpDp = 10f + ((seed / 19) % 16),
                color = FestivePalette[i % FestivePalette.size],
                isStreamer = i % 5 == 0
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progress.value.coerceIn(0f, 1f)
            val minDim = minOf(size.width, size.height)

            // 1. Aerial fireworks bursts
            for ((spec, sparks) in bursts) {
                val localT = ((t - spec.startProgress) / spec.durationProgress)
                if (localT !in 0f..1f) continue

                val cx = size.width * spec.centerXFrac
                val cy = size.height * spec.centerYFrac
                val maxRadius = minDim * spec.radiusFrac
                val dragProgress = 1f - (1f - localT) * (1f - localT) * (1f - localT)
                val gravityDrop = localT * localT * 52.dp.toPx()

                // Brief central flash at burst ignition
                if (localT < 0.22f) {
                    val flashAlpha = (1f - localT / 0.22f) * 0.65f
                    drawCircle(
                        color = Color.White.copy(alpha = flashAlpha),
                        radius = (8.dp.toPx() + 20.dp.toPx() * (localT / 0.22f)),
                        center = Offset(cx, cy)
                    )
                }

                val alphaBase = if (localT < 0.7f) 1f else ((1f - localT) / 0.3f).coerceIn(0f, 1f)
                for (spark in sparks) {
                    val twinkle = if (localT > 0.45f) {
                        0.6f + 0.4f * sin(localT * 28f + spark.phaseOffset)
                    } else {
                        1f
                    }
                    val alpha = (alphaBase * twinkle).coerceIn(0f, 1f)
                    if (alpha <= 0.02f) continue

                    val dist = maxRadius * spark.speedScale * dragProgress
                    val tailDist = maxRadius * spark.speedScale * (dragProgress - 0.14f).coerceAtLeast(0f)
                    val sx = cx + cos(spark.angleRad).toFloat() * dist
                    val sy = cy + sin(spark.angleRad).toFloat() * dist + gravityDrop
                    val tx = cx + cos(spark.angleRad).toFloat() * tailDist
                    val ty = cy + sin(spark.angleRad).toFloat() * tailDist + gravityDrop * 0.72f

                    val sparkColor = if (spark.useSecondary) spec.secondaryColor else spec.primaryColor
                    val strokeW = (2.6.dp.toPx() * spark.sizeScale * (1f - localT * 0.45f)).coerceAtLeast(1f)
                    drawLine(
                        color = sparkColor.copy(alpha = alpha * 0.85f),
                        start = Offset(tx, ty),
                        end = Offset(sx, sy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.75f),
                        radius = strokeW * 0.65f,
                        center = Offset(sx, sy)
                    )
                }
            }

            // 2. Confetti & streamers
            val gravityPx = size.height * 1.15f
            val launchSpeedBase = hypot(size.width, size.height) * 0.72f
            for (p in confetti) {
                val pt = ((t - p.startDelay) / (1f - p.startDelay)).coerceIn(0f, 1f)
                if (pt <= 0f || pt >= 1f) continue

                val startX = if (p.launchFromLeft) size.width * 0.08f else size.width * 0.92f
                val startY = size.height * 0.30f
                val vx = cos(p.angleRad).toFloat() * launchSpeedBase * p.speedFrac
                val vy = sin(p.angleRad).toFloat() * launchSpeedBase * p.speedFrac
                val dragT = 1f - (1f - pt) * (1f - pt)
                val swayX = sin(pt * 12f + p.swayPhase) * p.swayAmpDp.dp.toPx()
                val px = startX + vx * dragT * 0.7f + swayX
                val py = startY + vy * dragT * 0.55f + 0.5f * gravityPx * pt * pt

                if (py > size.height + 40.dp.toPx()) continue

                val fadeOut = if (pt > 0.78f) ((1f - pt) / 0.22f).coerceIn(0f, 1f) else 1f
                val tumbleScale = (0.3f + 0.7f * kotlin.math.abs(cos(pt * 14f + p.swayPhase)))
                val w = p.widthDp.dp.toPx() * tumbleScale
                val h = p.heightDp.dp.toPx()
                val angleDeg = p.initialSpin + pt * p.spinSpeed

                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = angleDeg, pivot = Offset.Zero)
                }) {
                    drawRect(
                        color = p.color.copy(alpha = 0.92f * fadeOut),
                        topLeft = Offset(-w / 2f, -h / 2f),
                        size = Size(w, h)
                    )
                }
            }
        }

        // 3. Floating praise callout pill during initial celebration
        val t = progress.value.coerceIn(0f, 1f)
        if (praiseText.isNotBlank() && t in 0.03f..0.52f) {
            val localIn = ((t - 0.03f) / 0.10f).coerceIn(0f, 1f)
            val localOut = ((0.52f - t) / 0.10f).coerceIn(0f, 1f)
            val alpha = minOf(localIn, localOut).coerceIn(0f, 1f)
            val popScale = when {
                localIn < 0.7f -> 0.65f + (localIn / 0.7f) * (1.08f - 0.65f)
                localIn < 1f -> 1.08f - ((localIn - 0.7f) / 0.3f) * 0.08f
                else -> 1f
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
                    .widthIn(max = 360.dp)
                    .graphicsLayer {
                        scaleX = popScale
                        scaleY = popScale
                        this.alpha = alpha
                    },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = praiseText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}
