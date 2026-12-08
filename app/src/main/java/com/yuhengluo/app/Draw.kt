package com.yuhengluo.app

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin

// 角色配色
private val HeroYellow = Color(0xFFFFD43B)
private val HeroShade = Color(0xFFF2B705)
private val HeroBelly = Color(0xFFFFF1C9)
private val HeroOlive = Color(0xFF8A9A3B)
private val EyeGreen = Color(0xFF3FAE49)
private val InkDark = Color(0xFF2B2B2B)
private val Cheek = Color(0x66FF8A8A)

// 场景配色
private val SkyTop = Color(0xFF8ED4FF)
private val SkyBottom = Color(0xFFE3F6FF)
private val HillFar = Color(0xFFB4E39A)
private val HillNear = Color(0xFF8FD16F)
private val Grass = Color(0xFF6CC24A)
private val GrassDark = Color(0xFF4FA834)
private val Dirt = Color(0xFFC08A5A)
private val DirtDark = Color(0xFFA87547)
private val WaterTop = Color(0xFF6DD0F5)
private val WaterBottom = Color(0xFF2E86C9)
private val LilyPad = Color(0xFF5DBB4A)

private fun hash(i: Int): Float {
    val x = sin(i * 12.9898f) * 43758.547f
    return x - kotlin.math.floor(x)
}

fun DrawScope.drawGame(g: Game, tm: TextMeasurer) {
    val W = size.width
    val H = size.height
    val gy = g.groundY

    // 天空
    drawRect(Brush.verticalGradient(listOf(SkyTop, SkyBottom), endY = gy))
    // 太阳
    drawCircle(Color(0x33FFF3B0), radius = H * 0.12f, center = Offset(W * 0.86f, H * 0.17f))
    drawCircle(Color(0xFFFFE680), radius = H * 0.075f, center = Offset(W * 0.86f, H * 0.17f))

    // 云（视差 0.08）
    for (i in 0 until 5) {
        val span = W * 1.6f
        val base = i * span / 5
        val x = ((base - g.scroll * 0.08f) % span + span) % span - W * 0.3f
        val y = H * (0.10f + hash(i) * 0.22f)
        val r = H * (0.045f + hash(i + 7) * 0.03f)
        val c = Color.White.copy(alpha = 0.92f)
        drawCircle(c, r, Offset(x, y))
        drawCircle(c, r * 0.8f, Offset(x - r * 1.1f, y + r * 0.25f))
        drawCircle(c, r * 0.85f, Offset(x + r * 1.15f, y + r * 0.2f))
        drawRoundRect(c, Offset(x - r * 1.6f, y), Size(r * 3.3f, r * 0.9f), CornerRadius(r * 0.45f))
    }

    // 远山（视差 0.2）和近处草丛（视差 0.45）
    hills(W, gy, g.scroll * 0.2f, H * 0.32f, W * 0.42f, HillFar, 0)
    hills(W, gy, g.scroll * 0.45f, H * 0.16f, W * 0.22f, HillNear, 50)

    // 地面：跳过池塘的位置分段画
    val ponds = g.obstacles.filter { it.type == ObType.POND }.sortedBy { it.x }
    var cursor = -10f
    for (p in ponds) {
        if (p.x > cursor) groundSegment(cursor, p.x, gy, H, g.scroll)
        drawPond(p, gy, H, g.time)
        cursor = maxOf(cursor, p.x + p.w)
    }
    if (cursor < W + 10f) groundSegment(cursor, W + 10f, gy, H, g.scroll)

    // 障碍
    for (o in g.obstacles) {
        when (o.type) {
            ObType.ROCK -> drawRock(o, gy)
            ObType.REED -> drawReed(o, gy, g.time)
            ObType.BEE -> drawBee(o, g.beeY(o), g.time)
            ObType.POND -> {}
        }
    }

    // 小飞虫
    for (f in g.flyList) drawFly(f.x, g.flyY(f), H, g.time + f.seed * 3f)

    // 主角
    drawHero(g)

    // 掉进池塘的水花
    if (g.phase == Phase.OVER && g.sinking) {
        val t = (g.time - g.overAt)
        if (t < 1.2f) {
            val a = (1f - t / 1.2f)
            for (i in 0 until 7) {
                val ang = (i / 6f) * 3.14159f
                val r = H * (0.04f + t * 0.25f)
                drawCircle(
                    Color.White.copy(alpha = a * 0.9f), H * 0.012f,
                    Offset(g.px + kotlin.math.cos(ang) * r, gy + H * 0.04f - sin(ang) * r * 0.8f + t * t * H * 0.3f)
                )
            }
        }
    }

    // +10 飘字
    for (p in g.popups) {
        drawText(
            tm, p.text, topLeft = Offset(p.x - H * 0.03f, p.y - H * 0.05f),
            style = TextStyle(
                color = Color(0xFFFF8F00).copy(alpha = (p.life / 0.7f).coerceIn(0f, 1f)),
                fontSize = 20.sp, fontWeight = FontWeight.Black
            )
        )
    }
}

