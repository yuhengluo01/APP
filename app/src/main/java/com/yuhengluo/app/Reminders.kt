package com.yuhengluo.app

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Reminders {
    const val CH_POST = "post"
    const val CH_DAILY = "daily"
    const val ACTION_POST = "com.yuhengluo.app.ALARM_POST"
    const val ACTION_DAILY = "com.yuhengluo.app.ALARM_DAILY"
    private val HM = DateTimeFormatter.ofPattern("HH:mm")

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_POST, "发布提醒", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_DAILY, "每日创作 & 断更提醒", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(ctx: Context, action: String, code: Int, postId: String? = null): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(action)
        if (postId != null) i.putExtra("id", postId)
        return PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }.onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
    }

    fun schedulePost(ctx: Context, post: Post) {
        val pi = alarmIntent(ctx, ACTION_POST, post.id.hashCode(), post.id)
        val at = post.time - Store.settings.advanceMin * 60_000L
        if (post.published || at <= System.currentTimeMillis()) {
            ctx.getSystemService(AlarmManager::class.java).cancel(pi)
            return
        }
        setAlarm(ctx, at, pi)
    }

    fun cancelPost(ctx: Context, post: Post) {
        ctx.getSystemService(AlarmManager::class.java)
            .cancel(alarmIntent(ctx, ACTION_POST, post.id.hashCode(), post.id))
    }

    fun scheduleDaily(ctx: Context) {
        val s = Store.settings
        var next = LocalDate.now().atTime(s.dailyHour, s.dailyMinute)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(ctx, at, alarmIntent(ctx, ACTION_DAILY, 1))
    }

    fun rescheduleAll(ctx: Context) {
        scheduleDaily(ctx)
        Store.posts.forEach { schedulePost(ctx, it) }
    }

    /** 已断更的系列 + 距上次更新的天数 */
    fun staleSeries(): List<Pair<Series, Long>> {
        val today = Store.today()
        return Store.series.filter { it.lastUpdateDay >= 0 }
            .map { it to (today - it.lastUpdateDay) }
            .filter { it.second >= it.first.staleDays }
    }

    fun fmtHM(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(HM)

    fun sendDaily(ctx: Context) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val todays = Store.posts
            .filter { !it.published && Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() == today }
            .sortedBy { it.time }
        val ideas = Store.topics.count { it.status == TopicStatus.IDEA }
        val making = Store.topics.count { it.status == TopicStatus.MAKING }
        val text = when {
            todays.isNotEmpty() -> "今天有 ${todays.size} 条待发布：\n" +
                todays.joinToString("\n") { "· ${fmtHM(it.time)} ${it.title}" }
            making > 0 -> "今天没有排期，制作中还有 $making 个选题，冲一个出来吧！"
            else -> "选题池里有 $ideas 个想法，挑一个开工吧～"
        }
        notify(ctx, 1001, CH_DAILY, "☀️ 早上好，今天也要创作哦", text)

        val stale = staleSeries()
        if (stale.isNotEmpty()) {
            notify(
                ctx, 1002, CH_DAILY, "⚠️ 有 ${stale.size} 个系列要断更啦",
                stale.joinToString("\n") { (s, d) -> "${s.emoji} ${s.name}：已经 $d 天没更新" }
            )
        }
    }

    fun notify(ctx: Context, id: Int, channel: String, title: String, text: String) {
        if (!canNotify(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setColor(0xFFFF7A9A.toInt())
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Reminders.createChannels(ctx)
        when (intent.action) {
            Reminders.ACTION_POST -> {
                val id = intent.getStringExtra("id") ?: return
                val p = Store.posts.find { it.id == id } ?: return
                if (p.published) return
                val acc = Store.account(p.accountId)?.name
                Reminders.notify(
                    ctx, p.id.hashCode(), Reminders.CH_POST,
                    "⏰ ${Reminders.fmtHM(p.time)} 要发布啦",
                    "「${p.title}」" + (if (acc != null) " → $acc" else "")
                )
            }
            Reminders.ACTION_DAILY -> {
                Reminders.sendDaily(ctx)
                Reminders.scheduleDaily(ctx)
            }
        }
    }
}

/** 手机重启 / App 更新后，闹钟会被系统清掉，这里重新排上 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Reminders.createChannels(ctx)
        Reminders.rescheduleAll(ctx)
    }
}
