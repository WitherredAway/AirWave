package com.witherredaway.airwave.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.ContentType
import com.witherredaway.airwave.model.DisplayMode
import com.witherredaway.airwave.model.DotStyle
import com.witherredaway.airwave.model.NeonPalette
import com.witherredaway.airwave.model.SavedPreset
import com.witherredaway.airwave.model.WaveConfig
import com.witherredaway.airwave.render.BannerGrid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

@Composable
fun SetupScreen(
    config: WaveConfig,
    presets: List<SavedPreset>,
    onConfigChange: (WaveConfig) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onResetPresets: () -> Unit,
    onOpenTutorial: () -> Unit,
    onLaunchWave: () -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var editingColorTarget by remember { mutableStateOf<String?>(null) }

    val grid = remember(config.contentType, config.text, config.pixelArt, config.pixelArtColors) {
        when (config.contentType) {
            ContentType.TEXT -> BannerGrid.fromText(config.text)
            ContentType.PIXEL_ART -> BannerGrid.fromPixelArt(config.pixelArt, config.pixelArtColors)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onLaunchWave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "START WAVING",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AirWave",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Wave your phone to paint light in mid-air",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenTutorial) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "How to use",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        presetNameInput = if (config.contentType == ContentType.TEXT) {
                            config.text.take(16)
                        } else {
                            "My Pixel Art"
                        }
                        showSaveDialog = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = "Save preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Live simulated wave preview
            SimulatedWavePreview(grid = grid, config = config)

            // Saved Presets Carousel (with Reset button when empty)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Saved Presets")
                if (presets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            PresetChip(
                                preset = preset,
                                onSelect = { onConfigChange(preset.config) },
                                onDelete = { onDeletePreset(preset.id) }
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onResetPresets,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Default Presets")
                    }
                }
            }

            // Content Type + Input / Pixel Art Editor
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContentType.entries.forEach { type ->
                            FilterChip(
                                selected = config.contentType == type,
                                onClick = { onConfigChange(config.copy(contentType = type)) },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    when (config.contentType) {
                        ContentType.TEXT -> {
                            OutlinedTextField(
                                value = config.text,
                                onValueChange = { input ->
                                    if (input.length <= 20) {
                                        onConfigChange(config.copy(text = input))
                                    }
                                },
                                label = { Text("Air message (up to 20 chars)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ContentType.PIXEL_ART -> {
                            PixelArtEditor(
                                pixels = config.pixelArt,
                                pixelColors = config.pixelArtColors,
                                colorMode = config.colorMode,
                                primaryColorArgb = config.primaryColorArgb,
                                secondaryColorArgb = config.secondaryColorArgb,
                                onArtChanged = { updatedPixels, updatedColors ->
                                    onConfigChange(
                                        config.copy(
                                            pixelArt = updatedPixels,
                                            pixelArtColors = updatedColors
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Display Mode Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionLabel("Display Mode")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.displayMode == mode,
                                onClick = { onConfigChange(config.copy(displayMode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(
                        text = config.displayMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SectionLabel("LED Style")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DotStyle.entries.forEach { style ->
                            FilterChip(
                                selected = config.dotStyle == style,
                                onClick = { onConfigChange(config.copy(dotStyle = style)) },
                                label = { Text(style.label) }
                            )
                        }
                    }
                }
            }

            // Color & Style Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionLabel("Color Mode")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ColorMode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.colorMode == mode,
                                onClick = { onConfigChange(config.copy(colorMode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    if (config.colorMode != ColorMode.RAINBOW) {
                        Text(
                            text = if (config.colorMode == ColorMode.GRADIENT) "Start Color" else "LED Color",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ColorSwatchRow(
                            selectedArgb = config.primaryColorArgb,
                            onSelect = { onConfigChange(config.copy(primaryColorArgb = it)) },
                            onOpenCustomPicker = { editingColorTarget = "primary" }
                        )
                    }

                    if (config.colorMode == ColorMode.GRADIENT) {
                        Text(
                            text = "End Color",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ColorSwatchRow(
                            selectedArgb = config.secondaryColorArgb,
                            onSelect = { onConfigChange(config.copy(secondaryColorArgb = it)) },
                            onOpenCustomPicker = { editingColorTarget = "secondary" }
                        )
                    }
                }
            }

            // Motion & Controls Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionLabel("Motion & Feedback")

                    SettingToggleRow(
                        title = "Mirror Mode",
                        subtitle = "Flip horizontally so you can test in front of a mirror",
                        checked = config.mirrorMode,
                        onCheckedChange = { onConfigChange(config.copy(mirrorMode = it)) }
                    )

                    SettingToggleRow(
                        title = "Edge Haptics",
                        subtitle = "Light tap at each end of your wave so you feel the rhythm",
                        checked = config.hapticsEnabled,
                        onCheckedChange = { onConfigChange(config.copy(hapticsEnabled = it)) }
                    )

                    SettingToggleRow(
                        title = "Auto-Pace Metronome",
                        subtitle = "Sweep at a fixed rhythm instead of live gyro tracking",
                        checked = config.autoPace,
                        onCheckedChange = { onConfigChange(config.copy(autoPace = it)) }
                    )

                    if (config.autoPace) {
                        Text(
                            text = "Wave Tempo: ${"%.1f".format(config.autoPaceHz)} Hz",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = config.autoPaceHz,
                            onValueChange = { onConfigChange(config.copy(autoPaceHz = it)) },
                            valueRange = 0.6f..2.6f
                        )
                    } else {
                        Text(
                            text = "Swing Sensitivity: ${"%.1f".format(config.sensitivity)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = config.sensitivity,
                            onValueChange = { onConfigChange(config.copy(sensitivity = it)) },
                            valueRange = 0.5f..2.0f
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    editingColorTarget?.let { target ->
        val isPrimary = target == "primary"
        ColorPickerDialog(
            title = if (isPrimary) {
                if (config.colorMode == ColorMode.GRADIENT) "Pick Start Color" else "Pick LED Color"
            } else {
                "Pick End Color"
            },
            initialColorArgb = if (isPrimary) config.primaryColorArgb else config.secondaryColorArgb,
            onDismiss = { editingColorTarget = null },
            onColorSelected = { chosen ->
                onConfigChange(
                    if (isPrimary) config.copy(primaryColorArgb = chosen)
                    else config.copy(secondaryColorArgb = chosen)
                )
                editingColorTarget = null
            }
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { if (it.length <= 24) presetNameInput = it },
                    label = { Text("Preset name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePreset(presetNameInput)
                        showSaveDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SimulatedWavePreview(
    grid: BannerGrid,
    config: WaveConfig
) {
    var sweepPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var startNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (startNs == 0L) startNs = frameNs
                val sec = (frameNs - startNs) * 1e-9
                sweepPhase = (0.5 - 0.5 * cos(2.0 * PI * 0.55 * sec)).toFloat()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel("Mid-Air Preview")
            Text(
                text = if (config.mirrorMode) "${config.displayMode.label} • Mirror" else config.displayMode.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        ) {
            val padX = 14.dp.toPx()
            val padY = 12.dp.toPx()
            val drawW = (size.width - padX * 2).coerceAtLeast(1f)
            val drawH = (size.height - padY * 2).coerceAtLeast(1f)
            val cellW = drawW / grid.width
            val cellH = drawH / grid.height
            val dotRadius = min(cellW, cellH) * 0.42f

            // Subtle moving phone window indicator
            val windowWidthFraction = if (config.displayMode == DisplayMode.POV_STRIP) 0.05f else 0.22f
            val windowW = drawW * windowWidthFraction
            val windowLeft = padX + sweepPhase * (drawW - windowW)
            drawRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(windowLeft, 0f),
                size = Size(windowW, size.height)
            )

            for (c in 0 until grid.width) {
                val srcCol = if (config.mirrorMode) (grid.width - 1 - c) else c
                val colCenterX = padX + (c + 0.5f) * cellW
                val distFromSweep = kotlin.math.abs(colCenterX - (windowLeft + windowW * 0.5f)) / drawW
                val trailAlpha = (1f - distFromSweep * 1.15f).coerceIn(0.32f, 1f)

                for (r in 0 until grid.height) {
                    if (!grid.isLit(srcCol, r)) continue
                    val baseColor = Color(
                        grid.resolveColorArgb(
                            col = srcCol,
                            row = r,
                            colorMode = config.colorMode,
                            primaryArgb = config.primaryColorArgb,
                            secondaryArgb = config.secondaryColorArgb
                        )
                    )
                    val cx = padX + (c + 0.5f) * cellW
                    val cy = padY + (r + 0.5f) * cellH

                    when (config.dotStyle) {
                        DotStyle.LED_DOTS -> {
                            drawCircle(
                                color = baseColor.copy(alpha = trailAlpha * 0.30f),
                                radius = dotRadius * 1.65f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = baseColor.copy(alpha = trailAlpha),
                                radius = dotRadius,
                                center = Offset(cx, cy)
                            )
                        }
                        DotStyle.SOLID_BLOCKS -> {
                            drawRect(
                                color = baseColor.copy(alpha = trailAlpha),
                                topLeft = Offset(padX + c * cellW, padY + r * cellH),
                                size = Size(cellW * 0.92f, cellH * 0.92f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    preset: SavedPreset,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(preset.config.primaryColorArgb))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Delete preset",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val isCustomSelected = NeonPalette.SWATCHES.none { it.second == selectedArgb }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isCustomSelected) Color(selectedArgb) else MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = if (isCustomSelected) 3.dp else 1.dp,
                    color = if (isCustomSelected) Color.White else MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .clickable(onClick = onOpenCustomPicker),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = "Custom color picker",
                tint = if (isCustomSelected) Color.Black else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        NeonPalette.SWATCHES.forEach { (_, argb) ->
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
