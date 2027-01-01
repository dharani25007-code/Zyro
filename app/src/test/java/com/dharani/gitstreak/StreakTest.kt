package com.dharani.gitstreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDateTime

class StreakTest {
    private val now = LocalDateTime.of(2026, 11, 6, 18, 0) // 6:00 PM
    private fun cache(vararg days: Pair<String, Int>) = Streak.encode(mapOf(*days))

    @Test fun parsesGithubHtml() {
        val html = """<td tabindex="0" data-ix="0" data-date="2026-11-05" id="x" data-level="2" class="ContributionCalendar-day"></td>
            <td data-date="2026-11-06" data-level="0"></td><td>ignore</td>"""
        assertEquals(mapOf("2026-11-05" to 2, "2026-11-06" to 0), GitHubApi.parse(html))
        assertNull(GitHubApi.parse("<html>nothing</html>"))
    }

    @Test fun parsesExactTooltipContributionCount() {
        val html = """
            <td tabindex="0" data-ix="0" id="contribution-day-component-4-6" data-date="2026-11-06" data-level="3" role="gridcell" class="ContributionCalendar-day"></td>
            <tool-tip for="contribution-day-component-4-6">36 contributions on November 6th.</tool-tip>
        """.trimIndent()
        val res = GitHubApi.parseHtmlDetailed(html, "dharani25007-code")
        assertNotNull(res)
        assertEquals(36, res?.counts?.get("2026-11-06"))
        assertEquals(3, res?.data?.get("2026-11-06"))
    }

    @Test fun parsesGraphQLResponse() {
        val json = """
        {
          "data": {
            "user": {
              "login": "octocat",
              "contributionsCollection": {
                "contributionCalendar": {
                  "totalContributions": 1337,
                  "weeks": [
                    {
                      "contributionDays": [
                        { "date": "2026-11-04", "contributionLevel": "FIRST_QUARTILE", "contributionCount": 1 },
                        { "date": "2026-11-05", "contributionLevel": "SECOND_QUARTILE", "contributionCount": 3 },
                        { "date": "2026-11-06", "contributionLevel": "NONE", "contributionCount": 0 }
                      ]
                    }
                  ]
                }
              }
            }
          }
        }
        """.trimIndent()
        val res = GitHubApi.parseGraphQL(json)
        assertNotNull(res)
        assertEquals("octocat", res?.username)
        assertEquals(1337, res?.totalContributions)
        assertEquals(1, res?.data?.get("2026-11-04"))
        assertEquals(2, res?.data?.get("2026-11-05"))
        assertEquals(0, res?.data?.get("2026-11-06"))
        assertEquals(3, res?.counts?.get("2026-11-05"))
    }

    @Test fun streakCountsConsecutiveDaysIncludingToday() {
        val s = Streak.compute(cache("2026-11-06" to 1, "2026-11-05" to 3, "2026-11-04" to 1, "2026-11-02" to 2), 22, 0, now)
        assertEquals(3, s.streak); assertEquals(Mood.HAPPY, s.mood)
    }

    @Test fun streakSurvivesUntilDeadlineIfTodayMissing() {
        val c = cache("2026-11-05" to 1, "2026-11-04" to 1)
        assertEquals(2, Streak.compute(c, 22, 0, now).streak)
        assertEquals(Mood.OK, Streak.compute(c, 22, 0, LocalDateTime.of(2026, 11, 6, 12, 0)).mood)
        assertEquals(Mood.WORRIED, Streak.compute(c, 22, 0, LocalDateTime.of(2026, 11, 6, 20, 30)).mood)
        assertEquals(Mood.SLEEPY, Streak.compute(c, 22, 0, LocalDateTime.of(2026, 11, 6, 22, 30)).mood)
    }

    @Test fun calculatesLongestStreakAndCounts() {
        val c = Streak.encode(
            mapOf("2026-10-01" to 1, "2026-10-02" to 2, "2026-10-03" to 1, "2026-10-04" to 3, "2026-11-05" to 1, "2026-11-06" to 2),
            mapOf("2026-10-01" to 2, "2026-10-02" to 4, "2026-10-03" to 1, "2026-10-04" to 5, "2026-11-05" to 3, "2026-11-06" to 6)
        )
        val s = Streak.compute(c, 22, 0, now)
        assertEquals(2, s.streak)
        assertEquals(4, s.longestStreak)
        assertEquals(21, s.totalContributions)
        assertEquals(6, s.todayCommits)
        assertEquals(9, s.thisWeekCommits)
    }

