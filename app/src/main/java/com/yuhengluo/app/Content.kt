package com.yuhengluo.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Card(val title: String, val body: String)

/**
 * type: 'c' 选择题（options[0] 是正确答案，显示时打乱）
 *       'o' 排序题（items 是正确顺序）
 *       'm' 配对题（pairs 是正确配对）
 */
data class Question(
    val id: String,
    val type: Char,
    val prompt: String,
    val options: List<String> = emptyList(),
    val items: List<String> = emptyList(),
    val pairs: List<Pair<String, String>> = emptyList(),
    val explain: String = "",
) {
    val answerText: String
        get() = when (type) {
            'c' -> options.first()
            'o' -> items.joinToString(" → ")
            else -> pairs.joinToString("\n") { "${it.first} ＝ ${it.second}" }
        }
}

data class Level(
    val id: String,
    val name: String,
    val monster: String,
    val boss: Boolean,
    val cards: List<Card>,
    val questions: List<Question>,
)

data class Chapter(val name: String, val levels: List<Level>)

data class Region(
    val id: String,
    val name: String,
    val emoji: String,
    val bg: String,
    val accent: String,
    val chapters: List<Chapter>,
) {
    val levels: List<Level> by lazy { chapters.flatMap { it.levels } }
}

object Content {
    var regions: List<Region> = emptyList()
        private set
    private val questions = HashMap<String, Question>()
    private val levelRegion = HashMap<String, Region>()

    fun load(ctx: Context) {
        if (regions.isNotEmpty()) return
        regions = listOf("english", "math", "politics").mapNotNull { name ->
            runCatching {
                val text = ctx.assets.open("$name.json").bufferedReader().use { it.readText() }
                parseRegion(JSONObject(text))
            }.getOrNull()
        }
        regions.forEach { r ->
            r.levels.forEach { l ->
                levelRegion[l.id] = r
                l.questions.forEach { questions[it.id] = it }
            }
        }
    }

    fun question(id: String) = questions[id]
    fun regionOf(levelId: String) = levelRegion[levelId]
    fun level(levelId: String) = levelRegion[levelId]?.levels?.find { it.id == levelId }

    fun nextLevel(levelId: String): Level? {
        val r = levelRegion[levelId] ?: return null
        val i = r.levels.indexOfFirst { it.id == levelId }
        return r.levels.getOrNull(i + 1)
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

    private fun parseRegion(o: JSONObject): Region {
        val chs = o.getJSONArray("chapters")
        val chapters = (0 until chs.length()).map { ci ->
            val c = chs.getJSONObject(ci)
            val lv = c.getJSONArray("levels")
            Chapter(c.getString("name"), (0 until lv.length()).map { li -> parseLevel(lv.getJSONObject(li)) })
        }
        return Region(
            o.getString("id"), o.getString("name"), o.getString("emoji"),
            o.getString("bg"), o.getString("accent"), chapters
        )
    }

    private fun parseLevel(o: JSONObject): Level {
        val id = o.getString("id")
        val cards = o.getJSONArray("cards").let { a ->
            (0 until a.length()).map { val x = a.getJSONArray(it); Card(x.getString(0), x.getString(1)) }
        }
        val qs = o.getJSONArray("qs").let { a ->
            (0 until a.length()).map { i ->
                val q = a.getJSONObject(i)
                val pairs = q.optJSONArray("p")?.let { p ->
                    (0 until p.length()).map { val x = p.getJSONArray(it); x.getString(0) to x.getString(1) }
                } ?: emptyList()
                Question(
                    id = "$id-$i",
                    type = q.getString("t")[0],
                    prompt = q.getString("q"),
                    options = strings(q.optJSONArray("o")),
                    items = strings(q.optJSONArray("i")),
                    pairs = pairs,
                    explain = q.optString("e"),
                )
            }
        }
        return Level(id, o.getString("name"), o.optString("monster", "slime"), o.optBoolean("boss"), cards, qs)
    }
}
