package com.witherredaway.airwave.model

enum class DisplayMode(val label: String, val subtitle: String) {
    POV_STRIP(
        label = "POV Strip",
        subtitle = "Classic Nokia-style LED strip on pure black. Best in the dark."
    ),
    SLIT_WINDOW(
        label = "Slit Window",
        subtitle = "Full screen acts as a moving window over a giant banner. Works at slower waves."
    )
}

enum class ContentType(val label: String) {
    TEXT("Text"),
    PIXEL_ART("Pixel Art")
}

enum class DotStyle(val label: String) {
    LED_DOTS("LED Dots"),
    SOLID_BLOCKS("Sharp Blocks")
}

enum class ColorMode(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    RAINBOW("Rainbow")
}

data class WaveConfig(
    val contentType: ContentType = ContentType.TEXT,
    val text: String = "HELLO!",
    val pixelArt: List<Boolean> = PixelArtPresets.HEART.pixels,
    val pixelArtColors: List<Long> = emptyList(),
    val displayMode: DisplayMode = DisplayMode.POV_STRIP,
    val dotStyle: DotStyle = DotStyle.LED_DOTS,
    val colorMode: ColorMode = ColorMode.SOLID,
    val primaryColorArgb: Long = 0xFFFFAB00,
    val secondaryColorArgb: Long = 0xFFFF3D00,
    val mirrorMode: Boolean = false,
    val autoPace: Boolean = false,
    val autoPaceHz: Float = 1.4f,
    val hapticsEnabled: Boolean = true,
    val sensitivity: Float = 1.0f
)

data class SavedPreset(
    val id: String,
    val name: String,
    val config: WaveConfig
)

object PixelArtDimensions {
    const val WIDTH = 24
    const val HEIGHT = 16
    const val TOTAL = WIDTH * HEIGHT
}

data class PixelArtStamp(
    val name: String,
    val pixels: List<Boolean>
)

object PixelArtPresets {
    private fun fromAscii(rows: List<String>): List<Boolean> {
        require(rows.size == PixelArtDimensions.HEIGHT) {
            "Expected ${PixelArtDimensions.HEIGHT} rows, got ${rows.size}"
        }
        val out = ArrayList<Boolean>(PixelArtDimensions.TOTAL)
        for (row in rows) {
            val padded = row.padEnd(PixelArtDimensions.WIDTH, '.').take(PixelArtDimensions.WIDTH)
            for (ch in padded) {
                out.add(ch == '#')
            }
        }
        return out
    }

    val HEART = PixelArtStamp(
        name = "Heart",
        pixels = fromAscii(
            listOf(
                "........................",
                ".....####......####.....",
                "...########..########...",
                "..####################..",
                "..####################..",
                "..####################..",
                "...##################...",
                "....################....",
                ".....##############.....",
                "......############......",
                ".......##########.......",
                "........########........",
                ".........######.........",
                "..........####..........",
                "...........##...........",
                "........................"
            )
        )
    )

    val SMILEY = PixelArtStamp(
        name = "Smiley",
        pixels = fromAscii(
            listOf(
                "........................",
                "........########........",
                "......##........##......",
                ".....#............#.....",
                "....#..............#....",
                "....#...##....##...#....",
                "...#....##....##....#...",
                "...#................#...",
                "...#................#...",
                "...#...#........#...#...",
                "....#...#......#...#....",
                "....#....######....#....",
                ".....#............#.....",
                "......##........##......",
                "........########........",
                "........................"
            )
        )
    )

    val STAR = PixelArtStamp(
        name = "Star",
        pixels = fromAscii(
            listOf(
                "...........##...........",
                "...........##...........",
                "..........####..........",
                ".........######.........",
                ".........######.........",
                "..####################..",
                "...##################...",
                ".....##############.....",
                "......############......",
                ".......##########.......",
                "......#####..#####......",
                ".....#####....#####.....",
                "....####........####....",
                "...###............###...",
                "..##................##..",
                "........................"
            )
        )
    )

    val ARROW = PixelArtStamp(
        name = "Arrow",
        pixels = fromAscii(
            listOf(
                "........................",
                ".............##.........",
                ".............###........",
                ".............####.......",
                ".............#####......",
                ".............######.....",
                "..###################...",
                "..####################..",
                "..####################..",
                "..###################...",
                ".............######.....",
                ".............#####......",
                ".............####.......",
                ".............###........",
                ".............##.........",
                "........................"
            )
        )
    )

    val GHOST = PixelArtStamp(
        name = "Ghost",
        pixels = fromAscii(
            listOf(
                "........................",
                "........########........",
                "......############......",
                ".....##############.....",
                "....################....",
                "....###..######..###....",
                "...###....####....###...",
                "...###.##.####.##.###...",
                "...###.##.####.##.###...",
                "...##################...",
                "...##################...",
                "...##################...",
                "...##################...",
                "...###..###..###..###...",
                "...##....##..##....##...",
                "........................"
            )
        )
    )

    val MUSIC = PixelArtStamp(
        name = "Music",
        pixels = fromAscii(
            listOf(
                "........................",
                ".........############...",
                ".........############...",
                ".........##........##...",
                ".........##........##...",
                ".........##........##...",
                ".........##........##...",
                ".........##........##...",
                ".........##........##...",
                ".........##.....#####...",
                "......#####....######...",
                ".....######....######...",
                ".....######.....####....",
                "......####..............",
                "........................",
                "........................"
            )
        )
    )

    val ALL = listOf(HEART, SMILEY, STAR, ARROW, GHOST, MUSIC)

    fun empty(): List<Boolean> = List(PixelArtDimensions.TOTAL) { false }
}

object NeonPalette {
    val SWATCHES: List<Pair<String, Long>> = listOf(
        "Nokia Amber" to 0xFFFFAB00,
        "Laser Red" to 0xFFFF1744,
        "Neon Pink" to 0xFFFF4081,
        "Cyan" to 0xFF00E5FF,
        "Electric Lime" to 0xFF76FF03,
        "Ultraviolet" to 0xFF7C4DFF,
        "Pure White" to 0xFFFFFFFF
    )
}
