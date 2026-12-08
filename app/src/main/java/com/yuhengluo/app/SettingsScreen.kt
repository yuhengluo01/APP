@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.yuhengluo.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val s = Store.settings
    var granted by remember { mutableStateOf(Reminders.canNotify(ctx)) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        if (!it) openNotifSettings(ctx)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTitle("设置", "提醒、账号和备份") }

        item {
            SettingCard("☀️ 每日创作提醒", "每天 ${hm(s.dailyHour, s.dailyMinute)} 推送今天要做什么，顺便检查断更") {
                TextButton(onClick = {
                    pickTime(ctx, s.dailyHour, s.dailyMinute) { h, m ->
                        Store.updateSettings(Store.settings.copy(dailyHour = h, dailyMinute = m))
                    }
                }) { Text("修改时间") }
            }
        }

        item {
            SettingCard("⏰ 发布提醒", "排期的视频在发布前多久提醒你") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 10, 30, 60).forEach { m ->
                        FilterChip(
                            selected = s.advanceMin == m,
                            onClick = { Store.updateSettings(Store.settings.copy(advanceMin = m)) },
                            label = { Text(if (m == 0) "准点" else "提前 $m 分钟") }
                        )
                    }
                }
            }
        }

        item {
            SettingCard(
                "🔔 通知权限",
                if (granted) "已开启 ✅" else "还没开启，收不到任何提醒哦"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!granted) {
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openNotifSettings(ctx)
                        }) { Text("去开启") }
                    }
                    OutlinedButton(onClick = {
                        granted = Reminders.canNotify(ctx)
                        Reminders.notify(ctx, 999, Reminders.CH_DAILY, "🎉 测试成功", "创作小助手的通知可以正常收到啦")
                        Reminders.sendDaily(ctx)
                    }) { Text("发一条测试通知") }
                }
            }
        }

        item {
            Text(
                "📱 我的账号", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)
            )
        }
        items(Store.accounts, key = { it.id }) { a ->
            WhiteCard(onClick = { editingAccount = a }) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Pill(a.platform, Peach)
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { editingAccount = Account(platform = "", name = "") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("＋ 添加账号") }
        }

        item {
            SettingCard("💾 备份", "数据只存在这台手机里，换手机或卸载前记得备份") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        clipboard.setText(AnnotatedString(Store.exportJson()))
                        Toast.makeText(ctx, "已复制，粘贴到备忘录或发给自己保存", Toast.LENGTH_LONG).show()
                    }) { Text("复制备份") }
                    OutlinedButton(onClick = { confirmImport = true }) { Text("从剪贴板恢复") }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    editingAccount?.let { AccountDialog(it) { editingAccount = null } }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            containerColor = Cream,
            title = { Text("从剪贴板恢复？") },
            text = { Text("会用剪贴板里的备份覆盖现在所有的数据。") },
            confirmButton = {
                TextButton(onClick = {
                    val ok = Store.importJson(clipboard.getText()?.text.orEmpty())
                    Toast.makeText(ctx, if (ok) "恢复成功 🎉" else "剪贴板里不是有效的备份", Toast.LENGTH_LONG).show()
                    confirmImport = false
                }) { Text("覆盖恢复", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("取消") } }
        )
    }
}

private fun openNotifSettings(ctx: android.content.Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
private fun SettingCard(title: String, sub: String, content: @Composable () -> Unit) {
    WhiteCard {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun AccountDialog(initial: Account, onDismiss: () -> Unit) {
    val isNew = Store.accounts.none { it.id == initial.id }
    var name by remember { mutableStateOf(initial.name) }
    var platform by remember { mutableStateOf(initial.platform) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        title = { Text(if (isNew) "添加账号" else "编辑账号", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("账号名（比如：抖音·Vibe号）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = platform, onValueChange = { platform = it },
                    label = { Text("平台（抖音 / 快手 / B站…）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                Store.saveAccount(initial.copy(name = name.trim(), platform = platform.trim()))
                onDismiss()
            }) { Text("保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Store.deleteAccount(initial.id); onDismiss() }) {
                    Text("删除", color = Danger)
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
