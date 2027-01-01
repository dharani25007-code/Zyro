package com.dharani.gitstreak

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

data class CalendarResult(
    val data: Map<String, Int>,
    val totalContributions: Int? = null,
    val username: String? = null,
    val counts: Map<String, Int> = emptyMap()
)

object GitHubApi {
    private val dateRe = Regex("""data-date="([0-9-]+)"""")
    private val levelRe = Regex("""data-level="(\d)"""")
    private val idRe = Regex("""id="([^"]+)"""")

    /** Parses GitHub's contribution calendar HTML into date -> level (0..4). Null if nothing found. */
    fun parse(html: String): Map<String, Int>? {
        val out = HashMap<String, Int>()
        for (tag in Regex("""<td[^>]*>""").findAll(html)) {
            val t = tag.value
            val d = dateRe.find(t)?.groupValues?.get(1) ?: continue
            out[d] = levelRe.find(t)?.groupValues?.get(1)?.toInt() ?: 0
        }
        return if (out.isEmpty()) null else out
    }

    /** Parses GitHub's HTML calendar and extracts both level and exact counts from tooltips. */
    fun parseHtmlDetailed(html: String, username: String): CalendarResult? {
        val levels = HashMap<String, Int>()
        val counts = HashMap<String, Int>()
        val idToDate = HashMap<String, String>()

        for (tag in Regex("""<td[^>]*>""").findAll(html)) {
            val t = tag.value
            val d = dateRe.find(t)?.groupValues?.get(1) ?: continue
            val lv = levelRe.find(t)?.groupValues?.get(1)?.toInt() ?: 0
            levels[d] = lv
            counts[d] = lv // default fallback

            val id = idRe.find(t)?.groupValues?.get(1)
            if (id != null) {
                idToDate[id] = d
            }
        }

        if (levels.isEmpty()) return null

        // 1. Extract exact counts from <tool-tip for="id">X contributions...</tool-tip>
        val matchedById = HashSet<String>()
        val tooltipRe = Regex("""<tool-tip[^>]*for="([^"]+)"[^>]*>(.*?)</tool-tip>""", RegexOption.DOT_MATCHES_ALL)
        val fallbackHtml = tooltipRe.replace(html) { m ->
            val id = m.groupValues[1]
            val text = m.groupValues[2]
            val date = idToDate[id] ?: return@replace m.value
            val rawCount = Regex("""([\d,]+)\s+contribution""").find(text)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
            val cnt = rawCount ?: if (text.contains("No contribution", ignoreCase = true)) 0 else null
            if (cnt != null) {
                counts[date] = cnt
                if (cnt > 0 && (levels[date] ?: 0) == 0) {
                    levels[date] = 1
                }
                matchedById.add(date)
                ""
            } else {
                m.value
            }
        }

        // 2. Secondary fallback: match unlinked tooltips with date text across actual calendar years
        val textTooltipRe = Regex("""([\d,]+)\s+contribution[s]?\s+on\s+([A-Za-z]+)\s+(\d+)""")
        val calendarYears = levels.keys
            .mapNotNull { it.take(4).toIntOrNull() }
            .distinct()
            .sortedDescending()
            .ifEmpty { listOf(LocalDate.now().year) }
        val monthMap = mapOf(
            "january" to 1, "february" to 2, "march" to 3, "april" to 4,
            "may" to 5, "june" to 6, "july" to 7, "august" to 8,
            "september" to 9, "october" to 10, "november" to 11, "december" to 12
        )
        for (m in textTooltipRe.findAll(fallbackHtml)) {
            val cnt = m.groupValues[1].replace(",", "").toIntOrNull() ?: continue
            val monthName = m.groupValues[2].lowercase()
            val month = monthMap[monthName] ?: continue
            val day = m.groupValues[3].toIntOrNull() ?: continue
            val matchedDate = calendarYears
                .map { yr -> String.format("%04d-%02d-%02d", yr, month, day) }
                .firstOrNull { levels.containsKey(it) && !matchedById.contains(it) }
                ?: continue
            counts[matchedDate] = cnt
            if (cnt > 0 && (levels[matchedDate] ?: 0) == 0) {
                levels[matchedDate] = 1
            }
        }

        val total = counts.values.sum()
        return CalendarResult(levels, totalContributions = total, username = username, counts = counts)
    }

    /** Parses GitHub GraphQL API JSON response into CalendarResult with exact daily commit counts. */
    fun parseGraphQL(json: String): CalendarResult? {
        if (!json.contains("contributionCalendar")) return null
        val levels = HashMap<String, Int>()
        val counts = HashMap<String, Int>()

        val blockPattern = Regex("""\{[^{}]*"date"\s*:\s*"([0-9-]+)"[^{}]*\}""")
        for (m in blockPattern.findAll(json)) {
            val block = m.value
            val date = m.groupValues[1]
            val levelStr = Regex(""""contributionLevel"\s*:\s*"([A-Z_]+)"""").find(block)?.groupValues?.get(1) ?: "NONE"
            val count = Regex(""""contributionCount"\s*:\s*(\d+)""").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val lv = levelFromName(levelStr)
            levels[date] = lv
            counts[date] = count
        }

        val totalRe = Regex(""""totalContributions"\s*:\s*(\d+)""")
        val total = totalRe.find(json)?.groupValues?.get(1)?.toIntOrNull()

        val loginRe = Regex(""""login"\s*:\s*"([^"]+)"""")
        val login = loginRe.find(json)?.groupValues?.get(1)

        return if (levels.isEmpty()) null else CalendarResult(levels, total, login, counts)
    }

    private fun levelFromName(name: String): Int = when (name.uppercase()) {
        "NONE" -> 0
        "FIRST_QUARTILE" -> 1
        "SECOND_QUARTILE" -> 2
        "THIRD_QUARTILE" -> 3
        "FOURTH_QUARTILE" -> 4
        else -> 0
    }

    /** Verifies a Personal Access Token via REST API. Returns Pair(username, avatarUrl) on success. */
    fun verifyToken(token: String): Pair<String, String>? = try {
        val c = URL("https://api.github.com/user").openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "Zyro-Android")
        c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 15000
        c.readTimeout = 15000
        if (c.responseCode == 200) {
            val resp = c.inputStream.bufferedReader().readText()
            val login = Regex(""""login"\s*:\s*"([^"]+)"""").find(resp)?.groupValues?.get(1) ?: ""
            val avatar = Regex(""""avatar_url"\s*:\s*"([^"]+)"""").find(resp)?.groupValues?.get(1) ?: ""
            if (login.isNotBlank()) Pair(login, avatar) else null
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    /** Fetches contributions using official GitHub GraphQL API with Personal Access Token (supports private commits). */
    fun fetchWithToken(token: String, username: String? = null): CalendarResult? = try {
        val c = URL("https://api.github.com/graphql").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.useCaches = false
        c.setRequestProperty("User-Agent", "Zyro-Android")
        c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
        c.setRequestProperty("Pragma", "no-cache")
        c.connectTimeout = 15000
        c.readTimeout = 15000

        val cleanUser = username?.trim().orEmpty()
        val jsonPayload = if (cleanUser.isNotBlank()) {
            val q = "query(\$u: String!) { user(login: \$u) { login contributionsCollection { contributionCalendar { totalContributions weeks { contributionDays { date contributionLevel contributionCount } } } } } }"
            """{"query":"$q","variables":{"u":"$cleanUser"}}"""
        } else {
            val q = "query { viewer { login contributionsCollection { contributionCalendar { totalContributions weeks { contributionDays { date contributionLevel contributionCount } } } } } }"
            """{"query":"$q"}"""
        }

        OutputStreamWriter(c.outputStream).use { it.write(jsonPayload); it.flush() }
        if (c.responseCode == 200) {
            val resp = c.inputStream.bufferedReader().readText()
            parseGraphQL(resp)
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    internal fun buildPublicRollingUrl(user: String, nocacheTs: Long = System.currentTimeMillis()): String {
        val name = URLEncoder.encode(user.trim(), "UTF-8")
        return "https://github.com/users/$name/contributions?_nocache=$nocacheTs"
    }

    internal fun buildPublicYearUrl(user: String, year: Int, to: LocalDate, nocacheTs: Long = System.currentTimeMillis()): String {
        val name = URLEncoder.encode(user.trim(), "UTF-8")
        val from = LocalDate.of(year, 1, 1)
        val cappedTo = if (to.year == year) to else LocalDate.of(year, 12, 31)
        return "https://github.com/users/$name/contributions?from=$from&to=$cappedTo&_nocache=$nocacheTs"
    }

    internal fun mergeCalendarResults(primary: CalendarResult?, overlay: CalendarResult?, maxDate: LocalDate): CalendarResult? {
        if (primary == null) return overlay
        if (overlay == null) return primary
        val mergedLevels = HashMap(primary.data)
        val mergedCounts = HashMap(primary.counts)
        val cutoff = maxDate.toString()
        for ((date, lv) in overlay.data) {
            if (date <= cutoff) {
                val curLv = mergedLevels[date] ?: 0
                if (!mergedLevels.containsKey(date) || lv > curLv) {
                    mergedLevels[date] = lv
                }
            }
        }
        for ((date, cnt) in overlay.counts) {
            if (date <= cutoff) {
                val curCnt = mergedCounts[date] ?: 0
                if (!mergedCounts.containsKey(date) || cnt > curCnt) {
                    mergedCounts[date] = cnt
                }
            }
        }
        return CalendarResult(
            data = mergedLevels,
            totalContributions = mergedCounts.values.sum(),
            username = primary.username ?: overlay.username,
            counts = mergedCounts
        )
    }

    private fun fetchPublicHtmlResult(urlStr: String, username: String): CalendarResult? = try {
        val c = URL(urlStr).openConnection() as HttpURLConnection
        c.useCaches = false
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml")
        c.setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
        c.setRequestProperty("Pragma", "no-cache")
        c.setRequestProperty("Expires", "0")
        c.connectTimeout = 15000
        c.readTimeout = 15000
        if (c.responseCode == 200) {
            val html = c.inputStream.bufferedReader().readText()
            parseHtmlDetailed(html, username)
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Fetches the public contribution calendar without cross-year `?from=...&to=...` truncation.
     * On Jan 1 in east-of-UTC timezones where GitHub's rolling graph ends on Dec 31 UTC, also
     * merges the new year's same-year slice up to [today]. If the rolling endpoint fails, falls
     * back to merging both [today.year - 1] and [today.year] so prior-year streaks are preserved.
     */
    fun fetchPublic(user: String, today: LocalDate = LocalDate.now()): CalendarResult? {
        val cleanUser = user.trim()
        if (cleanUser.isBlank()) return null
        val ts = System.currentTimeMillis()
        val rolling = fetchPublicHtmlResult(buildPublicRollingUrl(cleanUser, ts), cleanUser)
        if (rolling != null && rolling.data.size >= 300 && rolling.data.containsKey(today.toString())) {
            return rolling
        }
        val currentYearRes = fetchPublicHtmlResult(buildPublicYearUrl(cleanUser, today.year, today, ts), cleanUser)
        if (rolling != null && rolling.data.size >= 300) {
            return mergeCalendarResults(rolling, currentYearRes, today)
        }

        // Rolling failed or returned an incomplete grid: fetch prior year too so cross-year streaks stay intact
        val prevYearRes = fetchPublicHtmlResult(buildPublicYearUrl(cleanUser, today.year - 1, today, ts), cleanUser)
        val combinedYears = mergeCalendarResults(prevYearRes, currentYearRes, today)
        return if (rolling != null) {
            mergeCalendarResults(rolling, combinedYears, today) ?: rolling
        } else {
            combinedYears
        }
    }

    /** Combined fetch: tries token GraphQL first if token present, falls back to public scraper. */
    fun fetch(user: String, token: String? = null): Map<String, Int>? {
        if (!token.isNullOrBlank()) {
            val res = fetchWithToken(token, user.ifBlank { null })
            if (res != null) return res.data
        }
        return if (user.isNotBlank()) fetchPublic(user)?.data else null
    }
}
