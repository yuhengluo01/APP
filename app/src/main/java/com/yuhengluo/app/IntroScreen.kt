package com.yuhengluo.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 进关前的知识卷轴 */
@Composable
fun IntroScreen(region: Region, level: Level, onBack: () -> Unit, onFight: () -> Unit) {
    BackHandler(onBack = onBack)
    var page by remember(level.id) { mutableIntStateOf(0) }
    val cards = level.cards
    val bg = hex(region.bg)

    Column(
        Modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding().padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelButton("◀ 地图", size = 13.sp, bg = Paper, onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column {
                PText(level.name, 18.sp, Color.White)
                PText("${region.emoji} ${region.name}" + if (level.boss) " · BOSS 关" else "", 12.sp, Color.White, bold = false)
            }
        }
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            PixelSprite(Sprites.hero, 64.dp)
            Spacer(Modifier.weight(1f))
            PText(if (level.boss) "⚠ 前方 BOSS 出没" else "前方有怪物…", 13.sp, Color.White)
            Spacer(Modifier.weight(1f))
            PixelSprite(Sprites.monster(level.monster), if (level.boss) 80.dp else 64.dp, mirror = false)
        }
        Spacer(Modifier.height(16.dp))

        if (cards.isEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) { PText("这一关没有卷轴，直接开打！", 15.sp) }
        } else {
            val card = cards[page.coerceIn(0, cards.lastIndex)]
            PixelPanel(Modifier.fillMaxWidth().weight(1f), padding = 16.dp) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PText("📜 知识卷轴 ${page + 1}/${cards.size}", 12.sp, Color(0xFF8D6E63))
                    Spacer(Modifier.height(8.dp))
                    PText(card.title, 19.sp)
                    Spacer(Modifier.height(10.dp))
                    PText(card.body, 15.sp, bold = false)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (page > 0) PixelButton("上一张", Modifier.weight(1f), bg = Paper) { page-- }
            if (page < cards.lastIndex) {
                PixelButton("下一张 ▶", Modifier.weight(1f)) { page++ }
            } else {
                PixelButton("⚔ 开战！", Modifier.weight(1f), bg = Bad, fg = Color.White, onClick = onFight)
            }
        }
        if (page < cards.lastIndex) {
            Spacer(Modifier.height(8.dp))
            PText("跳过卷轴，直接开战 ›", 12.sp, Color.White, bold = false,
                modifier = Modifier.align(Alignment.End).clickable(onClick = onFight).padding(4.dp))
        }
    }
}
