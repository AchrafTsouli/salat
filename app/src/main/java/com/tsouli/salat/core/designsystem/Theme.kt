package com.tsouli.salat.core.designsystem

import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.tsouli.salat.R
import java.util.Locale
import java.text.NumberFormat

val ArabicLocale: Locale = Locale.forLanguageTag("ar-MA-u-nu-latn")

/** Semantic design-system extras (neutral track, warm gold badges, soft danger). */
data class SalatExtras(
    val track: Color,
    val warmBg: Color,
    val warmFg: Color,
    val dangerSoftBg: Color,
    val dangerSoftFg: Color,
    val gold: Color,
    val isDark: Boolean
)

val LocalSalatExtras = staticCompositionLocalOf {
    SalatExtras(
        track = Color(0xffe4ece8),
        warmBg = Color(0xfffff0d9),
        warmFg = Color(0xff794217),
        dangerSoftBg = Color(0xfffdecec),
        dangerSoftFg = Color(0xffa82424),
        gold = Color(0xffbe9858),
        isDark = false
    )
}

val extras @Composable get() = LocalSalatExtras.current

fun amount(value:Number, unit:String=""):String {
    val fmt = NumberFormat.getNumberInstance(ArabicLocale)
    fmt.maximumFractionDigits = 1
    if(fmt is java.text.DecimalFormat) fmt.decimalFormatSymbols = fmt.decimalFormatSymbols.apply { groupingSeparator = 160.toChar() }
    return "\u2066" + fmt.format(value) + (if(unit.isBlank()) "" else "\u00A0" + unit) + "\u2069"
}

data class AccentPalette(
    val id: String,
    val dayPrimary: Color,
    val dayContainer: Color,
    val dayOnContainer: Color,
    val nightPrimary: Color,
    val nightOnPrimary: Color,
    val nightContainer: Color,
    val nightOnContainer: Color
)

val AccentPalettes = listOf(
    AccentPalette("emerald", Color(0xff056859), Color(0xffdcf0e8), Color(0xff04574a), Color(0xff8ae2c2), Color(0xff08322d), Color(0xff1e4a44), Color(0xff9ff2d6)),
    AccentPalette("sapphire", Color(0xff1b5587), Color(0xffdcecf8), Color(0xff13436d), Color(0xff91caf7), Color(0xff0b2c49), Color(0xff1c3f5d), Color(0xffb5ddfb)),
    AccentPalette("plum", Color(0xff743757), Color(0xfff5e2ec), Color(0xff5f2946), Color(0xffe6a6c7), Color(0xff42192f), Color(0xff542840), Color(0xfff5c6de)),
    AccentPalette("ochre", Color(0xff7c4913), Color(0xfff8ead7), Color(0xff63380c), Color(0xfff2be7d), Color(0xff3e2206), Color(0xff4f341a), Color(0xffffd8a8)),
    AccentPalette("indigo", Color(0xff4b3d78), Color(0xffe9e4f8), Color(0xff3a2e62), Color(0xffc3b5f5), Color(0xff241a44), Color(0xff382d5b), Color(0xffdad0fc))
)

// Note: secondaryContainer is now neutral teal/slate so M3 chips, tracks, and tonal buttons never turn muddy brown!
// Warm amber/gold badges use extras.warmBg / extras.warmFg intentionally.
val Day = lightColorScheme(
    background = Color(0xfff7f6f0),
    surface = Color.White,
    surfaceVariant = Color(0xffe4ece8),
    onSurface = Color(0xff13332f),
    onBackground = Color(0xff13332f),
    onSurfaceVariant = Color(0xff4a625b),
    primary = Color(0xff056859),
    onPrimary = Color.White,
    primaryContainer = Color(0xffdcf0e8),
    onPrimaryContainer = Color(0xff04574a),
    secondary = Color(0xff2c5e56),
    onSecondary = Color.White,
    secondaryContainer = Color(0xffe4ece8),
    onSecondaryContainer = Color(0xff13332f),
    error = Color(0xffc63636),
    onError = Color.White,
    outlineVariant = Color(0xffdde6e1)
)

val Night = darkColorScheme(
    background = Color(0xff0b1d1e),
    surface = Color(0xff142c2d),
    surfaceVariant = Color(0xff1f3f40),
    onSurface = Color(0xffeff6f0),
    onBackground = Color(0xffeff6f0),
    onSurfaceVariant = Color(0xffb9cfc8),
    primary = Color(0xff8ae2c2),
    onPrimary = Color(0xff08322d),
    primaryContainer = Color(0xff1e4a44),
    onPrimaryContainer = Color(0xff9ff2d6),
    secondary = Color(0xff7ec8b1),
    onSecondary = Color(0xff08322d),
    secondaryContainer = Color(0xff1f3f40),
    onSecondaryContainer = Color(0xffeff6f0),
    error = Color(0xffc93b3b),
    onError = Color.White,
    outlineVariant = Color(0xff264444)
)

