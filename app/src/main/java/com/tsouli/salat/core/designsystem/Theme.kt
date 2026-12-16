package com.tsouli.salat.core.designsystem

import androidx.compose.runtime.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.tsouli.salat.R
import java.util.Locale
import java.text.NumberFormat

val Language = staticCompositionLocalOf { "fr" }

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

@Composable fun tr(fr:String,ar:String,en:String)=when(Language.current){"ar"->ar;"en"->en;else->fr}
@Composable fun amount(value:Number,fr:String="",ar:String=fr,en:String=fr):String {
    val lang=Language.current
    val fmt=NumberFormat.getNumberInstance(Locale.forLanguageTag(if(lang=="ar") "ar-MA-u-nu-latn" else lang))
    fmt.maximumFractionDigits=1
    if(lang=="ar" && fmt is java.text.DecimalFormat)fmt.decimalFormatSymbols=fmt.decimalFormatSymbols.apply{groupingSeparator=160.toChar()}
    val unit=tr(fr,ar,en)
    return "\u2066"+fmt.format(value)+(if(unit.isBlank()) "" else "\u00A0"+unit)+"\u2069"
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

@Composable fun SalatTheme(
    lang:String,
    theme:String,
    accent:String="emerald",
    scale:Float=1f,
    content:@Composable ()->Unit
) {
    val rtl = lang == "ar"
    val oled = theme == "oled"
    val dark = when(theme) { "dark", "oled" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val palette = AccentPalettes.find { it.id == accent } ?: AccentPalettes.first()
    val baseDark = if(oled) OledNight else Night
    val scheme = if(dark) {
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
    val extraTokens = if(dark) {
        SalatExtras(
            track = if(oled) Color(0xff182c2d) else Color(0xff1f3f40),
            warmBg = Color(0xff3d2f22),
            warmFg = Color(0xffffd197),
            dangerSoftBg = Color(0xff361b1d),
            dangerSoftFg = Color(0xffff948e),
            gold = Color(0xffa98a50),
            isDark = true
        )
    } else {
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
    val clampedScale = scale.coerceIn(0.85f, 1.3f)
    val type = remember(rtl, clampedScale) {
        val face = FontFamily(
            Font(if(rtl) R.font.noto_500 else R.font.manrope_500),
            Font(if(rtl) R.font.noto_700 else R.font.manrope_700, FontWeight.Bold)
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
        Language provides lang,
        LocalSalatExtras provides extraTokens,
        LocalLayoutDirection provides if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = type,
            shapes = Shapes(medium = RoundedCornerShape(15.dp), large = RoundedCornerShape(22.dp)),
            content = content
        )
    }
}
