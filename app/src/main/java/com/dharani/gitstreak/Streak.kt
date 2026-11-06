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
    val totalContributions: Int = 0,
    val counts: Map<String, Int> = emptyMap(),
    val todayCommits: Int = 0,
    val thisWeekCommits: Int = 0
)

object Streak {
    fun encode(levels: Map<String, Int>, counts: Map<String, Int> = emptyMap()): String =
        levels.entries.joinToString(";") { (k, v) ->
            val cnt = counts[k] ?: v
            "$k:$v:$cnt"
        }

    fun parse(s: String): Map<String, Int> = parseDetailed(s).first

    fun parseDetailed(s: String): Pair<Map<String, Int>, Map<String, Int>> {
        val levels = HashMap<String, Int>()
        val counts = HashMap<String, Int>()
        for (item in s.split(";")) {
            val parts = item.split(":")
            if (parts.size >= 2) {
                val date = parts[0]
                val lv = parts[1].toIntOrNull() ?: 0
                val cnt = if (parts.size >= 3) parts[2].toIntOrNull() ?: lv else lv
                levels[date] = lv
                counts[date] = cnt
            }
        }
        return Pair(levels, counts)
    }

    fun compute(p: Prefs, now: LocalDateTime = LocalDateTime.now()): State =
        compute(p.cache, p.hour, p.minute, now)

    fun compute(cache: String, hour: Int, minute: Int, now: LocalDateTime): State {
        val (d, counts) = parseDetailed(cache)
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

        val todayCount = counts[today.toString()] ?: if (done) 1 else 0
        var weekTotal = 0
        for (i in 0..6) {
            weekTotal += counts[today.minusDays(i.toLong()).toString()] ?: 0
        }

        val total = if (counts.isNotEmpty()) counts.values.sum() else d.values.sum()

        return State(
            streak = n,
            done = done,
            mood = mood,
            data = d,
            minsLeft = left,
            longestStreak = best,
            totalContributions = total,
            counts = counts,
            todayCommits = todayCount,
            thisWeekCommits = weekTotal
        )
    }
}
