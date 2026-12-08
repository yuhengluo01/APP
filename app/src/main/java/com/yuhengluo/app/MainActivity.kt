package com.yuhengluo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Content.load(this)
        Progress.load(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { MaterialTheme { App() } }
    }
}

private sealed class Nav {
    object Map : Nav()
    data class Intro(val levelId: String) : Nav()
    data class Battle(val spec: BattleSpec) : Nav()
    data class Result(val result: BattleResult) : Nav()
}

/** 一关的题目每次进入都打乱顺序 */
private fun levelSpec(region: Region, level: Level) = BattleSpec(
    title = level.name,
    monster = level.monster,
    regionId = region.id,
    levelId = level.id,
    questions = level.questions.shuffled(),
    boss = level.boss,
)

@Composable
fun App() {
    var nav by remember { mutableStateOf<Nav>(Nav.Map) }
    var regionIndex by rememberSaveable { mutableIntStateOf(0) }

    when (val n = nav) {
        Nav.Map -> MapScreen(
            regionIndex = regionIndex,
            onRegion = { regionIndex = it },
            onLevel = { _, lv -> nav = Nav.Intro(lv.id) },
            onRevenge = { qs ->
                nav = Nav.Battle(BattleSpec("☠ 复仇关", "ghost", null, null, qs, revenge = true))
            }
        )
        is Nav.Intro -> {
            val region = Content.regionOf(n.levelId)
            val level = Content.level(n.levelId)
            if (region == null || level == null) { nav = Nav.Map; return }
            IntroScreen(region, level, onBack = { nav = Nav.Map }, onFight = { nav = Nav.Battle(levelSpec(region, level)) })
        }
        is Nav.Battle -> BattleScreen(
            spec = n.spec,
            onExit = { nav = Nav.Map },
            onFinish = { nav = Nav.Result(it) }
        )
        is Nav.Result -> {
            val spec = n.result.spec
            val next = spec.levelId?.let { Content.nextLevel(it) }
            ResultScreen(
                n.result,
                onMap = { nav = Nav.Map },
                onRetry = {
                    nav = if (spec.revenge) {
                        val due = Progress.dueWrong()
                        if (due.isEmpty()) Nav.Map else Nav.Battle(spec.copy(questions = due.take(15)))
                    } else Nav.Battle(spec.copy(questions = spec.questions.shuffled()))
                },
                onNext = next?.let { lv -> { nav = Nav.Intro(lv.id) } }
            )
        }
    }
}
