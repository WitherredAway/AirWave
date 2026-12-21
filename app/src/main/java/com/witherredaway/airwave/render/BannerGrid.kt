package com.witherredaway.airwave.render

import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.PixelArtDimensions
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 2D binary LED/pixel matrix representing either rendered text or custom pixel art.
 * Pure Kotlin so slicing, mirroring, and color sampling can be unit tested on JVM.
 */
class BannerGrid(
    val width: Int,
    val height: Int,
    private val pixels: BooleanArray,
    private val pixelColors: LongArray? = null
) {
    init {
        require(width > 0 && height > 0) { "Grid dimensions must be positive" }
        require(pixels.size == width * height) {
            "Expected ${width * height} pixels, got ${pixels.size}"
        }
        require(pixelColors == null || pixelColors.size == width * height) {
            "Expected ${width * height} pixel colors"
        }
    }

    fun isLit(col: Int, row: Int): Boolean {
        if (col !in 0 until width || row !in 0 until height) return false
        return pixels[row * width + col]
    }

    fun colorAt(col: Int, row: Int): Long {
        if (col !in 0 until width || row !in 0 until height) return 0L
        return pixelColors?.get(row * width + col) ?: 0L
    }

    fun resolveColorArgb(
        col: Int,
        row: Int,
        colorMode: ColorMode,
        primaryArgb: Long,
        secondaryArgb: Long
    ): Long {
        val custom = colorAt(col, row)
        if (custom != 0L) return custom
        return sampleColorArgb(col, row, width, height, colorMode, primaryArgb, secondaryArgb)
    }

    fun columnAt(phase: Float, mirror: Boolean = false): Int {
        val clamped = phase.coerceIn(0f, 1f)
        val effective = if (mirror) 1f - clamped else clamped
        return (effective * (width - 1)).roundToInt().coerceIn(0, width - 1)
    }

    fun litPixelCount(): Int = pixels.count { it }

    fun mirrored(): BannerGrid {
        val out = BooleanArray(width * height)
        val outColors = pixelColors?.let { LongArray(width * height) }
        for (r in 0 until height) {
            for (c in 0 until width) {
                val src = r * width + c
                val dst = r * width + (width - 1 - c)
                out[dst] = pixels[src]
                if (outColors != null && pixelColors != null) {
                    outColors[dst] = pixelColors[src]
                }
            }
        }
        return BannerGrid(width, height, out, outColors)
    }

    companion object {
        private const val EDGE_PAD_COLUMNS = 2

        fun fromPixelArt(
            art: List<Boolean>,
            artColors: List<Long> = emptyList(),
            artWidth: Int = PixelArtDimensions.WIDTH,
            artHeight: Int = PixelArtDimensions.HEIGHT
        ): BannerGrid {
            val totalWidth = artWidth + EDGE_PAD_COLUMNS * 2
            val out = BooleanArray(totalWidth * artHeight)
            val hasCustomColors = artColors.size == artWidth * artHeight && artColors.any { it != 0L }
            val outColors = if (hasCustomColors) LongArray(totalWidth * artHeight) else null
            for (r in 0 until artHeight) {
                for (c in 0 until artWidth) {
                    val idx = r * artWidth + c
                    if (idx < art.size && art[idx]) {
                        val dst = r * totalWidth + (c + EDGE_PAD_COLUMNS)
                        out[dst] = true
                        if (outColors != null) {
                            outColors[dst] = artColors[idx]
                        }
                    }
                }
            }
            return BannerGrid(totalWidth, artHeight, out, outColors)
        }

        /**
         * Renders text into a 16-row LED dot-matrix banner using a crisp 5x7 font
         * scaled 2x vertically (with 1-row top/bottom padding) so it looks super clean
         * on both POV Strip and Slit Window modes.
         */
        fun fromText(rawText: String): BannerGrid {
            val text = rawText.trim().ifEmpty { "HI" }.uppercase()
            val glyphWidth = 5
            val charSpacing = 1
            val scaleX = 1
            val scaleY = 2
            val padY = 1
            val gridHeight = 7 * scaleY + padY * 2 // 16 rows
            val contentCols = text.length * (glyphWidth * scaleX) +
                (text.length - 1).coerceAtLeast(0) * charSpacing
            val totalWidth = contentCols + EDGE_PAD_COLUMNS * 2
            val pixels = BooleanArray(totalWidth * gridHeight)

            var cursorX = EDGE_PAD_COLUMNS
            for (ch in text) {
                val glyph = PixelFont5x7.glyphFor(ch)
                for (gy in 0 until 7) {
                    val rowBits = glyph[gy]
                    for (gx in 0 until glyphWidth) {
                        val lit = ((rowBits shr (glyphWidth - 1 - gx)) and 1) == 1
                        if (lit) {
                            for (sy in 0 until scaleY) {
                                val targetY = padY + gy * scaleY + sy
                                val targetX = cursorX + gx * scaleX
                                pixels[targetY * totalWidth + targetX] = true
                            }
                        }
                    }
                }
                cursorX += glyphWidth * scaleX + charSpacing
            }

            return BannerGrid(totalWidth, gridHeight, pixels)
        }

        fun sampleColorArgb(
            col: Int,
            row: Int,
            width: Int,
            height: Int,
            colorMode: ColorMode,
            primaryArgb: Long,
            secondaryArgb: Long
        ): Long {
            val t = if (width <= 1) 0f else (col.toFloat() / (width - 1)).coerceIn(0f, 1f)
            return when (colorMode) {
                ColorMode.SOLID -> primaryArgb
                ColorMode.GRADIENT -> lerpArgb(primaryArgb, secondaryArgb, t)
                ColorMode.RAINBOW -> {
                    val hue = (t * 360f + (row.toFloat() / height.coerceAtLeast(1)) * 25f) % 360f
                    hsvToArgb(hue, 0.95f, 1.0f)
                }
            }
        }

        private fun lerpArgb(start: Long, end: Long, t: Float): Long {
            val a1 = ((start ushr 24) and 0xFF).toInt()
            val r1 = ((start ushr 16) and 0xFF).toInt()
            val g1 = ((start ushr 8) and 0xFF).toInt()
            val b1 = (start and 0xFF).toInt()

            val a2 = ((end ushr 24) and 0xFF).toInt()
            val r2 = ((end ushr 16) and 0xFF).toInt()
            val g2 = ((end ushr 8) and 0xFF).toInt()
            val b2 = (end and 0xFF).toInt()

            val a = (a1 + (a2 - a1) * t).roundToInt().coerceIn(0, 255)
            val r = (r1 + (r2 - r1) * t).roundToInt().coerceIn(0, 255)
            val g = (g1 + (g2 - g1) * t).roundToInt().coerceIn(0, 255)
            val b = (b1 + (b2 - b1) * t).roundToInt().coerceIn(0, 255)

            return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
        }

        private fun hsvToArgb(hueDeg: Float, sat: Float, value: Float): Long {
            val h = ((hueDeg % 360f) + 360f) % 360f
            val c = value * sat
            val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
            val m = value - c
            val (r1, g1, b1) = when (floor(h / 60f).toInt()) {
                0 -> Triple(c, x, 0f)
                1 -> Triple(x, c, 0f)
                2 -> Triple(0f, c, x)
                3 -> Triple(0f, x, c)
                4 -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
            val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
            val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
            return (0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
        }
    }
}

/**
 * Crisp 5x7 dot-matrix bitmap font (each Int is 5 bits wide, MSB = left).
 */
internal object PixelFont5x7 {
    private val GLYPHS: Map<Char, IntArray> = mapOf(
        ' ' to intArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00),
        '!' to intArrayOf(0x04, 0x04, 0x04, 0x04, 0x04, 0x00, 0x04),
        '?' to intArrayOf(0x0E, 0x11, 0x01, 0x06, 0x04, 0x00, 0x04),
        '.' to intArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x0C, 0x0C),
        ',' to intArrayOf(0x00, 0x00, 0x00, 0x00, 0x04, 0x04, 0x08),
        ':' to intArrayOf(0x00, 0x04, 0x04, 0x00, 0x04, 0x04, 0x00),
        '-' to intArrayOf(0x00, 0x00, 0x00, 0x1F, 0x00, 0x00, 0x00),
        '+' to intArrayOf(0x00, 0x04, 0x04, 0x1F, 0x04, 0x04, 0x00),
        '/' to intArrayOf(0x01, 0x02, 0x02, 0x04, 0x08, 0x08, 0x10),
        '&' to intArrayOf(0x0C, 0x12, 0x14, 0x08, 0x15, 0x12, 0x0D),
        '#' to intArrayOf(0x0A, 0x0A, 0x1F, 0x0A, 0x1F, 0x0A, 0x0A),
        '@' to intArrayOf(0x0E, 0x11, 0x17, 0x15, 0x17, 0x10, 0x0E),
        '<' to intArrayOf(0x02, 0x04, 0x08, 0x10, 0x08, 0x04, 0x02),
        '>' to intArrayOf(0x08, 0x04, 0x02, 0x01, 0x02, 0x04, 0x08),
        '(' to intArrayOf(0x02, 0x04, 0x08, 0x08, 0x08, 0x04, 0x02),
        ')' to intArrayOf(0x08, 0x04, 0x02, 0x02, 0x02, 0x04, 0x08),
        '\'' to intArrayOf(0x04, 0x04, 0x08, 0x00, 0x00, 0x00, 0x00),
        '♥' to intArrayOf(0x00, 0x0A, 0x1F, 0x1F, 0x0E, 0x04, 0x00),
        '❤' to intArrayOf(0x00, 0x0A, 0x1F, 0x1F, 0x0E, 0x04, 0x00),
        '★' to intArrayOf(0x04, 0x04, 0x1F, 0x0E, 0x0E, 0x1B, 0x11),
        '0' to intArrayOf(0x0E, 0x11, 0x13, 0x15, 0x19, 0x11, 0x0E),
        '1' to intArrayOf(0x04, 0x0C, 0x04, 0x04, 0x04, 0x04, 0x0E),
        '2' to intArrayOf(0x0E, 0x11, 0x01, 0x06, 0x08, 0x10, 0x1F),
        '3' to intArrayOf(0x1F, 0x02, 0x04, 0x02, 0x01, 0x11, 0x0E),
        '4' to intArrayOf(0x02, 0x06, 0x0A, 0x12, 0x1F, 0x02, 0x02),
        '5' to intArrayOf(0x1F, 0x10, 0x1E, 0x01, 0x01, 0x11, 0x0E),
        '6' to intArrayOf(0x06, 0x08, 0x10, 0x1E, 0x11, 0x11, 0x0E),
        '7' to intArrayOf(0x1F, 0x01, 0x02, 0x04, 0x08, 0x08, 0x08),
        '8' to intArrayOf(0x0E, 0x11, 0x11, 0x0E, 0x11, 0x11, 0x0E),
        '9' to intArrayOf(0x0E, 0x11, 0x11, 0x0F, 0x01, 0x02, 0x0C),
        'A' to intArrayOf(0x0E, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11),
        'B' to intArrayOf(0x1E, 0x11, 0x11, 0x1E, 0x11, 0x11, 0x1E),
        'C' to intArrayOf(0x0E, 0x11, 0x10, 0x10, 0x10, 0x11, 0x0E),
        'D' to intArrayOf(0x1C, 0x12, 0x11, 0x11, 0x11, 0x12, 0x1C),
        'E' to intArrayOf(0x1F, 0x10, 0x10, 0x1E, 0x10, 0x10, 0x1F),
        'F' to intArrayOf(0x1F, 0x10, 0x10, 0x1E, 0x10, 0x10, 0x10),
        'G' to intArrayOf(0x0E, 0x11, 0x10, 0x17, 0x11, 0x11, 0x0F),
        'H' to intArrayOf(0x11, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11),
        'I' to intArrayOf(0x0E, 0x04, 0x04, 0x04, 0x04, 0x04, 0x0E),
        'J' to intArrayOf(0x07, 0x02, 0x02, 0x02, 0x02, 0x12, 0x0C),
        'K' to intArrayOf(0x11, 0x12, 0x14, 0x18, 0x14, 0x12, 0x11),
        'L' to intArrayOf(0x10, 0x10, 0x10, 0x10, 0x10, 0x10, 0x1F),
        'M' to intArrayOf(0x11, 0x1B, 0x15, 0x15, 0x11, 0x11, 0x11),
        'N' to intArrayOf(0x11, 0x19, 0x15, 0x13, 0x11, 0x11, 0x11),
        'O' to intArrayOf(0x0E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E),
        'P' to intArrayOf(0x1E, 0x11, 0x11, 0x1E, 0x10, 0x10, 0x10),
        'Q' to intArrayOf(0x0E, 0x11, 0x11, 0x11, 0x15, 0x12, 0x0D),
        'R' to intArrayOf(0x1E, 0x11, 0x11, 0x1E, 0x14, 0x12, 0x11),
        'S' to intArrayOf(0x0F, 0x10, 0x10, 0x0E, 0x01, 0x01, 0x1E),
        'T' to intArrayOf(0x1F, 0x04, 0x04, 0x04, 0x04, 0x04, 0x04),
        'U' to intArrayOf(0x11, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E),
        'V' to intArrayOf(0x11, 0x11, 0x11, 0x11, 0x11, 0x0A, 0x04),
        'W' to intArrayOf(0x11, 0x11, 0x11, 0x15, 0x15, 0x1B, 0x11),
        'X' to intArrayOf(0x11, 0x11, 0x0A, 0x04, 0x0A, 0x11, 0x11),
        'Y' to intArrayOf(0x11, 0x11, 0x0A, 0x04, 0x04, 0x04, 0x04),
        'Z' to intArrayOf(0x1F, 0x01, 0x02, 0x04, 0x08, 0x10, 0x1F)
    )

    private val FALLBACK = intArrayOf(0x0E, 0x11, 0x01, 0x06, 0x04, 0x00, 0x04)

    fun glyphFor(ch: Char): IntArray = GLYPHS[ch] ?: FALLBACK
}
