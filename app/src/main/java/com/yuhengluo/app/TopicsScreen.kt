@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.yuhengluo.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun TopicsScreen(onSchedule: (Topic) -> Unit) {
    var status by rememberSaveable { mutableStateOf(TopicStatus.IDEA) }
    var editing by remember { mutableStateOf<Topic?>(null) }
    val list = Store.topics.filter { it.status == status }.sortedByDescending { it.createdAt }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenTitle("选题看板", "想法 → 制作中 → 已发布") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopicStatus.entries.forEach { s ->
                        val n = Store.topics.count { it.status == s }
                        val sel = s == status
                        Surface(
                            onClick = { status = s },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            color = if (sel) Pink else Color.White,
                            border = if (sel) null else BorderStroke(1.dp, Color(0xFFF1DDD5)),
                        ) {
                            Text(
                                "${s.emoji} ${s.label} $n",
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = TextAlign.Center,
                                color = if (sel) Color.White else Ink,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
            if (list.isEmpty()) {
                item {
                    EmptyHint(
                        status.emoji,
                        when (status) {
                            TopicStatus.IDEA -> "还没有想法～\n点右下角 ＋ 记下第一个选题"
                            TopicStatus.MAKING -> "没有正在做的选题\n去「想法」里挑一个开工吧"
                            TopicStatus.DONE -> "还没有发布的选题\n加油！"
                        }
                    )
                }
            }
            items(list, key = { it.id }) { t ->
                TopicCard(t, onClick = { editing = t }, onSchedule = { onSchedule(t) })
            }
        }
        CuteFab(
            onClick = { editing = Topic(title = "", status = status) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        )
    }

    editing?.let { TopicDialog(it, onDismiss = { editing = null }) }
}

@Composable
private fun TopicCard(t: Topic, onClick: () -> Unit, onSchedule: () -> Unit) {
    WhiteCard(onClick = onClick) {
        Column(Modifier.padding(16.dp)) {
            Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (t.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    t.note, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = Muted, style = MaterialTheme.typography.bodyMedium
                )
            }
            Store.seriesOf(t.seriesId)?.let {
                Spacer(Modifier.height(8.dp))
                Pill("${it.emoji} ${it.name}", Peach)
            }
            if (t.status != TopicStatus.DONE) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val next = TopicStatus.entries[t.status.ordinal + 1]
                    Button(
                        onClick = { Store.moveTopic(t.id, next) },
                        colors = ButtonDefaults.buttonColors(containerColor = YellowSoft, contentColor = Ink),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) { Text("→ ${next.emoji} ${next.label}") }
                    Button(
                        onClick = onSchedule,
                        colors = ButtonDefaults.buttonColors(containerColor = SkySoft, contentColor = Ink),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) { Text("📅 排期") }
                }
            }
        }
    }
}

@Composable
fun TopicDialog(initial: Topic, onDismiss: () -> Unit) {
    val isNew = Store.topics.none { it.id == initial.id }
    var title by remember { mutableStateOf(initial.title) }
    var note by remember { mutableStateOf(initial.note) }
    var seriesId by remember { mutableStateOf(initial.seriesId) }
    var status by remember { mutableStateOf(initial.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        title = { Text(if (isNew) "新选题 💡" else "编辑选题", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("选题标题") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("灵感 / 备注") }, minLines = 3, modifier = Modifier.fillMaxWidth()
                )
                SeriesPicker(seriesId) { seriesId = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TopicStatus.entries.forEach { s ->
                        FilterChip(
                            selected = status == s, onClick = { status = s },
                            label = { Text("${s.emoji} ${s.label}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                Store.saveTopic(initial.copy(title = title.trim(), note = note.trim(), seriesId = seriesId))
                if (status != initial.status) Store.moveTopic(initial.id, status)
                onDismiss()
            }) { Text("保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Store.deleteTopic(initial.id); onDismiss() }) {
                    Text("删除", color = Danger)
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