private fun DrawScope.hills(W: Float, gy: Float, off: Float, r: Float, spacing: Float, color: Color, seed: Int) {
    val n = (W / spacing).toInt() + 3
    val startIdx = kotlin.math.floor(off / spacing).toInt() - 1
    for (k in 0 until n) {
        val idx = startIdx + k
        val x = idx * spacing - off
        val rr = r * (0.75f + hash(idx + seed) * 0.5f)
        drawCircle(color, rr, Offset(x, gy + rr * 0.45f))
    }
}

private fun DrawScope.groundSegment(x0: Float, x1: Float, gy: Float, H: Float, scroll: Float) {
    if (x1 <= x0) return
    drawRect(Dirt, Offset(x0, gy), Size(x1 - x0, H - gy))
    drawRect(Grass, Offset(x0, gy), Size(x1 - x0, H * 0.04f))
    drawRect(GrassDark, Offset(x0, gy + H * 0.04f), Size(x1 - x0, H * 0.008f))
    // 草尖和土里的小石子，跟着地面一起滚动
    val step = H * 0.11f
    val first = kotlin.math.floor((x0 + scroll) / step).toInt()
    val last = kotlin.math.ceil((x1 + scroll) / step).toInt()
    for (i in first..last) {
        val x = i * step - scroll + hash(i) * step * 0.5f
        if (x < x0 + H * 0.01f || x > x1 - H * 0.02f) continue
        val p = Path().apply {
            moveTo(x, gy + 1f)
            lineTo(x + H * 0.008f, gy - H * 0.022f)
            lineTo(x + H * 0.016f, gy + 1f)
            moveTo(x + H * 0.012f, gy + 1f)
            lineTo(x + H * 0.022f, gy - H * 0.015f)
            lineTo(x + H * 0.03f, gy + 1f)
        }
        drawPath(p, Grass)
        if (hash(i + 3) > 0.5f) {
            drawCircle(DirtDark, H * 0.008f, Offset(x + H * 0.02f, gy + H * (0.09f + hash(i + 9) * 0.08f)))
        }
    }
}

private fun DrawScope.drawPond(p: Obstacle, gy: Float, H: Float, time: Float) {
    val top = gy + H * 0.05f
    // 两侧泥土岸边
    drawRect(DirtDark, Offset(p.x, gy), Size(p.w, H - gy))
    drawRoundRect(
        Brush.verticalGradient(listOf(WaterTop, WaterBottom), startY = top, endY = H),
        Offset(p.x + H * 0.008f, top), Size(p.w - H * 0.016f, H - top + 20f), CornerRadius(H * 0.02f)
    )
    // 水波纹
    for (i in 0 until 3) {
        val wx = p.x + p.w * (0.2f + i * 0.3f) + sin(time * 2f + i) * H * 0.01f
        drawLine(Color.White.copy(alpha = 0.55f), Offset(wx, top + H * 0.02f), Offset(wx + H * 0.03f, top + H * 0.02f),
            strokeWidth = H * 0.006f, cap = StrokeCap.Round)
    }
    // 一片荷叶（只是装饰，不能踩！）
    if (p.w > H * 0.22f) {
        val lx = p.x + p.w * (0.35f + p.seed * 0.3f)
        drawArc(LilyPad, 20f, 320f, true, Offset(lx - H * 0.035f, top - H * 0.008f), Size(H * 0.07f, H * 0.025f))
    }
}

private fun DrawScope.drawRock(o: Obstacle, gy: Float) {
    drawRoundRect(Color(0xFF8E98A3), Offset(o.x, gy - o.h), Size(o.w, o.h + 4f), CornerRadius(o.h * 0.6f))
    drawRoundRect(Color(0xFFB4BDC6), Offset(o.x + o.w * 0.15f, gy - o.h * 0.92f), Size(o.w * 0.4f, o.h * 0.35f), CornerRadius(o.h * 0.3f))
}

