package com.yuhengluo.app

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { GameScreen() }
    }
}

private val shadowStyle = Shadow(Color(0x66000000), Offset(2f, 3f), 6f)

@Composable
fun GameScreen() {
    val ctx = LocalContext.current
    val view = LocalView.current
    val prefs = remember { ctx.getSharedPreferences("game", Context.MODE_PRIVATE) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var newRecord by remember { mutableStateOf(false) }

    val game = remember {
        Game { score ->
            newRecord = score > best
            if (newRecord) {
                best = score
                prefs.edit().putInt("best", score).apply()
            }
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
    val tm = rememberTextMeasurer()

    // 游戏主循环
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                game.update(dt)
            }
        }
    }

    // 切到后台自动暂停
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) game.pause() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF8ED4FF))
            .onSizeChanged { game.resize(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(Unit) { detectTapGestures(onPress = { game.tap() }) }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            game.frame // 读取帧号，每帧重绘
            drawGame(game, tm)
        }

        val big = TextStyle(color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, shadow = shadowStyle)
        val small = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, shadow = shadowStyle)

        if (game.phase != Phase.READY) {
            Column(Modifier.align(Alignment.TopStart).padding(horizontal = 36.dp, vertical = 16.dp)) {
                Text("${game.score}", style = big)
                Text("🪰 × ${game.flies}", style = small)
            }
        }
        Text(
            "🏆 最高 $best", style = small,
            modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 36.dp, vertical = 20.dp)
        )

        when (game.phase) {
            Phase.READY -> Panel(Modifier.align(Alignment.Center)) {
                Text("小黄跳跳", style = TextStyle(color = Color(0xFFFF8F00), fontSize = 40.sp, fontWeight = FontWeight.Black))
                Spacer(Modifier.height(8.dp))
                Text(
                    "点一下跳，空中再点一下二段跳\n吃小飞虫 +10 分 · 别掉进池塘 · 蜜蜂飞得高，别跳上去",
                    style = TextStyle(color = Color(0xFF5D4037), fontSize = 15.sp, textAlign = TextAlign.Center)
                )
                Spacer(Modifier.height(14.dp))
                Text("👆 点击屏幕开始", style = TextStyle(color = Color(0xFF43A047), fontSize = 20.sp, fontWeight = FontWeight.Bold))
            }
            Phase.PAUSED -> Panel(Modifier.align(Alignment.Center)) {
                Text("已暂停", style = TextStyle(color = Color(0xFFFF8F00), fontSize = 32.sp, fontWeight = FontWeight.Black))
                Spacer(Modifier.height(8.dp))
                Text("👆 点击继续", style = TextStyle(color = Color(0xFF43A047), fontSize = 18.sp, fontWeight = FontWeight.Bold))
            }
            Phase.OVER -> Panel(Modifier.align(Alignment.Center)) {
                Text(game.deathText, style = TextStyle(color = Color(0xFF5D4037), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(6.dp))
                Text("${game.score} 分", style = TextStyle(color = Color(0xFFFF8F00), fontSize = 44.sp, fontWeight = FontWeight.Black))
                if (newRecord) {
                    Text("🎉 新纪录！", style = TextStyle(color = Color(0xFFE91E63), fontSize = 20.sp, fontWeight = FontWeight.Black))
                }
                Text("吃到 ${game.flies} 只小飞虫", style = TextStyle(color = Color(0xFF8D6E63), fontSize = 14.sp))
                Spacer(Modifier.height(12.dp))
                Text("👆 点击屏幕再来一次", style = TextStyle(color = Color(0xFF43A047), fontSize = 18.sp, fontWeight = FontWeight.Bold))
            }
            Phase.PLAYING -> {}
        }
    }
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xF2FFFBEF))
            .padding(horizontal = 36.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
