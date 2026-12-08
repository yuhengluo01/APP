package com.yuhengluo.app

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val MAX_HEARTS = 3

@Composable
fun BattleScreen(spec: BattleSpec, onExit: () -> Unit, onFinish: (BattleResult) -> Unit) {
    val view = LocalView.current
    val qs = spec.questions
    val region = spec.regionId?.let { id -> Content.regions.find { it.id == id } }
    val bg = region?.let { hex(it.bg) } ?: Night

    var idx by remember { mutableIntStateOf(0) }
    var hearts by remember { mutableIntStateOf(MAX_HEARTS) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var outcome by remember { mutableStateOf<Boolean?>(null) }
    val rightIds = remember { mutableStateListOf<String>() }
    val wrongIds = remember { mutableStateListOf<String>() }
    var heroAttack by remember { mutableIntStateOf(0) }
    var monsterAttack by remember { mutableIntStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }
    val eliminated = remember { mutableStateListOf<String>() }

    BackHandler { confirmExit = true }

    if (qs.isEmpty()) { onExit(); return }
    val q = qs[idx]
    val monsterHp = qs.size - rightIds.size

    fun answer(ok: Boolean) {
        if (outcome != null) return
        outcome = ok
        if (ok) {
            rightIds.add(q.id); combo++; maxCombo = maxOf(maxCombo, combo); heroAttack++
        } else {
            wrongIds.add(q.id); combo = 0; hearts--; monsterAttack++
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    fun next() {
        val dead = hearts <= 0
        if (dead || idx == qs.lastIndex) {
            onFinish(Progress.finishBattle(spec, win = !dead, rightIds.toList(), wrongIds.toList(), maxCombo))
        } else {
            idx++; outcome = null; eliminated.clear()
        }
    }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding()) {
        // 顶部：退出 / 进度 / 连击
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelButton("✕", size = 13.sp, bg = Paper) { confirmExit = true }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                PText(spec.title, 14.sp, Color.White)
                PText("第 ${idx + 1}/${qs.size} 回合", 12.sp, Color.White, bold = false)
            }
            if (combo >= 2) PText("🔥连击×$combo", 15.sp, Gold)
        }

        Arena(spec, hearts, monsterHp, qs.size, heroAttack, monsterAttack)

        // 题目区
        Column(
            Modifier.weight(1f).fillMaxWidth().background(Paper)
                .verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            PText(
                when (q.type) { 'o' -> "【排序】"; 'm' -> "【配对】"; else -> "" } + q.prompt,
                17.sp
            )
            Spacer(Modifier.height(14.dp))
            when (q.type) {
                'o' -> OrderUI(q, outcome, ::answer)
                'm' -> MatchUI(q, outcome, ::answer)
                else -> ChoiceUI(q, outcome, eliminated, ::answer)
            }

            if (outcome == null) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (q.type == 'c') {
                        PixelButton(
                            "🧪排除 ×${Progress.hintPotions}", size = 12.sp, bg = Color(0xFFB39DDB),
                            enabled = Progress.hintPotions > 0 && eliminated.size < q.options.size - 2
                        ) {
                            val cand = q.options.drop(1).filter { it !in eliminated }
                            if (cand.isNotEmpty() && Progress.useHint()) eliminated.add(cand.random())
                        }
                    }
                    PixelButton(
                        "❤️回血 ×${Progress.heartPotions}", size = 12.sp, bg = Color(0xFFFFAB91),
                        enabled = Progress.heartPotions > 0 && hearts < MAX_HEARTS
                    ) { if (Progress.useHeart()) hearts++ }
                }
            } else {
                Spacer(Modifier.height(16.dp))
                Feedback(q, outcome == true, combo, hearts <= 0, isLast = idx == qs.lastIndex, onNext = ::next)
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = Paper, shape = RectangleShape,
            title = { PText("撤退？", 18.sp) },
            text = { PText("现在退出，这场战斗不会结算。", 14.sp, bold = false) },
            confirmButton = { PixelButton("撤退", size = 13.sp, bg = Bad, fg = Color.White) { confirmExit = false; onExit() } },
            dismissButton = { PixelButton("继续战斗", size = 13.sp) { confirmExit = false } }
        )
    }
}

