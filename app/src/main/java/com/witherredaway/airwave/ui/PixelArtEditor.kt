package com.witherredaway.airwave.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.NeonPalette
import com.witherredaway.airwave.model.PixelArtDimensions
import com.witherredaway.airwave.model.PixelArtPresets
import com.witherredaway.airwave.render.BannerGrid

@Composable
fun PixelArtEditor(
    pixels: List<Boolean>,
    pixelColors: List<Long>,
    colorMode: ColorMode,
    primaryColorArgb: Long,
    secondaryColorArgb: Long,
    onArtChanged: (List<Boolean>, List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    var eraseMode by remember { mutableStateOf(false) }
    var brushColorArgb by remember { mutableLongStateOf(primaryColorArgb) }
    var showBrushColorPicker by remember { mutableStateOf(false) }

    fun normalizedColors(): MutableList<Long> =
        if (pixelColors.size == PixelArtDimensions.TOTAL) {
            pixelColors.toMutableList()
        } else {
            MutableList(PixelArtDimensions.TOTAL) { 0L }
        }

    fun paintAt(offset: Offset, canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val col = ((offset.x / canvasWidth) * PixelArtDimensions.WIDTH)
            .toInt()
            .coerceIn(0, PixelArtDimensions.WIDTH - 1)
        val row = ((offset.y / canvasHeight) * PixelArtDimensions.HEIGHT)
            .toInt()
            .coerceIn(0, PixelArtDimensions.HEIGHT - 1)
        val idx = row * PixelArtDimensions.WIDTH + col
        if (idx !in pixels.indices) return

        val targetLit = !eraseMode
        val targetColor = if (targetLit) brushColorArgb else 0L
        val currentColor = pixelColors.getOrElse(idx) { 0L }

        if (pixels[idx] != targetLit || currentColor != targetColor) {
            val copyPixels = pixels.toMutableList()
            val copyColors = normalizedColors()
            copyPixels[idx] = targetLit
            copyColors[idx] = targetColor
            onArtChanged(copyPixels, copyColors)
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
                    onClick = { onArtChanged(stamp.pixels, emptyList()) },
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
                .pointerInput(pixels, pixelColors, eraseMode, brushColorArgb) {
                    detectTapGestures { offset ->
                        paintAt(offset, size.width.toFloat(), size.height.toFloat())
                    }
                }
                .pointerInput(pixels, pixelColors, eraseMode, brushColorArgb) {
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
                        val custom = pixelColors.getOrElse(idx) { 0L }
                        val argb = if (custom != 0L) {
                            custom
                        } else {
                            BannerGrid.sampleColorArgb(
                                col = c,
                                row = r,
                                width = PixelArtDimensions.WIDTH,
                                height = PixelArtDimensions.HEIGHT,
                                colorMode = colorMode,
                                primaryArgb = primaryColorArgb,
                                secondaryArgb = secondaryColorArgb
                            )
                        }
                        Color(argb)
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
                onClick = { onArtChanged(PixelArtPresets.empty(), emptyList()) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null)
                Text("Clear", modifier = Modifier.padding(start = 4.dp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Brush Color (per pixel)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))

        val isCustomBrush = NeonPalette.SWATCHES.none { it.second == brushColorArgb }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCustomBrush) Color(brushColorArgb)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = if (isCustomBrush) 2.5.dp else 1.dp,
                        color = if (isCustomBrush) Color.White else MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
                    .clickable {
                        eraseMode = false
                        showBrushColorPicker = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = "Custom brush color",
                    tint = if (isCustomBrush) Color.Black else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            NeonPalette.SWATCHES.forEach { (_, argb) ->
                val selected = !eraseMode && brushColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable {
                            eraseMode = false
                            brushColorArgb = argb
                        }
                )
            }
        }
    }

    if (showBrushColorPicker) {
        ColorPickerDialog(
            title = "Pick Brush Color",
            initialColorArgb = brushColorArgb,
            onDismiss = { showBrushColorPicker = false },
            onColorSelected = { chosen ->
                brushColorArgb = chosen
                eraseMode = false
                showBrushColorPicker = false
            }
        )
    }
}
