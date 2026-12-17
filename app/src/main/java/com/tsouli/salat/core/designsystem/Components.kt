package com.tsouli.salat.core.designsystem

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

val colors @Composable get() = MaterialTheme.colorScheme
val fonts @Composable get() = MaterialTheme.typography

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable fun Panel(modifier:Modifier = Modifier, content:@Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable fun Pill(text:String, warm:Boolean = false) {
    val bg = if(warm) extras.warmBg else colors.primaryContainer
    val fg = if(warm) extras.warmFg else colors.onPrimaryContainer
    Surface(shape = CircleShape, color = bg, contentColor = fg) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = fonts.labelMedium.tnum())
    }
}

@Composable fun SegmentedBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = extras.track,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                Surface(
                    onClick = { onSelect(i) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if(selected) colors.primaryContainer else Color.Transparent,
                    contentColor = if(selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                ) {
                    Text(
                        label,
                        Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        textAlign = TextAlign.Center,
                        style = fonts.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable fun PairLine(label:String, value:String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, style = fonts.titleSmall.tnum(), color = colors.primary)
    }
}

@Composable fun Action(
    label:String,
    soft:Boolean = false,
    danger:Boolean = false,
    dangerSolid:Boolean = false,
    click:() -> Unit
) {
    val bg = when {
        dangerSolid -> colors.error
        danger -> extras.dangerSoftBg
        soft -> colors.primaryContainer
        else -> colors.primary
    }
    val fg = when {
        dangerSolid -> colors.onError
        danger -> extras.dangerSoftFg
        soft -> colors.onPrimaryContainer
        else -> colors.onPrimary
    }
    val border = if(danger && !dangerSolid) BorderStroke(1.dp, extras.dangerSoftFg.copy(alpha = 0.28f)) else null
    Button(
        onClick = click,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        border = border,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg)
    ) { Text(label, style = fonts.labelLarge) }
}

@Composable fun Item(icon:ImageVector, label:String, hint:String = "", click:(() -> Unit)? = null, end:@Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .then(if(click == null) Modifier else Modifier.clickable(onClick = click)).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).background(colors.primaryContainer, MaterialTheme.shapes.medium), Alignment.Center) {
            Icon(icon, null, tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = fonts.bodyLarge)
            if(hint.isNotEmpty()) Text(hint, style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }
        end()
    }
}

@Composable fun InfoButton(title: String = "معلومة", text: String) {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }, Modifier.size(36.dp)) {
        Icon(Icons.Outlined.Info, title, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            icon = { Icon(Icons.Outlined.Info, null, tint = colors.primary) },
            title = { Text(title, style = fonts.titleMedium) },
            text = { Text(text, style = fonts.bodyMedium, color = colors.onSurfaceVariant) },
            confirmButton = { TextButton({ open = false }) { Text("حسناً") } }
        )
    }
}

@Composable fun Toolbar(
    label: String,
    back: (() -> Unit)? = null,
    menu: (() -> Unit)? = null,
    info: Pair<String, String>? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع") }
        else if (menu != null) IconButton(menu) { Icon(Icons.Outlined.Menu, "القائمة") }
        Text(label, Modifier.weight(1f).padding(horizontal = 4.dp), style = fonts.headlineSmall, maxLines = 1)
        info?.let { (t, body) -> InfoButton(t, body) }
        actions()
    }
}

