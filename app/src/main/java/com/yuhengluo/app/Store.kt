package com.yuhengluo.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** 所有数据都存在手机本地 files/data.json */
object Store {
    val accounts = mutableStateListOf<Account>()
    val series = mutableStateListOf<Series>()
    val topics = mutableStateListOf<Topic>()
    val posts = mutableStateListOf<Post>()
    var settings by mutableStateOf(AppSettings())
        private set

    private var file: File? = null
    private lateinit var appCtx: Context

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        appCtx = ctx.applicationContext
        val f = File(appCtx.filesDir, "data.json")
        file = f
        if (f.exists() && runCatching { load(JSONObject(f.readText())) }.isSuccess) return
        loadDefaults()
        save()
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    private fun load(o: JSONObject) {
        val a = o.optJSONArray("accounts").mapObjects(::accountFrom)
        val s = o.optJSONArray("series").mapObjects(::seriesFrom)
        val t = o.optJSONArray("topics").mapObjects(::topicFrom)
        val p = o.optJSONArray("posts").mapObjects(::postFrom)
        accounts.clear(); accounts.addAll(a)
        series.clear(); series.addAll(s)
        topics.clear(); topics.addAll(t)
        posts.clear(); posts.addAll(p)
        settings = settingsFrom(o.optJSONObject("settings"))
    }

    private fun loadDefaults() {
        accounts.clear()
        accounts.addAll(
            listOf(
                Account(platform = "抖音", name = "抖音 1号"),
                Account(platform = "抖音", name = "抖音 2号"),
                Account(platform = "快手", name = "快手 1号"),
                Account(platform = "快手", name = "快手 2号"),
                Account(platform = "B站", name = "B站"),
                Account(platform = "视频号", name = "视频号"),
                Account(platform = "公众号", name = "公众号"),
                Account(platform = "X", name = "X"),
            )
        )
        series.clear()
        series.addAll(
            listOf(
                Series(name = "皮影戏·西游记", emoji = "🎭"),
                Series(name = "AI异常调查所", emoji = "🔍"),
                Series(name = "Vibe知识大赏", emoji = "✨"),
                Series(name = "初高全学科科普", emoji = "📘"),
                Series(name = "恋爱性格图鉴", emoji = "💕"),
                Series(name = "人间动物志", emoji = "🐾"),
                Series(name = "识人录", emoji = "🖤"),
                Series(name = "MBTI人格短片", emoji = "🧠"),
                Series(name = "Mind Flip｜认知反转", emoji = "🔄"),
                Series(name = "今日黄历", emoji = "📜"),
                Series(name = "知识探索者", emoji = "🧒"),
            )
        )
        topics.clear(); posts.clear()
        settings = AppSettings()
    }

    fun exportJson(): String = JSONObject()
        .put("version", 1)
        .put("accounts", JSONArray(accounts.map { it.toJson() }))
        .put("series", JSONArray(series.map { it.toJson() }))
        .put("topics", JSONArray(topics.map { it.toJson() }))
        .put("posts", JSONArray(posts.map { it.toJson() }))
        .put("settings", settings.toJson())
        .toString()

    fun importJson(text: String): Boolean {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return false
        if (!o.has("series") && !o.has("topics")) return false
        posts.forEach { Reminders.cancelPost(appCtx, it) }
        load(o)
        save()
        Reminders.rescheduleAll(appCtx)
        return true
    }

    fun save() {
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, "data.json.tmp")
            tmp.writeText(exportJson())
            tmp.renameTo(f)
        }
    }

    private fun <T> MutableList<T>.upsert(item: T, same: (T) -> Boolean) {
        val i = indexOfFirst(same)
        if (i >= 0) this[i] = item else add(item)
    }

    fun account(id: String?) = accounts.find { it.id == id }
    fun seriesOf(id: String?) = series.find { it.id == id }

    // ---------- 选题 ----------
    fun saveTopic(t: Topic) { topics.upsert(t) { it.id == t.id }; save() }
    fun deleteTopic(id: String) { topics.removeAll { it.id == id }; save() }

    fun moveTopic(id: String, status: TopicStatus, bump: Boolean = true) {
        val t = topics.find { it.id == id } ?: return
        if (t.status == status) return
        if (bump && status == TopicStatus.DONE && t.seriesId != null) bumpSeries(t.seriesId)
        topics.upsert(t.copy(status = status)) { it.id == id }
        save()
    }

    // ---------- 系列 ----------
    fun saveSeries(s: Series) { series.upsert(s) { it.id == s.id }; save() }
    fun deleteSeries(id: String) { series.removeAll { it.id == id }; save() }

    fun bumpSeries(id: String) {
        val s = series.find { it.id == id } ?: return
        series.upsert(s.copy(episodes = s.episodes + 1, lastUpdateDay = today())) { it.id == id }
        save()
    }

    // ---------- 排期 ----------
    fun savePost(p: Post) {
        posts.upsert(p) { it.id == p.id }
        save()
        Reminders.schedulePost(appCtx, p)
    }

    fun deletePost(p: Post) {
        Reminders.cancelPost(appCtx, p)
        posts.removeAll { it.id == p.id }
        save()
    }

    fun setPublished(p: Post, value: Boolean) {
        if (value && !p.published) {
            p.seriesId?.let { bumpSeries(it) }
            p.topicId?.let { moveTopic(it, TopicStatus.DONE, bump = false) }
        }
        savePost(p.copy(published = value))
    }

    // ---------- 账号 ----------
    fun saveAccount(a: Account) { accounts.upsert(a) { it.id == a.id }; save() }
    fun deleteAccount(id: String) { accounts.removeAll { it.id == id }; save() }

    // ---------- 设置 ----------
    fun updateSettings(s: AppSettings) {
        settings = s
        save()
        Reminders.rescheduleAll(appCtx)
    }
}
