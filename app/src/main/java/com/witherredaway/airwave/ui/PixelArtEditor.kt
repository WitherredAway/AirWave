package com.witherredaway.airwave.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.PixelArtDimensions
import com.witherredaway.airwave.model.PixelArtPresets
import com.witherredaway.airwave.render.BannerGrid

@Composable
fun PixelArtEditor(
    pixels: List<Boolean>,
    colorMode: ColorMode,
    primaryColorArgb: Long,
    secondaryColorArgb: Long,
    onPixelsChanged: (List<Boolean>) -> Unit,
    modifier: Modifier = Modifier
) {
    var eraseMode by remember { mutableStateOf(false) }

    fun paintAt(offset: Offset, canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val col = ((offset.x / canvasWidth) * PixelArtDimensions.WIDTH)
            .toInt()
            .coerceIn(0, PixelArtDimensions.WIDTH - 1)
        val row = ((offset.y / canvasHeight) * PixelArtDimensions.HEIGHT)
            .toInt()
            .coerceIn(0, PixelArtDimensions.HEIGHT - 1)
        val idx = row * PixelArtDimensions.WIDTH + col
        val target = !eraseMode
        if (idx in pixels.indices && pixels[idx] != target) {
            val copy = pixels.toMutableList()
            copy[idx] = target
            onPixelsChanged(copy)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelArtPresets.ALL.forEach { stamp ->
                OutlinedButton(
                    onClick = { onPixelsChanged(stamp.pixels) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stamp.name)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PixelArtDimensions.WIDTH.toFloat() / PixelArtDimensions.HEIGHT.toFloat())
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .pointerInput(pixels, eraseMode) {
                    detectTapGestures { offset ->
                        paintAt(offset, size.width.toFloat(), size.height.toFloat())
                    }
                }
                .pointerInput(pixels, eraseMode) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        paintAt(change.position, size.width.toFloat(), size.height.toFloat())
                    }
                }
        ) {
            val cellW = size.width / PixelArtDimensions.WIDTH
            val cellH = size.height / PixelArtDimensions.HEIGHT
            for (r in 0 until PixelArtDimensions.HEIGHT) {
                for (c in 0 until PixelArtDimensions.WIDTH) {
                    val idx = r * PixelArtDimensions.WIDTH + c
                    val isLit = idx < pixels.size && pixels[idx]
                    val fill = if (isLit) {
                        Color(
                            BannerGrid.sampleColorArgb(
                                col = c,
                                row = r,
                                width = PixelArtDimensions.WIDTH,
                                height = PixelArtDimensions.HEIGHT,
                                colorMode = colorMode,
                                primaryArgb = primaryColorArgb,
                                secondaryArgb = secondaryColorArgb
                            )
                        )
                    } else {
                        Color(0xFF141821)
                    }
                    drawRect(
                        color = fill,
                        topLeft = Offset(c * cellW + 1f, r * cellH + 1f),
                        size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !eraseMode,
                onClick = { eraseMode = false },
                label = { Text("Draw") },
                leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null) }
            )
            FilterChip(
                selected = eraseMode,
                onClick = { eraseMode = true },
                label = { Text("Erase") },
                leadingIcon = { Icon(Icons.Default.EditOff, contentDescription = null) }
            )
            Spacer(modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = { onPixelsChanged(PixelArtPresets.empty()) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null)
                Text("Clear", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}
