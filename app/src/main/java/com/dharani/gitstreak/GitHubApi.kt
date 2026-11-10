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
        val tooltipRe = Regex("""<tool-tip[^>]*for="([^"]+)"[^>]*>(.*?)</tool-tip>""", RegexOption.DOT_MATCHES_ALL)
        for (m in tooltipRe.findAll(html)) {
            val id = m.groupValues[1]
            val text = m.groupValues[2]
            val date = idToDate[id] ?: continue
            val cnt = Regex("""(\d+)\s+contribution""").find(text)?.groupValues?.get(1)?.toIntOrNull()
                ?: if (text.contains("No contribution", ignoreCase = true)) 0 else null
            if (cnt != null) {
                counts[date] = cnt
            }
        }

        // 2. Secondary fallback: match directly in tooltips with date text
        val textTooltipRe = Regex("""(\d+)\s+contribution[s]?\s+on\s+([A-Za-z]+)\s+(\d+)""")
        val currentYear = LocalDate.now().year
        val monthMap = mapOf(
            "january" to 1, "february" to 2, "march" to 3, "april" to 4,
            "may" to 5, "june" to 6, "july" to 7, "august" to 8,
            "september" to 9, "october" to 10, "november" to 11, "december" to 12
        )
        for (m in textTooltipRe.findAll(html)) {
            val cnt = m.groupValues[1].toIntOrNull() ?: continue
            val monthName = m.groupValues[2].lowercase()
            val month = monthMap[monthName] ?: continue
            val day = m.groupValues[3].toIntOrNull() ?: continue
            val dateStr = String.format("%04d-%02d-%02d", currentYear, month, day)
            if (levels.containsKey(dateStr)) {
                counts[dateStr] = cnt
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
        c.setRequestProperty("User-Agent", "GitStreak-Android")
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
        c.setRequestProperty("User-Agent", "GitStreak-Android")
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

    /** Fetches the public contribution calendar (no token). Null on any failure. */
    fun fetchPublic(user: String): CalendarResult? = try {
        val to = LocalDate.now()
        val from = to.minusDays(140)
        val name = URLEncoder.encode(user.trim(), "UTF-8")
        val ts = System.currentTimeMillis()
        val c = URL("https://github.com/users/$name/contributions?from=$from&to=$to&_nocache=$ts").openConnection() as HttpURLConnection
        c.useCaches = false
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
        c.setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
        c.setRequestProperty("Pragma", "no-cache")
        c.setRequestProperty("Expires", "0")
        c.connectTimeout = 15000
        c.readTimeout = 15000
        if (c.responseCode == 200) {
            val html = c.inputStream.bufferedReader().readText()
            parseHtmlDetailed(html, user.trim())
        } else {
            null
        }
    } catch (e: Exception) {
        null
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
