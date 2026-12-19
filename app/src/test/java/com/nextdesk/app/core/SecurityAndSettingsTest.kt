package com.nextdesk.app.core

import com.nextdesk.app.backup.AutoBackupPolicy
import com.nextdesk.app.core.security.AppLock
import com.nextdesk.app.core.security.LockoutPolicy
import com.nextdesk.app.core.security.PinHasher
import com.nextdesk.app.core.security.UnlockResult
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.storage.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndSettingsTest {
    @Test fun pinHashVerifiesOnlyTheRightPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("senha123", salt)
        assertTrue(PinHasher.verify("senha123", salt, hash))
        assertFalse(PinHasher.verify("senha124", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
    }

    @Test fun saltsAreDifferentAndHashDoesNotContainThePin() {
        val a = PinHasher.newSalt()
        val b = PinHasher.newSalt()
        assertNotEquals(a, b)
        assertNotEquals(PinHasher.hash("1234", a), PinHasher.hash("1234", b))
        assertFalse(PinHasher.hash("1234", a).contains("1234"))
    }

    @Test fun pinLengthRules() {
        assertFalse(PinHasher.isValidNewPin("123"))
        assertTrue(PinHasher.isValidNewPin("1234"))
        assertTrue(PinHasher.isValidNewPin("x".repeat(32)))
        assertFalse(PinHasher.isValidNewPin("x".repeat(33)))
    }

    @Test fun lockoutGrowsAfterFiveFailures() {
        assertEquals(0, LockoutPolicy.delaySeconds(4))
        assertEquals(30, LockoutPolicy.delaySeconds(5))
        assertEquals(60, LockoutPolicy.delaySeconds(6))
        assertEquals(300, LockoutPolicy.delaySeconds(9))
    }

    private fun prefsWithPin(pin: String, relock: Int = 30): AppPrefs {
        val salt = PinHasher.newSalt()
        return AppPrefs(pinHash = PinHasher.hash(pin, salt), pinSalt = salt, relockSeconds = relock)
    }

    @Test fun appLockUnlocksWithTheRightPinAndBlocksAfterErrors() {
        val prefs = prefsWithPin("4321")
        val lock = AppLock()
        assertTrue(lock.locked)
        repeat(4) { assertTrue(lock.attempt("0000", prefs, 1_000) is UnlockResult.Wrong) }
        assertTrue(lock.attempt("0000", prefs, 1_000) is UnlockResult.Wrong)
        val blocked = lock.attempt("4321", prefs, 2_000)
        assertTrue(blocked is UnlockResult.Blocked)
        assertTrue(lock.locked)
        assertEquals(UnlockResult.Ok, lock.attempt("4321", prefs, 1_000 + 31_000))
        assertFalse(lock.locked)
    }

    @Test fun appLockRelocksOnlyAfterTheChosenTime() {
        val prefs = prefsWithPin("4321", relock = 60)
        val lock = AppLock()
        lock.attempt("4321", prefs, 0)
        lock.onBackgrounded(10_000)
        lock.onForegrounded(40_000, prefs)
        assertFalse(lock.locked)
        lock.onBackgrounded(50_000)
        lock.onForegrounded(111_000, prefs)
        assertTrue(lock.locked)
    }

    @Test fun lockIsOnlyEnabledWithAPin() {
        assertFalse(AppPrefs().lockEnabled)
        assertTrue(prefsWithPin("1234").lockEnabled)
    }

    @Test fun autoBackupIsDueByInterval() {
        val day = 86_400_000L
        assertTrue(AutoBackupPolicy.isDue(10 * day, 0, 7))
        assertFalse(AutoBackupPolicy.isDue(10 * day, 5 * day, 7))
        assertTrue(AutoBackupPolicy.isDue(12 * day, 5 * day, 7))
        assertTrue(AutoBackupPolicy.isDue(6 * day, 5 * day, 1))
    }

    @Test fun oldAutoBackupsArePruned() {
        val names = listOf(
            "auto-20261201-0900.zip", "auto-20261210-0900.zip", "auto-20261205-0900.zip",
            "auto-20261215-0900.zip", "antes-da-restauracao.zip", "manual.zip",
        )
        assertEquals(
            listOf("auto-20261205-0900.zip", "auto-20261201-0900.zip"),
            AutoBackupPolicy.namesToDelete(names, 2),
        )
        assertTrue(AutoBackupPolicy.namesToDelete(names, 10).isEmpty())
    }

    @Test fun byteFormatting() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1,5 KB", formatBytes(1536))
        assertEquals("2,0 MB", formatBytes(2L * 1024 * 1024))
    }

    @Test fun datePatternsFollowTheChosenFormat() {
        val old = AppFormats.datePattern
        try {
            val day = java.time.LocalDate.of(2026, 12, 5)
            assertEquals("05/12/2026", AppFormats.date().format(day))
            AppFormats.datePattern = "yyyy-MM-dd"
            assertEquals("2026-12-05", AppFormats.date().format(day))
            AppFormats.datePattern = "MM/dd/yyyy"
            assertEquals("12/05/2026", AppFormats.date().format(day))
        } finally {
            AppFormats.datePattern = old
        }
    }
}
