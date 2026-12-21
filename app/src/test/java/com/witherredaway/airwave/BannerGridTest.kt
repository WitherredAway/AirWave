package com.witherredaway.airwave

import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.PixelArtDimensions
import com.witherredaway.airwave.model.PixelArtPresets
import com.witherredaway.airwave.render.BannerGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerGridTest {

    @Test
    fun textRenderingCreates16RowGridWithLitPixels() {
        val grid = BannerGrid.fromText("HELLO")
        assertEquals(16, grid.height)
        assertTrue("Expected non-zero lit pixels", grid.litPixelCount() > 50)
        // Left and right padding columns should be empty
        for (r in 0 until grid.height) {
            assertFalse(grid.isLit(0, r))
            assertFalse(grid.isLit(grid.width - 1, r))
        }
    }

    @Test
    fun blankTextFallsBackSafely() {
        val grid = BannerGrid.fromText("   ")
        assertEquals(16, grid.height)
        assertTrue(grid.litPixelCount() > 0)
    }

    @Test
    fun pixelArtPresetsHaveValidDimensions() {
        for (preset in PixelArtPresets.ALL) {
            assertEquals(PixelArtDimensions.TOTAL, preset.pixels.size)
            val grid = BannerGrid.fromPixelArt(preset.pixels)
            assertEquals(PixelArtDimensions.HEIGHT, grid.height)
            assertEquals(PixelArtDimensions.WIDTH + 4, grid.width)
            assertTrue("${preset.name} should have lit pixels", grid.litPixelCount() > 10)
        }
    }

    @Test
    fun mirroredGridFlipsColumnsHorizontally() {
        val pixels = BooleanArray(4 * 2)
        pixels[0] = true // (col=0, row=0)
        pixels[7] = true // (col=3, row=1)
        val grid = BannerGrid(width = 4, height = 2, pixels = pixels)
        val mirrored = grid.mirrored()

        assertTrue(mirrored.isLit(3, 0))
        assertFalse(mirrored.isLit(0, 0))
        assertTrue(mirrored.isLit(0, 1))
        assertFalse(mirrored.isLit(3, 1))
    }

    @Test
    fun columnAtHandlesBoundsAndMirror() {
        val grid = BannerGrid.fromText("A")
        assertEquals(0, grid.columnAt(0f, mirror = false))
        assertEquals(grid.width - 1, grid.columnAt(1f, mirror = false))
        assertEquals(grid.width - 1, grid.columnAt(0f, mirror = true))
        assertEquals(0, grid.columnAt(1f, mirror = true))
    }

    @Test
    fun gradientAndRainbowColorSamplingWorks() {
        val start = 0xFF000000L
        val end = 0xFFFFFFFFL
        assertEquals(
            start,
            BannerGrid.sampleColorArgb(0, 0, 10, 16, ColorMode.GRADIENT, start, end)
        )
        assertEquals(
            end,
            BannerGrid.sampleColorArgb(9, 0, 10, 16, ColorMode.GRADIENT, start, end)
        )
        val rainbowLeft = BannerGrid.sampleColorArgb(0, 0, 10, 16, ColorMode.RAINBOW, start, end)
        val rainbowMid = BannerGrid.sampleColorArgb(5, 0, 10, 16, ColorMode.RAINBOW, start, end)
        assertTrue("Rainbow colors should vary across width", rainbowLeft != rainbowMid)
    }

    @Test
    fun pixelArtCustomColorsPersistAndMirrorCorrectly() {
        val art = MutableList(PixelArtDimensions.TOTAL) { false }
        val colors = MutableList(PixelArtDimensions.TOTAL) { 0L }
        art[0] = true
        colors[0] = 0xFFFF1744L
        art[PixelArtDimensions.WIDTH - 1] = true
        colors[PixelArtDimensions.WIDTH - 1] = 0xFF76FF03L

        val grid = BannerGrid.fromPixelArt(art, colors)
        assertEquals(0xFFFF1744L, grid.resolveColorArgb(2, 0, ColorMode.SOLID, 0xFFFFAB00L, 0xFFFFFFFFL))
        assertEquals(0xFF76FF03L, grid.resolveColorArgb(grid.width - 3, 0, ColorMode.SOLID, 0xFFFFAB00L, 0xFFFFFFFFL))

        val mirrored = grid.mirrored()
        assertEquals(0xFF76FF03L, mirrored.resolveColorArgb(2, 0, ColorMode.SOLID, 0xFFFFAB00L, 0xFFFFFFFFL))
        assertEquals(0xFFFF1744L, mirrored.resolveColorArgb(mirrored.width - 3, 0, ColorMode.SOLID, 0xFFFFAB00L, 0xFFFFFFFFL))
    }

    @Test
    fun dragLineInterpolationCoversEveryCellWithoutGaps() {
        val visited = mutableListOf<Pair<Int, Int>>()
        com.witherredaway.airwave.ui.forEachLineCell(0, 0, 4, 2) { c, r ->
            visited.add(c to r)
        }
        assertEquals(0 to 0, visited.first())
        assertEquals(4 to 2, visited.last())
        assertEquals(5, visited.size)
        for (i in 1 until visited.size) {
            val dx = kotlin.math.abs(visited[i].first - visited[i - 1].first)
            val dy = kotlin.math.abs(visited[i].second - visited[i - 1].second)
            assertTrue("Consecutive cells must be adjacent", dx <= 1 && dy <= 1)
        }
    }
}