@Composable
private fun Arena(spec: BattleSpec, hearts: Int, monsterHp: Int, maxHp: Int, heroAttack: Int, monsterAttack: Int) {
    val heroX = remember { Animatable(0f) }
    val monsterX = remember { Animatable(0f) }
    var monsterFlash by remember { mutableStateOf(false) }
    var heroFlash by remember { mutableStateOf(false) }

    LaunchedEffect(heroAttack) {
        if (heroAttack == 0) return@LaunchedEffect
        heroX.animateTo(90f, tween(130))
        monsterFlash = true
        heroX.animateTo(0f, tween(200))
        delay(120); monsterFlash = false
    }
    LaunchedEffect(monsterAttack) {
        if (monsterAttack == 0) return@LaunchedEffect
        monsterX.animateTo(-90f, tween(130))
        heroFlash = true
        monsterX.animateTo(0f, tween(200))
        repeat(3) { heroX.animateTo(8f, tween(40)); heroX.animateTo(-8f, tween(40)) }
        heroX.animateTo(0f, tween(40))
        heroFlash = false
    }

    Box(Modifier.fillMaxWidth().height(190.dp)) {
        // 地面
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp).background(Color(0x55000000)))

        // 主角血量（像素心）
        Row(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 6.dp)) {
            repeat(MAX_HEARTS) { i -> PixelSprite(Sprites.heart, 22.dp, gray = i >= hearts, modifier = Modifier.padding(end = 3.dp)) }
        }
        // 怪物血条
        Column(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 6.dp), horizontalAlignment = Alignment.End) {
            PText("HP $monsterHp/$maxHp", 11.sp, Color.White)
            Row(Modifier.padding(top = 2.dp).pixelBox(Color(0xFF3A3A3A), shadow = 2.dp, border = 2.dp).padding(2.dp)) {
                val cells = maxHp.coerceAtMost(15)
                val filled = if (maxHp == 0) 0 else (monsterHp * cells + maxHp - 1) / maxHp
                repeat(cells) { i ->
                    Box(Modifier.size(width = 8.dp, height = 10.dp).padding(end = 1.dp).background(if (i < filled) Bad else Color(0xFF555555)))
                }
            }
        }

        PixelSprite(
            Sprites.hero, 92.dp,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 14.dp)
                .offset { IntOffset(heroX.value.roundToInt(), 0) },
            flash = heroFlash
        )
        PixelSprite(
            Sprites.monster(spec.monster), if (spec.boss) 124.dp else 100.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 14.dp)
                .offset { IntOffset(monsterX.value.roundToInt(), 0) },
            flash = monsterFlash,
            gray = monsterHp == 0
        )
    }
}

@Composable
private fun ChoiceUI(q: Question, outcome: Boolean?, eliminated: List<String>, onAnswer: (Boolean) -> Unit) {
    val opts = remember(q.id) { q.options.shuffled() }
    var chosen by remember(q.id) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        opts.forEachIndexed { i, opt ->
            val isRight = opt == q.options.first()
            val gone = opt in eliminated
            val color = when {
                outcome != null && isRight -> Good
                outcome != null && opt == chosen -> Bad
                gone -> Color(0xFFD7CCC8)
                else -> Color.White
            }
            Box(
                Modifier.fillMaxWidth().pixelBox(color)
                    .clickable(enabled = outcome == null && !gone) { chosen = opt; onAnswer(isRight) }
                    .padding(12.dp)
            ) {
                PText("${"ABCD"[i.coerceAtMost(3)]}. " + if (gone) "（已排除）" else opt, 15.sp,
                    if (gone) Color(0xFF9E9E9E) else Ink, bold = false)
            }
        }
    }
}