private fun DrawScope.drawReed(o: Obstacle, gy: Float, time: Float) {
    val stems = listOf(0.25f to 1f, 0.5f to 0.82f, 0.75f to 0.92f)
    for ((i, s) in stems.withIndex()) {
        val (fx, fh) = s
        val sway = sin(time * 2.5f + i + o.seed * 5f) * o.w * 0.06f
        val x = o.x + o.w * fx
        val topY = gy - o.h * fh
        drawLine(Color(0xFF4E9A3A), Offset(x, gy), Offset(x + sway, topY), strokeWidth = o.w * 0.08f, cap = StrokeCap.Round)
        drawRoundRect(Color(0xFF8B5A2B), Offset(x + sway - o.w * 0.08f, topY - o.h * 0.05f), Size(o.w * 0.16f, o.h * 0.28f), CornerRadius(o.w * 0.08f))
    }
    // 叶子
    drawLine(Color(0xFF5FB347), Offset(o.x + o.w * 0.4f, gy), Offset(o.x - o.w * 0.1f, gy - o.h * 0.45f), strokeWidth = o.w * 0.07f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBee(o: Obstacle, cy: Float, time: Float) {
    val cx = o.x + o.w / 2
    val r = o.w * 0.36f
    val flap = abs(sin(time * 30f))
    drawOval(Color.White.copy(alpha = 0.75f), Offset(cx - r * 0.7f, cy - r * (1.1f + flap * 0.5f)), Size(r * 0.8f, r * (0.7f + flap * 0.5f)))
    drawOval(Color.White.copy(alpha = 0.75f), Offset(cx - r * 0.05f, cy - r * (1.1f + flap * 0.5f)), Size(r * 0.8f, r * (0.7f + flap * 0.5f)))
    drawOval(Color(0xFFFFC107), Offset(cx - r * 1.2f, cy - r * 0.8f), Size(r * 2.4f, r * 1.6f))
    drawLine(InkDark, Offset(cx - r * 0.2f, cy - r * 0.75f), Offset(cx - r * 0.2f, cy + r * 0.75f), strokeWidth = r * 0.3f)
    drawLine(InkDark, Offset(cx + r * 0.35f, cy - r * 0.65f), Offset(cx + r * 0.35f, cy + r * 0.65f), strokeWidth = r * 0.3f)
    // 头朝左（迎着主角）
    drawCircle(InkDark, r * 0.14f, Offset(cx - r * 0.8f, cy - r * 0.2f))
    val sting = Path().apply {
        moveTo(cx + r * 1.15f, cy - r * 0.15f); lineTo(cx + r * 1.55f, cy); lineTo(cx + r * 1.15f, cy + r * 0.15f); close()
    }
    drawPath(sting, InkDark)
}

private fun DrawScope.drawFly(x: Float, y: Float, H: Float, t: Float) {
    val r = H * 0.016f
    drawCircle(Color(0x55FFE066), r * 2.6f, Offset(x, y))
    val flap = abs(sin(t * 28f))
    drawOval(Color(0xCCBFE9FF), Offset(x - r * 1.2f, y - r * (1.2f + flap)), Size(r * 1.1f, r * (0.8f + flap)))
    drawOval(Color(0xCCBFE9FF), Offset(x + r * 0.1f, y - r * (1.2f + flap)), Size(r * 1.1f, r * (0.8f + flap)))
    drawCircle(Color(0xFF3D3D3D), r, Offset(x, y))
    drawCircle(Color(0xFFE53935), r * 0.35f, Offset(x - r * 0.55f, y - r * 0.3f))
}

private fun DrawScope.drawHero(g: Game) {
    val s = g.size
    val cx = g.px
    val foot = g.py
    val running = g.onGround && (g.phase == Phase.PLAYING || g.phase == Phase.READY)
    val runT = g.time * 16f
    val bob = if (running) abs(sin(runT)) * s * 0.05f else 0f
    val stretchY = when {
        g.squash > 0f -> 1f - g.squash * 0.18f
        !g.onGround && g.phase == Phase.PLAYING -> 1.08f
        else -> 1f
    }
    val stretchX = 2f - stretchY
    val dead = g.phase == Phase.OVER
    val rot = if (dead && g.knocked) ((g.time - g.overAt) * 540f).coerceAtMost(720f) else 0f

    rotate(rot, Offset(cx, foot - s * 0.45f)) {
        scale(stretchX, stretchY, Offset(cx, foot)) {
            val bodyBottom = foot - s * 0.08f - bob
            val bodyH = s * 0.78f
            val bodyW = s * 0.86f
            val bodyTop = bodyBottom - bodyH

            // 脚
            val swing = if (running) sin(runT) * s * 0.13f else if (!g.onGround) s * 0.06f else 0f
            drawOval(HeroOlive, Offset(cx - s * 0.32f + swing, foot - s * 0.14f - (if (!g.onGround) s * 0.05f else 0f)), Size(s * 0.28f, s * 0.15f))
            drawOval(HeroOlive, Offset(cx + s * 0.04f - swing, foot - s * 0.14f - (if (!g.onGround) s * 0.05f else 0f)), Size(s * 0.28f, s * 0.15f))

            // 身体
            drawOval(HeroShade, Offset(cx - bodyW / 2, bodyTop + s * 0.03f), Size(bodyW, bodyH))
            drawOval(HeroYellow, Offset(cx - bodyW / 2, bodyTop), Size(bodyW, bodyH * 0.97f))
            // 奶油色肚皮
            drawOval(HeroBelly, Offset(cx - bodyW * 0.3f, bodyTop + bodyH * 0.42f), Size(bodyW * 0.6f, bodyH * 0.5f))

            // 手
            val arm = if (running) -sin(runT) * s * 0.08f else if (!g.onGround) -s * 0.12f else 0f
            drawOval(HeroOlive, Offset(cx - bodyW * 0.58f, bodyTop + bodyH * 0.45f + arm), Size(s * 0.18f, s * 0.13f))
            drawOval(HeroOlive, Offset(cx + bodyW * 0.42f, bodyTop + bodyH * 0.45f - arm), Size(s * 0.18f, s * 0.13f))

            // 大眼睛（绿色眼圈），长在头顶
            val eyeR = s * 0.17f
            val eyeY = bodyTop + s * 0.06f
            for (ex in listOf(cx - s * 0.2f, cx + s * 0.2f)) {
                drawCircle(HeroYellow, eyeR * 1.18f, Offset(ex, eyeY))
                drawCircle(Color.White, eyeR, Offset(ex, eyeY))
                drawCircle(EyeGreen, eyeR * 0.9f, Offset(ex, eyeY), style = Stroke(width = eyeR * 0.22f))
                if (dead) {
                    val k = eyeR * 0.38f
                    drawLine(InkDark, Offset(ex - k, eyeY - k), Offset(ex + k, eyeY + k), strokeWidth = eyeR * 0.22f, cap = StrokeCap.Round)
                    drawLine(InkDark, Offset(ex - k, eyeY + k), Offset(ex + k, eyeY - k), strokeWidth = eyeR * 0.22f, cap = StrokeCap.Round)
                } else {
                    val look = if (!g.onGround) -eyeR * 0.12f else 0f
                    drawCircle(InkDark, eyeR * 0.4f, Offset(ex + eyeR * 0.22f, eyeY + look))
                    drawCircle(Color.White, eyeR * 0.14f, Offset(ex + eyeR * 0.32f, eyeY - eyeR * 0.12f + look))
                }
            }

            // 腮红和嘴
            drawOval(Cheek, Offset(cx - bodyW * 0.42f, bodyTop + bodyH * 0.3f), Size(s * 0.14f, s * 0.08f))
            drawOval(Cheek, Offset(cx + bodyW * 0.42f - s * 0.14f, bodyTop + bodyH * 0.3f), Size(s * 0.14f, s * 0.08f))
            val mouthY = bodyTop + bodyH * 0.3f
            if (dead) {
                drawOval(InkDark, Offset(cx - s * 0.06f, mouthY), Size(s * 0.12f, s * 0.09f))
            } else {
                val mouth = Path().apply {
                    moveTo(cx - s * 0.11f, mouthY)
                    quadraticTo(cx, mouthY + s * (if (!g.onGround) 0.12f else 0.08f), cx + s * 0.11f, mouthY)
                }
                drawPath(mouth, InkDark, style = Stroke(width = s * 0.035f, cap = StrokeCap.Round))
            }
        }
    }
}
