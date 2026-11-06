package com.dharani.gitstreak

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

enum class Mood { HAPPY, OK, WORRIED, SLEEPY }

data class State(
    val streak: Int,
    val done: Boolean,
    val mood: Mood,
    val data: Map<String, Int>,
    val minsLeft: Long,
    val longestStreak: Int = 0,
    val totalContributions: Int = 0
)

object Streak {
    fun encode(m: Map<String, Int>) = m.entries.joinToString(";") { "${it.key}:${it.value}" }

    fun parse(s: String): Map<String, Int> = s.split(";").filter { it.contains(":") }.associate {
        val (a, b) = it.split(":")
        a to b.toInt()
    }

    fun compute(p: Prefs, now: LocalDateTime = LocalDateTime.now()): State =
        compute(p.cache, p.hour, p.minute, now)

    fun compute(cache: String, hour: Int, minute: Int, now: LocalDateTime): State {
        val d = parse(cache)
        val today = now.toLocalDate()
        val done = (d[today.toString()] ?: 0) > 0
        var day = if (done) today else today.minusDays(1)
        var n = 0
        while ((d[day.toString()] ?: 0) > 0) { n++; day = day.minusDays(1) }
        val left = Duration.between(now, today.atTime(hour, minute)).toMinutes()
        val mood = when {
            done -> Mood.HAPPY
            left < 0 -> Mood.SLEEPY
            left <= 120 -> Mood.WORRIED
            else -> Mood.OK
        }

        var best = 0
        var run = 0
        val dates = d.keys.mapNotNull {
            try { LocalDate.parse(it) } catch (e: Exception) { null }
        }.sorted()

        var prev: LocalDate? = null
        for (dt in dates) {
            val lv = d[dt.toString()] ?: 0
            if (lv > 0) {
                if (prev != null && dt == prev.plusDays(1)) {
                    run++
                } else {
                    run = 1
                }
                if (run > best) best = run
            } else {
                run = 0
            }
            prev = dt
        }
        if (n > best) best = n

        val total = d.values.sum()

        return State(
            streak = n,
            done = done,
            mood = mood,
            data = d,
            minsLeft = left,
            longestStreak = best,
            totalContributions = total
        )
    }
}