@Composable fun Counter(n:Int, total:Int, pulseKey:Int = n, click:() -> Unit) {
    val progress by animateFloatAsState(
        targetValue = (n.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "counterProgress"
    )
    var rippleTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(pulseKey) { if(pulseKey > 0) rippleTrigger++ }
    val rippleAnim = remember { Animatable(0f) }
    LaunchedEffect(rippleTrigger) {
        if(rippleTrigger > 0) {
            rippleAnim.snapTo(0f)
            rippleAnim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.size(246.dp), Alignment.Center) {
        if(rippleAnim.value in 0.01f..0.99f) {
            val r = rippleAnim.value
            Box(
                Modifier
                    .size((210 + 36 * r).dp)
                    .border(2.dp, colors.primary.copy(alpha = (1f - r) * 0.55f), CircleShape)
            )
        }
        Box(
            Modifier
                .size(226.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), CircleShape)
                .clickable(onClick = click),
            Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize().padding(6.dp),
                strokeWidth = 9.dp,
                trackColor = extras.track,
                strokeCap = StrokeCap.Round
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = n,
                    transitionSpec = {
                        (slideInVertically { -it / 3 } + fadeIn(tween(150))) togetherWith
                            (slideOutVertically { it / 3 } + fadeOut(tween(120)))
                    },
                    label = "counterRoll"
                ) { value ->
                    Text(amount(value), style = fonts.headlineLarge.copy(fontSize = 56.sp, lineHeight = 70.sp).tnum())
                }
                Text("/ " + amount(total), style = fonts.bodyMedium.tnum(), color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable fun Notice(text:String, detail:String = "", error:Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(if(error) Icons.Outlined.ErrorOutline else Icons.Outlined.Info, null, Modifier.size(22.dp), tint = if(error) colors.error else colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, style = fonts.titleSmall)
            if(detail.isNotEmpty()) Text(detail, style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable fun MiniPlayer(label:String, artist:String, playing:Boolean, toggle:() -> Unit, next:() -> Unit, close:() -> Unit, open:(() -> Unit)? = null) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            .then(if(open != null) Modifier.clickable(onClick = open) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.75f)),
        tonalElevation = 2.dp
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalIconButton(
                onClick = toggle,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
            ) {
                Icon(if(playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if(playing) "إيقاف مؤقت" else "تشغيل")
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = fonts.titleSmall, maxLines = 1)
                Text(artist, style = fonts.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
            IconButton(next) { Icon(Icons.Outlined.SkipNext, "التالي") }
            IconButton(close) { Icon(Icons.Outlined.Close, "إغلاق") }
        }
    }
}

@Composable fun Ornament(label:String) {
    Surface(shape = CircleShape, border = BorderStroke(1.dp, extras.gold), color = extras.warmBg) {
        Text("✧   $label   ✧", Modifier.fillMaxWidth().padding(10.dp), textAlign = TextAlign.Center, color = extras.warmFg)
    }
}

enum class Sky(val start:Long, val end:Long, val sun:Float) {
    FAJR(0xff253967, 0xffed9daf, 113f),
    DOHR(0xff10516c, 0xff75cfe5, 48f),
    ASR(0xff064e50, 0xffeeba64, 96f),
    MAGHRIB(0xff612f47, 0xffff8245, 119f),
    ISHA(0xff101932, 0xff354575, 60f)
}

@Composable fun Landscape(sky:Sky, modifier:Modifier = Modifier, transparentSky:Boolean = false) {
    Canvas(modifier) {
        withTransform({
            if(this@Canvas.layoutDirection == LayoutDirection.Rtl) scale(-1f, 1f, center)
            scale(size.width / 360f, size.height / 190f, Offset.Zero)
        }) {
            val start = Color(sky.start)
            if(!transparentSky) {
                drawRect(
                    Brush.horizontalGradient(0f to start, .44f to start, 1f to Color(sky.end), endX = 360f),
                    size = androidx.compose.ui.geometry.Size(360f, 190f)
                )
            }
            val gold = Color(0xffffdc9c)
            if(sky == Sky.ISHA || sky == Sky.FAJR) repeat(36) {
                drawCircle(gold, .55f + it % 3 * .38f, Offset(160f + it * 37 % 198, 12f + it * 29 % 83))
            }
            val sun = Offset(275f, sky.sun)
            listOf(55f, 43f, 31f).forEach { drawCircle(gold.copy(alpha = if(it == 31f) 1f else .12f), it, sun) }
            if(sky == Sky.ISHA) drawCircle(Color(0xff303e67), 29f, sun + Offset(10f, -9f))
            fun path(color:Color, d:String) = drawPath(PathParser().parsePathString(d).toPath(), color)
            path(Color(0xff357d77), "M0 190Q85 170 144 148T247 127L360 79V190Z")
            val teal = Color(0xff094747)
            for((x, y) in listOf(322f to 19f, 228f to 44f)) translate(x, y) {
                path(teal, "M0 133V52l-3-5h4V35l4-13 4 13v12h4l-3 5v81Z")
                path(gold, "M4 39h2v7H4zm0 21h2v12H4z")
            }
            path(teal, "M210 170v-23h30v-11h10c-4-22 17-24 25-38 8 14 29 16 25 38h9v10h39v34Z")
            drawLine(teal, Offset(275f, 104f), Offset(275f, 89f), 1.4f)
            path(teal, "M275 84a5 5 0 1 0 6 5 5 5 0 0 1-6-5")
            repeat(7) { path(gold, "M${251 + it * 7.4} 159v-12q2-7 4 0v12Z") }
            path(Color(0xff083f40), "M0 178Q72 182 127 167T254 162Q315 170 360 140V190H0z")
        }
    }
}

@Composable fun Hero(sky:Sky, content:@Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 190.dp).clip(MaterialTheme.shapes.large)) {
        Landscape(sky, Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxWidth(.64f).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        }
    }
}

/** 30-day visual regularity heatmap (Prayer Stats & Reading Stats). */
@Composable fun ActivityHeatmap(
    title: String,
    values: List<Int>,
    maxPerDay: Int
) {
    Panel {
        Text(title, style = fonts.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            values.chunked(10).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { v ->
                        val ratio = (v.toFloat() / maxPerDay.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val cellColor = when {
                            v <= 0 -> extras.track
                            ratio < 0.4f -> colors.primary.copy(alpha = 0.30f)
                            ratio < 0.8f -> colors.primary.copy(alpha = 0.62f)
                            else -> colors.primary
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1.35f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(cellColor)
                        )
                    }
                    repeat(10 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