    @Test fun brokenStreakIsZero() {
        assertEquals(0, Streak.compute(cache("2026-11-03" to 4), 22, 0, now).streak)
        assertEquals(0, Streak.compute("", 22, 0, now).streak)
    }

    @Test fun resolvesLegacyMascotFallbackSafely() {
        assertEquals("mouse", Renderer.resolveMascotId("mickey"))
        assertEquals("panda", Renderer.resolveMascotId("mrbean"))
        assertEquals("volt_lynx", Renderer.resolveMascotId("pikachu"))
        assertEquals("volt_lynx", Renderer.resolveMascotId("pika_3d"))
        assertEquals("cat", Renderer.resolveMascotId("garfield"))
        assertEquals("cat", Renderer.resolveMascotId("garfield_3d"))
        assertEquals("cat", Renderer.resolveMascotId("tom"))
        assertEquals("cat", Renderer.resolveMascotId("cat"))
        assertEquals("astro_owl", Renderer.resolveMascotId("doraemon"))
        assertEquals("penguin", Renderer.resolveMascotId("dexter"))
        assertEquals("fox_coding", Renderer.resolveMascotId("fox_coding"))
        assertEquals("fox_coding", Renderer.resolveMascotId("fox"))
        assertEquals("dragon", Renderer.resolveMascotId("dragon"))
        assertEquals("robot", Renderer.resolveMascotId("otter"))
        assertEquals("robot", Renderer.resolveMascotId("robot"))
        assertEquals("raccoon", Renderer.resolveMascotId("raccoon"))
    }

    @Test fun actionPoseHoldsCorrectMovementProperties() {
        val dancePose = Renderer.ActionPose(-14f, -9.0f, 0.94f, 1.08f, "💃 DANCE BREAK! Groove on! 🎶", -18f, "dance")
        assertEquals(-14f, dancePose.bounce, 0.001f)
        assertEquals(-9.0f, dancePose.tilt, 0.001f)
        assertEquals(-18f, dancePose.swayX, 0.001f)
        assertEquals("dance", dancePose.actionType)
        assertTrue(dancePose.bubble.contains("DANCE"))

        val singPose = Renderer.ActionPose(-36f, -8.5f, 0.90f, 1.18f, "🎶 HIGH NOTE: git push main! ♬", 0f, "sing")
        assertEquals("sing", singPose.actionType)
        assertTrue(singPose.bubble.contains("HIGH NOTE"))
    }

    @Test fun allCharactersHaveValidUniqueNonBrandedNamesAndIds() {
        val ids = Renderer.CHARACTERS.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        val names = Renderer.CHARACTERS.map { it.name }
        assertEquals("No duplicate character display names allowed", names.size, names.distinct().size)
        val bannedTerms = listOf("pikachu", "doraemon", "dexter", "mickey", "garfield", "princess", "mrbean", "tom")
        for (c in Renderer.CHARACTERS) {
            assertTrue(c.id.isNotBlank())
            assertTrue(c.name.isNotBlank())
            val lower = "${c.id} ${c.name}".lowercase()
            for (term in bannedTerms) {
                assertFalse("Unexpected branded companion term '$term' in ${c.name}", lower.contains(term))
            }
        }
    }

    @Test fun detectsUrgentWindowCorrectly() {
        // Cutoff at 22:00. Time is 20:30 (90 mins left, 0 commits today) -> Urgent!
        val c = cache("2026-11-05" to 1)
        val s = Streak.compute(c, 22, 0, LocalDateTime.of(2026, 11, 6, 20, 30))
        val isUrgent = s.minsLeft in -5..120 && !s.done
        org.junit.Assert.assertTrue(isUrgent)

        // Cutoff at 22:00. Time is 18:00 (240 mins left) -> Not yet urgent
        val sEarly = Streak.compute(c, 22, 0, LocalDateTime.of(2026, 11, 6, 18, 0))
        val isEarlyUrgent = sEarly.minsLeft in -5..120 && !sEarly.done
        org.junit.Assert.assertFalse(isEarlyUrgent)

        // Committed today -> Never urgent
        val sDone = Streak.compute(cache("2026-11-06" to 1), 22, 0, LocalDateTime.of(2026, 11, 6, 20, 30))
        val isDoneUrgent = sDone.minsLeft in -5..120 && !sDone.done
        org.junit.Assert.assertFalse(isDoneUrgent)
    }

