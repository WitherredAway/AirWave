package com.witherredaway.airwave.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.witherredaway.airwave.model.ContentType
import com.witherredaway.airwave.model.DisplayMode
import com.witherredaway.airwave.model.DotStyle
import com.witherredaway.airwave.model.WaveConfig
import com.witherredaway.airwave.motion.AndroidMotionController
import com.witherredaway.airwave.motion.SwingDirection
import com.witherredaway.airwave.motion.SwingMotionTracker
import com.witherredaway.airwave.motion.SwingState
import com.witherredaway.airwave.render.BannerGrid
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@Composable
fun WaveScreen(
    config: WaveConfig,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val grid = remember(config.contentType, config.text, config.pixelArt, config.mirrorMode) {
        val base = when (config.contentType) {
            ContentType.TEXT -> BannerGrid.fromText(config.text)
            ContentType.PIXEL_ART -> BannerGrid.fromPixelArt(config.pixelArt)
        }
        if (config.mirrorMode) base.mirrored() else base
    }

    val tracker = remember {
        SwingMotionTracker(
            sensitivity = config.sensitivity,
            mirrorMode = false
        )
    }

    LaunchedEffect(config.sensitivity) {
        tracker.sensitivity = config.sensitivity
    }

    var swingState by remember {
        mutableStateOf(SwingState(phase = 0.5f, direction = SwingDirection.IDLE, isActive = false))
    }

    val motionController = remember(context) {
        AndroidMotionController(
            context = context,
            tracker = tracker,
            onStateUpdated = { state -> swingState = state }
        )
    }

    LaunchedEffect(config.hapticsEnabled) {
        motionController.hapticsEnabled = config.hapticsEnabled
    }

    // Immersive fullscreen + max brightness + highest refresh rate (90/120Hz) + wake lock
    DisposableEffect(context) {
        val activity = context as? Activity
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val originalDisplayModeId = window?.attributes?.preferredDisplayModeId ?: 0
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }

        val highestRefreshModeId = runCatching {
            val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                activity?.display
            } else {
                @Suppress("DEPRECATION")
                activity?.windowManager?.defaultDisplay
            }
            display?.supportedModes
                ?.maxByOrNull { it.refreshRate }
                ?.modeId
                ?: 0
        }.getOrDefault(0)

        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.attributes = window?.attributes?.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            if (highestRefreshModeId != 0) {
                preferredDisplayModeId = highestRefreshModeId
            }
        }
        insetsController?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            motionController.stop()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window?.attributes?.apply {
                screenBrightness = originalBrightness
                preferredDisplayModeId = originalDisplayModeId
            }
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Drive either live sensors or auto-pace metronome
    DisposableEffect(config.autoPace) {
        if (!config.autoPace) {
            motionController.start()
        } else {
            motionController.stop()
        }
        onDispose {
            motionController.stop()
        }
    }

    LaunchedEffect(config.autoPace, config.autoPaceHz, config.hapticsEnabled) {
        if (config.autoPace) {
            tracker.reset()
            while (true) {
                withFrameNanos { frameNs ->
                    val state = tracker.sampleAutoPace(frameNs, config.autoPaceHz)
                    if (state.edgeTriggered != null) {
                        motionController.triggerEdgeHaptic()
                    }
                    swingState = state
                }
            }
        }
    }

    // Brief hint that fades out completely so screen is pure OLED black
    var showHint by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(2200)
        showHint = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures { onExit() }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = Color.Black, size = size)

            when (config.displayMode) {
                DisplayMode.POV_STRIP -> {
                    // Blank the LED strip when stationary so pausing doesn't leave a bright vertical bar
                    if (swingState.isActive || config.autoPace) {
                        drawPovStrip(
                            grid = grid,
                            config = config,
                            phase = swingState.phase
                        )
                    }
                }
                DisplayMode.SLIT_WINDOW -> drawSlitWindow(
                    grid = grid,
                    config = config,
                    phase = swingState.phase
                )
            }
        }

        AnimatedVisibility(
            visible = showHint,
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (config.autoPace) {
                        "Wave in time with the haptic taps"
                    } else {
                        "Wave phone side to side"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Text(
                    text = "Tap anywhere to stop",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPovStrip(
    grid: BannerGrid,
    config: WaveConfig,
    phase: Float
) {
    // Phase already includes mirror flip from SwingMotionTracker
    val col = grid.columnAt(phase = phase, mirror = false)
    val verticalMargin = size.height * 0.08f
    val usableHeight = (size.height - verticalMargin * 2f).coerceAtLeast(1f)
    val cellH = usableHeight / grid.height
    val stripWidth = min(size.width * 0.14f, cellH * 1.15f)
    val centerX = size.width * 0.5f
    val dotRadius = min(stripWidth, cellH) * 0.44f

    for (row in 0 until grid.height) {
        if (!grid.isLit(col, row)) continue
        val color = Color(
            BannerGrid.sampleColorArgb(
                col = col,
                row = row,
                width = grid.width,
                height = grid.height,
                colorMode = config.colorMode,
                primaryArgb = config.primaryColorArgb,
                secondaryArgb = config.secondaryColorArgb
            )
        )
        val cy = verticalMargin + (row + 0.5f) * cellH

        when (config.dotStyle) {
            DotStyle.LED_DOTS -> {
                drawCircle(
                    color = color.copy(alpha = 0.32f),
                    radius = dotRadius * 1.75f,
                    center = Offset(centerX, cy)
                )
                drawCircle(
                    color = color,
                    radius = dotRadius,
                    center = Offset(centerX, cy)
                )
            }
            DotStyle.SOLID_BLOCKS -> {
                drawRect(
                    color = color,
                    topLeft = Offset(centerX - stripWidth * 0.5f, verticalMargin + row * cellH),
                    size = Size(stripWidth, cellH * 0.94f)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSlitWindow(
    grid: BannerGrid,
    config: WaveConfig,
    phase: Float
) {
    val verticalMargin = size.height * 0.10f
    val usableHeight = (size.height - verticalMargin * 2f).coerceAtLeast(1f)
    val cellH = usableHeight / grid.height

    // Show a window of ~6..8 columns across the phone width, smoothly gliding across the full banner
    val visibleCols = max(5f, min(9f, size.width / cellH))
    val maxStartCol = (grid.width - visibleCols).coerceAtLeast(0f)
    val startColF = phase.coerceIn(0f, 1f) * maxStartCol
    val cellW = size.width / visibleCols

    val firstCol = floor(startColF).toInt().coerceIn(0, grid.width - 1)
    val lastCol = ceil(startColF + visibleCols).toInt().coerceIn(0, grid.width - 1)
    val dotRadius = min(cellW, cellH) * 0.42f

    for (col in firstCol..lastCol) {
        val xLeft = (col - startColF) * cellW
        val cx = xLeft + cellW * 0.5f

        for (row in 0 until grid.height) {
            if (!grid.isLit(col, row)) continue
            val color = Color(
                BannerGrid.sampleColorArgb(
                    col = col,
                    row = row,
                    width = grid.width,
                    height = grid.height,
                    colorMode = config.colorMode,
                    primaryArgb = config.primaryColorArgb,
                    secondaryArgb = config.secondaryColorArgb
                )
            )
            val cy = verticalMargin + (row + 0.5f) * cellH

            when (config.dotStyle) {
                DotStyle.LED_DOTS -> {
                    drawCircle(
                        color = color.copy(alpha = 0.25f),
                        radius = dotRadius * 1.5f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = color,
                        radius = dotRadius,
                        center = Offset(cx, cy)
                    )
                }
                DotStyle.SOLID_BLOCKS -> {
                    drawRect(
                        color = color,
                        topLeft = Offset(xLeft, verticalMargin + row * cellH),
                        size = Size(cellW * 0.94f, cellH * 0.94f)
                    )
                }
            }
        }
    }
}
