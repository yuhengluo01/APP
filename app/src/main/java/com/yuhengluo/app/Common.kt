@file:OptIn(ExperimentalMaterial3Api::class)

package com.yuhengluo.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

val Pink = Color(0xFFFF7A9A)
val PinkSoft = Color(0xFFFFE0E8)
val Yellow = Color(0xFFFFC94D)
val YellowSoft = Color(0xFFFFF0C2)
val Orange = Color(0xFFFFA726)
val Sky = Color(0xFF6CC5FF)
val SkySoft = Color(0xFFDDF1FF)
val Mint = Color(0xFF4CCB98)
val Cream = Color(0xFFFFF8F0)
val Peach = Color(0xFFFFEDE4)
val Ink = Color(0xFF3A2E39)
val Muted = Color(0xFF8A7680)
val Danger = Color(0xFFE5484D)

@Composable
fun CuteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Pink, onPrimary = Color.White,
            primaryContainer = PinkSoft, onPrimaryContainer = Ink,
            secondary = Yellow, onSecondary = Ink,
            secondaryContainer = YellowSoft, onSecondaryContainer = Ink,
            tertiary = Sky, onTertiary = Color.White,
            background = Cream, onBackground = Ink,
            surface = Color.White, onSurface = Ink,
            surfaceVariant = Peach, onSurfaceVariant = Muted,
            surfaceContainerHigh = Color.White, surfaceContainerHighest = Peach,
            outline = Color(0xFFE9D3CB),
        ),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content
    )
}

@Composable
fun ScreenTitle(title: String, sub: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Ink)
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color = Ink) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1
    )
}

@Composable
fun EmptyHint(emoji: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 44.sp)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SeriesPicker(selected: String?, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(Store.seriesOf(selected)?.let { "${it.emoji} ${it.name}" } ?: "📚 所属系列：无（点击选择）")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("无") }, onClick = { onSelect(null); open = false })
            Store.series.forEach { s ->
                DropdownMenuItem(
                    text = { Text("${s.emoji} ${s.name}") },
                    onClick = { onSelect(s.id); open = false }
                )
            }
        }
    }
}

@Composable
fun CuteFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = Pink,
        contentColor = Color.White,
        shape = RoundedCornerShape(22.dp)
    ) { Text("＋", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun WhiteCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = Color.White)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = colors, elevation = elevation, content = content)
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = colors, elevation = elevation, content = content)
    }
}

fun pickDate(ctx: Context, init: LocalDate, cb: (LocalDate) -> Unit) {
    DatePickerDialog(ctx, { _, y, m, d -> cb(LocalDate.of(y, m + 1, d)) },
        init.year, init.monthValue - 1, init.dayOfMonth).show()
}

fun pickTime(ctx: Context, h: Int, m: Int, cb: (Int, Int) -> Unit) {
    TimePickerDialog(ctx, { _, hh, mm -> cb(hh, mm) }, h, m, true).show()
}

fun weekdayCn(d: LocalDate): String = "周" + "一二三四五六日"[d.dayOfWeek.value - 1]

fun hm(h: Int, m: Int): String = "%02d:%02d".format(h, m)
