package com.yuhengluo.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ResultScreen(r: BattleResult, onMap: () -> Unit, onRetry: () -> Unit, onNext: (() -> Unit)?) {
    BackHandler(onBack = onMap)
    Column(
        Modifier.fillMaxSize().background(Night).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PText(
            when {
                r.spec.revenge && r.win -> "复仇成功！"
                r.win && r.spec.boss -> "BOSS 击败！"
                r.win -> "胜 利 ！"
                else -> "战 败 …"
            },
            34.sp, if (r.win) Gold else Color(0xFFFF8A80)
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            PixelSprite(Sprites.hero, 96.dp, gray = !r.win)
            if (!r.win) {
                Spacer(Modifier.width(16.dp))
                PixelSprite(Sprites.monster(r.spec.monster), 96.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!r.spec.revenge) {
            Row {
                repeat(3) { i -> PixelSprite(Sprites.star, 40.dp, gray = i >= r.stars, modifier = Modifier.padding(4.dp)) }
            }
            Spacer(Modifier.height(12.dp))
        }

        PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PText("答对 ${r.correct}/${r.total}   最高连击 ×${r.maxCombo}", 15.sp)
                PText("+${r.xpGain} 经验   +${r.goldGain} 金币", 15.sp, Color(0xFF6D4C41))
                if (r.levelUp) PText("🎉 升级！现在是 Lv.${Progress.level}", 15.sp, Color(0xFFE91E63))
                if (r.newWrong > 0) PText("☠ ${r.newWrong} 道错题变成了幽灵，明天回来复仇", 13.sp, bold = false)
                if (r.mastered > 0) PText("✨ 彻底消灭 ${r.mastered} 只错题幽灵（已掌握）", 13.sp, bold = false)
                if (!r.win) PText("提示：去商店买 ❤️ 生命药水，战斗中能回血", 12.sp, Color(0xFF8D6E63), bold = false)
            }
        }
        Spacer(Modifier.height(20.dp))
        if (onNext != null && r.win) {
            PixelButton("下一关 ▶", Modifier.fillMaxWidth(), bg = Good, fg = Color.White, onClick = onNext)
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton(if (r.win) "再刷一次" else "再战", Modifier.weight(1f), bg = Paper, onClick = onRetry)
            PixelButton("回地图", Modifier.weight(1f), onClick = onMap)
        }
    }
}
