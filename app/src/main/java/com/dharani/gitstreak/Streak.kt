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

    /**
     * Persists fresh telemetry without letting a partial (< 300-day) fallback wipe out
     * prior-year history for the same user across Dec 31 -> Jan 1 boundaries.
     */
    fun mergeAndEncodeCache(
        existingCache: String,
        existingUser: String,
        targetUser: String,
        fresh: CalendarResult,
        today: LocalDate = LocalDate.now()
    ): Pair<String, Int> {
        val normExisting = existingUser.trim().lowercase()
        val normTarget = (fresh.username ?: targetUser).trim().lowercase()
        val sameUser = normExisting.isNotBlank() && normExisting == normTarget

        if (!sameUser || fresh.data.size >= 300 || existingCache.isBlank()) {
            val total = fresh.totalContributions ?: fresh.counts.values.sum()
            return encode(fresh.data, fresh.counts) to total
        }

        val (prevLevels, prevCounts) = parseDetailed(existingCache)
        val mergedLevels = HashMap(fresh.data)
        val mergedCounts = HashMap(fresh.counts)
        val minKeep = today.minusDays(371)

        for ((dateStr, lv) in prevLevels) {
            if (!mergedLevels.containsKey(dateStr)) {
                val parsedDate = try { LocalDate.parse(dateStr) } catch (e: Exception) { null }
                if (parsedDate != null && !parsedDate.isBefore(minKeep) && !parsedDate.isAfter(today)) {
                    mergedLevels[dateStr] = lv
                    mergedCounts[dateStr] = prevCounts[dateStr] ?: lv
                }
            }
        }
        val total = mergedCounts.values.sum()
        return encode(mergedLevels, mergedCounts) to total
    }

    fun compute(p: Prefs, now: LocalDateTime = LocalDateTime.now()): State =
        compute(p.cache, p.hour, p.minute, now)

    fun compute(cache: String, hour: Int, minute: Int, now: LocalDateTime): State {
        val (d, counts) = parseDetailed(cache)
        val today = now.toLocalDate()
        fun isActive(dateKey: String): Boolean = (d[dateKey] ?: 0) > 0 || (counts[dateKey] ?: 0) > 0
        val done = isActive(today.toString())
        var day = if (done) today else today.minusDays(1)
        var n = 0
        while (isActive(day.toString())) { n++; day = day.minusDays(1) }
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
            val k = dt.toString()
            if (isActive(k)) {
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
