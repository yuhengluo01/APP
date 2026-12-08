package com.yuhengluo.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

enum class TopicStatus(val label: String, val emoji: String) {
    IDEA("想法", "💡"), MAKING("制作中", "🎬"), DONE("已发布", "✅")
}

data class Account(val id: String = newId(), val platform: String, val name: String)

data class Series(
    val id: String = newId(),
    val name: String,
    val emoji: String = "📺",
    val staleDays: Int = 3,
    val episodes: Int = 0,
    /** 上次更新的 epochDay，-1 表示还没开始 */
    val lastUpdateDay: Long = -1,
    val nextPlan: String = ""
)

data class Topic(
    val id: String = newId(),
    val title: String,
    val note: String = "",
    val seriesId: String? = null,
    val status: TopicStatus = TopicStatus.IDEA,
    val createdAt: Long = System.currentTimeMillis()
)

data class Post(
    val id: String = newId(),
    val title: String,
    val accountId: String? = null,
    val seriesId: String? = null,
    val topicId: String? = null,
    val time: Long,
    val published: Boolean = false
)

data class AppSettings(val dailyHour: Int = 9, val dailyMinute: Int = 0, val advanceMin: Int = 10)

// ---------- JSON ----------

private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null

fun Account.toJson(): JSONObject = JSONObject().put("id", id).put("platform", platform).put("name", name)
fun accountFrom(o: JSONObject) = Account(o.getString("id"), o.optString("platform"), o.optString("name"))

fun Series.toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("emoji", emoji)
    .put("staleDays", staleDays).put("episodes", episodes).put("lastUpdateDay", lastUpdateDay)
    .put("nextPlan", nextPlan)

fun seriesFrom(o: JSONObject) = Series(
    id = o.getString("id"), name = o.optString("name"), emoji = o.optString("emoji", "📺"),
    staleDays = o.optInt("staleDays", 3), episodes = o.optInt("episodes", 0),
    lastUpdateDay = o.optLong("lastUpdateDay", -1), nextPlan = o.optString("nextPlan")
)

fun Topic.toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("note", note)
    .put("seriesId", seriesId).put("status", status.name).put("createdAt", createdAt)

fun topicFrom(o: JSONObject) = Topic(
    id = o.getString("id"), title = o.optString("title"), note = o.optString("note"),
    seriesId = o.str("seriesId"),
    status = runCatching { TopicStatus.valueOf(o.optString("status")) }.getOrDefault(TopicStatus.IDEA),
    createdAt = o.optLong("createdAt", System.currentTimeMillis())
)

fun Post.toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("accountId", accountId)
    .put("seriesId", seriesId).put("topicId", topicId).put("time", time).put("published", published)

fun postFrom(o: JSONObject) = Post(
    id = o.getString("id"), title = o.optString("title"), accountId = o.str("accountId"),
    seriesId = o.str("seriesId"), topicId = o.str("topicId"), time = o.getLong("time"),
    published = o.optBoolean("published", false)
)

fun AppSettings.toJson(): JSONObject = JSONObject().put("dailyHour", dailyHour)
    .put("dailyMinute", dailyMinute).put("advanceMin", advanceMin)

fun settingsFrom(o: JSONObject?) = if (o == null) AppSettings() else AppSettings(
    o.optInt("dailyHour", 9), o.optInt("dailyMinute", 0), o.optInt("advanceMin", 10)
)

fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i -> runCatching { f(getJSONObject(i)) }.getOrNull() }
}
