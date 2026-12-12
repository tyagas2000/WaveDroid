package com.wavedroid.app.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class AccentPreset(
    val id: String,
    val nameEn: String,
    val nameTr: String,
    val argb: Long
)

data class GeneratedPaletteArgb(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val outline: Long
)

/**
 * Pure-Kotlin HSL palette generator that derives accessible Dark, AMOLED, and Light
 * Material 3 color palettes from any user-selected ARGB accent color.
 */
object ThemeColorGenerator {

    const val DEFAULT_ACCENT_ARGB: Long = 0xFFC62828L

    val PRESETS: List<AccentPreset> = listOf(
        AccentPreset("crimson", "Deep Red", "Koyu Kırmızı", 0xFFC62828L),
        AccentPreset("ruby", "Ruby Rose", "Yakut Pembe", 0xFFD81B60L),
        AccentPreset("violet", "Midnight Violet", "Gece Moru", 0xFF7E57C2L),
        AccentPreset("ocean", "Ocean Blue", "Okyanus Mavisi", 0xFF1E88E5L),
        AccentPreset("teal", "Deep Teal", "Turkuaz", 0xFF00897BL),
        AccentPreset("emerald", "Emerald", "Zümrüt Yeşili", 0xFF2E7D32L),
        AccentPreset("amber", "Warm Amber", "Kehribar", 0xFFEF6C00L),
        AccentPreset("gold", "Royal Gold", "Altın", 0xFFC99700L)
    )

    fun generateDarkPalette(seedArgb: Long, amoled: Boolean): GeneratedPaletteArgb {
        val (h, s, _) = rgbToHsl(seedArgb)
        val primaryS = s.coerceIn(0.45f, 0.92f)
        val primaryL = 0.50f
        val primary = hslToArgb(h, primaryS, primaryL)
        val onPrimary = if (relativeLuminance(primary) > 0.42) 0xFF161010L else 0xFFFFFFFFL

        val container = hslToArgb(h, min(primaryS, 0.75f), 0.20f)
        val onContainer = hslToArgb(h, min(primaryS, 0.70f), 0.90f)
        val secondary = hslToArgb(h, min(primaryS * 0.85f, 0.78f), 0.68f)
        val onSecondary = 0xFF1B0C0EL

        val bg = if (amoled) 0xFF000000L else hslToArgb(h, min(s * 0.25f, 0.22f), 0.045f)
        val surface = if (amoled) 0xFF000000L else hslToArgb(h, min(s * 0.22f, 0.20f), 0.075f)
        val surfaceVariant = if (amoled) {
            hslToArgb(h, min(s * 0.24f, 0.20f), 0.068f)
        } else {
            hslToArgb(h, min(s * 0.22f, 0.20f), 0.115f)
        }
        val outline = hslToArgb(h, min(s * 0.20f, 0.18f), 0.20f)

        return GeneratedPaletteArgb(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            background = bg,
            onBackground = 0xFFF6F0F1L,
            surface = surface,
            onSurface = 0xFFF6F0F1L,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = 0xFFB8A6A9L,
            outline = outline
        )
    }

    fun generateLightPalette(seedArgb: Long): GeneratedPaletteArgb {
        val (h, s, _) = rgbToHsl(seedArgb)
        val primaryS = s.coerceIn(0.48f, 0.90f)
        val primaryL = 0.37f
        val primary = hslToArgb(h, primaryS, primaryL)
        val onPrimary = 0xFFFFFFFFL

        val container = hslToArgb(h, min(primaryS * 0.75f, 0.70f), 0.90f)
        val onContainer = hslToArgb(h, min(primaryS, 0.80f), 0.14f)
        val secondary = hslToArgb(h, min(primaryS * 0.80f, 0.72f), 0.30f)
        val onSecondary = 0xFFFFFFFFL

        val bg = hslToArgb(h, min(s * 0.18f, 0.16f), 0.975f)
        val surface = 0xFFFFFFFFL
        val surfaceVariant = hslToArgb(h, min(s * 0.22f, 0.20f), 0.925f)
        val outline = hslToArgb(h, min(s * 0.18f, 0.18f), 0.84f)

        return GeneratedPaletteArgb(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            background = bg,
            onBackground = 0xFF1B1415L,
            surface = surface,
            onSurface = 0xFF1B1415L,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = 0xFF605154L,
            outline = outline
        )
    }

    fun parseHexColor(raw: String): Long? {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        return if (cleaned.length == 6) {
            0xFF000000L or parsed
        } else {
            0xFF000000L or (parsed and 0x00FFFFFFL)
        }
    }

    fun formatHexColor(argb: Long): String {
        val rgb = (argb and 0x00FFFFFFL).toInt()
        return String.format("#%06X", rgb)
    }

    fun rgbToHsl(argb: Long): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFFL).toFloat() / 255f
        val g = ((argb shr 8) and 0xFFL).toFloat() / 255f
        val b = (argb and 0xFFL).toFloat() / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToArgb(h: Float, s: Float, l: Float): Long {
        val hue = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val light = l.coerceIn(0f, 1f)

        val c = (1f - abs(2f * light - 1f)) * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = light - c / 2f

        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
        return 0xFF000000L or (r shl 16) or (g shl 8) or b
    }

    private fun relativeLuminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFFL).toDouble() / 255.0
        val g = ((argb shr 8) and 0xFFL).toDouble() / 255.0
        val b = (argb and 0xFFL).toDouble() / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
