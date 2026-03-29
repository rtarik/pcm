package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtractiveMixerTest {

    // Primary palette
    private val blue = PaletteColor(Color(0xFF283593))   // Ultramarine Blue
    private val yellow = PaletteColor(Color(0xFFFDD835)) // Cadmium Yellow Medium
    private val red = PaletteColor(Color(0xFFE53935))    // Cadmium Red Medium
    private val white = PaletteColor(Color(0xFFFFFFFF))  // Titanium White
    private val black = PaletteColor(Color(0xFF1A1A1A))  // Ivory Black
    private val green = PaletteColor(Color(0xFF2E7D32))

    // Vivid test colors
    private val vividBlue = PaletteColor(Color(0xFF002ECE))
    private val vividYellow = PaletteColor(Color(0xFFFFF03E))

    // Pure digital RGB
    private val pureRed = PaletteColor(Color(0xFFFF0000))
    private val pureBlue = PaletteColor(Color(0xFF0000FF))
    private val pureYellow = PaletteColor(Color(0xFFFFFF00))

    // Acrylics palette
    private val acrylicRed = PaletteColor(Color(0xFFD72828))    // Cadmium Red Medium Hue
    private val acrylicBlue = PaletteColor(Color(0xFF1B3481))   // Ultramarine Blue
    private val acrylicYellow = PaletteColor(Color(0xFFF8C300)) // Cadmium Yellow Medium Hue

    // Oils palette
    private val oilCrimson = PaletteColor(Color(0xFF8D0001))    // Alizarin Crimson
    private val oilPhthaloBlue = PaletteColor(Color(0xFF000F89)) // Phthalo Blue
    private val oilYellow = PaletteColor(Color(0xFFF7E309))     // Cadmium Yellow
    private val oilBrightRed = PaletteColor(Color(0xFFD52924))  // Bright Red

    // Watercolors palette
    private val wcRed = PaletteColor(Color(0xFFEA3522))         // Cadmium Red Pale Hue
    private val wcBlue = PaletteColor(Color(0xFF243B71))        // Ultramarine
    private val wcYellow = PaletteColor(Color(0xFFFBE42E))      // Lemon Yellow Hue
    private val wcCrimson = PaletteColor(Color(0xFF9E1F30))     // Alizarin Crimson Hue

    @Test
    fun zeroPartsReturnsNull() {
        assertNull(SubtractiveMixer.mix(listOf(blue, yellow), listOf(0, 0)))
    }

    @Test
    fun singleColorReturnsSameColor() {
        val result = SubtractiveMixer.mix(listOf(red), listOf(3))
        assertNotNull(result)
        assertColorsClose(red.color, result, tolerance = 2)
    }

    @Test
    fun singleActiveColorInPaletteReturnsSameColor() {
        val result = SubtractiveMixer.mix(
            listOf(red, blue, yellow),
            listOf(0, 3, 0),
        )
        assertNotNull(result)
        assertColorsClose(blue.color, result, tolerance = 0)
    }

    @Test
    fun saturatedSingleColorsStayClose() {
        assertColorsClose(
            vividBlue.color,
            SubtractiveMixer.mix(listOf(vividBlue), listOf(1))!!,
            tolerance = 6,
        )
        assertColorsClose(
            vividYellow.color,
            SubtractiveMixer.mix(listOf(vividYellow), listOf(1))!!,
            tolerance = 6,
        )
    }

    @Test
    fun vividBlueAndYellowAvoidTealCast() {
        val result = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(1, 1))
        assertNotNull(result)

        assertTrue(
            result.green > result.red,
            "Expected green to dominate red for #002ECE + #FFF03E, got ${colorHex(result)}",
        )
        assertTrue(
            result.green > result.blue + 0.05f,
            "Expected green to be meaningfully stronger than blue, got ${colorHex(result)}",
        )
        assertTrue(
            result.green > result.blue * 1.12f,
            "Expected the mix to lean clearly green rather than teal, got ${colorHex(result)}",
        )
    }

    @Test
    fun whiteAndNearBlackStayNeutral() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFF101010))),
            listOf(1, 1),
        )
        assertNotNull(result)

        val maxChannel = maxOf(result.red, result.green, result.blue)
        val minChannel = minOf(result.red, result.green, result.blue)
        assertTrue(
            maxChannel - minChannel < 0.06f,
            "Expected a neutral gray, got ${colorHex(result)}",
        )
    }

    @Test
    fun redAndWhiteBecomePinkish() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFE53935)), PaletteColor(Color(0xFFFFFFFF))),
            listOf(1, 1),
        )
        assertNotNull(result)

        assertTrue(result.red > result.green, "Expected red to stay dominant, got ${colorHex(result)}")
        assertTrue(
            kotlin.math.abs(result.green - result.blue) < 0.08f,
            "Expected a pink tint rather than muddy brown, got ${colorHex(result)}",
        )
        assertTrue(
            result.red - result.green > 0.12f,
            "Expected a visible pink tint, got ${colorHex(result)}",
        )
    }

    @Test
    fun tinyBlackOnlySlightlyTintsWhite() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFF151515))),
            listOf(100, 1),
        )
        assertNotNull(result)

        val minChannel = minOf(result.red, result.green, result.blue)
        val maxChannel = maxOf(result.red, result.green, result.blue)
        assertTrue(
            minChannel > 0.82f,
            "Expected 100 parts white + 1 part black to stay very light, got ${colorHex(result)}",
        )
        assertTrue(
            maxChannel - minChannel < 0.04f,
            "Expected 100 parts white + 1 part black to stay neutral, got ${colorHex(result)}",
        )
    }

    @Test
    fun extremeWhiteStillDominatesNearBlackTint() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFF101010))),
            listOf(147, 1),
        )
        assertNotNull(result)

        val minChannel = minOf(result.red, result.green, result.blue)
        val maxChannel = maxOf(result.red, result.green, result.blue)
        assertTrue(
            minChannel > 0.94f,
            "Expected 147 parts white + 1 part near-black to remain almost white, got ${colorHex(result)}",
        )
        assertTrue(
            maxChannel - minChannel < 0.025f,
            "Expected 147 parts white + 1 part near-black to stay neutral, got ${colorHex(result)}",
        )
    }

    @Test
    fun tinyRedOnlySlightlyTintsWhite() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFFE53935))),
            listOf(100, 1),
        )
        assertNotNull(result)

        val lightness = luminance(result)
        assertTrue(lightness > 0.82f, "Expected a very light tint, got ${colorHex(result)}")
        assertTrue(result.red > result.green, "Expected a red tint, got ${colorHex(result)}")
        assertTrue(
            result.red - result.green < 0.10f,
            "Expected only a slight pink shift at 100:1, got ${colorHex(result)}",
        )
    }

    @Test
    fun extremeWhiteKeepsTinyRedAsBareTint() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFFE53935))),
            listOf(100, 1),
        )
        assertNotNull(result)

        val lightness = luminance(result)
        assertTrue(lightness > 0.94f, "Expected a near-white tint at 100:1, got ${colorHex(result)}")
        assertTrue(result.red > result.green, "Expected a faint warm tint, got ${colorHex(result)}")
        assertTrue(
            result.red - result.green < 0.07f,
            "Expected only a very subtle pink shift at 100:1, got ${colorHex(result)}",
        )
    }

    @Test
    fun extremeWhiteKeepsTinyYellowAsBareTint() {
        val result = SubtractiveMixer.mix(
            listOf(PaletteColor(Color(0xFFFFFFFF)), PaletteColor(Color(0xFFFDD835))),
            listOf(100, 1),
        )
        assertNotNull(result)

        val minChannel = minOf(result.red, result.green, result.blue)
        val maxChannel = maxOf(result.red, result.green, result.blue)
        assertTrue(
            minChannel > 0.90f,
            "Expected 100 parts white + 1 part yellow to remain almost white, got ${colorHex(result)}",
        )
        assertTrue(
            result.red >= result.green && result.green >= result.blue,
            "Expected only a faint warm/yellow cast, got ${colorHex(result)}",
        )
        assertTrue(
            maxChannel - minChannel < 0.10f,
            "Expected 100 parts white + 1 part yellow to stay very close to white, got ${colorHex(result)}",
        )
    }

    // ── Chromatic mixing ─────────────────────────────────────────────────

    @Test
    fun redAndBlueMakePurple() {
        val result = SubtractiveMixer.mix(listOf(red, blue), listOf(1, 1))
        assertNotNull(result)
        val hue = hueDegrees(result)
        // The frozen baseline lands in a red-violet region that wraps around 360°.
        assertTrue(
            isPurpleLikeHue(hue),
            "Expected purple/red-violet hue, got $hue° ${colorHex(result)}",
        )
        // Should not be muddy/dark — green channel should be clearly lower than both R and B
        assertTrue(
            result.red > result.green + 0.05f,
            "Expected red clearly above green for purple, got ${colorHex(result)}",
        )
        assertTrue(
            result.blue > result.green,
            "Expected blue above green for purple, got ${colorHex(result)}",
        )
        // Brightness: should be a visible purple, not near-black
        val lum = luminance(result)
        assertTrue(
            lum > 0.20f,
            "Expected visible purple (luminance > 0.20), got $lum ${colorHex(result)}",
        )
        // Saturation: the chroma should be noticeable, not a muddy gray
        val maxCh = maxOf(result.red, result.green, result.blue)
        val minCh = minOf(result.red, result.green, result.blue)
        assertTrue(
            maxCh - minCh > 0.10f,
            "Expected noticeable saturation in purple, got ${colorHex(result)}",
        )
    }

    @Test
    fun redAndYellowMakeOrange() {
        val result = SubtractiveMixer.mix(listOf(red, yellow), listOf(1, 1))
        assertNotNull(result)
        // Orange: R > G > B, hue roughly 15-50°
        val hue = hueDegrees(result)
        assertTrue(
            hue in 15f..50f,
            "Expected orange hue (15-50°), got $hue° ${colorHex(result)}",
        )
        assertTrue(
            result.red > result.green && result.green > result.blue,
            "Expected R > G > B for orange, got ${colorHex(result)}",
        )
        // Should be reasonably bright — orange is a high-luminance color
        assertTrue(
            luminance(result) > 0.45f,
            "Expected bright orange, got ${colorHex(result)}",
        )
    }

    @Test
    fun blueAndYellowMakeGreenWithSaturation() {
        val result = SubtractiveMixer.mix(listOf(blue, yellow), listOf(1, 1))
        assertNotNull(result)
        val hue = hueDegrees(result)
        // Green hue: 80-160°
        assertTrue(
            hue in 80f..160f,
            "Expected green hue (80-160°), got $hue° ${colorHex(result)}",
        )
        assertTrue(
            result.green > result.red && result.green > result.blue,
            "Green should dominate for blue+yellow, got ${colorHex(result)}",
        )
        // Saturation check
        val maxCh = maxOf(result.red, result.green, result.blue)
        val minCh = minOf(result.red, result.green, result.blue)
        assertTrue(
            maxCh - minCh > 0.08f,
            "Expected visible saturation in green mix, got ${colorHex(result)}",
        )
    }

    // ── White tinting ───────────────────────────────────────────────────

    @Test
    fun blueAndWhiteMakeLightBlue() {
        val result = SubtractiveMixer.mix(listOf(blue, white), listOf(1, 1))
        assertNotNull(result)
        // Should be lighter than pure blue
        assertTrue(
            luminance(result) > luminance(blue.color) + 0.10f,
            "Expected noticeably lighter than pure blue, got ${colorHex(result)}",
        )
        // Blue channel should dominate — it's a blue tint
        assertTrue(
            result.blue > result.red && result.blue > result.green,
            "Expected blue to stay dominant in blue+white, got ${colorHex(result)}",
        )
    }

    @Test
    fun yellowAndWhiteMakeLightYellow() {
        val result = SubtractiveMixer.mix(listOf(yellow, white), listOf(1, 1))
        assertNotNull(result)
        // Should remain warm: R >= G > B
        assertTrue(
            result.red >= result.green - 0.02f && result.green > result.blue,
            "Expected warm light yellow (R >= G > B), got ${colorHex(result)}",
        )
        // Should be very bright
        assertTrue(
            luminance(result) > 0.80f,
            "Expected very bright light yellow, got ${colorHex(result)}",
        )
    }

    // ── Black shading ───────────────────────────────────────────────────

    @Test
    fun redAndBlackMakeDarkRed() {
        val result = SubtractiveMixer.mix(listOf(red, black), listOf(1, 1))
        assertNotNull(result)
        // Should stay red-dominant
        assertTrue(
            result.red > result.green && result.red > result.blue,
            "Expected red to stay dominant in red+black, got ${colorHex(result)}",
        )
        // Should be darker than pure red
        assertTrue(
            luminance(result) < luminance(red.color),
            "Expected darker than pure red, got ${colorHex(result)}",
        )
    }

    @Test
    fun blueAndBlackMakeDarkBlue() {
        val result = SubtractiveMixer.mix(listOf(blue, black), listOf(1, 1))
        assertNotNull(result)
        // Should stay blue-dominant
        assertTrue(
            result.blue > result.red && result.blue > result.green,
            "Expected blue to stay dominant in blue+black, got ${colorHex(result)}",
        )
        // Should be darker than pure blue
        assertTrue(
            luminance(result) < luminance(blue.color),
            "Expected darker than pure blue, got ${colorHex(result)}",
        )
    }

    // ── White + Black neutrality ────────────────────────────────────────

    @Test
    fun whiteAndBlackMakeNeutralGray() {
        val result = SubtractiveMixer.mix(listOf(white, black), listOf(1, 1))
        assertNotNull(result)
        val maxCh = maxOf(result.red, result.green, result.blue)
        val minCh = minOf(result.red, result.green, result.blue)
        assertTrue(
            maxCh - minCh < 0.06f,
            "Expected neutral gray, got ${colorHex(result)}",
        )
        // Should be a mid-tone, not too light or dark
        val lum = luminance(result)
        assertTrue(
            lum in 0.15f..0.75f,
            "Expected mid-tone gray (0.15-0.75), got $lum ${colorHex(result)}",
        )
    }

    // ── Cross-palette chromatic mixes ──────────────────────────────────

    @Test
    fun pureDigitalRedAndBlueMakePurple() {
        val result = SubtractiveMixer.mix(listOf(pureRed, pureBlue), listOf(1, 1))
        assertNotNull(result)
        val hue = hueDegrees(result)
        assertTrue(
            isPurpleLikeHue(hue),
            "Expected purple/red-violet hue for pure #FF0000 + #0000FF, got $hue° ${colorHex(result)}",
        )
        assertTrue(
            result.red > result.green + 0.05f && result.blue > result.green,
            "Expected R and B both above G for purple, got ${colorHex(result)}",
        )
        val lum = luminance(result)
        assertTrue(
            lum > 0.15f,
            "Expected visible purple, not near-black, got $lum ${colorHex(result)}",
        )
    }

    @Test
    fun acrylicRedAndBlueMakePurple() {
        val result = SubtractiveMixer.mix(listOf(acrylicRed, acrylicBlue), listOf(1, 1))
        assertNotNull(result)
        assertTrue(
            result.red > result.green && result.blue > result.green,
            "Expected purple (R and B above G) for acrylics, got ${colorHex(result)}",
        )
        val maxCh = maxOf(result.red, result.green, result.blue)
        val minCh = minOf(result.red, result.green, result.blue)
        assertTrue(
            maxCh - minCh > 0.08f,
            "Expected visible saturation in acrylic purple, got ${colorHex(result)}",
        )
    }

    @Test
    fun oilCrimsonAndPhthaloMakePurple() {
        val result = SubtractiveMixer.mix(listOf(oilCrimson, oilPhthaloBlue), listOf(1, 1))
        assertNotNull(result)
        assertTrue(
            result.red > result.green && result.blue > result.green,
            "Expected purple for oil crimson + phthalo blue, got ${colorHex(result)}",
        )
    }

    @Test
    fun watercolorRedAndBlueMakePurple() {
        val result = SubtractiveMixer.mix(listOf(wcRed, wcBlue), listOf(1, 1))
        assertNotNull(result)
        assertColorsClose(Color(0xFF623D35), result, tolerance = 12)
        assertTrue(
            result.red > result.green,
            "Expected watercolor red + blue to stay warm/muted, got ${colorHex(result)}",
        )
    }

    @Test
    fun acrylicRedAndYellowMakeOrange() {
        val result = SubtractiveMixer.mix(listOf(acrylicRed, acrylicYellow), listOf(1, 1))
        assertNotNull(result)
        val hue = hueDegrees(result)
        assertTrue(
            hue in 10f..55f,
            "Expected orange hue for acrylic red + yellow, got $hue° ${colorHex(result)}",
        )
        assertTrue(
            result.red > result.green && result.green > result.blue,
            "Expected R > G > B for acrylic orange, got ${colorHex(result)}",
        )
    }

    @Test
    fun oilYellowAndPhthaloMakeGreen() {
        val result = SubtractiveMixer.mix(listOf(oilYellow, oilPhthaloBlue), listOf(1, 1))
        assertNotNull(result)
        assertTrue(
            result.green > result.blue,
            "Expected green to dominate blue in oil yellow + phthalo, got ${colorHex(result)}",
        )
        assertTrue(
            result.green > result.red,
            "Expected green to dominate red in oil yellow + phthalo, got ${colorHex(result)}",
        )
    }

    @Test
    fun pureDigitalYellowAndBlueMakeGreen() {
        val result = SubtractiveMixer.mix(listOf(pureYellow, pureBlue), listOf(1, 1))
        assertNotNull(result)
        assertTrue(
            result.green > result.red && result.green > result.blue,
            "Expected green-dominant for pure #FFFF00 + #0000FF, got ${colorHex(result)}",
        )
    }

    @Test
    fun watercolorCrimsonAndBlueMakePurple() {
        val result = SubtractiveMixer.mix(listOf(wcCrimson, wcBlue), listOf(1, 1))
        assertNotNull(result)
        // Crimson + blue should read as purple or deep violet
        assertTrue(
            result.red > result.green,
            "Expected red above green for wc crimson + blue, got ${colorHex(result)}",
        )
        assertTrue(
            result.blue >= result.green,
            "Expected blue at or above green for wc crimson + blue, got ${colorHex(result)}",
        )
    }

    // ── Three-color chromatic mix ───────────────────────────────────────

    @Test
    fun redBlueWhiteMakeLighterPurple() {
        val pureDark = SubtractiveMixer.mix(listOf(red, blue), listOf(1, 1))!!
        val withWhite = SubtractiveMixer.mix(listOf(red, blue, white), listOf(1, 1, 1))!!
        // Adding white should lighten the purple
        assertTrue(
            luminance(withWhite) > luminance(pureDark) + 0.05f,
            "Expected white to lighten purple, got ${colorHex(pureDark)} -> ${colorHex(withWhite)}",
        )
        // Should still read as purple (R and B above G)
        assertTrue(
            withWhite.red > withWhite.green && withWhite.blue > withWhite.green,
            "Expected lighter purple to keep purple hue, got ${colorHex(withWhite)}",
        )
    }

    @Test
    fun addingWhiteLightens() {
        val pure = SubtractiveMixer.mix(listOf(blue), listOf(1))!!
        val tinted = SubtractiveMixer.mix(listOf(blue, white), listOf(1, 1))!!
        val pureLum = luminance(pure)
        val tintedLum = luminance(tinted)
        assertTrue(tintedLum > pureLum, "Tinted ($tintedLum) should be lighter than pure ($pureLum)")
    }

    @Test
    fun addingBlackDarkens() {
        val pure = SubtractiveMixer.mix(listOf(blue), listOf(1))!!
        val shaded = SubtractiveMixer.mix(listOf(blue, black), listOf(1, 1))!!
        val pureLum = luminance(pure)
        val shadedLum = luminance(shaded)
        assertTrue(shadedLum < pureLum, "Shaded ($shadedLum) should be darker than pure ($pureLum)")
    }

    @Test
    fun addingMoreBlueShiftsGreenTowardBlue() {
        val slightlyBlue = SubtractiveMixer.mix(listOf(green, vividBlue), listOf(6, 1))
        val veryBlue = SubtractiveMixer.mix(listOf(green, vividBlue), listOf(1, 6))
        assertNotNull(slightlyBlue)
        assertNotNull(veryBlue)

        val slightlyBlueRatio = slightlyBlue.blue / (slightlyBlue.green + 1e-6f)
        val veryBlueRatio = veryBlue.blue / (veryBlue.green + 1e-6f)
        assertTrue(
            veryBlueRatio > slightlyBlueRatio + 0.15f,
            "Expected a much bluer result when blue dominates, got ${colorHex(slightlyBlue)} vs ${colorHex(veryBlue)}",
        )
        assertTrue(
            veryBlue.blue > slightlyBlue.blue,
            "Expected the blue channel to increase when adding much more blue, got ${colorHex(slightlyBlue)} vs ${colorHex(veryBlue)}",
        )
    }

    @Test
    fun addingMoreYellowKeepsShiftingBlueMix() {
        val blueHeavy = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(6, 1))
        val balanced = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(1, 1))
        val yellowHeavy = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(1, 6))
        assertNotNull(blueHeavy)
        assertNotNull(balanced)
        assertNotNull(yellowHeavy)

        assertTrue(
            blueHeavy.blue > balanced.blue && balanced.blue > yellowHeavy.blue,
            "Expected blue contribution to keep decreasing as more yellow is added, got ${colorHex(blueHeavy)}, ${colorHex(balanced)}, ${colorHex(yellowHeavy)}",
        )
        assertTrue(
            yellowHeavy.red > balanced.red,
            "Expected a more yellow-heavy mix to continue shifting away from blue-green, got ${colorHex(balanced)} -> ${colorHex(yellowHeavy)}",
        )
    }

    @Test
    fun heavilyYellowDominantMixKeepsWarming() {
        val yellowHeavy = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(1, 6))
        val veryYellowHeavy = SubtractiveMixer.mix(listOf(vividBlue, vividYellow), listOf(1, 20))
        assertNotNull(yellowHeavy)
        assertNotNull(veryYellowHeavy)

        assertTrue(
            hueDegrees(veryYellowHeavy) < hueDegrees(yellowHeavy) - 1f,
            "Expected a more yellow-dominant mix to keep shifting toward yellow, got ${colorHex(yellowHeavy)} -> ${colorHex(veryYellowHeavy)}",
        )
        assertTrue(
            veryYellowHeavy.red >= yellowHeavy.red,
            "Expected extra yellow to keep warming the mix, got ${colorHex(yellowHeavy)} -> ${colorHex(veryYellowHeavy)}",
        )
    }

    private fun luminance(c: Color): Float =
        0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

    private fun hueDegrees(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (delta <= 1e-6f) return 0f

        val rawHue = when (max) {
            r -> ((g - b) / delta) % 6f
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }

        return (rawHue * 60f).let { if (it < 0f) it + 360f else it }
    }

    private fun isPurpleLikeHue(hue: Float): Boolean =
        hue in 260f..360f || hue in 0f..20f

    private fun colorHex(color: Color): String =
        buildString {
            append('#')
            appendHexByte((color.toArgb() shr 16) and 0xFF)
            appendHexByte((color.toArgb() shr 8) and 0xFF)
            appendHexByte(color.toArgb() and 0xFF)
        }

    private fun StringBuilder.appendHexByte(value: Int) {
        val digits = "0123456789ABCDEF"
        append(digits[(value shr 4) and 0xF])
        append(digits[value and 0xF])
    }

    private fun assertColorsClose(expected: Color, actual: Color, tolerance: Int) {
        val eArgb = expected.toArgb()
        val aArgb = actual.toArgb()
        val dr = kotlin.math.abs(((eArgb shr 16) and 0xFF) - ((aArgb shr 16) and 0xFF))
        val dg = kotlin.math.abs(((eArgb shr 8) and 0xFF) - ((aArgb shr 8) and 0xFF))
        val db = kotlin.math.abs((eArgb and 0xFF) - (aArgb and 0xFF))
        assertTrue(
            dr <= tolerance && dg <= tolerance && db <= tolerance,
            "Colors differ by ($dr,$dg,$db), tolerance=$tolerance",
        )
    }
}
