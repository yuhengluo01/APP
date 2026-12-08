package com.yuhengluo.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MapScreen(
    regionIndex: Int,
    onRegion: (Int) -> Unit,
    onLevel: (Region, Level) -> Unit,
    onRevenge: (List<Question>) -> Unit,
) {
    val ctx = LocalContext.current
    val regions = Content.regions
    if (regions.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
            PText("题库加载失败", color = Color.White)
        }
        return
    }
    val region = regions[regionIndex.coerceIn(0, regions.lastIndex)]
    val bg = hex(region.bg)
    val accent = hex(region.accent)
    var shop by rememberSaveable { mutableStateOf(false) }
    val due = Progress.dueWrong()

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding()) {
        StatusBar(onShop = { shop = true })

        // 区域切换
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            regions.forEachIndexed { i, r ->
                val sel = i == regionIndex
                Box(
                    Modifier.weight(1f)
                        .pixelBox(if (sel) hex(r.accent) else Paper, shadow = if (sel) 2.dp else 4.dp)
                        .clickable { onRegion(i) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PText(r.emoji, 18.sp)
                        PText(r.name, 12.sp)
                        PText("★${Progress.regionStars(r)}/${r.levels.size * 3}", 10.sp, bold = false)
                    }
                }
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (due.isNotEmpty()) {
                item {
                    Row(
                        Modifier.fillMaxWidth().pixelBox(Night).clickable { onRevenge(due.take(15)) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelSprite(Sprites.ghost, 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            PText("☠ 复仇关", 17.sp, Color(0xFFFF8A80))
                            PText("${due.size} 道错题回来找你了！先打复仇关再推新关", 12.sp, Color.White, bold = false)
                        }
                        PText("▶", 22.sp, Gold)
                    }
                }
            }
            var flatIndex = 0
            region.chapters.forEach { ch ->
                val startIndex = flatIndex
                item(key = "ch-" + ch.name) {
                    PixelPanel(Modifier.fillMaxWidth().padding(top = 8.dp), bg = PaperDark, padding = 10.dp) {
                        PText("◆ ${ch.name}", 16.sp)
                    }
                }
                itemsIndexed(ch.levels, key = { _, l -> l.id }) { i, lv ->
                    val idx = startIndex + i
                    LevelNode(
                        region = region, level = lv, index = idx, posInChapter = i, accent = accent,
                        onClick = {
                            if (Progress.unlocked(region, idx)) onLevel(region, lv)
                            else Toast.makeText(ctx, "先打通上一关才能解锁哦", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                flatIndex += ch.levels.size
            }
        }
    }

    if (shop) ShopDialog { shop = false }
}

@Composable
private fun StatusBar(onShop: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Night).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelSprite(Sprites.hero, 40.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            PText("Lv.${Progress.level}  🔥${Progress.streak}天", 14.sp, Color.White)
            // 经验条（像素格）
            Row(Modifier.padding(top = 4.dp)) {
                val filled = Progress.xpInLevel * 10 / Progress.XP_PER_LEVEL
                repeat(10) { i ->
                    Box(
                        Modifier.size(width = 11.dp, height = 8.dp).padding(end = 1.dp)
                            .background(if (i < filled) Good else Color(0xFF3A3760))
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            PText("💰${Progress.gold}", 13.sp, Gold)
            PText("🧪${Progress.hintPotions} ❤️${Progress.heartPotions}", 12.sp, Color.White)
        }
        Spacer(Modifier.width(8.dp))
        PixelButton("商店", size = 12.sp, onClick = onShop)
    }
}

@Composable
private fun LevelNode(
    region: Region, level: Level, index: Int, posInChapter: Int, accent: Color, onClick: () -> Unit
) {
    val unlocked = Progress.unlocked(region, index)
    val star = Progress.stars[level.id] ?: 0
    val isNext = unlocked && star == 0
    // 关卡节点左右蛇形排列，像地图上的路
    val bias = listOf(-0.6f, 0f, 0.6f, 0f)[posInChapter % 4]
    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.BiasAlignment(bias, 0f)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
            Box(
                Modifier.size(if (level.boss) 72.dp else 60.dp)
                    .pixelBox(
                        when {
                            !unlocked -> Locked
                            level.boss -> Color(0xFFFF7043)
                            isNext -> Gold
                            else -> accent
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !unlocked -> PText("🔒", 20.sp)
                    level.boss -> PixelSprite(Sprites.dragon, 48.dp)
                    else -> PText("${index + 1}", 22.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            PText(level.name, 12.sp, Color.White)
            Row {
                repeat(3) { i -> PixelSprite(Sprites.star, 14.dp, gray = i >= star) }
            }
        }
    }
}

@Composable
private fun ShopDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        shape = androidx.compose.ui.graphics.RectangleShape,
        title = { PText("🏪 道具商店", 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PText("你有 💰${Progress.gold}", 14.sp)
                ShopItem("🧪 智慧药水", "选择题里排除一个错误选项", Progress.HINT_PRICE) {
                    if (!Progress.buy(true)) Toast.makeText(ctx, "金币不够啦", Toast.LENGTH_SHORT).show()
                }
                ShopItem("❤️ 生命药水", "战斗中回复 1 颗心", Progress.HEART_PRICE) {
                    if (!Progress.buy(false)) Toast.makeText(ctx, "金币不够啦", Toast.LENGTH_SHORT).show()
                }
                PText("背包：🧪×${Progress.hintPotions}  ❤️×${Progress.heartPotions}", 13.sp, bold = false)
            }
        },
        confirmButton = { PixelButton("关闭", size = 13.sp, onClick = onDismiss) }
    )
}

@Composable
private fun ShopItem(name: String, desc: String, price: Int, onBuy: () -> Unit) {
    Row(Modifier.fillMaxWidth().pixelBox(Color.White).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PText(name, 14.sp)
            PText(desc, 11.sp, bold = false)
        }
        PixelButton("💰$price", size = 12.sp, onClick = onBuy)
    }
}