val OledNight = Night.copy(
    background = Color(0xff000000),
    surface = Color(0xff0d1819),
    surfaceVariant = Color(0xff182c2d),
    secondaryContainer = Color(0xff182c2d),
    outlineVariant = Color(0xff1f3536)
)

val GlassTheme = darkColorScheme(
    background = Color(0xff091416),
    surface = Color(0xff112326),
    surfaceVariant = Color(0xff1a3438),
    onSurface = Color(0xfff2faf8),
    onBackground = Color(0xfff2faf8),
    onSurfaceVariant = Color(0xffb5d2cc),
    primary = Color(0xff6de9cb),
    onPrimary = Color(0xff06332a),
    primaryContainer = Color(0xff15483f),
    onPrimaryContainer = Color(0xff9cf7df),
    secondary = Color(0xff72d5be),
    onSecondary = Color(0xff06332a),
    secondaryContainer = Color(0xff1a3438),
    onSecondaryContainer = Color(0xfff2faf8),
    error = Color(0xffdf4848),
    onError = Color.White,
    outlineVariant = Color(0xff23454a)
)

val OledGoldTheme = darkColorScheme(
    background = Color(0xff000000),
    surface = Color(0xff0d0c09),
    surfaceVariant = Color(0xff1b1811),
    onSurface = Color(0xfffaf6ec),
    onBackground = Color(0xfffaf6ec),
    onSurfaceVariant = Color(0xffc9bfa8),
    primary = Color(0xfff2cd6d),
    onPrimary = Color(0xff2c1f03),
    primaryContainer = Color(0xff35280b),
    onPrimaryContainer = Color(0xffffe59e),
    secondary = Color(0xffd4af37),
    onSecondary = Color(0xff2c1f03),
    secondaryContainer = Color(0xff1b1811),
    onSecondaryContainer = Color(0xfffaf6ec),
    error = Color(0xffdf4848),
    onError = Color.White,
    outlineVariant = Color(0xff4a3b17)
)

val SkyMosqueTheme = darkColorScheme(
    background = Color(0xff0e1a2d),
    surface = Color(0xff162742),
    surfaceVariant = Color(0xff203659),
    onSurface = Color(0xfff4f7fc),
    onBackground = Color(0xfff4f7fc),
    onSurfaceVariant = Color(0xffb8c9e0),
    primary = Color(0xfff6cd84),
    onPrimary = Color(0xff2b1e06),
    primaryContainer = Color(0xff233f64),
    onPrimaryContainer = Color(0xffffe6b5),
    secondary = Color(0xff89c7d9),
    onSecondary = Color(0xff0a2530),
    secondaryContainer = Color(0xff203659),
    onSecondaryContainer = Color(0xfff4f7fc),
    error = Color(0xffe04f4f),
    onError = Color.White,
    outlineVariant = Color(0xff2e4970)
)

val DeepNightTheme = darkColorScheme(
    background = Color(0xff081012),
    surface = Color(0xff101d20),
    surfaceVariant = Color(0xff192d31),
    onSurface = Color(0xffeef6f4),
    onBackground = Color(0xffeef6f4),
    onSurfaceVariant = Color(0xffa9c2be),
    primary = Color(0xff7de8cd),
    onPrimary = Color(0xff053028),
    primaryContainer = Color(0xff0e4f44),
    onPrimaryContainer = Color(0xffa7f7e2),
    secondary = Color(0xff67c9b3),
    onSecondary = Color(0xff053028),
    secondaryContainer = Color(0xff192d31),
    onSecondaryContainer = Color(0xffeef6f4),
    error = Color(0xffd94343),
    onError = Color.White,
    outlineVariant = Color(0xff20383d)
)

val PaperCreamTheme = lightColorScheme(
    background = Color(0xfff4ede0),
    surface = Color(0xfffdfaf2),
    surfaceVariant = Color(0xffebe1cc),
    onSurface = Color(0xff1c2b24),
    onBackground = Color(0xff1c2b24),
    onSurfaceVariant = Color(0xff5a5649),
    primary = Color(0xff105c4e),
    onPrimary = Color.White,
    primaryContainer = Color(0xffdbeee6),
    onPrimaryContainer = Color(0xff0b443a),
    secondary = Color(0xff7a5418),
    onSecondary = Color.White,
    secondaryContainer = Color(0xffebe1cc),
    onSecondaryContainer = Color(0xff1c2b24),
    error = Color(0xffb83232),
    onError = Color.White,
    outlineVariant = Color(0xffd8c8a8)
)

data class AppThemePreset(
    val id: String,
    val ar: String,
    val subtitle: String,
    val previewBg: Color,
    val previewCard: Color,
    val previewAccent: Color,
    val previewBorder: Color,
    val isDark: Boolean
)

