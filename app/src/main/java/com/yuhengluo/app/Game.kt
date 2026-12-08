package com.yuhengluo.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.min
import kotlin.random.Random

enum class Phase { READY, PLAYING, PAUSED, OVER }
enum class ObType { ROCK, REED, BEE, POND }

class Obstacle(var x: Float, val type: ObType, val w: Float, val h: Float, val cy: Float, val seed: Float)
class Fly(var x: Float, val y: Float, val seed: Float, var taken: Boolean = false)
class Popup(var x: Float, var y: Float, var life: Float, val text: String)

/**
 * 小黄跳跳的全部游戏逻辑。
 * 所有尺寸都按屏幕高度 H 的比例来算，这样不同手机上手感一致。
 */
class Game(private val onGameOver: (score: Int) -> Unit) {
    var W = 1f
        private set
    var H = 1f
        private set

    var phase by mutableStateOf(Phase.READY)
    var frame by mutableLongStateOf(0L)
    var score by mutableIntStateOf(0)
    var flies by mutableIntStateOf(0)
    var deathText by mutableStateOf("")

    var time = 0f
        private set
    var overAt = 0f
        private set
    var scroll = 0f
        private set          // 背景累计滚动距离（视差用）
    private var dist = 0f
    var speed = 0f
        private set

    // 主角：px 是身体中心 x，py 是脚底 y
    val px get() = W * 0.22f
    var py = 0f
        private set
    private var vy = 0f
    var onGround = true
        private set
    private var jumps = 0
    var sinking = false
        private set
    var knocked = false
        private set
    var squash = 0f
        private set          // 落地压扁动画 1→0

    val obstacles = mutableListOf<Obstacle>()
    val flyList = mutableListOf<Fly>()
    val popups = mutableListOf<Popup>()
    private var spawnLeft = 0f
    private val rnd = Random(System.nanoTime())

    val groundY get() = H * 0.80f
    val size get() = H * 0.13f            // 主角大小

    private val gravity get() = H * 3.4f
    private val jump1 get() = H * 1.30f
    private val jump2 get() = H * 1.10f
    private val startSpeed get() = H * 0.62f
    private val maxSpeed get() = H * 1.45f
    val difficulty get() = ((speed - startSpeed) / (maxSpeed - startSpeed)).coerceIn(0f, 1f)

    fun resize(w: Float, h: Float) {
        if (w == W && h == H) return
        val first = W == 1f
        W = w; H = h
        if (first || phase != Phase.PLAYING) reset()
    }

    fun reset() {
        obstacles.clear(); flyList.clear(); popups.clear()
        py = groundY; vy = 0f; onGround = true; jumps = 0
        sinking = false; knocked = false; squash = 0f
        dist = 0f; speed = startSpeed
        spawnLeft = W * 0.6f
        score = 0; flies = 0
    }

    fun tap() {
        when (phase) {
            Phase.READY -> { reset(); phase = Phase.PLAYING; jump() }
            Phase.PLAYING -> jump()
            Phase.PAUSED -> phase = Phase.PLAYING
            Phase.OVER -> if (time - overAt > 0.7f) { reset(); phase = Phase.PLAYING }
        }
    }

    fun pause() { if (phase == Phase.PLAYING) phase = Phase.PAUSED }

    private fun jump() {
        if (sinking) return
        if (onGround) {
            vy = -jump1; onGround = false; jumps = 1
        } else if (jumps < 2) {
            vy = -jump2; jumps = 2
        }
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 1f / 30f)
        if (phase == Phase.PAUSED) { frame++; return }
        time += dt
        val sp = when (phase) {
            Phase.READY -> H * 0.35f
            Phase.PLAYING -> speed
            else -> 0f
        }
        scroll += sp * dt

        if (phase == Phase.PLAYING) {
            speed = min(maxSpeed, speed + H * 0.018f * dt)
            dist += sp * dt
            score = (dist / (H * 0.25f)).toInt() + flies * 10
        }

        obstacles.forEach { it.x -= sp * dt }
        obstacles.removeAll { it.x + it.w < -H * 0.3f }
        flyList.forEach { it.x -= sp * dt }
        flyList.removeAll { it.x < -H * 0.2f || it.taken }
        popups.forEach { it.life -= dt; it.y -= H * 0.25f * dt; it.x -= sp * dt }
        popups.removeAll { it.life <= 0f }
        if (squash > 0f) squash = (squash - dt * 5f).coerceAtLeast(0f)

