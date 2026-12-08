package com.yuhengluo.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- 复古像素配色 ----------
val Ink = Color(0xFF1A1A1A)
val Paper = Color(0xFFFFF4D6)
val PaperDark = Color(0xFFF0DDB0)
val Good = Color(0xFF4CC45A)
val Bad = Color(0xFFE5484D)
val Gold = Color(0xFFFFC23A)
val Night = Color(0xFF1E1B3A)
val Locked = Color(0xFF8A8A9A)

fun hex(s: String): Color = Color(android.graphics.Color.parseColor(s))

fun pixelText(size: TextUnit = 15.sp, color: Color = Ink, bold: Boolean = true) = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size,
    color = color,
    lineHeight = size * 1.35f
)

@Composable
fun PText(text: String, size: TextUnit = 15.sp, color: Color = Ink, bold: Boolean = true, modifier: Modifier = Modifier) {
    Text(text, style = pixelText(size, color, bold), modifier = modifier)
}

/** 像素面板：粗黑边 + 右下硬阴影，没有圆角 */
fun Modifier.pixelBox(bg: Color, shadow: Dp = 4.dp, border: Dp = 3.dp): Modifier = this
    .drawBehind {
        val s = shadow.toPx()
        drawRect(Ink, topLeft = Offset(s, s), size = size)
    }
    .background(bg)
    .border(border, Ink)

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    bg: Color = Paper,
    padding: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.pixelBox(bg).padding(padding), content = content)
}

@Composable
fun PixelButton(
    text: String,
    modifier: Modifier = Modifier,
    bg: Color = Gold,
    fg: Color = Ink,
    size: TextUnit = 16.sp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier
            .pixelBox(if (enabled) bg else Locked)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { PText(text, size, if (enabled) fg else Color.White) }
}

// ---------- 像素精灵 ----------
private val palette = mapOf(
    'K' to Color(0xFF1A1A1A),
    'W' to Color(0xFFFFFFFF),
    'Y' to Color(0xFFFFD43B),
    'y' to Color(0xFFE0A800),
    'G' to Color(0xFF3FAE49),
    'C' to Color(0xFFFFF1C9),
    'O' to Color(0xFF8A9A3B),
    'P' to Color(0xFFFF9AA2),
    'S' to Color(0xFFCFD8DC),
    'g' to Color(0xFF5BD16B),
    'H' to Color(0xFFB8F5C0),
    'r' to Color(0xFF9E9E9E),
    'R' to Color(0xFF6D6D6D),
    'E' to Color(0xFFFF3B30),
    'v' to Color(0xFF8E5BD6),
    'w' to Color(0xFFEEF4FF),
    'b' to Color(0xFF3D7BFF),
    'd' to Color(0xFFE53935),
    'D' to Color(0xFF9E1F1A),
    'F' to Color(0xFFFFB300),
)

object Sprites {
    // 黄色胖胖角色（像素版）手拿小剑
    val hero = listOf(
        ".KKKK..KKKK...",
        "KGWWGKKGWWGK..",
        "KGWKGKKGWKGK..",
        "KYGGGYYGGGYK..",
        "KYYYYYYYYYYK.S",
        "KYPYYKKYYPYK.S",
        "KYYYYYYYYYYKS.",
        "OKYCCCCCCYKOK.",
        "OKYCCCCCCYKO..",
        ".KYYCCCCYYK...",
        ".KKYYYYYYKK...",
        "..OOO..OOO....",
    )
    val slime = listOf(
        "............",
        "....KKKK....",
        "..KKggggKK..",
        ".KgHHgggggK.",
        ".KgHggggggK.",
        "KggKKggKKggK",
        "KggKWggKWggK",
        "KggggggggggK",
        "KgggKKKKgggK",
        "KggggggggggK",
        ".KKKKKKKKKK.",
        "............",
    )
    val golem = listOf(
        "...KKKKKK...",
        "..KrrrrrrK..",
        ".KrRrrrrRrK.",
        ".KrEErrEErK.",
        ".KrrrrrrrrK.",
        ".KrRKKKKRrK.",
        "KKrrrrrrrrKK",
        "KrKrrRRrrKrK",
        "KrKrrrrrrKrK",
        "KKKrrrrrrKKK",
        "..KrrKKrrK..",
        "..KKK..KKK..",
    )
    val bat = listOf(
        "............",
        "K..........K",
        "KK..KKKK..KK",
        "KvKKvvvvKKvK",
        "KvvvvvvvvvvK",
        "KvvvEvvEvvvK",
        ".KvvvvvvvvK.",
        "..KvWvvWvK..",
        "...KvvvvK...",
        "....KKKK....",
        "............",
        "............",
    )
    val ghost = listOf(
        "....KKKK....",
        "..KKwwwwKK..",
        ".KwwwwwwwwK.",
        ".KwKKwwKKwK.",
        "KwwKbwwKbwwK",
        "KwwwwwwwwwwK",
        "KwwwwKKwwwwK",
        "KwwwwwwwwwwK",
        "KwwwwwwwwwwK",
        "KwKwwKKwwKwK",
        "KK.KK..KK.KK",
        "............",
    )
    val dragon = listOf(
        ".K........K.",
        ".KK......KK.",
        "..KKKKKKKK..",
        ".KddddddddK.",
        "KddEddddEddK",
        "KddddddddddK",
        "KdDWdWWdWDdK",
        ".KdddddddDK.",
        "KKKddddddKKK",
        "KdKdDDDDdKdK",
        "KdKddddddKdK",
        ".K.KK..KK.K.",
    )
    val heart = listOf(
        ".KK.KK.",
        "KddKddK",
        "KdddddK",
        ".KdddK.",
        "..KdK..",
        "...K...",
    )
    val star = listOf(
        "...K...",
        "..KYK..",
        "KKKYKKK",
        "KYYYYYK",
        ".KYYYK.",
        ".KYKYK.",
        "KK...KK",
    )

    fun monster(name: String) = when (name) {
        "slime" -> slime
        "golem" -> golem
        "bat" -> bat
        "ghost" -> ghost
        "dragon" -> dragon
        else -> slime
    }
}

/**
 * 画一个像素精灵。
 * flash = 受击时整体变白；gray = 置灰（没拿到的星星 / 空心）。
 */
@Composable
fun PixelSprite(
    rows: List<String>,
    size: Dp,
    modifier: Modifier = Modifier,
    flash: Boolean = false,
    gray: Boolean = false,
    mirror: Boolean = false,
) {
    Canvas(modifier.size(size)) {
        val n = maxOf(rows.size, rows.maxOf { it.length })
        val cell = this.size.minDimension / n
        val offX = (n - rows.maxOf { it.length }) * cell / 2
        val offY = (n - rows.size) * cell
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x0, ch ->
                val base = palette[ch] ?: return@forEachIndexed
                val c = when {
                    flash -> Color.White
                    gray -> if (ch == 'K') Color(0xFF555555) else Color(0xFFBDBDBD)
                    else -> base
                }
                val x = if (mirror) row.length - 1 - x0 else x0
                drawRect(c, Offset(offX + x * cell, offY + y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}
