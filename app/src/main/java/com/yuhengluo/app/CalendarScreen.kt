@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.yuhengluo.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

private fun Post.date(): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun CalendarScreen() {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var editing by remember { mutableStateOf<Post?>(null) }
    val byDay = Store.posts.groupBy { it.date() }
    val dayPosts = byDay[selected].orEmpty().sortedBy { it.time }
    val now = System.currentTimeMillis()
    val upcoming = Store.posts.filter { !it.published && it.time >= now }.sortedBy { it.time }.take(5)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenTitle("发布排期", "点日期看当天发什么，到点前会提醒你") }
            item {
                MonthCard(
                    month = month, selected = selected, byDay = byDay,
                    onPrev = { month = month.minusMonths(1) },
                    onNext = { month = month.plusMonths(1) },
                    onPick = { selected = it }
                )
            }
            item {
                Text(
                    "${selected.monthValue}月${selected.dayOfMonth}日 ${weekdayCn(selected)}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                )
            }
            if (dayPosts.isEmpty()) {
                item { EmptyHint("🗓️", "这天还没有排期\n点右下角 ＋ 安排一条") }
            }
            items(dayPosts, key = { "d" + it.id }) { p -> PostCard(p, showDate = false) { editing = p } }
            if (upcoming.isNotEmpty()) {
                item {
                    Text(
                        "接下来要发 🚀", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(upcoming, key = { "u" + it.id }) { p -> PostCard(p, showDate = true) { editing = p } }
            }
        }
        CuteFab(
            onClick = { editing = Post(title = "", time = defaultPostTime(selected)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        )
    }

    editing?.let { PostDialog(it, onDismiss = { editing = null }) }
}

@Composable
private fun MonthCard(
    month: YearMonth, selected: LocalDate, byDay: Map<LocalDate, List<Post>>,
    onPrev: () -> Unit, onNext: () -> Unit, onPick: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    WhiteCard {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPrev) { Text("‹", fontSize = 24.sp) }
                Text(
                    "${month.year}年${month.monthValue}月", Modifier.weight(1f),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onNext) { Text("›", fontSize = 24.sp) }
            }
            Row {
                "一二三四五六日".forEach {
                    Text(
                        "$it", Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = Muted, style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val offset = month.atDay(1).dayOfWeek.value - 1
            val days = month.lengthOfMonth()
            val rows = (offset + days + 6) / 7
            for (r in 0 until rows) {
                Row {
                    for (c in 0..6) {
                        val idx = r * 7 + c - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                            if (idx in 1..days) {
                                val d = month.atDay(idx)
                                DayCell(d, d == selected, d == today, byDay[d]) { onPick(d) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(d: LocalDate, sel: Boolean, isToday: Boolean, posts: List<Post>?, onClick: () -> Unit) {
    val bg = when {
        sel -> Pink
        isToday -> PinkSoft
        else -> Color.Transparent
    }
    Column(
        Modifier.fillMaxSize().clip(CircleShape).background(bg).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "${d.dayOfMonth}",
            color = if (sel) Color.White else Ink,
            fontWeight = if (isToday || sel) FontWeight.Bold else FontWeight.Normal,
            fontSize = 14.sp
        )
        if (!posts.isNullOrEmpty()) {
            val allDone = posts.all { it.published }
            Box(
                Modifier.padding(top = 1.dp).size(6.dp).clip(CircleShape)
                    .background(if (sel) Color.White else if (allDone) Mint else Orange)
            )
        }
    }
}

@Composable
private fun PostCard(p: Post, showDate: Boolean, onClick: () -> Unit) {
    WhiteCard(onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val d = p.date()
                Text(
                    (if (showDate) "${d.monthValue}/${d.dayOfMonth} " else "") + Reminders.fmtHM(p.time),
                    color = Pink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge
                )
                Text(
                    p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    textDecoration = if (p.published) TextDecoration.LineThrough else null,
                    color = if (p.published) Muted else Ink
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Store.account(p.accountId)?.let { Pill("📱 ${it.name}", YellowSoft) }
                    Store.seriesOf(p.seriesId)?.let { Pill("${it.emoji} ${it.name}", Peach) }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Checkbox(
                    checked = p.published,
                    onCheckedChange = { Store.setPublished(p, it) },
                    colors = CheckboxDefaults.colors(checkedColor = Mint)
                )
                Text(if (p.published) "已发 ✅" else "待发", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

@Composable
fun PostDialog(initial: Post, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val isNew = Store.posts.none { it.id == initial.id }
    var title by remember { mutableStateOf(initial.title) }
    var accountId by remember { mutableStateOf(initial.accountId) }
    var seriesId by remember { mutableStateOf(initial.seriesId) }
    var dt by remember {
        mutableStateOf(LocalDateTime.ofInstant(Instant.ofEpochMilli(initial.time), zone).withSecond(0).withNano(0))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        title = { Text(if (isNew) "安排一条发布 📅" else "编辑排期", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("发什么") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text("发到哪个账号", style = MaterialTheme.typography.labelLarge, color = Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Store.accounts.forEach { a ->
                        FilterChip(
                            selected = accountId == a.id,
                            onClick = { accountId = if (accountId == a.id) null else a.id },
                            label = { Text(a.name) }
                        )
                    }
                }
                SeriesPicker(seriesId) { seriesId = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickDate(ctx, dt.toLocalDate()) { dt = it.atTime(dt.toLocalTime()) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("📅 ${dt.monthValue}月${dt.dayOfMonth}日") }
                    OutlinedButton(
                        onClick = { pickTime(ctx, dt.hour, dt.minute) { h, m -> dt = dt.withHour(h).withMinute(m) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("⏰ ${hm(dt.hour, dt.minute)}") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                Store.savePost(
                    initial.copy(
                        title = title.trim(), accountId = accountId, seriesId = seriesId,
                        time = dt.atZone(zone).toInstant().toEpochMilli()
                    )
                )
                onDismiss()
            }) { Text("保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Store.deletePost(initial); onDismiss() }) {
                    Text("删除", color = Danger)
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