val AppThemePresets = listOf(
    AppThemePreset("glass", "زمرد زجاجي", "تباين ناعم وحديث", Color(0xff091416), Color(0xff112326), Color(0xff14a88a), Color(0xff2a5a60), true),
    AppThemePreset("oled_gold", "OLED ذهبي", "أسود نقي + لمسات ذهبية", Color(0xff000000), Color(0xff0d0c09), Color(0xffd4af37), Color(0xff785e22), true),
    AppThemePreset("sky", "سماء المسجد", "أزرق سماوي وذهبي دافئ", Color(0xff0e1a2d), Color(0xff162742), Color(0xfff6cd84), Color(0xff3c5e8c), true),
    AppThemePreset("deep_night", "ليل عميق", "داكن هادئ للقراءة", Color(0xff081012), Color(0xff101d20), Color(0xff0e7c6b), Color(0xff25454b), true),
    AppThemePreset("paper", "ورقي كريمي", "فاتح دافئ مثل المصحف", Color(0xfff4ede0), Color(0xfffdfaf2), Color(0xff105c4e), Color(0xffbe9858), false),
    AppThemePreset("dynamic", "ألوان الخلفية", "Material You تلقائي", Color(0xff1f2d34), Color(0xff2c3f48), Color(0xff9ad4e0), Color(0xff527585), true)
)

@Composable fun SalatTheme(
    theme:String,
    accent:String="emerald",
    scale:Float=1f,
    content:@Composable ()->Unit
) {
    val ctx = LocalContext.current
    val sysDark = isSystemInDarkTheme()
    val dark = when(theme) {
        "dark", "oled", "glass", "oled_gold", "sky", "deep_night" -> true
        "light", "paper" -> false
        else -> sysDark
    }
    val palette = AccentPalettes.find { it.id == accent } ?: AccentPalettes.first()
    val scheme = when (theme) {
        "glass" -> GlassTheme
        "oled_gold" -> OledGoldTheme
        "sky" -> SkyMosqueTheme
        "deep_night" -> DeepNightTheme
        "paper" -> PaperCreamTheme
        "dynamic" -> if (Build.VERSION.SDK_INT >= 31) {
            if (sysDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        } else {
            if (sysDark) Night else Day
        }
        else -> {
            val baseDark = if (theme == "oled") OledNight else Night
            if (dark) {
                baseDark.copy(
                    primary = palette.nightPrimary,
                    onPrimary = palette.nightOnPrimary,
                    primaryContainer = palette.nightContainer,
                    onPrimaryContainer = palette.nightOnContainer
                )
            } else {
                Day.copy(
                    primary = palette.dayPrimary,
                    primaryContainer = palette.dayContainer,
                    onPrimaryContainer = palette.dayOnContainer
                )
            }
        }
    }
    val extraTokens = if(dark) {
        SalatExtras(
            track = when (theme) {
                "oled_gold" -> Color(0xff1b1811)
                "sky" -> Color(0xff203659)
                "oled" -> Color(0xff182c2d)
                else -> Color(0xff1f3f40)
            },
            warmBg = if (theme == "oled_gold") Color(0xff2f240b) else Color(0xff3d2f22),
            warmFg = Color(0xffffd197),
            dangerSoftBg = Color(0xff361b1d),
            dangerSoftFg = Color(0xffff948e),
            gold = if (theme == "oled_gold") Color(0xffd4af37) else Color(0xffa98a50),
            isDark = true
        )
    } else {
        SalatExtras(
            track = if (theme == "paper") Color(0xffebe1cc) else Color(0xffe4ece8),
            warmBg = Color(0xfffff0d9),
            warmFg = Color(0xff794217),
            dangerSoftBg = Color(0xfffdecec),
            dangerSoftFg = Color(0xffa82424),
            gold = Color(0xffbe9858),
            isDark = false
        )
    }
    val clampedScale = scale.coerceIn(0.85f, 1.3f)
    val type = remember(clampedScale) {
        val face = FontFamily(
            Font(R.font.noto_500),
            Font(R.font.noto_700, FontWeight.Bold)
        )
        fun style(n:Int, bold:Boolean = false) = androidx.compose.ui.text.TextStyle(
            fontFamily = face,
            fontSize = (n * clampedScale).sp,
            lineHeight = (n * clampedScale * 1.52).sp,
            fontWeight = if(bold) FontWeight.Bold else FontWeight.Normal
        )
        Typography(
            headlineLarge = style(32, true),
            headlineMedium = style(24, true),
            titleLarge = style(20, true),
            titleMedium = style(16, true),
            titleSmall = style(14, true),
            bodyLarge = style(15),
            bodyMedium = style(14),
            bodySmall = style(12),
            labelLarge = style(15, true),
            labelMedium = style(12, true),
            labelSmall = style(11, true)
        )
    }
    CompositionLocalProvider(
        LocalSalatExtras provides extraTokens,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = type,
            shapes = Shapes(medium = RoundedCornerShape(15.dp), large = RoundedCornerShape(22.dp)),
            content = content
        )
    }
}
