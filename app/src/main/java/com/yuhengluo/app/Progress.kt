package com.yuhengluo.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.time.LocalDate

data class BattleSpec(
    val title: String,
    val monster: String,
    val regionId: String?,
    val levelId: String?,
    val questions: List<Question>,
    val revenge: Boolean = false,
    val boss: Boolean = false,
)

data class BattleResult(
    val spec: BattleSpec,
    val win: Boolean,
    val correct: Int,
    val total: Int,
    val stars: Int,
    val xpGain: Int,
    val goldGain: Int,
    val newWrong: Int,
    val mastered: Int,
    val maxCombo: Int,
    val levelUp: Boolean,
)

/** 存档：星星、经验、金币、药水、错题（间隔重复） */
object Progress {
    private lateinit var prefs: SharedPreferences

    val stars = mutableStateMapOf<String, Int>()
    /** 错题：题目 id → (盒子 0..3, 下次复习的 epochDay) */
    val wrong = mutableStateMapOf<String, Pair<Int, Long>>()
    var xp by mutableIntStateOf(0)
    var gold by mutableIntStateOf(0)
    var hintPotions by mutableIntStateOf(3)
    var heartPotions by mutableIntStateOf(2)
    var streak by mutableIntStateOf(0)
    private var lastDay = -1L

    private val intervals = intArrayOf(1, 2, 4, 7)
    const val XP_PER_LEVEL = 200
    const val HINT_PRICE = 30
    const val HEART_PRICE = 40

    val level get() = xp / XP_PER_LEVEL + 1
    val xpInLevel get() = xp % XP_PER_LEVEL

    fun today(): Long = LocalDate.now().toEpochDay()

    fun load(ctx: Context) {
        prefs = ctx.getSharedPreferences("save", Context.MODE_PRIVATE)
        val o = runCatching { JSONObject(prefs.getString("data", "{}")!!) }.getOrDefault(JSONObject())
        stars.clear()
        o.optJSONObject("stars")?.let { s -> s.keys().forEach { stars[it] = s.getInt(it) } }
        wrong.clear()
        o.optJSONObject("wrong")?.let { w ->
            w.keys().forEach { k ->
                val a = w.getJSONArray(k)
                wrong[k] = a.getInt(0) to a.getLong(1)
            }
        }
        xp = o.optInt("xp", 0)
        gold = o.optInt("gold", 0)
        hintPotions = o.optInt("hint", 3)
        heartPotions = o.optInt("heart", 2)
        streak = o.optInt("streak", 0)
        lastDay = o.optLong("lastDay", -1)
        // 断签了就把连续天数清零（但还没玩的今天不清）
        if (lastDay >= 0 && today() - lastDay > 1) streak = 0
    }

    fun save() {
        val o = JSONObject()
        o.put("stars", JSONObject().apply { stars.forEach { (k, v) -> put(k, v) } })
        o.put("wrong", JSONObject().apply {
            wrong.forEach { (k, v) -> put(k, org.json.JSONArray().put(v.first).put(v.second)) }
        })
        o.put("xp", xp).put("gold", gold).put("hint", hintPotions).put("heart", heartPotions)
        o.put("streak", streak).put("lastDay", lastDay)
        prefs.edit().putString("data", o.toString()).apply()
    }

    fun unlocked(region: Region, index: Int): Boolean =
        index == 0 || (stars[region.levels[index - 1].id] ?: 0) > 0

    fun regionStars(region: Region) = region.levels.sumOf { stars[it.id] ?: 0 }

    fun dueWrong(): List<Question> {
        val t = today()
        return wrong.filter { it.value.second <= t }.keys
            .mapNotNull { Content.question(it) }
            .shuffled()
    }

    fun buy(hint: Boolean): Boolean {
        val price = if (hint) HINT_PRICE else HEART_PRICE
        if (gold < price) return false
        gold -= price
        if (hint) hintPotions++ else heartPotions++
        save()
        return true
    }

    fun useHint(): Boolean { if (hintPotions <= 0) return false; hintPotions--; save(); return true }
    fun useHeart(): Boolean { if (heartPotions <= 0) return false; heartPotions--; save(); return true }

    private fun markPlayed() {
        val t = today()
        if (lastDay == t) return
        streak = if (lastDay == t - 1) streak + 1 else 1
        lastDay = t
    }

    /** 一场战斗结束，结算奖励并更新错题本 */
    fun finishBattle(
        spec: BattleSpec, win: Boolean, rightIds: List<String>, wrongIds: List<String>, maxCombo: Int
    ): BattleResult {
        val total = spec.questions.size
        val correct = rightIds.size
        val acc = if (total == 0) 0f else correct.toFloat() / total
        val starCount = if (!win) 0 else if (acc >= 0.9f) 3 else if (acc >= 0.7f) 2 else 1
        val oldLevel = level
        val t = today()

        var newWrong = 0
        var mastered = 0
        if (spec.revenge) {
            rightIds.forEach { id ->
                val box = (wrong[id]?.first ?: 0) + 1
                if (box >= intervals.size) { wrong.remove(id); mastered++ }
                else wrong[id] = box to (t + intervals[box])
            }
            wrongIds.forEach { id -> wrong[id] = 0 to (t + 1) }
        } else {
            wrongIds.forEach { id ->
                if (!wrong.containsKey(id)) newWrong++
                wrong[id] = 0 to (t + intervals[0])
            }
        }

        if (spec.levelId != null && starCount > (stars[spec.levelId] ?: 0)) stars[spec.levelId] = starCount

        val xpGain = correct * 10 + starCount * 20 + (if (spec.boss && win) 50 else 0) + mastered * 15
        val goldGain = correct * 5 + (if (win) 10 else 0) + (if (spec.boss && win) 40 else 0)
        xp += xpGain
        gold += goldGain
        markPlayed()
        save()
        return BattleResult(
            spec, win, correct, total, starCount, xpGain, goldGain, newWrong, mastered, maxCombo,
            levelUp = level > oldLevel
        )
    }
}