        when (phase) {
            Phase.PLAYING -> {
                spawnLeft -= sp * dt
                if (spawnLeft <= 0f) spawn()
                physics(dt)
                collide()
            }
            Phase.OVER -> {
                // 死亡后：撞飞往下掉 / 在池塘里下沉
                vy += gravity * dt * (if (sinking) 0.25f else 1f)
                if (sinking) vy = min(vy, H * 0.25f)
                py += vy * dt
            }
            else -> { py = groundY; onGround = true }
        }
        frame++
    }

    private fun pondUnderFeet(): Boolean = obstacles.any {
        it.type == ObType.POND && px > it.x + size * 0.28f && px < it.x + it.w - size * 0.28f
    }

    private fun physics(dt: Float) {
        vy += gravity * dt
        py += vy * dt
        if (!sinking && py >= groundY) {
            if (pondUnderFeet()) {
                onGround = false
                if (py > groundY + H * 0.02f) sinking = true
            } else {
                if (!onGround) squash = 1f
                py = groundY; vy = 0f; onGround = true; jumps = 0
            }
        }
        if (sinking && py > groundY + H * 0.10f) die("扑通！掉进池塘啦 💦", pond = true)
    }

    private fun collide() {
        val s = size
        val l = px - s * 0.34f
        val r = px + s * 0.34f
        val t = py - s * 0.88f
        val b = py - s * 0.06f
        for (o in obstacles) {
            val hit = when (o.type) {
                ObType.ROCK -> overlap(l, t, r, b, o.x + o.w * 0.12f, groundY - o.h * 0.9f, o.x + o.w * 0.88f, groundY)
                ObType.REED -> overlap(l, t, r, b, o.x + o.w * 0.25f, groundY - o.h * 0.92f, o.x + o.w * 0.75f, groundY)
                ObType.BEE -> {
                    val cx = o.x + o.w / 2
                    val cy = beeY(o)
                    val rr = o.w * 0.36f
                    overlap(l, t, r, b, cx - rr, cy - rr, cx + rr, cy + rr)
                }
                ObType.POND -> false
            }
            if (hit) {
                die(
                    when (o.type) {
                        ObType.ROCK -> "哎哟！撞到石头了 🪨"
                        ObType.REED -> "被芦苇绊倒啦 🌾"
                        ObType.BEE -> "被蜜蜂蛰了一口 🐝"
                        ObType.POND -> ""
                    }, pond = false
                )
                return
            }
        }
        val cx = px
        val cy = py - s * 0.45f
        for (f in flyList) {
            val dx = f.x - cx
            val dy = flyY(f) - cy
            if (dx * dx + dy * dy < (s * 0.6f) * (s * 0.6f)) {
                f.taken = true
                flies += 1
                score += 10
                popups.add(Popup(f.x, flyY(f), 0.7f, "+10"))
            }
        }
    }

    fun beeY(o: Obstacle) = o.cy + kotlin.math.sin(time * 6f + o.seed * 10f) * H * 0.012f
    fun flyY(f: Fly) = f.y + kotlin.math.sin(time * 5f + f.seed * 10f) * H * 0.01f

    private fun overlap(l1: Float, t1: Float, r1: Float, b1: Float, l2: Float, t2: Float, r2: Float, b2: Float) =
        l1 < r2 && r1 > l2 && t1 < b2 && b1 > t2

    private fun die(text: String, pond: Boolean) {
        if (phase != Phase.PLAYING) return
        phase = Phase.OVER
        overAt = time
        deathText = text
        sinking = pond
        knocked = !pond
        if (!pond) vy = -H * 0.9f
        onGameOver(score)
    }

    private fun spawn() {
        val x = W + H * 0.15f
        val d = difficulty
        val r = rnd.nextFloat()
        val o = when {
            r < 0.30f -> Obstacle(x, ObType.ROCK, H * (0.08f + rnd.nextFloat() * 0.04f), H * (0.06f + rnd.nextFloat() * 0.03f), 0f, rnd.nextFloat())
            r < 0.52f -> Obstacle(x, ObType.REED, H * 0.08f, H * (0.13f + rnd.nextFloat() * 0.05f), 0f, rnd.nextFloat())
            r < 0.76f -> Obstacle(x, ObType.POND, H * (0.20f + rnd.nextFloat() * 0.10f + d * 0.10f), 0f, 0f, rnd.nextFloat())
            time > 6f -> Obstacle(x, ObType.BEE, H * 0.10f, H * 0.08f, groundY - size - H * 0.075f, rnd.nextFloat())
            else -> Obstacle(x, ObType.ROCK, H * 0.09f, H * 0.07f, 0f, rnd.nextFloat())
        }
        obstacles.add(o)

        // 一半概率在障碍上方摆一串小飞虫（蜜蜂那里不放，免得诱导你跳起来撞上）
        if (o.type != ObType.BEE && rnd.nextFloat() < 0.55f) {
            val mid = o.x + o.w / 2
            for (i in -1..1) {
                val arc = if (i == 0) H * 0.06f else 0f
                flyList.add(Fly(mid + i * H * 0.13f, groundY - H * 0.20f - arc, rnd.nextFloat()))
            }
        } else if (o.type == ObType.BEE && rnd.nextFloat() < 0.6f) {
            // 蜜蜂下面放一只贴地的，奖励你别乱跳
            flyList.add(Fly(o.x + o.w / 2, groundY - size * 0.45f, rnd.nextFloat()))
        }

        // 下一个障碍出现前要跑多远：开局 1.2~2.0 秒，最难时 0.8~1.4 秒
        val minT = 1.2f - 0.4f * d
        val maxT = 2.0f - 0.6f * d
        spawnLeft = o.w + speed * (minT + rnd.nextFloat() * (maxT - minT))
    }
}
