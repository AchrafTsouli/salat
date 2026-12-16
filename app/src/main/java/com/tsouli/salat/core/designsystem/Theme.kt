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

val Language=staticCompositionLocalOf { "fr" }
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
    AccentPalette("emerald", Color(0xff056859), Color(0xffe0f1ea), Color(0xff055f52), Color(0xff8ae2c2), Color(0xff093732), Color(0xff204a45), Color(0xff98efd4)),
    AccentPalette("sapphire", Color(0xff1b5587), Color(0xffdcecf8), Color(0xff13436d), Color(0xff91caf7), Color(0xff0b2c49), Color(0xff1c3f5d), Color(0xffb5ddfb)),
    AccentPalette("plum", Color(0xff743757), Color(0xfff5e2ec), Color(0xff5f2946), Color(0xffe6a6c7), Color(0xff42192f), Color(0xff542840), Color(0xfff5c6de)),
    AccentPalette("ochre", Color(0xff7c4913), Color(0xfff8ead7), Color(0xff63380c), Color(0xfff2be7d), Color(0xff3e2206), Color(0xff4f341a), Color(0xffffd8a8)),
    AccentPalette("indigo", Color(0xff4b3d78), Color(0xffe9e4f8), Color(0xff3a2e62), Color(0xffc3b5f5), Color(0xff241a44), Color(0xff382d5b), Color(0xffdad0fc))
)

val Day=lightColorScheme(
    background=Color(0xfff9f8f2),surface=Color.White,onSurface=Color(0xff153934),
    onBackground=Color(0xff153934),onSurfaceVariant=Color(0xff475d57),
    primary=Color(0xff056859),onPrimary=Color.White,
    primaryContainer=Color(0xffe0f1ea),onPrimaryContainer=Color(0xff055f52),
    secondaryContainer=Color(0xfffff0d9),onSecondaryContainer=Color(0xff794217),
    outlineVariant=Color(0xffe3e9e4))
val Night=darkColorScheme(
    background=Color(0xff0c2223),surface=Color(0xff163031),onSurface=Color(0xffeff6f0),
    onBackground=Color(0xffeff6f0),onSurfaceVariant=Color(0xffc4d6cf),
    primary=Color(0xff8ae2c2),onPrimary=Color(0xff093732),
    primaryContainer=Color(0xff204a45),onPrimaryContainer=Color(0xff98efd4),
    secondaryContainer=Color(0xff433528),onSecondaryContainer=Color(0xffffce92),
    outlineVariant=Color(0xff294746))

@Composable fun SalatTheme(
    lang:String,
    theme:String,
    accent:String="emerald",
    scale:Float=1f,
    content:@Composable ()->Unit
) {
    val rtl=lang=="ar"
    val dark=when(theme){"dark"->true;"light"->false;else->isSystemInDarkTheme()}
    val palette=AccentPalettes.find{it.id==accent} ?: AccentPalettes.first()
    val scheme=if(dark) {
        Night.copy(
            primary=palette.nightPrimary,
            onPrimary=palette.nightOnPrimary,
            primaryContainer=palette.nightContainer,
            onPrimaryContainer=palette.nightOnContainer
        )
    } else {
        Day.copy(
            primary=palette.dayPrimary,
            primaryContainer=palette.dayContainer,
            onPrimaryContainer=palette.dayOnContainer
        )
    }
    val clampedScale=scale.coerceIn(0.85f, 1.3f)
    val type=remember(rtl, clampedScale) {
        val face=FontFamily(Font(if(rtl) R.font.noto_500 else R.font.manrope_500),
            Font(if(rtl) R.font.noto_700 else R.font.manrope_700,FontWeight.Bold))
        fun style(n:Int,bold:Boolean=false)=androidx.compose.ui.text.TextStyle(
            fontFamily=face,fontSize=(n*clampedScale).sp,lineHeight=(n*clampedScale*1.55).sp,
            fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal)
        Typography(headlineLarge=style(32,true),headlineMedium=style(24,true),
            titleLarge=style(21,true),titleMedium=style(16,true),titleSmall=style(14,true),
            bodyLarge=style(15),bodyMedium=style(14),bodySmall=style(12),
            labelLarge=style(15,true),labelMedium=style(12,true),labelSmall=style(11,true))
    }
    CompositionLocalProvider(Language provides lang,LocalLayoutDirection provides if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(colorScheme=scheme,typography=type,
            shapes=Shapes(medium=RoundedCornerShape(15.dp),large=RoundedCornerShape(21.dp)),content=content)
    }
}