    @Test fun tokenCryptoEncryptsAndDecryptsWithAesGcmRoundTrip() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val key = keyGen.generateKey()
        val wrongKey = keyGen.generateKey()

        val secretToken = "ghp_readUserOnlySecretToken987654"
        val encrypted = TokenCrypto.encryptWithKey(secretToken, key)
        assertTrue(TokenCrypto.isEncryptedFormat(encrypted))
        assertFalse(encrypted.contains(secretToken))
        assertEquals(secretToken, TokenCrypto.decryptWithKey(encrypted, key))

        // Tampered or wrong key never recovers plaintext
        assertNull(
            try {
                TokenCrypto.decryptWithKey(encrypted, wrongKey)
            } catch (e: Exception) {
                null
            }
        )
        assertNull(TokenCrypto.decryptWithKey("plain_legacy_token", key))
    }

    @Test fun notificationBadgeSumsMultipleMultiMessageChatsAndHandlesGroupSummary() {
        val ledger = UnseenBadgeLedger()

        // Two separate WhatsApp chats with 5 and 3 messages must sum to 8 (not max=5)
        val twoChatsNoSummary = listOf(
            NotifSummaryEntry("com.whatsapp", number = 0, isOngoing = false, isGroupSummary = false, extraHintCount = 5, key = "chat_alice"),
            NotifSummaryEntry("com.whatsapp", number = 0, isOngoing = false, isGroupSummary = false, extraHintCount = 3, key = "chat_bob")
        )
        ledger.syncActiveSnapshot(twoChatsNoSummary)
        assertEquals(8, ledger.snapshotCounts()["com.whatsapp"])

        // When Android also attaches a group summary (number=0 or summary total=8), count stays 8 (not 5 or 16)
        val twoChatsWithSummaryZero = twoChatsNoSummary + NotifSummaryEntry(
            "com.whatsapp", number = 0, isOngoing = false, isGroupSummary = true, extraHintCount = 0, key = "wa_summary"
        )
        ledger.syncActiveSnapshot(twoChatsWithSummaryZero)
        assertEquals(8, ledger.snapshotCounts()["com.whatsapp"])

        val twoChatsWithSummaryEight = twoChatsNoSummary + NotifSummaryEntry(
            "com.whatsapp", number = 0, isOngoing = false, isGroupSummary = true, extraHintCount = 8, key = "wa_summary"
        )
        ledger.syncActiveSnapshot(twoChatsWithSummaryEight)
        assertEquals(8, ledger.snapshotCounts()["com.whatsapp"])

        // Dismissing Bob's 3-message chat leaves Alice's 5 messages
        ledger.onRemoved(
            "com.whatsapp",
            "chat_bob",
            android.service.notification.NotificationListenerService.REASON_CANCEL,
            listOf(twoChatsNoSummary.first())
        )
        assertEquals(5, ledger.snapshotCounts()["com.whatsapp"])

        // An app stamping package-wide globalBadgeHint=10 on multiple alerts must show 10 (not 20)
        val repeatedGlobalTotal = listOf(
            NotifSummaryEntry("com.google.android.gm", number = 0, isOngoing = false, isGroupSummary = false, globalBadgeHint = 10, key = "mail_1"),
            NotifSummaryEntry("com.google.android.gm", number = 0, isOngoing = false, isGroupSummary = false, globalBadgeHint = 10, key = "mail_2")
        )
        ledger.syncActiveSnapshot(repeatedGlobalTotal)
        assertEquals(10, ledger.snapshotCounts()["com.google.android.gm"])
    }

    @Test fun quickDialSlotsSupportUpTo24AppsAndConcentricRings() {
        assertEquals(16, Prefs.DEFAULT_QUICK_DIAL_COUNT)
        assertEquals(24, Prefs.MAX_QUICK_DIAL_COUNT)
        val defaultKeys = (0 until Prefs.MAX_QUICK_DIAL_COUNT).map { Prefs.defaultSlotKey(it) }
        assertEquals(24, defaultKeys.size)
        assertEquals(24, defaultKeys.distinct().size)
        org.junit.Assert.assertFalse(defaultKeys.contains("settings"))

        assertEquals(listOf(6), QuickDialHelper.computeRingDistribution(6))
        assertEquals(listOf(10), QuickDialHelper.computeRingDistribution(10))
        assertEquals(listOf(6, 10), QuickDialHelper.computeRingDistribution(16))
        assertEquals(listOf(8, 16), QuickDialHelper.computeRingDistribution(24))
    }

    @Test fun notificationBadgeCountsAggregateUnreadAndIgnoreOngoing() {
        val entries = listOf(
            NotifSummaryEntry("com.snapchat.android", number = 111, isOngoing = false, isGroupSummary = true),
            NotifSummaryEntry("com.snapchat.android", number = 0, isOngoing = false, isGroupSummary = false),
            NotifSummaryEntry("com.whatsapp", number = 0, isOngoing = false, isGroupSummary = false),
            NotifSummaryEntry("com.whatsapp", number = 0, isOngoing = false, isGroupSummary = false),
            NotifSummaryEntry("com.whatsapp", number = 0, isOngoing = false, isGroupSummary = true),
            NotifSummaryEntry("com.instagram.android", number = 0, isOngoing = false, isGroupSummary = false),
            NotifSummaryEntry("com.spotify.music", number = 0, isOngoing = true, isGroupSummary = false)
        )
        val counts = MediaListenerService.computeBadgeCounts(entries)
        assertEquals(111, counts["com.snapchat.android"])
        assertEquals(2, counts["com.whatsapp"])
        assertEquals(1, counts["com.instagram.android"])
        org.junit.Assert.assertFalse(counts.containsKey("com.spotify.music"))
    }

    @Test fun notificationBadgeExtracts111FromSummaryTextWhenNumberIsZero() {
        val parsed = MediaListenerService.parseExplicitCountFromTexts("Snapchat", "111 new snaps")
        assertEquals(111, parsed)

        val entries = listOf(
            NotifSummaryEntry(
                packageName = "com.snapchat.android",
                number = 0,
                isOngoing = false,
                isGroupSummary = false,
                extraHintCount = parsed
            )
        )
        val counts = MediaListenerService.computeBadgeCounts(entries)
        assertEquals(111, counts["com.snapchat.android"])
    }

    @Test fun liveNotificationTabSyncShowsArrivalsAndClearsOnDismissOrRead() {
        val ledger = UnseenBadgeLedger()

        // 1. 113 Snapchat alerts and 4 Instagram alerts arrive in the notification tab
        val snapEntries = (1..113).map { i ->
            NotifSummaryEntry("com.snapchat.android", 0, false, false, key = "snap_$i")
        }
        val igEntries = (1..4).map { i ->
            NotifSummaryEntry("com.instagram.android", 0, false, false, key = "ig_$i")
        }
        val combined = snapEntries + igEntries

        // Syncing repeatedly (e.g., across process restarts / rebinds) NEVER inflates 113 -> 190
        repeat(5) {
            ledger.syncActiveSnapshot(combined)
        }
        assertEquals(113, ledger.snapshotCounts()["com.snapchat.android"])
        assertEquals(4, ledger.snapshotCounts()["com.instagram.android"])

        // 2. Partial swipe clears 1 Instagram alert -> remaining 3 still stay indicated
        ledger.onRemoved(
            "com.instagram.android",
            "ig_1",
            android.service.notification.NotificationListenerService.REASON_CANCEL,
            snapEntries + igEntries.drop(1)
        )
        assertEquals(113, ledger.snapshotCounts()["com.snapchat.android"])
        assertEquals(3, ledger.snapshotCounts()["com.instagram.android"])

        // 3. User opens app to read messages (REASON_APP_CANCEL_ALL) or clears notification tab (REASON_CANCEL_ALL)
        // -> indicator clears immediately back to 0 (not banked!)
        ledger.onRemoved(
            "com.snapchat.android",
            "snap_1",
            android.service.notification.NotificationListenerService.REASON_CANCEL_ALL,
            emptyList()
        )
        org.junit.Assert.assertFalse(ledger.snapshotCounts().containsKey("com.snapchat.android"))
        org.junit.Assert.assertFalse(ledger.snapshotCounts().containsKey("com.instagram.android"))

        // 4. 205 new alerts arrive (200+ count preserved) and clicking/seeing the messages clears cleanly
        val over200 = (1..205).map { i ->
            NotifSummaryEntry("com.snapchat.android", 0, false, false, key = "snap_new_$i")
        }
        ledger.syncActiveSnapshot(over200)
        assertEquals(205, ledger.snapshotCounts()["com.snapchat.android"])

        // When opening the conversation clears the notifications from shade -> indicator clears to 0
        ledger.onRemoved(
            "com.snapchat.android",
            "snap_new_1",
            android.service.notification.NotificationListenerService.REASON_CLICK,
            emptyList()
        )
        org.junit.Assert.assertFalse(ledger.snapshotCounts().containsKey("com.snapchat.android"))

        // If another unread alert remains in the notification tab, remaining shade count stays indicated
        ledger.syncActiveSnapshot(igEntries)
        ledger.onRemoved(
            "com.instagram.android",
            "ig_1",
            android.service.notification.NotificationListenerService.REASON_CLICK,
            listOf(igEntries.last())
        )
        assertEquals(1, ledger.snapshotCounts()["com.instagram.android"])

        // 5. Even if an old key was ignored via long-press clear, a new post with that key re-indicates immediately
        ledger.syncActiveSnapshot(igEntries)
        ledger.clearPackage("com.instagram.android")
        org.junit.Assert.assertFalse(ledger.snapshotCounts().containsKey("com.instagram.android"))
        ledger.onPostedKey("com.instagram.android", "ig_1")
        ledger.syncActiveSnapshot(listOf(igEntries.first()))
        assertEquals(1, ledger.snapshotCounts()["com.instagram.android"])
    }

    @Test fun rotatableWheelMathHandlesWraparoundAndUprightCoordinates() {
        // Crossing -PI / +PI boundary (left edge of wheel) yields minimal signed step, never 350deg jump
        val cwJump = QuickDialHelper.normalizeAngleDeltaRad(-3.0 - 3.0)
        assertTrue(cwJump > 0.0 && cwJump < 0.35)

        val ccwJump = QuickDialHelper.normalizeAngleDeltaRad(3.0 - (-3.0))
        assertTrue(ccwJump < 0.0 && ccwJump > -0.35)

        assertEquals(0f, QuickDialHelper.normalizeRotationDeg(360f), 0.001f)
        assertEquals(350f, QuickDialHelper.normalizeRotationDeg(-10f), 0.001f)
        assertEquals(45f, QuickDialHelper.normalizeRotationDeg(405f), 0.001f)

        // Top slot (-PI/2) rotated clockwise +90deg moves cleanly to right (radius, 0)
        val (rx, ry) = QuickDialHelper.computeRotatedOffset(100f, -Math.PI / 2.0, 90f)
        assertEquals(100f, rx, 0.01f)
        assertEquals(0f, ry, 0.01f)

        // Rotated +180deg moves cleanly to bottom (0, radius)
        val (bx, by) = QuickDialHelper.computeRotatedOffset(100f, -Math.PI / 2.0, 180f)
        assertEquals(0f, bx, 0.01f)
        assertEquals(100f, by, 0.01f)
    }

    @Test fun uiScalingNormalizesExtremeFontScaleAcrossPhoneWidths() {
        // Standard and wide phones (390dp..420dp width, 1.0x font scale) remain exact 1.0x
        assertEquals(1.0f, UiScaling.computeNormalizedFontScale(1.0f, 390), 0.01f)
        assertEquals(1.0f, UiScaling.computeNormalizedFontScale(1.0f, 412), 0.01f)

        // Friend's zoomed/large-font phone (340dp width, 1.4x accessibility font scale) stays compact
        val largeFontSmallPhone = UiScaling.computeNormalizedFontScale(1.4f, 340)
        assertTrue(largeFontSmallPhone in 0.85f..0.96f)

        // Huge accessibility scale (2.0x) on narrow 320dp screen is tightly bounded so buttons never clip
        val extremePhone = UiScaling.computeNormalizedFontScale(2.0f, 320)
        assertTrue(extremePhone in 0.80f..0.92f)

        // Invalid/zero system inputs degrade gracefully
        assertEquals(1.0f, UiScaling.computeNormalizedFontScale(0f, 0), 0.01f)
    }

    @Test fun parsesCrossYearTooltipDatesUsingCalendarYears() {
        val html = """
            <td tabindex="0" id="day-dec-31" data-date="2026-12-31" data-level="1" role="gridcell" class="ContributionCalendar-day"></td>
            <tool-tip for="day-dec-31">12 contributions on December 31st.</tool-tip>
            <td tabindex="0" data-date="2026-12-30" data-level="1" role="gridcell" class="ContributionCalendar-day"></td>
            <tool-tip>9 contributions on December 30th.</tool-tip>
            <td tabindex="0" data-date="2027-01-01" data-level="2" role="gridcell" class="ContributionCalendar-day"></td>
            <tool-tip>5 contributions on January 1st.</tool-tip>
        """.trimIndent()
        val res = GitHubApi.parseHtmlDetailed(html, "dharani25007-code")
        assertNotNull(res)
        assertEquals(12, res?.counts?.get("2026-12-31"))
        assertEquals(9, res?.counts?.get("2026-12-30"))
        assertEquals(5, res?.counts?.get("2027-01-01"))
    }

    @Test fun buildsRollingAndSameYearPublicUrlsWithoutCrossYearRange() {
        val rollingUrl = GitHubApi.buildPublicRollingUrl("dharani25007-code", 123456L)
        assertTrue(rollingUrl.startsWith("https://github.com/users/dharani25007-code/contributions?"))
        assertFalse(rollingUrl.contains("from="))
        assertFalse(rollingUrl.contains("to="))

        val jan1 = java.time.LocalDate.of(2027, 1, 1)
        val sameYearUrl = GitHubApi.buildPublicYearUrl("dharani25007-code", 2027, jan1, 123456L)
        assertTrue(sameYearUrl.contains("from=2027-01-01"))
        assertTrue(sameYearUrl.contains("to=2027-01-01"))

        val clampedYearUrl = GitHubApi.buildPublicYearUrl("dharani25007-code", 2026, jan1, 123456L)
        assertTrue(clampedYearUrl.contains("from=2026-01-01"))
        assertTrue(clampedYearUrl.contains("to=2026-12-31"))
    }

    @Test fun mergesRollingCalendarWithNewYearOverlayKeepingPreviousYearAndStreak() {
        val rollingHtml = """
            <td id="d30" data-date="2026-12-30" data-level="1" class="ContributionCalendar-day"></td>
            <tool-tip for="d30">9 contributions on December 30th.</tool-tip>
            <td id="d31" data-date="2026-12-31" data-level="1" class="ContributionCalendar-day"></td>
            <tool-tip for="d31">12 contributions on December 31st.</tool-tip>
        """.trimIndent()
        val overlayHtml = """
            <td id="j01" data-date="2027-01-01" data-level="2" class="ContributionCalendar-day"></td>
            <tool-tip for="j01">4 contributions on January 1st.</tool-tip>
            <td id="j02" data-date="2027-01-02" data-level="1" class="ContributionCalendar-day"></td>
            <tool-tip for="j02">1 contribution on January 2nd.</tool-tip>
        """.trimIndent()

        val rolling = GitHubApi.parseHtmlDetailed(rollingHtml, "dharani25007-code")
        val overlay = GitHubApi.parseHtmlDetailed(overlayHtml, "dharani25007-code")
        val jan1 = java.time.LocalDate.of(2027, 1, 1)
        val merged = GitHubApi.mergeCalendarResults(rolling, overlay, jan1)
        assertNotNull(merged)
        assertEquals(9, merged?.counts?.get("2026-12-30"))
        assertEquals(12, merged?.counts?.get("2026-12-31"))
        assertEquals(4, merged?.counts?.get("2027-01-01"))
        assertFalse(merged?.data?.containsKey("2027-01-02") == true)
        assertEquals(25, merged?.totalContributions)

        // Streak on Jan 1 at 00:51 before any Jan 1 commits still preserves Dec 30-31 streak
        val rollingCache = Streak.encode(rolling!!.data, rolling.counts)
        val stateBeforeCommit = Streak.compute(rollingCache, 22, 0, LocalDateTime.of(2027, 1, 1, 0, 51))
        assertEquals(0, stateBeforeCommit.todayCommits)
        assertEquals(2, stateBeforeCommit.streak)
        assertEquals(21, stateBeforeCommit.totalContributions)
        assertEquals(Mood.OK, stateBeforeCommit.mood)

        // Merged Jan 1 overlay advances the cross-year streak to 3 days
        val mergedCache = Streak.encode(merged!!.data, merged.counts)
        val stateAfterCommit = Streak.compute(mergedCache, 22, 0, LocalDateTime.of(2027, 1, 1, 1, 15))
        assertEquals(4, stateAfterCommit.todayCommits)
        assertEquals(3, stateAfterCommit.streak)
        assertEquals(25, stateAfterCommit.totalContributions)
        assertEquals(Mood.HAPPY, stateAfterCommit.mood)
    }

    @Test fun idLinkedTooltipsPreventDuplicateOverlappingYearClobbering() {
        // GitHub's 370-day rolling page overlaps Dec 28..Jan 2 across two calendar years
        val html = """
            <td id="jan-2026" data-date="2026-01-01" data-level="3" class="ContributionCalendar-day"></td>
            <tool-tip for="jan-2026">17 contributions on January 1st.</tool-tip>
            <td id="dec-2026" data-date="2026-12-31" data-level="2" class="ContributionCalendar-day"></td>
            <tool-tip for="dec-2026">12 contributions on December 31st.</tool-tip>
            <td id="jan-2027" data-date="2027-01-01" data-level="1" class="ContributionCalendar-day"></td>
            <tool-tip for="jan-2027">2 contributions on January 1st.</tool-tip>
        """.trimIndent()

        val res = GitHubApi.parseHtmlDetailed(html, "dharani25007-code")
        assertNotNull(res)
        assertEquals(17, res?.counts?.get("2026-01-01"))
        assertEquals(12, res?.counts?.get("2026-12-31"))
        assertEquals(2, res?.counts?.get("2027-01-01"))
    }

    @Test fun mergeAndEncodeCachePreservesPriorYearOnPartialFallbackAndResetsOnUserChange() {
        val existing = Streak.encode(
            mapOf("2026-12-30" to 1, "2026-12-31" to 2),
            mapOf("2026-12-30" to 9, "2026-12-31" to 12)
        )
        val partialJan1 = CalendarResult(
            data = mapOf("2027-01-01" to 1),
            totalContributions = 2,
            username = "dharani25007-code",
            counts = mapOf("2027-01-01" to 2)
        )
        val jan1 = java.time.LocalDate.of(2027, 1, 1)

        // Same user with partial (<300 day) response preserves 2026 streak history
        val (mergedSameUser, totalSameUser) = Streak.mergeAndEncodeCache(
            existingCache = existing,
            existingUser = "Dharani25007-Code",
            targetUser = "dharani25007-code",
            fresh = partialJan1,
            today = jan1
        )
        assertEquals(23, totalSameUser)
        val stSame = Streak.compute(mergedSameUser, 22, 0, LocalDateTime.of(2027, 1, 1, 8, 30))
        assertEquals(3, stSame.streak)
        assertEquals(2, stSame.todayCommits)

        // Switching username discards previous account's cached days cleanly
        val (switchedCache, switchedTotal) = Streak.mergeAndEncodeCache(
            existingCache = existing,
            existingUser = "otheruser",
            targetUser = "dharani25007-code",
            fresh = partialJan1,
            today = jan1
        )
        assertEquals(2, switchedTotal)
        val stSwitched = Streak.compute(switchedCache, 22, 0, LocalDateTime.of(2027, 1, 1, 8, 30))
        assertEquals(1, stSwitched.streak)
    }

    @Test fun streakHandlesLeapYearAndNextYearBoundaryRollover() {
        val leapCache = Streak.encode(
            mapOf("2027-12-31" to 1, "2028-01-01" to 1, "2028-02-28" to 1, "2028-02-29" to 2, "2028-03-01" to 1),
            mapOf("2027-12-31" to 5, "2028-01-01" to 3, "2028-02-28" to 4, "2028-02-29" to 7, "2028-03-01" to 2)
        )
        val newYearState = Streak.compute(leapCache, 22, 0, LocalDateTime.of(2028, 1, 1, 9, 0))
        assertEquals(2, newYearState.streak)
        assertEquals(3, newYearState.todayCommits)

        val leapState = Streak.compute(leapCache, 22, 0, LocalDateTime.of(2028, 3, 1, 9, 0))
        assertEquals(3, leapState.streak)
        assertEquals(13, leapState.thisWeekCommits)
    }

    @Test fun computeNodeWrapperBoundsForUnclippedBadges() {
        val (w, h) = QuickDialHelper.computeNodeWrapperBoundsPx(126, 18, 15)
        assertEquals(162, w)
        assertEquals(141, h)
        assertTrue(w >= 126 + 36)
        assertTrue(h >= 126 + 15)

        val (minW, minH) = QuickDialHelper.computeNodeWrapperBoundsPx(0, -5, -2)
        assertEquals(1, minW)
        assertEquals(1, minH)
    }
}
