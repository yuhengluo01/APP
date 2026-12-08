@file:OptIn(ExperimentalMaterial3Api::class)

package com.yuhengluo.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SeriesScreen() {
    var editing by remember { mutableStateOf<Series?>(null) }
    val today = Store.today()
    val stale = Reminders.staleSeries()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenTitle("系列进度", "更到第几期、有没有断更，一眼看清") }
            if (stale.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE4E4)),
                        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("⚠️ ${stale.size} 个系列断更啦", fontWeight = FontWeight.Bold, color = Danger)
                            Text(
                                stale.joinToString("、") { it.first.name },
                                style = MaterialTheme.typography.bodyMedium, color = Ink
                            )
                        }
                    }
                }
            }
            items(Store.series, key = { it.id }) { s -> SeriesCard(s, today) { editing = s } }
        }
        CuteFab(
            onClick = { editing = Series(name = "") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        )
    }

    editing?.let { SeriesDialog(it) { editing = null } }
}

@Composable
private fun SeriesCard(s: Series, today: Long, onEdit: () -> Unit) {
    val since = if (s.lastUpdateDay < 0) null else today - s.lastUpdateDay
    val isStale = since != null && since >= s.staleDays
    WhiteCard(onClick = onEdit) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (isStale) Color(0xFFFFE4E4) else Peach),
                contentAlignment = Alignment.Center
            ) { Text(s.emoji, fontSize = 26.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text("已更到 第 ${s.episodes} 期", color = Pink, style = MaterialTheme.typography.labelLarge)
                Text(
                    when {
                        since == null -> "还没开始更新"
                        since == 0L -> "今天刚更新 🎉"
                        isStale -> "$since 天没更新，断更啦！"
                        else -> "$since 天前更新"
                    },
                    color = if (isStale) Danger else Muted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (s.nextPlan.isNotBlank()) {
                    Text(
                        "下一期：${s.nextPlan}", style = MaterialTheme.typography.bodySmall,
                        color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { Store.bumpSeries(s.id) },
                colors = ButtonDefaults.buttonColors(containerColor = YellowSoft, contentColor = Ink),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) { Text("+1 期", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun SeriesDialog(initial: Series, onDismiss: () -> Unit) {
    val isNew = Store.series.none { it.id == initial.id }
    var name by remember { mutableStateOf(initial.name) }
    var emoji by remember { mutableStateOf(initial.emoji) }
    var episodes by remember { mutableStateOf(initial.episodes.toString()) }
    var staleDays by remember { mutableStateOf(initial.staleDays.toString()) }
    var nextPlan by remember { mutableStateOf(initial.nextPlan) }
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        title = { Text(if (isNew) "新系列 📚" else "编辑系列", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji, onValueChange = { emoji = it.take(4) },
                        label = { Text("图标") }, singleLine = true, modifier = Modifier.width(80.dp)
                    )
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("系列名") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = episodes, onValueChange = { episodes = it.filter(Char::isDigit) },
                        label = { Text("已更期数") }, singleLine = true, keyboardOptions = num,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = staleDays, onValueChange = { staleDays = it.filter(Char::isDigit) },
                        label = { Text("几天不更算断更") }, singleLine = true, keyboardOptions = num,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = nextPlan, onValueChange = { nextPlan = it },
                    label = { Text("下一期做什么") }, modifier = Modifier.fillMaxWidth()
                )
                if (!isNew) {
                    TextButton(onClick = {
                        Store.saveSeries(initial.copy(lastUpdateDay = Store.today()))
                        onDismiss()
                    }) { Text("📌 只标记「今天更新了」（不加期数）") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                val cur = Store.seriesOf(initial.id) ?: initial
                Store.saveSeries(
                    cur.copy(
                        name = name.trim(), emoji = emoji.ifBlank { "📺" },
                        episodes = episodes.toIntOrNull() ?: 0,
                        staleDays = (staleDays.toIntOrNull() ?: 3).coerceAtLeast(1),
                        nextPlan = nextPlan.trim()
                    )
                )
                onDismiss()
            }) { Text("保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Store.deleteSeries(initial.id); onDismiss() }) {
                    Text("删除", color = Danger)
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