@Composable
private fun OrderUI(q: Question, outcome: Boolean?, onAnswer: (Boolean) -> Unit) {
    val pool = remember(q.id) {
        var s = q.items.shuffled()
        if (q.items.size > 1) while (s == q.items) s = q.items.shuffled()
        s
    }
    val picked = remember(q.id) { mutableStateListOf<String>() }

    PText("按正确顺序依次点击：", 13.sp, Color(0xFF8D6E63), bold = false)
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        pool.forEach { item ->
            val order = picked.indexOf(item)
            Box(
                Modifier.fillMaxWidth()
                    .pixelBox(if (order >= 0) Color(0xFFFFE082) else Color.White)
                    .clickable(enabled = outcome == null && order < 0) {
                        picked.add(item)
                        if (picked.size == q.items.size) onAnswer(picked.toList() == q.items)
                    }
                    .padding(12.dp)
            ) {
                PText((if (order >= 0) "【${order + 1}】" else "【  】") + item, 14.sp, bold = false)
            }
        }
    }
    if (outcome == null && picked.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        PixelButton("↺ 重排", size = 12.sp, bg = Paper) { picked.clear() }
    }
}

@Composable
private fun MatchUI(q: Question, outcome: Boolean?, onAnswer: (Boolean) -> Unit) {
    val right = remember(q.id) { q.pairs.map { it.second }.shuffled() }
    var selLeft by remember(q.id) { mutableStateOf<Int?>(null) }
    val matched = remember(q.id) { mutableStateListOf<Int>() }

    PText("先点左边，再点右边对应的意思：", 13.sp, Color(0xFF8D6E63), bold = false)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.pairs.forEachIndexed { i, p ->
                val done = i in matched
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .pixelBox(when { done -> Good; selLeft == i -> Gold; else -> Color.White })
                        .clickable(enabled = outcome == null && !done) { selLeft = i }
                        .padding(8.dp),
                    contentAlignment = Alignment.CenterStart
                ) { PText(p.first, 14.sp) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            right.forEach { r ->
                val doneIdx = q.pairs.indexOfFirst { it.second == r }
                val done = doneIdx in matched
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .pixelBox(if (done) Good else Color.White)
                        .clickable(enabled = outcome == null && !done && selLeft != null) {
                            val l = selLeft ?: return@clickable
                            if (q.pairs[l].second == r) {
                                matched.add(l); selLeft = null
                                if (matched.size == q.pairs.size) onAnswer(true)
                            } else {
                                onAnswer(false)
                            }
                        }
                        .padding(8.dp),
                    contentAlignment = Alignment.CenterStart
                ) { PText(r, 13.sp, bold = false) }
            }
        }
    }
}

@Composable
private fun Feedback(q: Question, ok: Boolean, combo: Int, dead: Boolean, isLast: Boolean, onNext: () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth(), bg = if (ok) Color(0xFFDDF5DF) else Color(0xFFFFE0E0)) {
        Column {
            PText(
                if (ok) (if (combo >= 3) "✔ 暴击！连击×$combo" else "✔ 答对了！你发起攻击")
                else "✘ 答错了，被怪物打中！",
                16.sp, if (ok) Color(0xFF1B7F2A) else Color(0xFFB71C1C)
            )
            if (!ok) {
                Spacer(Modifier.height(6.dp))
                PText("正确答案：", 13.sp)
                PText(q.answerText, 14.sp, bold = false)
            }
            if (q.explain.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                PText("💡 " + q.explain, 13.sp, bold = false)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    PixelButton(
        when { dead -> "倒下了…看结算"; isLast -> "结算战斗 ▶"; else -> "下一回合 ▶" },
        Modifier.fillMaxWidth(), onClick = onNext
    )
}
