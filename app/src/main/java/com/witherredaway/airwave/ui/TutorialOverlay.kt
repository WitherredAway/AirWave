package com.witherredaway.airwave.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class TutorialStep(
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val illustration: TutorialIllustration
)

private enum class TutorialIllustration {
    WAVE_ARC,
    MODES_COMPARE,
    HAPTICS_RHYTHM,
    MIRROR_TEST,
    EDITOR_PRESETS
}

private val TUTORIAL_STEPS = listOf(
    TutorialStep(
        title = "How AirWave Works",
        subtitle = "Turn your phone into a floating light banner.",
        bullets = listOf(
            "Hold your phone upright in portrait with the screen facing AWAY from you (toward friends or a mirror).",
            "Tap START WAVING — the screen turns pure black at max brightness.",
            "Wave your forearm side-to-side like a windshield wiper. As the screen sweeps, it paints your message in mid-air.",
            "Tap anywhere on the black screen to stop."
        ),
        illustration = TutorialIllustration.WAVE_ARC
    ),
    TutorialStep(
        title = "POV Strip vs Slit Window",
        subtitle = "Pick the mode that fits your lighting and wave speed.",
        bullets = listOf(
            "POV Strip (Nokia 3220 style): flashes a single vertical LED column on pure black. Looks magical in pitch-dark rooms and long-exposure photos, needs brisk steady waves.",
            "Slit Window: turns your whole screen into a moving window over a giant virtual sign. Much easier to read in dim rooms, on 60Hz screens, or with slower relaxed waves.",
            "LED Dots gives the classic glowing diode look; Sharp Blocks gives maximum brightness."
        ),
        illustration = TutorialIllustration.MODES_COMPARE
    ),
    TutorialStep(
        title = "Nailing the Wave Rhythm",
        subtitle = "Let haptics guide your swing while the screen faces away.",
        bullets = listOf(
            "Tuck your elbow near your side and pivot your forearm smoothly across a ~45° arc.",
            "Edge Haptics gives a light tap at both ends of your message so you know when to reverse direction.",
            "Too narrow or wide? Adjust Swing Sensitivity (higher = smaller wave needed).",
            "Prefer a fixed beat? Turn on Auto-Pace Metronome and wave in time with the taps."
        ),
        illustration = TutorialIllustration.HAPTICS_RHYTHM
    ),
    TutorialStep(
        title = "Test It Solo in a Mirror",
        subtitle = "Best way to see what everyone else sees.",
        bullets = listOf(
            "Turn on Mirror Mode so letters aren't backwards in the reflection.",
            "Dim the lights and stand about 1.5–2 meters (5–6 ft) from a mirror.",
            "Face your phone screen toward the mirror, tap START WAVING, and wave side-to-side.",
            "Pro tip: film yourself with another phone in Night / Long-Exposure mode to capture the full glowing trail!"
        ),
        illustration = TutorialIllustration.MIRROR_TEST
    ),
    TutorialStep(
        title = "Text, Pixel Art & Presets",
        subtitle = "Customize messages, drawings, and colors in seconds.",
        bullets = listOf(
            "Switch between Text (up to 20 chars) and the 24×16 Pixel Art canvas.",
            "In Pixel Art, drag to draw/erase or tap built-in stamps (Heart, Smiley, Star, Arrow, Ghost, Music).",
            "Try Solid, Gradient, or Rainbow colors — the Mid-Air Preview shows how it'll look live.",
            "Tap the Bookmark icon in the top-right to save your favorites for quick switching."
        ),
        illustration = TutorialIllustration.EDITOR_PRESETS
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TutorialOverlay(
    onDismiss: () -> Unit,
    onTryMirrorTest: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { TUTORIAL_STEPS.size })
    val scope = rememberCoroutineScope()

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (startNs == 0L) startNs = ns
                animTimeSec = ((ns - startNs) * 1e-9).toFloat()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HOW TO USE  •  ${pagerState.currentPage + 1}/${TUTORIAL_STEPS.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tutorial",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Swipeable steps
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val step = TUTORIAL_STEPS[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TutorialIllustrationBox(
                        illustration = step.illustration,
                        timeSec = animTimeSec
                    )

                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = step.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        step.bullets.forEachIndexed { idx, bullet ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Page indicator dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(TUTORIAL_STEPS.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }

            // Navigation buttons
            val isLast = pagerState.currentPage == TUTORIAL_STEPS.lastIndex
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerState.currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Back")
                    }
                } else {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Skip")
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (isLast) {
                    OutlinedButton(
                        onClick = onTryMirrorTest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Mirror Test")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Got it", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Next", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialIllustrationBox(
    illustration: TutorialIllustration,
    timeSec: Float
) {
    val cyan = Color(0xFFFFAB00)
    val pink = Color(0xFFFF3D00)
    val amber = Color(0xFFFFD54F)
    val outline = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .border(1.dp, outline, RoundedCornerShape(16.dp))
    ) {
        val w = size.width
        val h = size.height
        val swing = sin(timeSec * 2.4f) // -1..1

        when (illustration) {
            TutorialIllustration.WAVE_ARC -> {
                val pivot = Offset(w * 0.5f, h * 0.92f)
                val radius = h * 0.62f

                // Dashed arc trail
                drawArc(
                    color = cyan.copy(alpha = 0.35f),
                    startAngle = -140f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(pivot.x - radius, pivot.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(
                        width = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                    )
                )

                // Floating light dots along the arc
                for (i in 0..8) {
                    val deg = -132f + i * 10.5f
                    val rad = deg * (PI / 180.0)
                    val px = pivot.x + (radius * cos(rad)).toFloat()
                    val py = pivot.y + (radius * sin(rad)).toFloat()
                    drawCircle(color = cyan.copy(alpha = 0.25f), radius = 10f, center = Offset(px, py))
                    drawCircle(color = cyan, radius = 4.5f, center = Offset(px, py))
                }

                // Animated swinging phone
                val angleDeg = swing * 38f
                rotate(degrees = angleDeg, pivot = pivot) {
                    val phoneW = 28f
                    val phoneH = 52f
                    val topLeft = Offset(pivot.x - phoneW / 2f, pivot.y - radius - phoneH / 2f)
                    drawRoundRect(
                        color = Color(0xFF1F2736),
                        topLeft = topLeft,
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = cyan,
                        topLeft = topLeft,
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2.5f)
                    )
                    // Glowing LED strip on phone
                    for (dot in 0..4) {
                        drawCircle(
                            color = pink,
                            radius = 3f,
                            center = Offset(pivot.x, topLeft.y + 10f + dot * 8f)
                        )
                    }
                }
            }

            TutorialIllustration.MODES_COMPARE -> {
                val midX = w * 0.5f
                drawLine(
                    color = Color.White.copy(alpha = 0.15f),
                    start = Offset(midX, 16f),
                    end = Offset(midX, h - 16f),
                    strokeWidth = 2f
                )
                // Left: POV Strip (thin bright vertical LED column)
                val leftCenter = midX * 0.5f + swing * 24f
                for (r in 0..6) {
                    val y = 26f + r * 16f
                    drawCircle(color = amber.copy(alpha = 0.28f), radius = 10f, center = Offset(leftCenter, y))
                    drawCircle(color = amber, radius = 5f, center = Offset(leftCenter, y))
                }
                // Right: Slit Window (wide glowing window)
                val rightBase = midX + (w - midX) * 0.5f
                val winW = 74f
                val winLeft = rightBase - winW / 2f + swing * 24f
                drawRoundRect(
                    color = cyan.copy(alpha = 0.14f),
                    topLeft = Offset(winLeft, 20f),
                    size = Size(winW, h - 40f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = cyan,
                    topLeft = Offset(winLeft, 20f),
                    size = Size(winW, h - 40f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2f)
                )
                for (c in 0..4) {
                    for (r in 0..5) {
                        if ((c + r) % 2 == 0) {
                            drawCircle(
                                color = cyan,
                                radius = 4f,
                                center = Offset(winLeft + 13f + c * 12f, 34f + r * 16f)
                            )
                        }
                    }
                }
            }

            TutorialIllustration.HAPTICS_RHYTHM -> {
                val leftEdge = w * 0.20f
                val rightEdge = w * 0.80f
                val y = h * 0.5f
                val posX = w * 0.5f + swing * (w * 0.30f)

                drawLine(
                    color = Color.White.copy(alpha = 0.18f),
                    start = Offset(leftEdge, y),
                    end = Offset(rightEdge, y),
                    strokeWidth = 4f
                )

                // Edge pulse rings when near edges
                val leftPulse = ((leftEdge + 40f - posX) / 40f).coerceIn(0f, 1f)
                val rightPulse = ((posX - (rightEdge - 40f)) / 40f).coerceIn(0f, 1f)

                drawCircle(color = pink.copy(alpha = 0.25f + leftPulse * 0.6f), radius = 14f + leftPulse * 14f, center = Offset(leftEdge, y), style = Stroke(3f))
                drawCircle(color = pink.copy(alpha = 0.25f + rightPulse * 0.6f), radius = 14f + rightPulse * 14f, center = Offset(rightEdge, y), style = Stroke(3f))

                // Moving phone indicator
                drawRoundRect(
                    color = cyan,
                    topLeft = Offset(posX - 14f, y - 24f),
                    size = Size(28f, 48f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }

            TutorialIllustration.MIRROR_TEST -> {
                // Mirror pane on right
                val mirrorX = w * 0.72f
                drawRoundRect(
                    color = Color(0xFF1A2636),
                    topLeft = Offset(mirrorX, 18f),
                    size = Size(w * 0.20f, h - 36f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = cyan.copy(alpha = 0.6f),
                    topLeft = Offset(mirrorX, 18f),
                    size = Size(w * 0.20f, h - 36f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.5f)
                )

                // Phone on left facing mirror
                val phoneX = w * 0.24f
                val phoneY = h * 0.5f + swing * 18f
                drawRoundRect(
                    color = Color(0xFF222A3A),
                    topLeft = Offset(phoneX - 10f, phoneY - 26f),
                    size = Size(20f, 52f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawLine(
                    color = pink,
                    start = Offset(phoneX + 10f, phoneY - 20f),
                    end = Offset(phoneX + 10f, phoneY + 20f),
                    strokeWidth = 4f
                )

                // Light beam arrows to mirror
                drawLine(
                    color = pink.copy(alpha = 0.5f),
                    start = Offset(phoneX + 16f, phoneY),
                    end = Offset(mirrorX - 8f, phoneY),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )

                // Reflected glowing dots inside mirror
                for (r in 0..4) {
                    drawCircle(
                        color = cyan,
                        radius = 4.5f,
                        center = Offset(mirrorX + w * 0.10f, 40f + r * 18f)
                    )
                }
            }

            TutorialIllustration.EDITOR_PRESETS -> {
                val cols = 12
                val rows = 6
                val gridW = w * 0.72f
                val gridH = h * 0.72f
                val startX = (w - gridW) * 0.5f
                val startY = (h - gridH) * 0.5f
                val cellW = gridW / cols
                val cellH = gridH / rows
                val heartCoords = setOf(
                    3 to 1, 4 to 1, 7 to 1, 8 to 1,
                    2 to 2, 3 to 2, 4 to 2, 5 to 2, 6 to 2, 7 to 2, 8 to 2, 9 to 2,
                    3 to 3, 4 to 3, 5 to 3, 6 to 3, 7 to 3, 8 to 3,
                    4 to 4, 5 to 4, 6 to 4, 7 to 4,
                    5 to 5, 6 to 5
                )
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val lit = (c to r) in heartCoords
                        val color = if (lit) {
                            if (c < cols / 2) pink else cyan
                        } else {
                            Color(0xFF141923)
                        }
                        drawRect(
                            color = color,
                            topLeft = Offset(startX + c * cellW + 2f, startY + r * cellH + 2f),
                            size = Size(cellW - 4f, cellH - 4f)
                        )
                    }
                }
            }
        }
    }
}
