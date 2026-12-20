package com.nextdesk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class UpdateCheckTest {
    private val json = """{"tag_name":"v1.10.0-29712345","published_at":"2026-12-20T17:00:00Z",
      "body":"- Update dentro do app\nversionCode: 29712345",
      "assets":[{"name":"NextDesk.apk","size":15000000,"browser_download_url":"https://github.com/x/y/releases/download/t/NextDesk.apk"}]}"""

    @Test fun parsesTagAndAssets() {
        val r = UpdateCheck.parseRelease(json)!!
        assertEquals("1.10.0", r.versionName)
        assertEquals(29712345L, r.versionCode)
        assertEquals(15000000L, r.apkSize)
        assertEquals("- Update dentro do app", r.notes)
        assertTrue(r.publishedAt > 0)
    }

    @Test fun tagWithHyphenInName() { assertEquals("1.0-beta" to 5L, UpdateCheck.parseTag("v1.0-beta-5")) }
    @Test fun badTag() { assertNull(UpdateCheck.parseTag("build-abc")) }
    @Test fun invalidJson() { assertNull(UpdateCheck.parseRelease("<html>")) }

    @Test fun newerOnlyWhenCodeGreaterAndApkPresent() {
        val r = UpdateCheck.parseRelease(json)!!
        assertTrue(UpdateCheck.isNewer(r, 29712344L))
        assertFalse(UpdateCheck.isNewer(r, 29712345L))
        assertFalse(UpdateCheck.isNewer(r.copy(apkUrl = null), 1L))
    }

    @Test fun badgeRespectsIgnored() {
        assertTrue(UpdateCheck.shouldBadge(10, 5, 0))
        assertFalse(UpdateCheck.shouldBadge(10, 5, 10))
        assertTrue(UpdateCheck.shouldBadge(11, 5, 10))
        assertFalse(UpdateCheck.shouldBadge(5, 5, 0))
    }

    private val zone = ZoneId.of("America/Sao_Paulo")
    private fun ms(d: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun manualNeverAndOpenAlways() {
        assertFalse(UpdateSchedule.shouldCheck(UpdateAuto.MANUAL, 9, 0, 0, ms(20, 10, 0), zone))
        assertTrue(UpdateSchedule.shouldCheck(UpdateAuto.OPEN, 9, 0, ms(20, 9, 59), ms(20, 10, 0), zone))
    }

    @Test fun dailyRunsOncePerSlot() {
        assertTrue(UpdateSchedule.shouldCheck(UpdateAuto.DAILY, 9, 0, ms(19, 9, 30), ms(20, 9, 5), zone))
        assertFalse(UpdateSchedule.shouldCheck(UpdateAuto.DAILY, 9, 0, ms(20, 9, 1), ms(20, 15, 0), zone))
        assertFalse(UpdateSchedule.shouldCheck(UpdateAuto.DAILY, 9, 0, ms(19, 9, 30), ms(20, 8, 0), zone))
    }

    @Test fun weeklyWaitsSevenDays() {
        assertFalse(UpdateSchedule.shouldCheck(UpdateAuto.WEEKLY, 9, 0, ms(15, 10, 0), ms(20, 10, 0), zone))
        assertTrue(UpdateSchedule.shouldCheck(UpdateAuto.WEEKLY, 9, 0, ms(13, 8, 0), ms(20, 10, 0), zone))
    }

    @Test fun firstRunChecksWhenScheduled() { assertTrue(UpdateSchedule.shouldCheck(UpdateAuto.DAILY, 9, 0, 0, ms(20, 10, 0), zone)) }
}
