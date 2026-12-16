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
    return "\u2066"+fmt.format(value)+(if(unit.isBlank()) "" else " "+unit)+"\u2069"
}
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

@Composable fun SalatTheme(lang:String,theme:String,content:@Composable ()->Unit) {
    val rtl=lang=="ar"
    val dark=when(theme){"dark"->true;"light"->false;else->isSystemInDarkTheme()}
    val type=remember(rtl) {
        val face=FontFamily(Font(if(rtl) R.font.noto_500 else R.font.manrope_500),
            Font(if(rtl) R.font.noto_700 else R.font.manrope_700,FontWeight.Bold))
        fun style(n:Int,bold:Boolean=false)=androidx.compose.ui.text.TextStyle(
            fontFamily=face,fontSize=n.sp,lineHeight=(n*1.55).sp,
            fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal)
        Typography(headlineLarge=style(32,true),headlineMedium=style(24,true),
            titleLarge=style(21,true),titleMedium=style(16,true),titleSmall=style(14,true),
            bodyLarge=style(15),bodyMedium=style(14),bodySmall=style(12),
            labelLarge=style(15,true),labelMedium=style(12,true),labelSmall=style(11,true))
    }
    CompositionLocalProvider(Language provides lang,LocalLayoutDirection provides if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(colorScheme=if(dark)Night else Day,typography=type,
            shapes=Shapes(medium=RoundedCornerShape(15.dp),large=RoundedCornerShape(21.dp)),content=content)
    }
}

