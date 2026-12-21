package com.witherredaway.airwave.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BookmarkAdd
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import kotlin.math.abs

private const val MAX_UNDO_STEPS = 40

@Composable
fun PixelArtEditor(
    pixels: List<Boolean>,
    pixelColors: List<Long>,
    colorMode: ColorMode,
    primaryColorArgb: Long,
    secondaryColorArgb: Long,
    onArtChanged: (List<Boolean>, List<Long>) -> Unit,
    onSavePreset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var eraseMode by remember { mutableStateOf(false) }
    var brushColorArgb by remember { mutableLongStateOf(primaryColorArgb) }
    val undoStack = remember { mutableStateListOf<Pair<List<Boolean>, List<Long>>>() }

    val latestPixels by rememberUpdatedState(pixels)
    val latestColors by rememberUpdatedState(pixelColors)
    val latestEraseMode by rememberUpdatedState(eraseMode)
    val latestBrushColor by rememberUpdatedState(brushColorArgb)
    val latestOnArtChanged by rememberUpdatedState(onArtChanged)

    fun pushUndoSnapshot(p: List<Boolean>, c: List<Long>) {
        if (undoStack.size >= MAX_UNDO_STEPS) {
            undoStack.removeAt(0)
        }
        undoStack.add(p.toList() to c.toList())
    }

    fun applyWholeArt(nextPixels: List<Boolean>, nextColors: List<Long>) {
        if (nextPixels != latestPixels || nextColors != latestColors) {
            pushUndoSnapshot(latestPixels, latestColors)
            latestOnArtChanged(nextPixels, nextColors)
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
                    onClick = { applyWholeArt(stamp.pixels, emptyList()) },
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
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        val widthF = size.width.toFloat()
                        val heightF = size.height.toFloat()
                        if (widthF <= 0f || heightF <= 0f) return@awaitEachGesture

                        val workingPixels = if (latestPixels.size == PixelArtDimensions.TOTAL) {
                            latestPixels.toMutableList()
                        } else {
                            MutableList(PixelArtDimensions.TOTAL) { false }
                        }
                        val workingColors = if (latestColors.size == PixelArtDimensions.TOTAL) {
                            latestColors.toMutableList()
                        } else {
                            MutableList(PixelArtDimensions.TOTAL) { 0L }
                        }
                        val targetLit = !latestEraseMode
                        val targetColor = if (targetLit) latestBrushColor else 0L
                        var pushedUndoForStroke = false

                        fun toCell(pos: Offset): Pair<Int, Int> {
                            val col = ((pos.x / widthF) * PixelArtDimensions.WIDTH)
                                .toInt()
                                .coerceIn(0, PixelArtDimensions.WIDTH - 1)
                            val row = ((pos.y / heightF) * PixelArtDimensions.HEIGHT)
                                .toInt()
                                .coerceIn(0, PixelArtDimensions.HEIGHT - 1)
                            return col to row
                        }

                        fun paintSegment(fromCol: Int, fromRow: Int, toCol: Int, toRow: Int) {
                            var changed = false
                            forEachLineCell(fromCol, fromRow, toCol, toRow) { c, r ->
                                val idx = r * PixelArtDimensions.WIDTH + c
                                if (workingPixels[idx] != targetLit || workingColors[idx] != targetColor) {
                                    if (!pushedUndoForStroke) {
                                        pushUndoSnapshot(workingPixels, workingColors)
                                        pushedUndoForStroke = true
                                    }
                                    workingPixels[idx] = targetLit
                                    workingColors[idx] = targetColor
                                    changed = true
                                }
                            }
                            if (changed) {
                                latestOnArtChanged(workingPixels.toList(), workingColors.toList())
                            }
                        }

                        var (lastCol, lastRow) = toCell(down.position)
                        paintSegment(lastCol, lastRow, lastCol, lastRow)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            val (col, row) = toCell(change.position)
                            paintSegment(lastCol, lastRow, col, row)
                            lastCol = col
                            lastRow = row
                        }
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
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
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
            OutlinedButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        val (prevPixels, prevColors) = undoStack.removeAt(undoStack.lastIndex)
                        onArtChanged(prevPixels, prevColors)
                    }
                },
                enabled = undoStack.isNotEmpty(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text("Undo", modifier = Modifier.padding(start = 4.dp))
            }
            OutlinedButton(
                onClick = onSavePreset,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BookmarkAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text("Save", modifier = Modifier.padding(start = 4.dp))
            }
            OutlinedButton(
                onClick = { applyWholeArt(PixelArtPresets.empty(), emptyList()) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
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

        ColorSelectorRow(
            selectedArgb = brushColorArgb,
            isActive = !eraseMode,
            pickerTitle = "Pick Brush Color",
            onColorSelected = { chosen ->
                brushColorArgb = chosen
                eraseMode = false
            }
        )
    }
}

internal fun forEachLineCell(
    x0: Int,
    y0: Int,
    x1: Int,
    y1: Int,
    visit: (Int, Int) -> Unit
) {
    var x = x0
    var y = y0
    val dx = abs(x1 - x0)
    val dy = abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var err = dx - dy
    while (true) {
        visit(x, y)
        if (x == x1 && y == y1) break
        val e2 = 2 * err
        if (e2 > -dy) {
            err -= dy
            x += sx
        }
        if (e2 < dx) {
            err += dx
            y += sy
        }
    }
}
