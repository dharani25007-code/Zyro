package com.dharani.gitstreak

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

data class CalendarResult(
    val data: Map<String, Int>,
    val totalContributions: Int? = null,
    val username: String? = null
)

object GitHubApi {
    private val dateRe = Regex("data-date=\"([0-9-]+)\"")
    private val levelRe = Regex("data-level=\"(\\d)\"")

    /** Parses GitHub's contribution calendar HTML into date -> level (0..4). Null if nothing found. */
    fun parse(html: String): Map<String, Int>? {
        val out = HashMap<String, Int>()
        for (tag in Regex("<td[^>]*>").findAll(html)) {
            val t = tag.value
            val d = dateRe.find(t)?.groupValues?.get(1) ?: continue
            out[d] = levelRe.find(t)?.groupValues?.get(1)?.toInt() ?: 0
        }
        return if (out.isEmpty()) null else out
    }

    /** Parses GitHub GraphQL API JSON response into CalendarResult. */
    fun parseGraphQL(json: String): CalendarResult? {
        if (!json.contains("contributionCalendar")) return null
        val out = HashMap<String, Int>()

        // Match date and level within contributionDays objects
        val pattern1 = Regex("""\{[^{}]*"date"\s*:\s*"([0-9-]+)"[^{}]*"contributionLevel"\s*:\s*"([A-Z_]+)"[^{}]*\}""")
        for (m in pattern1.findAll(json)) {
            val date = m.groupValues[1]
            val level = levelFromName(m.groupValues[2])
            out[date] = level
        }

        if (out.isEmpty()) {
            val pattern2 = Regex("""\{[^{}]*"contributionLevel"\s*:\s*"([A-Z_]+)"[^{}]*"date"\s*:\s*"([0-9-]+)"[^{}]*\}""")
            for (m in pattern2.findAll(json)) {
                val level = levelFromName(m.groupValues[1])
                val date = m.groupValues[2]
                out[date] = level
            }
        }

        val totalRe = Regex(""""totalContributions"\s*:\s*(\d+)""")
        val total = totalRe.find(json)?.groupValues?.get(1)?.toIntOrNull()

        val loginRe = Regex(""""login"\s*:\s*"([^"]+)"""")
        val login = loginRe.find(json)?.groupValues?.get(1)

        return if (out.isEmpty()) null else CalendarResult(out, total, login)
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
        c.setRequestProperty("User-Agent", "GitStreak-Android")
        c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        c.setRequestProperty("Content-Type", "application/json")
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
        val c = URL("https://github.com/users/$name/contributions?from=$from&to=$to").openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        c.connectTimeout = 15000
        c.readTimeout = 15000
        if (c.responseCode == 200) {
            val html = c.inputStream.bufferedReader().readText()
            val map = parse(html)
            if (map != null) CalendarResult(map, username = user.trim()) else null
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
