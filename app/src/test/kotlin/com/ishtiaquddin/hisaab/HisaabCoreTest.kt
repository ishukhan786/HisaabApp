package com.ishtiaquddin.hisaab

import com.ishtiaquddin.hisaab.data.AppSettings
import com.ishtiaquddin.hisaab.data.AtomicTrashCoordinator
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.CashBalanceTimeline
import com.ishtiaquddin.hisaab.data.ChatE2EECrypto
import com.ishtiaquddin.hisaab.data.CloudSyncManager
import com.ishtiaquddin.hisaab.data.DriveBackupFile
import com.ishtiaquddin.hisaab.data.DriveDirtyTracker
import com.ishtiaquddin.hisaab.data.DriveRetryBackoff
import com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager
import com.ishtiaquddin.hisaab.data.HisaabDbHelper
import com.ishtiaquddin.hisaab.data.HisaabRepository
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataAccountTrashItem
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.KhataTrashItem
import com.ishtiaquddin.hisaab.data.ORPHAN_KHATA_ID
import com.ishtiaquddin.hisaab.data.ParsedAuthSession
import com.ishtiaquddin.hisaab.data.Party
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.data.RepoSnapshot
import com.ishtiaquddin.hisaab.data.SecureCredentialStore
import com.ishtiaquddin.hisaab.data.UNASSIGNED_PARTY_KEY
import com.ishtiaquddin.hisaab.data.sortedChronologically
import com.ishtiaquddin.hisaab.ui.LogoutCoordinator
import com.ishtiaquddin.hisaab.ui.PerDateDebouncer
import com.ishtiaquddin.hisaab.ui.ReLoginCapabilities
import com.ishtiaquddin.hisaab.ui.UnsyncedLogoutWarningRequiredException
import com.ishtiaquddin.hisaab.ui.WriteGuard
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.MonetaryAmount
import com.ishtiaquddin.hisaab.util.UrduUtils
import java.math.BigDecimal
import javax.crypto.KeyGenerator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HisaabCoreTest {

    @Test
    fun urduAndArabicDigitsNormalizeCorrectly() {
        assertEquals("1234567890", UrduUtils.normalizeDigits("۱۲۳۴۵۶۷۸۹۰"))
        assertEquals("98765.50", UrduUtils.normalizeDigits("٩٨٧٦٥٫٥٠"))
        assertEquals(150000.0, UrduUtils.parseAmount("۱۵۰,۰۰۰"), 0.001)
    }

    @Test
    fun urduShortAmountMatchesDesktopRules() {
        assertEquals("صفر", UrduUtils.amountToUrduShort("0"))
        assertEquals("پانچ سو", UrduUtils.amountToUrduShort("500"))
        assertEquals("پچیس ہزار", UrduUtils.amountToUrduShort("25000"))
        assertEquals("دو لاکھ پچاس ہزار", UrduUtils.amountToUrduShort("250000"))
        assertEquals("ایک کروڑ", UrduUtils.amountToUrduShort("10000000"))
    }

    @Test
    fun khataCodesAutoGenerateInYearSequenceFormat() {
        assertEquals("KH-0001", UrduUtils.nextKhataCode(emptyList()))
        assertEquals("KH-0002", UrduUtils.nextKhataCode(listOf("KH-0001")))
        assertEquals("KH-0010", UrduUtils.nextKhataCode(listOf("KH-0009", "KH-0003", "K-101")))
        // Coexists cleanly with legacy YYYY-NNN codes without resetting or colliding
        assertEquals("KH-0001", UrduUtils.nextKhataCode(listOf("2026-001", "2026-002")))
        // Scales past 9,999 seamlessly
        assertEquals("KH-10000", UrduUtils.nextKhataCode(listOf("KH-9999")))
        // Never reuses a number even if there is a gap
        assertEquals("KH-0006", UrduUtils.nextKhataCode(listOf("KH-0001", "KH-0005")))
    }

    @Test
    fun backupV4RoundtripPreservesAllData() {
        val original = HisaabState(
            settings = AppSettings(title = "Test Hisaab", lockedDates = setOf("2026-12-10")),
            parties = listOf(
                Party(name = "Alpha", currency = "pkr", position = 0),
                Party(name = "Kabul", currency = "afn", position = 1)
            ),
            registerEntries = listOf(
                RegisterEntry(
                    id = "r1",
                    entryDate = "2026-12-10",
                    sender = "Ali",
                    mobile = "03001234567",
                    receiver = "Ahmed",
                    place = "Peshawar",
                    branch = "Alpha",
                    balance = "0",
                    aed = "1000",
                    pkr = "75000"
                )
            ),
            journalEntries = listOf(
                JournalEntry(id = "j1", date = "2026-12-10", detail = "Cash received", debit = "", credit = "50000")
            ),
            cashCounts = mapOf("2026-12-10" to "50000"),
            khataAccounts = listOf(
                KhataAccount(id = "k1", code = "K-01", name = "Bilal Traders", mobile = "03111111111", currency = "pkr")
            ),
            khataEntries = listOf(
                KhataEntry(id = "ke1", khataId = "k1", date = "2026-12-10", detail = "Opening debit", debit = "12000", credit = "")
            )
        )

        val json = BackupManager.exportToDesktopV4Json(original, "2026-12-10")
        assertTrue(json.contains("\"version\": 4"))

        val (restored, preview) = BackupManager.parseDesktopV4Json(json)
        assertEquals("Test Hisaab", restored.settings.title)
        assertEquals(2, preview.partyCount)
        assertEquals("afn", restored.parties.find { it.name == "Kabul" }?.currency)
        assertEquals(1, preview.registerCount)
        assertEquals("75000", restored.registerEntries.first().pkr)
        assertEquals(1, preview.journalCount)
        assertEquals("50000", restored.cashCounts["2026-12-10"])
        assertEquals(1, preview.khataCount)
        assertEquals("12000", restored.khataEntries.first().debit)
    }

    @Test
    fun backupRestoreDeduplicatesKhataEntryIdsAcrossAccounts() {
        val rawJson = """
            {
              "version": 4,
              "title": "Desktop Backup",
              "date": "2026-12-10",
              "branches": [],
              "rows": [],
              "trash": [],
              "journal": { "date": "2026-12-10", "rows": [], "cashCounts": {} },
              "khatas": [
                {
                  "id": "k1", "code": "A1", "name": "Customer One", "currency": "pkr",
                  "rows": [{ "id": "row-1", "date": "2026-12-10", "detail": "Debit 1", "debit": "500", "credit": "" }]
                },
                {
                  "id": "k2", "code": "A2", "name": "Customer Two", "currency": "aed",
                  "rows": [{ "id": "row-1", "date": "2026-12-10", "detail": "Debit 2", "debit": "700", "credit": "" }]
                }
              ]
            }
        """.trimIndent()

        val (restored, preview) = BackupManager.parseDesktopV4Json(rawJson)
        assertEquals(2, preview.khataCount)
        assertEquals(2, restored.khataEntries.size)
        assertEquals(2, restored.khataEntries.map { it.id }.distinct().size)
    }

    @Test
    fun mergeKeepsLocalKhataAccountWhenCodesCollide() {
        // Both devices allocated the same auto code before syncing; the local account must survive with a new code
        val server = HisaabState(
            khataAccounts = listOf(KhataAccount(id = "s1", code = "2026-001", name = "Server One")),
            khataEntries = listOf(KhataEntry(id = "se1", khataId = "s1", date = "2026-12-10", debit = "10"))
        )
        val local = HisaabState(
            khataAccounts = listOf(KhataAccount(id = "l1", code = "2026-001", name = "Local One")),
            khataEntries = listOf(KhataEntry(id = "le1", khataId = "l1", date = "2026-12-10", debit = "20"))
        )

        val merged = CloudSyncManager.mergeStates(server = server, local = local, base = emptyMap())

        assertEquals(2, merged.khataAccounts.size)
        assertEquals("2026-001", merged.khataAccounts.first { it.id == "s1" }.code)
        val localCode = merged.khataAccounts.first { it.id == "l1" }.code
        assertNotEquals("2026-001", localCode)
        assertEquals(2, merged.khataAccounts.map { it.code.uppercase() }.distinct().size)
        assertEquals(2, merged.khataEntries.size)
    }

    @Test
    fun mergeDropsEntriesDeletedSinceBase() {
        fun stateWith(ids: List<String>) = HisaabState(
            registerEntries = ids.map { RegisterEntry(id = it, entryDate = "2026-12-10", sender = it) }
        )
        val base = CloudSyncManager.idsOf(stateWith(listOf("r1", "r2", "r3")))
        val server = stateWith(listOf("r1", "r2")) // r3 deleted on the server
        val local = stateWith(listOf("r1", "r3")) // r2 deleted locally

        val merged = CloudSyncManager.mergeStates(server = server, local = local, base = base)

        assertEquals(listOf("r1"), merged.registerEntries.map { it.id })
    }

    @Test
    fun mergeKeepsNewEntriesFromBothSides() {
        val server = HisaabState(registerEntries = listOf(RegisterEntry(id = "srv", entryDate = "2026-12-10", sender = "s")))
        val local = HisaabState(registerEntries = listOf(RegisterEntry(id = "loc", entryDate = "2026-12-10", sender = "l")))

        val merged = CloudSyncManager.mergeStates(server = server, local = local, base = emptyMap())

        assertEquals(setOf("srv", "loc"), merged.registerEntries.map { it.id }.toSet())
    }

    @Test
    fun mergePrefersLocalValuesOnSameIdEdits() {
        val base = CloudSyncManager.idsOf(
            HisaabState(registerEntries = listOf(RegisterEntry(id = "r1", entryDate = "2026-12-10")))
        )
        val server = HisaabState(registerEntries = listOf(RegisterEntry(id = "r1", entryDate = "2026-12-10", sender = "server edit")))
        val local = HisaabState(registerEntries = listOf(RegisterEntry(id = "r1", entryDate = "2026-12-10", sender = "local edit")))

        val merged = CloudSyncManager.mergeStates(server = server, local = local, base = base)

        assertEquals("local edit", merged.registerEntries.first().sender)
    }

    @Test
    fun cashTimelineMatchesDayByDayComputation() {
        val state = HisaabState(
            journalEntries = listOf(
                JournalEntry(id = "j1", date = "2026-01-01", debit = "100", credit = ""),
                JournalEntry(id = "j2", date = "2026-01-01", debit = "", credit = "300"),
                JournalEntry(id = "j3", date = "2026-01-03", debit = "", credit = "50")
            ),
            cashCounts = mapOf("2026-01-02" to "1000")
        )
        val timeline = CashBalanceTimeline(state)

        assertEquals(0.0, timeline.openingCash("2026-01-01"), 0.001)
        assertEquals(200.0, timeline.openingCash("2026-01-02"), 0.001)
        assertEquals(1000.0, timeline.openingCash("2026-01-03"), 0.001)
        assertEquals(1050.0, timeline.openingCash("2026-01-04"), 0.001)
        assertEquals(0.0, timeline.openingCash("2025-12-31"), 0.001)
    }

    @Test
    fun mergePrefersServerCashCountWhenLocalIsStale() {
        val baseCash = mapOf("2026-12-25" to "50000")
        val base = CloudSyncManager.idsOf(HisaabState(cashCounts = baseCash))
        val server = HisaabState(cashCounts = mapOf("2026-12-25" to "75000")) // updated on server
        val local = HisaabState(cashCounts = mapOf("2026-12-25" to "50000"))  // stale unchanged local value

        val merged = CloudSyncManager.mergeStates(
            server = server,
            local = local,
            base = base,
            baseCashValues = baseCash
        )

        assertEquals("75000", merged.cashCounts["2026-12-25"])
    }

    @Test
    fun mergePrefersLocalCashCountWhenLocalUpdatedAndServerUnchanged() {
        val baseCash = mapOf("2026-12-25" to "50000")
        val base = CloudSyncManager.idsOf(HisaabState(cashCounts = baseCash))
        val server = HisaabState(cashCounts = mapOf("2026-12-25" to "50000")) // unchanged on server
        val local = HisaabState(cashCounts = mapOf("2026-12-25" to "62000"))  // updated locally

        val merged = CloudSyncManager.mergeStates(
            server = server,
            local = local,
            base = base,
            baseCashValues = baseCash
        )

        assertEquals("62000", merged.cashCounts["2026-12-25"])
    }

    @Test
    fun mergePrefersServerCashCountOnUnbasedFirstSyncWhenLocalNotDirty() {
        val server = HisaabState(cashCounts = mapOf("2026-12-25" to "80000"))
        val local = HisaabState(cashCounts = mapOf("2026-12-25" to "50000"))

        val merged = CloudSyncManager.mergeStates(
            server = server,
            local = local,
            base = emptyMap(),
            baseCashValues = emptyMap(),
            preferServerOnUnbasedConflict = true
        )

        assertEquals("80000", merged.cashCounts["2026-12-25"])
    }

    // --- Fix #1: Safe Logout (never wipe unsynced data if sync or Drive backup fails) ---

    @Test
    fun fix01_logoutNeverWipesLocalDataWhenSyncOrDriveBackupFails() = runTest {
        var wiped = false
        val syncFailRes = LogoutCoordinator.executeSafeLogout(
            shouldSyncCloud = true,
            shouldBackupDrive = true,
            flushPendingInputs = {},
            syncCloud = { Result.failure(IllegalStateException("offline")) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue(syncFailRes.isFailure)
        assertFalse("Local data must NOT be wiped when cloud sync fails", wiped)

        val driveFailRes = LogoutCoordinator.executeSafeLogout(
            shouldSyncCloud = true,
            shouldBackupDrive = true,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.failure(IllegalStateException("drive quota")) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue(driveFailRes.isFailure)
        assertFalse("Local data must NOT be wiped when Drive backup fails", wiped)

        val okRes = LogoutCoordinator.executeSafeLogout(
            shouldSyncCloud = true,
            shouldBackupDrive = true,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue(okRes.isSuccess)
        assertTrue("Local data should wipe only after BOTH sync and Drive backup succeed", wiped)
    }

    // --- Fix #2: Full 3-way value merge for all records, settings, and lockedDates ---

    @Test
    fun fix02_threeWayMergePreservesServerUpdatesForRecordsSettingsAndLockedDates() {
        val baseState = HisaabState(
            settings = AppSettings(
                title = "Old Branch",
                auditRate = "75",
                auditFee = "10",
                lockedDates = setOf("2026-12-20", "2026-12-21")
            ),
            parties = listOf(Party(name = "Alpha", currency = "pkr")),
            registerEntries = listOf(RegisterEntry(id = "r1", sender = "Old Sender", pkr = "1000")),
            journalEntries = listOf(JournalEntry(id = "j1", detail = "Old Journal", credit = "500")),
            khataAccounts = listOf(KhataAccount(id = "k1", code = "2026-001", name = "Old Customer")),
            khataEntries = listOf(KhataEntry(id = "ke1", khataId = "k1", detail = "Old Detail", debit = "200"))
        )
        // Server edited records/settings and unlocked 2026-12-21
        val server = baseState.copy(
            settings = baseState.settings.copy(
                title = "Server Renamed Branch",
                auditRate = "78.5",
                lockedDates = setOf("2026-12-20")
            ),
            parties = listOf(Party(name = "Alpha", currency = "afn")),
            registerEntries = listOf(RegisterEntry(id = "r1", sender = "Server Updated Sender", pkr = "2000")),
            journalEntries = listOf(JournalEntry(id = "j1", detail = "Server Updated Journal", credit = "900")),
            khataAccounts = listOf(KhataAccount(id = "k1", code = "2026-001", name = "Server Updated Customer")),
            khataEntries = listOf(KhataEntry(id = "ke1", khataId = "k1", detail = "Server Updated Detail", debit = "450"))
        )
        // Local kept stale base values, only locked a new date 2026-12-25
        val local = baseState.copy(
            settings = baseState.settings.copy(
                lockedDates = setOf("2026-12-20", "2026-12-21", "2026-12-25")
            )
        )

        val merged = CloudSyncManager.mergeStates(
            server = server,
            local = local,
            base = CloudSyncManager.idsOf(baseState),
            baseState = baseState
        )

        assertEquals("Server Renamed Branch", merged.settings.title)
        assertEquals("78.5", merged.settings.auditRate)
        assertEquals(setOf("2026-12-20", "2026-12-25"), merged.settings.lockedDates)
        assertEquals("afn", merged.parties.first().currency)
        assertEquals("Server Updated Sender", merged.registerEntries.first().sender)
        assertEquals("Server Updated Journal", merged.journalEntries.first().detail)
        assertEquals("Server Updated Customer", merged.khataAccounts.first().name)
        assertEquals("Server Updated Detail", merged.khataEntries.first().detail)
    }

    // --- Fix #3: syncPass never saves server revision unless merged and applied ---

    @Test
    fun fix03_syncPassNeverAdvancesRevisionWithoutMergedAndAppliedState() {
        assertEquals(
            5L,
            CloudSyncManager.resolveRevisionAfterConflict(
                currentRevision = 5L,
                serverRevision = 9L,
                serverStateMergedAndApplied = false
            )
        )
        assertEquals(
            9L,
            CloudSyncManager.resolveRevisionAfterConflict(
                currentRevision = 5L,
                serverRevision = 9L,
                serverStateMergedAndApplied = true
            )
        )
    }

    // --- Fix #4: Drive dirty flag cleared ONLY if no edit happened during upload ---

    @Test
    fun fix04_driveDirtyStaysDirtyWhenEditOccursDuringUpload() {
        val tracker = DriveDirtyTracker()
        tracker.markDirty()
        val genBeforeUpload = tracker.captureGeneration()

        // User makes a new edit while the upload is in flight!
        tracker.markDirty()

        // Upload of older generation finishes -> must NOT clear dirty!
        val cleared = tracker.markUploaded(genBeforeUpload)
        assertFalse("Dirty flag must stay set so retry runs", cleared)
        assertTrue(tracker.isDirty())

        // Retry uploads the newer generation -> now dirty clears cleanly
        val retryGen = tracker.captureGeneration()
        val clearedAfterRetry = tracker.markUploaded(retryGen)
        assertTrue(clearedAfterRetry)
        assertFalse(tracker.isDirty())
    }

    // --- Fix #5: markBackupCompleted must not bump repository version ---

    @Test
    fun fix05_markBackupCompletedDoesNotIncrementRepositoryVersion() {
        val before = RepoSnapshot(state = HisaabState(), version = 42L)
        val after = HisaabRepository.applyBackupTimestampWithoutBumpingVersion(before, "27/12/2026 12:50")
        assertEquals("Repository version must remain unchanged", 42L, after.version)
        assertEquals("27/12/2026 12:50", after.state.settings.lastBackupAt)
    }

    // --- Fix #6 (v2.3.9) / Fix #3 (v2.4.0): Per-account auto-backup guard allows deletions & account switches ---

    @Test
    fun fix06_autoBackupGuardsAgainstSmallerOrOlderDataAndVersionsPerDevice() {
        // Empty auto-backup when same account had data must be rejected
        assertFalse(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 0,
                candidateTimestampMs = 2000L,
                lastAccountRecordCount = 50,
                lastAccountTimestampMs = 1000L
            )
        )
        // Legitimate deletions (50 -> 40) on same account MUST be allowed (not blocked by all-time max)
        assertTrue(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 40,
                candidateTimestampMs = 2000L,
                lastAccountRecordCount = 50,
                lastAccountTimestampMs = 1000L
            )
        )
        // Account switch: new account starts with lastAccountRecordCount = 0, so small account (3 records) is allowed
        assertTrue(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 3,
                candidateTimestampMs = 2000L,
                lastAccountRecordCount = 0,
                lastAccountTimestampMs = 0L
            )
        )
        // Older timestamp must be rejected
        assertFalse(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 55,
                candidateTimestampMs = 900L,
                lastAccountRecordCount = 50,
                lastAccountTimestampMs = 1000L
            )
        )
        // Per-device versioned filenames are distinct across devices & timestamps
        val f1 = GoogleDriveBackupManager.buildVersionedBackupFileName("admin", "devA12", "2026-12-27_12-00-00")
        val f2 = GoogleDriveBackupManager.buildVersionedBackupFileName("admin", "devB99", "2026-12-27_12-00-00")
        val f3 = GoogleDriveBackupManager.buildVersionedBackupFileName("admin", "devA12", "2026-12-27_12-05-00")
        assertNotEquals(f1, f2)
        assertNotEquals(f1, f3)
        assertTrue(f1.contains("devA12"))
    }

    // --- Fix #7: setCashCount debounces independently per date ---

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun fix07_setCashCountDebouncesPerDateWithoutCancellingOtherDates() = runTest {
        val saved = LinkedHashMap<String, String>()
        val debouncer = PerDateDebouncer(this, delayMs = 450L)

        debouncer.schedule("2026-12-26") { saved["2026-12-26"] = "5000" }
        advanceTimeBy(100L)
        debouncer.schedule("2026-12-26") { saved["2026-12-26"] = "5500" } // overrides same date
        debouncer.schedule("2026-12-27") { saved["2026-12-27"] = "8000" } // different date must NOT cancel 12-26!

        advanceTimeBy(500L)
        runCurrent()

        assertEquals("5500", saved["2026-12-26"])
        assertEquals("8000", saved["2026-12-27"])
    }

    // --- Fix #8: JPG export limits bitmap memory and splits tall documents into pages ---

    @Test
    fun fix08_jpgExportCapsBitmapMemoryAndSplitsTallDocumentsIntoPages() {
        val maxBytes = 16L * 1024L * 1024L // 16 MB
        val pages = HisaabPrintManager.planJpgPages(
            viewWidthPx = 1080,
            fullContentHeightPx = 15000,
            targetBitmapWidth = 2160,
            maxBitmapBytes = maxBytes
        )
        assertTrue("Tall report must split into multiple pages", pages.size > 1)
        pages.forEach { slice ->
            assertTrue("Each page bitmap must stay <= 16 MB", slice.estimatedBytes <= maxBytes)
        }
        assertEquals(15000, pages.sumOf { it.srcHeightPx })
    }

    // --- Fix #9: Per-user expiring Bearer token & server-only admin role ---

    @Test
    fun fix09_authSessionUsesServerAdminRoleAndExpiringToken() {
        val now = 1_700_000_000_000L
        // Even if username is "admin", isAdmin MUST be false if server says isAdmin=false!
        val fakeAdminJson = """{"username":"admin","isAdmin":false,"token":"tok_user_123","expiresIn":3600}"""
        val nonAdminSession = CloudSyncManager.parseAuthSession(fakeAdminJson, "admin", nowMs = now)
        assertFalse("Admin role must come strictly from server, never from username", nonAdminSession.isAdmin)
        assertEquals("tok_user_123", nonAdminSession.token)
        assertFalse(nonAdminSession.isExpired(now + 1000L))
        assertTrue(nonAdminSession.isExpired(now + 3_600_001L))

        // Server explicitly grants isAdmin=true
        val realAdminJson = """{"username":"owner","isAdmin":true,"token":"tok_admin_999","expiresIn":60}"""
        val adminSession = CloudSyncManager.parseAuthSession(realAdminJson, "owner", nowMs = now)
        assertTrue(adminSession.isAdmin)
        assertEquals("tok_admin_999", adminSession.token)
    }

    // --- Fix #10: Default number format is Pakistani ---

    @Test
    fun fix10_defaultNumberFormatIsPakistani() {
        val previous = UrduUtils.usePakistaniCommas
        try {
            assertTrue("Default number format must be Pakistani", UrduUtils.usePakistaniCommas)
            assertEquals("10,00,000", UrduUtils.formatAmount(1_000_000.0))
            assertEquals("17,34,98,640", UrduUtils.formatAmount(173_498_640.0))
            // Switching to American also works cleanly
            UrduUtils.usePakistaniCommas = false
            assertEquals("1,000,000", UrduUtils.formatAmount(1_000_000.0))
        } finally {
            UrduUtils.usePakistaniCommas = previous
        }
    }

    // --- v2.4.0 Fix #1: Same-user re-login preserves sync base & dirty flag; different user resets ---

    @Test
    fun v240_fix01_sameUserReLoginDoesNotResetSyncBaseOrDirtyFlag() {
        assertFalse(
            "Same user re-authenticating after expired token must keep sync base & dirty flag",
            CloudSyncManager.shouldResetSyncPositionOnLogin("admin", "admin")
        )
        assertFalse(
            "Case-insensitive same user must keep sync base & dirty flag",
            CloudSyncManager.shouldResetSyncPositionOnLogin("Admin", "admin")
        )
        assertTrue(
            "Different user signing in must reset sync position",
            CloudSyncManager.shouldResetSyncPositionOnLogin("admin", "staff1")
        )
        assertTrue(
            "Fresh login with no previous user resets sync position",
            CloudSyncManager.shouldResetSyncPositionOnLogin("", "admin")
        )
    }

    // --- v2.4.0 Fix #2: Logout requires sync OR backup OR exported local backup ---

    @Test
    fun v240_fix02_logoutRefusesWipeWhenNeitherSyncNorDriveRanWithoutExportedBackup() = runTest {
        var wiped = false
        val blocked = LogoutCoordinator.executeSafeLogout(
            hasLocalData = true,
            shouldSyncCloud = false,
            shouldBackupDrive = false,
            hasExportedBackup = false,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue("Logout must refuse to wipe when neither sync nor backup succeeded and no export exists", blocked.isFailure)
        assertFalse(wiped)

        val allowedAfterExport = LogoutCoordinator.executeSafeLogout(
            hasLocalData = true,
            shouldSyncCloud = false,
            shouldBackupDrive = false,
            hasExportedBackup = true,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue("Logout succeeds once user exported a local backup", allowedAfterExport.isSuccess)
        assertTrue(wiped)
    }

    // --- v2.4.0 Fix #4: Failed auto-backup uses exponential backoff with retry limit ---

    @Test
    fun v240_fix04_driveRetryBackoffDoublesAndStopsAtRetryLimit() {
        val backoff = DriveRetryBackoff(baseDelayMs = 6_000L, maxRetries = 4, maxDelayMs = 120_000L)
        assertEquals(6_000L, backoff.recordFailure())
        assertEquals(12_000L, backoff.recordFailure())
        assertEquals(24_000L, backoff.recordFailure())
        assertEquals(48_000L, backoff.recordFailure())
        assertEquals("Must stop retrying after maxRetries (no infinite 6s loop)", null, backoff.recordFailure())

        backoff.recordSuccess()
        assertEquals(0, backoff.consecutiveFailures)
        assertEquals(6_000L, backoff.recordFailure())
    }

    // --- v2.4.0 Fix #5: 30-day daily retention pruned strictly per account and device ---

    @Test
    fun v240_fix05_retentionKeepsDailyCopiesFor30DaysPrunedPerAccountAndDevice() {
        val nowMs = java.time.Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        val files = listOf(
            // Same account & device: 2 copies today -> keep newest, prune older same-day copy
            DriveBackupFile("1", "Hisaab-admin-devA-2026-12-27_11-00-00.json", "2026-12-27T11:00:00Z", 1000),
            DriveBackupFile("2", "Hisaab-admin-devA-2026-12-27_09-00-00.json", "2026-12-27T09:00:00Z", 950),
            // Same account & device: within 30 days (10 days ago) -> KEEP
            DriveBackupFile("3", "Hisaab-admin-devA-2026-12-17_10-00-00.json", "2026-12-17T10:00:00Z", 900),
            // Same account & device: older than 30 days (45 days ago) -> PRUNE
            DriveBackupFile("4", "Hisaab-admin-devA-2026-11-12_10-00-00.json", "2026-11-12T10:00:00Z", 800),
            // DIFFERENT device (devB) even if 45 days old -> MUST NOT BE PRUNED
            DriveBackupFile("5", "Hisaab-admin-devB-2026-11-12_10-00-00.json", "2026-11-12T10:00:00Z", 800),
            // DIFFERENT account (staff) even if 45 days old -> MUST NOT BE PRUNED
            DriveBackupFile("6", "Hisaab-staff-devA-2026-11-12_10-00-00.json", "2026-11-12T10:00:00Z", 800)
        )

        val prunedIds = GoogleDriveBackupManager
            .selectFilesToPrune(files, username = "admin", deviceId = "devA", nowMs = nowMs, retentionDays = 30, maxCopiesPerDay = 1)
            .map { it.id }
            .toSet()

        assertEquals(setOf("2", "4"), prunedIds)
    }

    // --- v2.4.0 Fix #6: JPG export splits pages cleanly on row boundaries ---

    @Test
    fun v240_fix06_jpgExportSplitsPagesOnRowBoundaries() {
        val maxBytes = 16L * 1024L * 1024L // 16 MB -> at width 2160, maxBmpH = 1941, at scale 2.0 maxSrcSliceH = 970
        // Simulate 15 table rows each 100px tall (bottoms at 100, 200, ..., 1500)
        val rowBottoms = (1..15).map { it * 100 }
        val pages = HisaabPrintManager.planJpgPages(
            viewWidthPx = 1080,
            fullContentHeightPx = 1500,
            targetBitmapWidth = 2160,
            maxBitmapBytes = maxBytes,
            rowBottomsPx = rowBottoms
        )
        assertEquals(2, pages.size)
        // Page 1 must cut cleanly at row 9 (y = 900), NOT mid-row at y = 970!
        assertEquals(0, pages[0].srcTopPx)
        assertEquals(900, pages[0].srcHeightPx)
        assertEquals(900, pages[1].srcTopPx)
        assertEquals(600, pages[1].srcHeightPx)
        pages.forEach { assertTrue(it.estimatedBytes <= maxBytes) }
    }

    // --- v2.4.1 Fix #1: Re-login locks username to current user; switching accounts rejected ---

    @Test
    fun v241_fix01_reLoginLocksUsernameAndBlocksAccountSwitchWithoutLogout() {
        val sameUser = CloudSyncManager.validateLoginUsername(
            currentlyLoggedIn = true,
            currentUsername = "admin",
            requestedUsername = "Admin"
        )
        assertTrue("Re-login with same username must succeed", sameUser.isSuccess)

        val switchAttempt = CloudSyncManager.validateLoginUsername(
            currentlyLoggedIn = true,
            currentUsername = "admin",
            requestedUsername = "staff1"
        )
        assertTrue("Switching username while still logged in must be rejected", switchAttempt.isFailure)

        val afterLogout = CloudSyncManager.validateLoginUsername(
            currentlyLoggedIn = false,
            currentUsername = "",
            requestedUsername = "staff1"
        )
        assertTrue("Different user allowed after safe logout", afterLogout.isSuccess)
    }

    // --- v2.4.1 Fix #2: markDirty records edits whenever logged in, even with missing/expired token ---

    @Test
    fun v241_fix02_markDirtyRecordsEditsEvenWhenTokenExpiredOrMissing() {
        assertTrue("Logged-in user with missing/expired token must still record dirty edits", CloudSyncManager.shouldRecordDirty(isLoggedIn = true))
        assertFalse("Logged-out state should not record dirty edits", CloudSyncManager.shouldRecordDirty(isLoggedIn = false))
    }

    // --- v2.4.1 Fix #3: Re-login screen allows offline read-only access and JSON export ---

    @Test
    fun v241_fix03_reLoginCapabilitiesAllowOfflineReadOnlyAndJsonExport() {
        val expiredCaps = ReLoginCapabilities.resolve(isLoggedIn = true, hasValidToken = false)
        assertTrue(expiredCaps.requiresReLogin)
        assertTrue(expiredCaps.lockUsernameToCurrentUser)
        assertTrue("Offline read-only browsing must be enabled on expired session", expiredCaps.allowOfflineReadOnly)
        assertTrue("Offline JSON export must be enabled on expired session", expiredCaps.allowOfflineJsonExport)

        val activeCaps = ReLoginCapabilities.resolve(isLoggedIn = true, hasValidToken = true)
        assertFalse(activeCaps.requiresReLogin)
    }

    // --- v2.4.1 Fix #4: Logout guard counts parties and cashCounts as local data ---

    @Test
    fun v241_fix04_logoutGuardCountsPartiesAndCashCountsAsLocalData() {
        assertFalse(LogoutCoordinator.hasLocalData(HisaabState()))
        assertTrue(
            "Parties alone must count as local data",
            LogoutCoordinator.hasLocalData(HisaabState(parties = listOf(Party(name = "Alpha"))))
        )
        assertTrue(
            "Cash counts alone must count as local data",
            LogoutCoordinator.hasLocalData(HisaabState(cashCounts = mapOf("2026-12-27" to "5000")))
        )
    }

    // --- v2.4.1 Fix #5: Drive retention keeps multiple copies per day (default 3), not only last one ---

    @Test
    fun v241_fix05_driveRetentionKeepsMultipleCopiesPerDay() {
        val nowMs = java.time.Instant.parse("2026-12-27T18:00:00Z").toEpochMilli()
        val files = listOf(
            DriveBackupFile("c1", "Hisaab-admin-devA-2026-12-27_17-00-00.json", "2026-12-27T17:00:00Z", 1000),
            DriveBackupFile("c2", "Hisaab-admin-devA-2026-12-27_15-00-00.json", "2026-12-27T15:00:00Z", 1000),
            DriveBackupFile("c3", "Hisaab-admin-devA-2026-12-27_12-00-00.json", "2026-12-27T12:00:00Z", 1000),
            DriveBackupFile("c4", "Hisaab-admin-devA-2026-12-27_09-00-00.json", "2026-12-27T09:00:00Z", 1000),
            DriveBackupFile("c5", "Hisaab-admin-devA-2026-12-27_07-00-00.json", "2026-12-27T07:00:00Z", 1000)
        )
        // Default keeps 3 newest copies per day (c1, c2, c3) and prunes only 4th & 5th (c4, c5)
        val pruned = GoogleDriveBackupManager
            .selectFilesToPrune(files, username = "admin", deviceId = "devA", nowMs = nowMs)
            .map { it.id }
            .toSet()

        assertEquals(setOf("c4", "c5"), pruned)
    }

    // --- v2.4.2 Fix #1: Offline read-only mode blocks every write/mutation ---

    @Test
    fun v242_fix01_offlineReadOnlyBlocksMutationsAndAllowsWritableSession() {
        val blockedEn = WriteGuard.checkWritable(isOfflineReadOnly = true, isEnglish = true)
        assertTrue("Offline read-only must block writes (EN)", blockedEn.isFailure)
        assertTrue(blockedEn.exceptionOrNull()?.message?.contains("read-only", ignoreCase = true) == true)

        val blockedUr = WriteGuard.checkWritable(isOfflineReadOnly = true, isEnglish = false)
        assertTrue("Offline read-only must block writes (UR)", blockedUr.isFailure)
        assertTrue(blockedUr.exceptionOrNull()?.message?.isNotBlank() == true)

        val allowed = WriteGuard.checkWritable(isOfflineReadOnly = false, isEnglish = true)
        assertTrue("Normal signed-in session must allow writes", allowed.isSuccess)
    }

    // --- v2.4.2 Fix #2: Logout with unsynced changes & unavailable cloud requires re-login or 2nd warning ---

    @Test
    fun v242_fix02_logoutWithUnsyncedChangesAndNoCloudRequiresReLoginOrSecondWarning() = runTest {
        var wiped = false

        // 1st attempt: unsynced changes exist, cloud sync unavailable, 2nd warning NOT acknowledged -> MUST fail with UnsyncedLogoutWarningRequiredException
        val firstAttempt = LogoutCoordinator.executeSafeLogout(
            hasLocalData = true,
            shouldSyncCloud = false,
            shouldBackupDrive = true,
            hasExportedBackup = false,
            hasUnsyncedChanges = true,
            cloudSyncAvailable = false,
            acknowledgedUnsyncedRisk = false,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue("1st attempt must fail with second-warning requirement", firstAttempt.isFailure)
        assertTrue(
            "Exception must be UnsyncedLogoutWarningRequiredException",
            firstAttempt.exceptionOrNull() is UnsyncedLogoutWarningRequiredException
        )
        assertFalse("Local data must NEVER be wiped before 2nd warning", wiped)

        // 2nd attempt: user acknowledged 2nd warning, but neither Drive nor exported backup exists -> STILL must not wipe
        val secondWithoutBackup = LogoutCoordinator.executeSafeLogout(
            hasLocalData = true,
            shouldSyncCloud = false,
            shouldBackupDrive = false,
            hasExportedBackup = false,
            hasUnsyncedChanges = true,
            cloudSyncAvailable = false,
            acknowledgedUnsyncedRisk = true,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue("Even after 2nd warning, logout without Drive or JSON export must still refuse", secondWithoutBackup.isFailure)
        assertFalse("Local data must still not be wiped without a backup", wiped)

        // 3rd attempt: user acknowledged 2nd warning AND exported JSON backup (or Drive succeeds) -> allowed
        val thirdWithExport = LogoutCoordinator.executeSafeLogout(
            hasLocalData = true,
            shouldSyncCloud = false,
            shouldBackupDrive = false,
            hasExportedBackup = true,
            hasUnsyncedChanges = true,
            cloudSyncAvailable = false,
            acknowledgedUnsyncedRisk = true,
            flushPendingInputs = {},
            syncCloud = { Result.success(Unit) },
            backupDrive = { Result.success(Unit) },
            clearLocalAndSignOut = { wiped = true }
        )
        assertTrue("After 2nd warning + exported backup, logout should succeed", thirdWithExport.isSuccess)
        assertTrue("Local data cleared only after explicit 2nd warning & backup", wiped)
    }

    // =========================================================================================
    // v2.4.2 Production-Grade Audit & Security Hardening Tests
    // =========================================================================================

    @Test
    fun audit_01_strictFinancialInputValidationAllRequiredCases() {
        // Valid English, formatted, Urdu & Arabic integer inputs (default maxDecimalPlaces = 0)
        assertEquals(0, BigDecimal("1500").compareTo(UrduUtils.parseAmountStrict("1500").getOrThrow()))
        assertEquals(0, BigDecimal("1500").compareTo(UrduUtils.parseAmountStrict("1,500").getOrThrow()))
        assertEquals(0, BigDecimal("1500").compareTo(UrduUtils.parseAmountStrict("۱۵۰۰").getOrThrow()))
        // Decimal inputs rejected by default (integer-only mode), allowed only when maxDecimalPlaces > 0 (e.g., auditRate)
        assertTrue("Decimals rejected in default integer-only mode", UrduUtils.parseAmountStrict("100.50").isFailure)
        assertEquals(0, BigDecimal("987.50").compareTo(UrduUtils.parseAmountStrict("٩٨٧٫٥٠", maxDecimalPlaces = 2).getOrThrow()))
        assertEquals(0, BigDecimal("100.50").compareTo(UrduUtils.parseAmountStrict("100.50", maxDecimalPlaces = 2).getOrThrow()))

        // Empty input MUST remain null (distinguishable from zero)
        val emptyRes = UrduUtils.parseAmountStrict("")
        assertTrue(emptyRes.isSuccess)
        assertEquals(null, emptyRes.getOrThrow())
        assertEquals(0, BigDecimal.ZERO.compareTo(UrduUtils.parseAmountStrict("0").getOrThrow()))

        // Invalid inputs MUST fail with clear Urdu errors (never silently become 0)
        val invalidCases = listOf("ABC", "12XYZ", "--100", "1..50", "-50", "100.555", "100.5,0", "1,,000")
        for (bad in invalidCases) {
            val res = UrduUtils.parseAmountStrict(bad, allowNegative = false)
            assertTrue("Expected failure for invalid input '$bad'", res.isFailure)
            assertTrue(
                "Error message for '$bad' should be non-blank Urdu guidance",
                res.exceptionOrNull()?.message?.isNotBlank() == true
            )
        }
    }

    @Test
    fun audit_02_bigDecimalPrecisionAndCurrencyIsolation() {
        // 1. Repeated fractional additions (0.1 * 1000) without IEEE-754 floating-point drift
        val repeated = List(1000) { "0.1" }
        assertEquals(0, BigDecimal("100.0").compareTo(UrduUtils.sumAmounts(repeated)))
        assertEquals(0, BigDecimal("0.3").compareTo(UrduUtils.sumAmounts(listOf("0.1", "0.2"))))

        // 2. Large PKR amounts + cents precision
        val largeSum = UrduUtils.sumAmounts(listOf("999999999999.99", "0.01"))
        assertEquals(0, BigDecimal("1000000000000.00").compareTo(largeSum))

        // 3. Consistent HALF_UP rounding (integer default + explicit 2-decimal scale)
        assertEquals(BigDecimal("10"), UrduUtils.roundMoney(BigDecimal("10.4")))
        assertEquals(BigDecimal("11"), UrduUtils.roundMoney(BigDecimal("10.5")))
        assertEquals(BigDecimal("10.01"), UrduUtils.roundMoney(BigDecimal("10.005"), 2))
        assertEquals(BigDecimal("10.00"), UrduUtils.roundMoney(BigDecimal("10.004"), 2))
        // formatAmount always outputs integer (no decimals)
        assertEquals("1,235", UrduUtils.formatAmount(BigDecimal("1234.60")))
        assertEquals("1,234", UrduUtils.formatAmount(BigDecimal("1234.40")))

        // 4. CashBalanceTimeline exact BigDecimal opening cash
        val timelineState = HisaabState(
            journalEntries = listOf(
                JournalEntry("j1", 0, "2026-12-01", "Credit 1", debit = "", credit = "100.10"),
                JournalEntry("j2", 1, "2026-12-01", "Credit 2", debit = "", credit = "200.20"),
                JournalEntry("j3", 2, "2026-12-01", "Debit 1", debit = "50.05", credit = "")
            )
        )
        assertEquals(
            0,
            BigDecimal("250.25").compareTo(CashBalanceTimeline(timelineState).openingCashDecimal("2026-12-02"))
        )

        // 5. Currency isolation: mixing AED & PKR without explicit conversion MUST throw
        val aed = MonetaryAmount(BigDecimal("100.00"), "aed")
        val pkr = MonetaryAmount(BigDecimal("7800.00"), "pkr")
        var mixedThrew = false
        try {
            aed.plus(pkr)
        } catch (_: IllegalArgumentException) {
            mixedThrew = true
        }
        assertTrue("Mixing AED and PKR without conversion must fail", mixedThrew)

        // Explicit conversion succeeds with exact rounding
        val aedInPkr = aed.convertTo("pkr", BigDecimal("78.50"))
        assertEquals(0, BigDecimal("15650.00").compareTo(aedInPkr.plus(pkr).amount))
    }

    @Test
    fun audit_03_atomicTrashTransactionRollbackPreservesAllRecords() {
        val acc = KhataAccount(id = "k1", code = "2026-001", name = "Ali Traders")
        val entry = KhataEntry(id = "e1", khataId = "k1", date = "2026-12-27", debit = "5000")
        val initial = HisaabState(khataAccounts = listOf(acc), khataEntries = listOf(entry))

        // Stage 1 failure: trash insert throws -> in-memory state unchanged, zero data lost
        val failTrashInsert = AtomicTrashCoordinator.executeAtomic(
            initialState = initial,
            runInTransaction = { throw RuntimeException("Simulated disk full during trash insert") },
            nextState = { it.copy(khataAccounts = emptyList(), khataEntries = emptyList()) }
        )
        assertTrue(failTrashInsert.isFailure)
        assertEquals(1, initial.khataAccounts.size)
        assertEquals(1, initial.khataEntries.size)

        // Stage 2 success: transaction commits -> new state returned cleanly
        val successDelete = AtomicTrashCoordinator.executeAtomic(
            initialState = initial,
            runInTransaction = { /* committed */ },
            nextState = {
                it.copy(
                    khataAccounts = emptyList(),
                    khataEntries = emptyList(),
                    khataAccountTrash = listOf(
                        KhataAccountTrashItem(
                            id = acc.id,
                            code = acc.code,
                            name = acc.name,
                            entries = listOf(entry),
                            deletedAtMs = 1000L
                        )
                    )
                )
            }
        )
        assertTrue(successDelete.isSuccess)
        assertEquals(0, successDelete.getOrThrow().khataAccounts.size)
        assertEquals(1, successDelete.getOrThrow().khataAccountTrash.size)
        assertEquals(1, successDelete.getOrThrow().khataAccountTrash.first().entries.size)
    }

    @Test
    fun audit_04_keystoreAesGcmEncryptionAndHttpsEnforcement() {
        // 1. AES-256-GCM encryption/decryption & tamper rejection
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val secretToken = "eyJhbGciOiJIUzI1NiJ9.test-user-token.signature"
        val enc1 = SecureCredentialStore.encryptWithKey(key, secretToken)
        val enc2 = SecureCredentialStore.encryptWithKey(key, secretToken)
        assertTrue(enc1.startsWith(SecureCredentialStore.ENCRYPTED_PREFIX))
        assertNotEquals("Random IV must produce distinct ciphertexts", enc1, enc2)
        assertEquals(secretToken, SecureCredentialStore.decryptWithKey(key, enc1))
        assertEquals(secretToken, SecureCredentialStore.decryptWithKey(key, enc2))

        // Tampered ciphertext MUST be rejected by GCM authentication tag
        val tampered = enc1.dropLast(2) + if (enc1.endsWith("AA")) "BB" else "AA"
        assertEquals(null, SecureCredentialStore.decryptWithKey(key, tampered))

        // 2. HTTPS enforcement for remote hosts (local dev hosts still allowed)
        assertEquals("https://hisaab.example.com", CloudSyncManager.validateAndNormalizeBaseUrl("https://hisaab.example.com/"))
        assertEquals("https://hisaab.example.com", CloudSyncManager.validateAndNormalizeBaseUrl("hisaab.example.com"))
        assertEquals("http://localhost:3000", CloudSyncManager.validateAndNormalizeBaseUrl("http://localhost:3000"))
        assertEquals("http://10.0.2.2:3000", CloudSyncManager.validateAndNormalizeBaseUrl("http://10.0.2.2:3000"))

        var remoteHttpThrew = false
        try {
            CloudSyncManager.validateAndNormalizeBaseUrl("http://hisaab.example.com")
        } catch (_: IllegalArgumentException) {
            remoteHttpThrew = true
        }
        assertTrue("Remote cleartext HTTP must be rejected", remoteHttpThrew)
    }

    @Test
    fun audit_05_backupRoundTripIntegrityTrashAndCorruptionDetection() {
        val original = HisaabState(
            settings = AppSettings(title = "Mussafah Branch", lockedDates = setOf("2026-12-20")),
            parties = listOf(Party("Hangu Fax", "pkr", 0)),
            registerEntries = listOf(
                RegisterEntry("r1", 0, "2026-12-27", sender = "Ali", branch = "Hangu Fax", aed = "100.50", pkr = "7850")
            ),
            journalEntries = listOf(
                JournalEntry("j1", 0, "2026-12-27", detail = "Cash received", credit = "50000")
            ),
            cashCounts = mapOf("2026-12-27" to "50000"),
            khataAccounts = listOf(KhataAccount("k1", 0, "2026-001", "Zeeshan", currency = "aed")),
            khataEntries = listOf(KhataEntry("e1", "k1", 0, "2026-12-27", "14:30", "Invoice", debit = "250.75")),
            khataTrash = listOf(KhataTrashItem("t1", "k1", "Zeeshan", "2026-001", "2026-12-26", "10:00", "Deleted", debit = "10", deletedAtMs = 5000L)),
            khataAccountTrash = listOf(
                KhataAccountTrashItem("ak1", "2026-002", "Old Client", entries = emptyList(), deletedAtMs = 6000L)
            )
        )

        val json = BackupManager.exportToDesktopV4Json(original, "2026-12-27")
        val (restored, preview) = BackupManager.parseDesktopV4Json(json)
        assertEquals(original.settings.title, restored.settings.title)
        assertEquals(original.settings.lockedDates, restored.settings.lockedDates)
        assertEquals(1, restored.registerEntries.size)
        assertEquals("100.50", restored.registerEntries.first().aed)
        assertEquals(1, restored.khataTrash.size)
        assertEquals(1, restored.khataAccountTrash.size)
        assertEquals(1, preview.khataCount)

        // Tampered backup MUST fail SHA-256 integrity verification
        val tamperedJson = json.replace("250.75", "999.99")
        var tamperDetected = false
        try {
            BackupManager.parseDesktopV4Json(tamperedJson)
        } catch (_: IllegalArgumentException) {
            tamperDetected = true
        }
        assertTrue("Tampered backup JSON must fail integrity verification", tamperDetected)

        // Corrupted / truncated JSON MUST fail cleanly
        var corruptDetected = false
        try {
            BackupManager.parseDesktopV4Json("{ \"version\": 4, \"rows\": [")
        } catch (_: IllegalArgumentException) {
            corruptDetected = true
        }
        assertTrue("Corrupted JSON must be rejected", corruptDetected)

        // Legacy v4 backup without `integrity` block MUST still parse (backward compatibility)
        val legacyJson = """{"version":4,"title":"Legacy","branches":["P1"],"rows":[],"journal":{"rows":[],"cashCounts":{}},"khatas":[]}"""
        val (legacyState, _) = BackupManager.parseDesktopV4Json(legacyJson)
        assertEquals("Legacy", legacyState.settings.title)
        assertEquals(1, legacyState.parties.size)

        // Restore safety warning when candidate backup is smaller than current local state
        val warning = BackupManager.validateRestoreSafety(current = original, candidate = legacyState)
        assertTrue("Restoring smaller backup over larger dataset must produce a safety warning", warning != null)
    }

    @Test
    fun audit_06_largeDatasetPerformance10kRecords() {
        val khataEntries = List(10_000) { i ->
            KhataEntry(
                id = "e_$i",
                khataId = "k1",
                position = i,
                date = "2026-12-27",
                detail = "Tx #$i",
                debit = "10.25"
            )
        }
        val state = HisaabState(
            khataAccounts = listOf(KhataAccount("k1", 0, "2026-001", "Stress Client", currency = "aed")),
            khataEntries = khataEntries
        )
        val startMs = System.currentTimeMillis()
        val totalDebit = UrduUtils.sumAmounts(khataEntries.map { it.debit })
        val exported = BackupManager.exportToDesktopV4Json(state, "2026-12-27")
        val (restored, _) = BackupManager.parseDesktopV4Json(exported)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(0, BigDecimal("102500.00").compareTo(totalDebit))
        assertEquals(10_000, restored.khataEntries.size)
        assertTrue("10k-record sum + backup round-trip should complete quickly (was ${elapsedMs}ms)", elapsedMs < 15_000L)
    }

    @Test
    fun audit_07_dbVersionNonDestructiveUpgrade() {
        assertEquals(11, HisaabDbHelper.DB_VERSION)
    }

    @Test
    fun v243_fix01_persistSessionFailsCleanlyWhenTokenStorageFails() {
        var metadataCommitted = false
        val failed = CloudSyncManager.persistSessionAtomically(
            storeToken = { Result.failure(IllegalStateException("AndroidKeyStore unavailable")) },
            commitMetadata = {
                metadataCommitted = true
                true
            }
        )
        assertTrue("Login must fail if secure token storage fails", failed.isFailure)
        assertFalse("is_logged_in metadata must NOT be committed without a stored token", metadataCommitted)

        val succeeded = CloudSyncManager.persistSessionAtomically(
            storeToken = { Result.success(Unit) },
            commitMetadata = {
                metadataCommitted = true
                true
            }
        )
        assertTrue("Login succeeds once encrypted token is persisted", succeeded.isSuccess)
        assertTrue(metadataCommitted)
    }

    @Test
    fun v243_fix04_canonicalSortedKeyBackupChecksumAndLegacyCompatibility() {
        val objA = org.json.JSONObject().apply {
            put("z", 1)
            put("a", org.json.JSONObject().apply {
                put("second", "two")
                put("first", "one")
            })
        }
        val objB = org.json.JSONObject().apply {
            put("a", org.json.JSONObject().apply {
                put("first", "one")
                put("second", "two")
            })
            put("z", 1)
        }
        assertEquals(
            "Canonical JSON must produce identical strings regardless of key insertion order",
            BackupManager.canonicalizeJson(objA),
            BackupManager.canonicalizeJson(objB)
        )
        assertEquals(
            "Canonical SHA-256 must match regardless of key order",
            BackupManager.computeCanonicalDigest(objA),
            BackupManager.computeCanonicalDigest(objB)
        )

        // Existing pre-canonical v2.4.2 backup (integrity block without format="canonical-v1") must still parse
        val legacyRoot = org.json.JSONObject(
            """{"version":4,"title":"Early v2.4.2","branches":["P1"],"rows":[],"journal":{"rows":[],"cashCounts":{}},"khatas":[]}"""
        )
        legacyRoot.put(
            "integrity",
            org.json.JSONObject().apply {
                put("algorithm", "SHA-256")
                put("recordCount", 1)
                put("sha256", BackupManager.computePayloadDigest(legacyRoot))
            }
        )
        val (restoredLegacy, _) = BackupManager.parseDesktopV4Json(legacyRoot.toString())
        assertEquals("Early v2.4.2", restoredLegacy.settings.title)
    }

    @Test
    fun v244_fix04_slidingTokenRefreshWindowAndMaxLifetime() {
        val now = 1_700_000_000_000L
        val maxExp = now + 7L * 24L * 60L * 60L * 1000L

        // Fresh token (20h left) -> no refresh needed yet
        assertFalse(
            CloudSyncManager.shouldRefreshToken(
                nowMs = now,
                expiresAtMs = now + 20L * 60L * 60L * 1000L,
                maxExpiresAtMs = maxExp
            )
        )
        // Within 4h refresh window (2h left) and under maxExp -> refresh!
        assertTrue(
            CloudSyncManager.shouldRefreshToken(
                nowMs = now,
                expiresAtMs = now + 2L * 60L * 60L * 1000L,
                maxExpiresAtMs = maxExp
            )
        )
        // Already capped at maxExp -> do not spin refresh calls
        assertFalse(
            CloudSyncManager.shouldRefreshToken(
                nowMs = now,
                expiresAtMs = maxExp,
                maxExpiresAtMs = maxExp
            )
        )
        // Parse maxExpiresAt from server login/refresh response
        val session = CloudSyncManager.parseAuthSession(
            """{"username":"admin","isAdmin":true,"token":"tok.sig","expiresAt":${now + 3600_000L},"maxExpiresAt":$maxExp}""",
            fallbackUsername = "admin",
            nowMs = now
        )
        assertEquals(maxExp, session.maxExpiresAtMs)
        assertFalse(session.isExpired(now))
        assertTrue(session.isExpired(maxExp + 1))
    }

    @Test
    fun v244_fix05_gzipSyncPayloadCompressionRoundTrip() {
        val raw = """{"revision":5,"state":{"version":4,"rows":[${(1..200).joinToString(",") { "{\"id\":\"$it\",\"sender\":\"Ali\"}" }}]}}"""
        val rawBytes = raw.toByteArray(Charsets.UTF_8)
        val compressed = CloudSyncManager.gzipPayload(rawBytes)
        assertTrue("Gzip should significantly shrink repetitive JSON payloads", compressed.size < rawBytes.size / 3)

        val decompressed = java.util.zip.GZIPInputStream(compressed.inputStream()).use { it.readBytes() }.toString(Charsets.UTF_8)
        assertEquals(raw, decompressed)
    }

    // =========================================================================================
    // v2.5.0 10-Point Audit Fixes Tests
    // =========================================================================================

    @Test
    fun v250_fix02_backupParsingNeverDropsDuplicatesOrSilentlyReplacesInvalidDates() {
        val trickyJson = """
            {
              "version": 4,
              "title": "Audit Test",
              "auditRate": "78.5",
              "auditFee": "15",
              "branches": ["P1"],
              "rows": [
                {"id": "r1", "entryDate": "2026-12-27", "sender": "A", "branch": "P1", "pkr": "1000"},
                {"id": "r1", "entryDate": "not-a-date", "sender": "B", "branch": "P1", "pkr": "BAD_AMT"}
              ],
              "journal": {
                "rows": [
                  {"id": "j1", "date": "2026-12-27", "detail": "One", "debit": "100"},
                  {"id": "j1", "date": "2026-12-27", "detail": "Two", "credit": "200"}
                ],
                "cashCounts": {}
              },
              "khatas": [
                {"id": "k1", "code": "2026-001", "name": "Ali", "rows": [{"id": "e1", "date": "2026-12-27", "debit": "500"}]},
                {"id": "k1", "code": "2026-001", "name": "Bilal", "rows": [{"id": "e1", "date": "bad-date", "credit": "300"}]}
              ]
            }
        """.trimIndent()
        val (parsed, preview) = BackupManager.parseDesktopV4Json(
            rawJson = trickyJson,
            sourceFileName = "Hisaab-ali-dev1-2026-12-27.json",
            sourceUsername = "ali"
        )
        // Zero records dropped!
        assertEquals(2, parsed.registerEntries.size)
        assertEquals(2, parsed.journalEntries.size)
        assertEquals(2, parsed.khataAccounts.size)
        assertEquals(2, parsed.khataEntries.size)
        // Duplicate code renamed & unique
        assertNotEquals(parsed.khataAccounts[0].code, parsed.khataAccounts[1].code)
        assertEquals(1, preview.renamedCodes)
        assertTrue(preview.reassignedIds >= 3)
        // Invalid dates preserved & flagged (NOT silently overwritten with todayIso!)
        assertEquals("not-a-date", parsed.registerEntries[1].entryDate)
        assertEquals("bad-date", parsed.khataEntries[1].date)
        assertEquals(2, preview.flaggedDates)
        assertEquals(1, preview.flaggedAmounts)
        assertEquals("Hisaab-ali-dev1-2026-12-27.json", preview.sourceFileName)
        assertEquals("ali", preview.sourceUsername)
        // Audit params preserved in backup
        assertEquals("78.5", parsed.settings.auditRate)
        assertEquals("15", parsed.settings.auditFee)
    }

    @Test
    fun v250_fix03_syncMergeReportsConflictsAndPreservesOrphanedEntries() {
        val baseAcc = KhataAccount("k1", 0, "2026-001", "Ali")
        val baseEntry = KhataEntry("e1", "k1", 0, "2026-12-20", "09:00", "Base", debit = "100")
        val baseState = HisaabState(
            parties = listOf(Party("BranchA", "pkr", 0)),
            khataAccounts = listOf(baseAcc),
            khataEntries = listOf(baseEntry)
        )
        // Device A (server): deleted k1 & edited e1? Actually server deleted k1; Device B (local) added e2 under k1 & edited e1
        val serverState = HisaabState(
            parties = listOf(Party("BranchB", "pkr", 0)),
            registerEntries = listOf(RegisterEntry("r1", 0, "2026-12-27", sender = "S", branch = "BranchA", pkr = "500")),
            khataAccounts = emptyList(),
            khataEntries = emptyList()
        )
        val localState = HisaabState(
            parties = listOf(Party("BranchA", "pkr", 0)),
            khataAccounts = listOf(baseAcc),
            khataEntries = listOf(
                baseEntry,
                KhataEntry("e2", "k1", 1, "2026-12-27", "10:00", "New entry on phone", debit = "250")
            )
        )
        val report = CloudSyncManager.mergeStatesWithReport(
            server = serverState,
            local = localState,
            base = mapOf("khataAccounts" to setOf("k1"), "khataEntries" to setOf("e1"), "parties" to setOf("BranchA")),
            baseState = baseState
        )
        // e2 MUST NOT be dropped! It must be moved to a dedicated recovery account preserving name & currency
        val expectedRecoveryId = "${ORPHAN_KHATA_ID}_k1"
        val recoveryAcc = report.mergedState.khataAccounts.find { it.id == expectedRecoveryId }
        assertTrue("Recovery khata account must be created for orphaned entry", recoveryAcc != null)
        assertTrue("Recovery account must preserve original name", recoveryAcc!!.name.contains("Ali"))
        assertEquals("pkr", recoveryAcc.currency)
        assertTrue("New entry e2 must be preserved under per-account recovery id", report.mergedState.khataEntries.any { it.id == "e2" && it.khataId == expectedRecoveryId })
        assertTrue("Orphan notice must be surfaced to user", report.orphanedEntries.isNotEmpty())
    }

    @Test
    fun fix01_orphanedKhataEntriesStaySeparatePerOriginalAccountWithNameAndCurrency() {
        val accPkr = KhataAccount("k_pkr", 0, "2026-001", "Peshawar Trader", mobile = "0300111", currency = "pkr")
        val accAed = KhataAccount("k_aed", 1, "2026-002", "Dubai Gold", mobile = "0500222", currency = "aed")
        val baseState = HisaabState(
            khataAccounts = listOf(accPkr, accAed),
            khataEntries = emptyList()
        )
        // Server deleted both accounts; local added new entries to each before syncing
        val serverState = HisaabState(
            khataAccounts = emptyList(),
            khataEntries = emptyList()
        )
        val localState = HisaabState(
            khataAccounts = listOf(accPkr, accAed),
            khataEntries = listOf(
                KhataEntry("e_pkr", "k_pkr", 0, "2026-12-29", "10:00", "PKR bill", debit = "5000"),
                KhataEntry("e_aed", "k_aed", 1, "2026-12-29", "10:05", "AED bill", credit = "300")
            )
        )
        val report = CloudSyncManager.mergeStatesWithReport(
            server = serverState,
            local = localState,
            base = mapOf("khataAccounts" to setOf("k_pkr", "k_aed")),
            baseState = baseState
        )

        val recPkrId = "${ORPHAN_KHATA_ID}_k_pkr"
        val recAedId = "${ORPHAN_KHATA_ID}_k_aed"
        val recPkr = report.mergedState.khataAccounts.find { it.id == recPkrId }
        val recAed = report.mergedState.khataAccounts.find { it.id == recAedId }

        assertTrue("PKR recovery account must exist separately", recPkr != null)
        assertTrue("AED recovery account must exist separately", recAed != null)
        assertEquals(2, report.mergedState.khataAccounts.size)
        assertTrue(recPkr!!.name.contains("Peshawar Trader"))
        assertEquals("pkr", recPkr.currency)
        assertEquals("0300111", recPkr.mobile)
        assertTrue(recAed!!.name.contains("Dubai Gold"))
        assertEquals("aed", recAed.currency)
        assertEquals("0500222", recAed.mobile)

        assertTrue(report.mergedState.khataEntries.any { it.id == "e_pkr" && it.khataId == recPkrId })
        assertTrue(report.mergedState.khataEntries.any { it.id == "e_aed" && it.khataId == recAedId })
        assertEquals(2, report.orphanedEntries.size)
    }

    @Test
    fun fix02_khataCodeCollisionKeepsAlreadySyncedCodeAndAddsNotice() {
        val syncedAcc = KhataAccount("k_synced", 0, "2026-005", "Synced Customer", currency = "pkr")
        val newServerAcc = KhataAccount("k_new", 0, "2026-005", "New Customer", currency = "pkr")
        val baseState = HisaabState(khataAccounts = listOf(syncedAcc))
        // Put k_new first in server list to prove priority is based on synced base status, not list order
        val serverState = HisaabState(khataAccounts = listOf(newServerAcc, syncedAcc))
        val localState = HisaabState(khataAccounts = listOf(syncedAcc))

        val report = CloudSyncManager.mergeStatesWithReport(
            server = serverState,
            local = localState,
            base = mapOf("khataAccounts" to setOf("k_synced")),
            baseState = baseState
        )

        val mergedSynced = report.mergedState.khataAccounts.first { it.id == "k_synced" }
        val mergedNew = report.mergedState.khataAccounts.first { it.id == "k_new" }
        assertEquals("Already-synced account must keep its original code", "2026-005", mergedSynced.code)
        assertTrue("New colliding account must be renumbered", mergedNew.code != "2026-005" && mergedNew.code.isNotBlank())
        assertTrue(
            "Renumbering must emit a visible sync notice",
            report.conflicts.any { it.contains("New Customer") && it.contains("2026-005") && it.contains(mergedNew.code) }
        )
    }

    @Test
    fun v250_fix04_currencyTotalsNeverMixPkrAndAed() {
        val items = listOf(
            MonetaryAmount(BigDecimal("5000"), "pkr"),
            MonetaryAmount(BigDecimal("2500"), "pkr"),
            MonetaryAmount(BigDecimal("100.50"), "aed"),
            MonetaryAmount(BigDecimal("49.50"), "aed")
        )
        val grouped = UrduUtils.sumByCurrency(items)
        assertEquals(2, grouped.size)
        assertEquals(0, BigDecimal("7500").compareTo(grouped["pkr"]!!.amount))
        assertEquals(0, BigDecimal("150.00").compareTo(grouped["aed"]!!.amount))
        val formatted = UrduUtils.formatCurrencyTotals(grouped)
        assertTrue("Formatted totals must include PKR separately", formatted.contains("PKR"))
        assertTrue("Formatted totals must include AED separately", formatted.contains("AED"))
    }

    @Test
    fun v250_fix05_urduAmountInWordsFullNoTruncation() {
        assertEquals("ایک لاکھ پچاس ہزار", UrduUtils.amountToUrduShort("150000"))
        assertEquals("ایک لاکھ ننانوے ہزار نو سو ننانوے", UrduUtils.amountToUrduShort("199999"))
        assertEquals("دو لاکھ پچاس ہزار", UrduUtils.amountToUrduShort("250000"))
        assertEquals("ایک لاکھ", UrduUtils.amountToUrduShort("100000"))
        assertEquals("ایک ہزار ایک", UrduUtils.amountToUrduShort("1001"))
        assertEquals("صفر", UrduUtils.amountToUrduShort("0"))
        assertEquals("ایک سو اکیاون", UrduUtils.amountToUrduShort("150.50"))
        assertEquals("منفی پانچ سو", UrduUtils.amountToUrduShort("-500"))
    }

    @Test
    fun v250_fix06_driveRestoreNeverFallsBackToOtherUserAndPaginates() {
        val files = listOf(
            DriveBackupFile("f1", "Hisaab-otheruser-dev1-2026-12-27_12-00-00.json", "2026-12-27T12:00:00Z", 500)
        )
        val selected = GoogleDriveBackupManager.selectLatestBackupForUser(files, "ali")
        assertEquals("Must NEVER fall back to another user's backup", null, selected)
        assertEquals("otheruser", GoogleDriveBackupManager.extractUsernameFromBackupName(files[0].name))

        // Pagination collects across multiple nextPageToken pages
        var calls = 0
        val all = GoogleDriveBackupManager.collectPaginatedBackups { token ->
            calls++
            when (token) {
                null -> listOf(DriveBackupFile("1", "a.json", "", 10)) to "page2"
                "page2" -> listOf(DriveBackupFile("2", "b.json", "", 20)) to null
                else -> emptyList<DriveBackupFile>() to null
            }
        }
        assertEquals(2, calls)
        assertEquals(listOf("1", "2"), all.map { it.id })
    }

    @Test
    fun v250_fix07_missingExpiryIsExpiredAndRefreshGuardedBySessionGen() {
        val missingExpSession = ParsedAuthSession(
            username = "admin",
            isAdmin = true,
            token = "valid.sig",
            expiresAtMs = 0L
        )
        assertTrue("expiresAtMs == 0 must be treated as EXPIRED", missingExpSession.isExpired(1_000_000L))
        assertFalse("Logout/session change during in-flight refresh must block commit", CloudSyncManager.shouldCommitRefresh(1L, 2L, true))
        assertFalse("Logged out during in-flight refresh must block commit", CloudSyncManager.shouldCommitRefresh(1L, 1L, false))
        assertTrue("Same active session allows refresh commit", CloudSyncManager.shouldCommitRefresh(2L, 2L, true))
    }

    @Test
    fun v250_fix08_and_09_and_10_commaValidationGzipFallbackAndTimeSorting() {
        // Fix #8: Malformed comma grouping "12,34" MUST be rejected!
        assertTrue("Malformed comma '12,34' must fail", UrduUtils.parseAmountStrict("12,34").isFailure)
        assertTrue("Valid Pakistani grouping '1,50,000' must pass", UrduUtils.parseAmountStrict("1,50,000").isSuccess)
        assertTrue("Valid Intl grouping '150,000' must pass", UrduUtils.parseAmountStrict("150,000").isSuccess)
        assertTrue("Invalid stored amount flagged", UrduUtils.isInvalidStoredAmount("12,34"))
        assertFalse("Valid stored amount not flagged", UrduUtils.isInvalidStoredAmount("1500.50"))

        // Fix #9: Gzip fallback triggers on 400/415/501
        assertTrue(CloudSyncManager.shouldFallbackFromGzip(400))
        assertTrue(CloudSyncManager.shouldFallbackFromGzip(415))
        assertTrue(CloudSyncManager.shouldFallbackFromGzip(501))
        assertFalse(CloudSyncManager.shouldFallbackFromGzip(409))

        // Fix #10: Time normalization ensures "9:00" sorts before "10:00"
        val entries = listOf(
            KhataEntry("e2", "k1", 0, "2026-12-27", "10:00", "Ten"),
            KhataEntry("e1", "k1", 1, "2026-12-27", "9:00", "Nine")
        ).sortedChronologically()
        assertEquals(listOf("e1", "e2"), entries.map { it.id })
        assertEquals("09:00", UrduUtils.normalizeTime24("9:00"))
    }

    @Test
    fun v253_jpgPagingNeverEmitsEmptyTrailingPage() {
        // Portrait 794 CSS px @ 3x density = 2382 viewWidthPx, target 2160px wide -> maxSrcSliceH ~= 2140 px.
        // Real content ends at 1950 px (fits in 1 page), but trailing CSS padding/viewport inflates total height to 2400 px.
        val pages = HisaabPrintManager.planJpgPages(
            viewWidthPx = 2382,
            fullContentHeightPx = 2400,
            targetBitmapWidth = 2160,
            rowBottomsPx = listOf(400, 800, 1200, 1600, 1950),
            lastContentBottomPx = 1950
        )
        assertEquals("Trailing whitespace must NOT spawn an empty 2nd JPG page", 1, pages.size)
        assertEquals(0, pages[0].srcTopPx)
        assertTrue("Single page must cover all real content", pages[0].srcHeightPx >= 1950)
    }

    @Test
    fun v254_tabBackStackNavigatesBackThroughTabsToDashboard() {
        val stack = com.ishtiaquddin.hisaab.ui.TabBackStack(com.ishtiaquddin.hisaab.ui.MainTab.DASHBOARD)
        stack.navigateTo(com.ishtiaquddin.hisaab.ui.MainTab.REGISTER)
        stack.navigateTo(com.ishtiaquddin.hisaab.ui.MainTab.JOURNAL)
        stack.navigateTo(com.ishtiaquddin.hisaab.ui.MainTab.KHATA)
        // Duplicate navigation to current tab must not pollute stack
        stack.navigateTo(com.ishtiaquddin.hisaab.ui.MainTab.KHATA)

        assertEquals(com.ishtiaquddin.hisaab.ui.MainTab.JOURNAL, stack.popBack())
        assertEquals(com.ishtiaquddin.hisaab.ui.MainTab.REGISTER, stack.popBack())
        assertEquals(com.ishtiaquddin.hisaab.ui.MainTab.DASHBOARD, stack.popBack())
        // At root Dashboard with empty history, popBack returns null (triggers double-back exit)
        assertEquals(null, stack.popBack())
    }

    @Test
    fun v257_khataCalculatorPercentOperatorWorksForAllOperations() {
        // 50000 × 2% = 1000 (previously rounded 0.02 -> 0!)
        val mulPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("50000×2")
        assertEquals("50000×0.02", mulPct)
        assertEquals("1000", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(mulPct!!))

        // 100000 × 2.5% = 2500
        val decMulPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("100000×2.5")
        assertEquals("100000×0.025", decMulPct)
        assertEquals("2500", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(decMulPct!!))

        // 10000 + 5% = 10500
        val addPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("10000+5")
        assertEquals("10000+500", addPct)
        assertEquals("10500", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(addPct!!))

        // 10000 - 10% = 9000
        val subPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("10000-10")
        assertEquals("10000-1000", subPct)
        assertEquals("9000", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(subPct!!))

        // 1000 ÷ 10% = 10000
        val divPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("1000÷10")
        assertEquals("1000÷0.1", divPct)
        assertEquals("10000", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(divPct!!))

        // Standalone 50% = 0.5 (not rounded to 1)
        assertEquals("0.5", com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("50"))

        // Fractional final evaluation rounds cleanly to integer so integer-only Save succeeds
        val fracPct = com.ishtiaquddin.hisaab.ui.screens.applyCalcPercent("150+5")
        assertEquals("150+7.5", fracPct)
        assertEquals("158", com.ishtiaquddin.hisaab.ui.screens.evaluateAmountExpression(fracPct!!))
    }

    @Test
    fun v258_profilePhotoPersistsInBackupAndSyncsAcrossDevices() {
        val samplePhoto = "FAKE_BASE64_AVATAR_DATA_123"
        val original = HisaabState(
            settings = AppSettings(title = "Hisaab Pro", profilePhotoBase64 = samplePhoto)
        )
        val json = BackupManager.exportToDesktopV4Json(original, "2026-12-28")
        val (parsed, _) = BackupManager.parseDesktopV4Json(json)
        assertEquals(samplePhoto, parsed.settings.profilePhotoBase64)

        // 3-way sync: device A uploaded photo, device B has blank base -> merged keeps uploaded photo
        val base = HisaabState(settings = AppSettings(profilePhotoBase64 = ""))
        val server = HisaabState(settings = AppSettings(profilePhotoBase64 = samplePhoto))
        val local = HisaabState(settings = AppSettings(profilePhotoBase64 = ""))
        val report = CloudSyncManager.mergeStatesWithReport(
            server = server,
            local = local,
            base = emptyMap(),
            baseState = base
        )
        assertEquals(samplePhoto, report.mergedState.settings.profilePhotoBase64)
    }

    @Test
    fun v2522_perUserGoogleDriveBindingIsIsolatedAcrossUsers() {
        val store = mutableMapOf<String, String>()
        GoogleDriveBackupManager.bindAccountToMap(store, "userA", "usera@gmail.com", "User A")
        assertEquals("usera@gmail.com", GoogleDriveBackupManager.getAccountFromMap(store, "userA")?.email)

        // Switching to User B on the same phone MUST NOT expose User A's Gmail
        assertEquals(null, GoogleDriveBackupManager.getAccountFromMap(store, "userB"))

        // User B connects their own Gmail
        GoogleDriveBackupManager.bindAccountToMap(store, "userB", "userb@gmail.com", "User B")
        assertEquals("userb@gmail.com", GoogleDriveBackupManager.getAccountFromMap(store, "userB")?.email)

        // Switching back to User A still has User A's own Gmail
        assertEquals("usera@gmail.com", GoogleDriveBackupManager.getAccountFromMap(store, "userA")?.email)

        // Logged-out blank user MUST NOT expose any Gmail
        assertEquals(null, GoogleDriveBackupManager.getAccountFromMap(store, ""))
    }

    @Test
    fun v2523_chatThreadsAndMessagesParsePresenceTypingAndUnread() {
        val threadsJson = """
            {
              "status": "ok",
              "unreadTotal": 2,
              "threads": [
                {
                  "username": "wahab",
                  "isAdmin": false,
                  "isOnline": true,
                  "isTyping": true,
                  "unreadCount": 2,
                  "lastMessage": "Salam",
                  "lastMessageFromMe": false,
                  "lastMessageAtMs": 1735400000000
                }
              ]
            }
        """.trimIndent()
        val (threads, unread) = CloudSyncManager.parseChatThreadsJson(threadsJson)
        assertEquals(2, unread)
        assertEquals(1, threads.size)
        assertTrue(threads[0].isOnline)
        assertTrue(threads[0].isTyping)
        assertEquals("wahab", threads[0].username)

        val msgsJson = """
            {
              "status": "ok",
              "peer": { "username": "wahab", "isOnline": true, "lastSeenMs": 1735400000000, "isTyping": false },
              "messages": [
                { "id": "m1", "fromUsername": "admin", "toUsername": "wahab", "text": "Hi", "fromMe": true, "isRead": true, "createdAtMs": 1735400000000 }
              ]
            }
        """.trimIndent()
        val resp = CloudSyncManager.parseChatMessagesJson(msgsJson)
        assertTrue(resp.isOnline)
        assertFalse(resp.isTyping)
        assertEquals(1, resp.messages.size)
        assertEquals("Hi", resp.messages[0].text)
        assertTrue(resp.messages[0].isRead)
    }

    @Test
    fun v2524_chatE2eeEncryptsDecryptsAndRejectsWrongKey() {
        val (pubA, privA) = ChatE2EECrypto.generateKeyPair()
        val (pubB, privB) = ChatE2EECrypto.generateKeyPair()
        val (_, privC) = ChatE2EECrypto.generateKeyPair()

        val secretMsg = "Hisaab 25,000 PKR jama ho gaya"
        val encrypted = ChatE2EECrypto.encrypt(
            plaintext = secretMsg,
            myPrivBase64 = privA,
            peerPubBase64 = pubB,
            userA = "admin",
            userB = "wahab"
        )

        // Ciphertext stored on server must NOT contain plaintext
        assertTrue(ChatE2EECrypto.isEncryptedPayload(encrypted))
        assertFalse(encrypted.contains("25,000"))
        assertFalse(encrypted.contains("Hisaab"))

        // Receiver B decrypts with privB + pubA
        val decryptedByB = ChatE2EECrypto.decrypt(encrypted, privB, pubA, "wahab", "admin")
        assertTrue(decryptedByB.isSuccess)
        assertEquals(secretMsg, decryptedByB.getOrThrow())

        // Sender A can also decrypt their own sent message with privA + pubB
        val decryptedByA = ChatE2EECrypto.decrypt(encrypted, privA, pubB, "admin", "wahab")
        assertEquals(secretMsg, decryptedByA.getOrThrow())

        // A third party C (or server) CANNOT decrypt it
        val decryptedByC = ChatE2EECrypto.decrypt(encrypted, privC, pubA, "admin", "wahab")
        assertTrue("Unauthorized key must fail AES-GCM authentication", decryptedByC.isFailure)
    }

    @Test
    fun v2526_pusherChannelNameAndEventParsingWork() {
        assertEquals("private-user-ishu_khan", CloudSyncManager.pusherChannelNameFor("Ishu Khan"))
        val newMsgRaw = """
            {
              "fromUsername": "wahab",
              "message": {
                "id": "m99",
                "fromUsername": "wahab",
                "toUsername": "admin",
                "text": "E2EE1:abc:xyz",
                "fromMe": false,
                "isRead": false,
                "createdAtMs": 1735400001000
              }
            }
        """.trimIndent()
        val parsedMsg = com.ishtiaquddin.hisaab.data.PusherChatSocket.parseNewMessageEvent(newMsgRaw)
        assertTrue(parsedMsg != null)
        assertEquals("wahab", parsedMsg!!.first)
        assertEquals("E2EE1:abc:xyz", parsedMsg.second.text)

        val typingRaw = """{"fromUsername":"wahab","isTyping":true}"""
        val parsedTyping = com.ishtiaquddin.hisaab.data.PusherChatSocket.parseTypingEvent(typingRaw)
        assertEquals("wahab" to true, parsedTyping)
    }

    @Test
    fun v2528_chatNotificationWorkerFingerprintAndFormattingHideCiphertext() {
        val t1 = com.ishtiaquddin.hisaab.data.ChatThreadSummary(
            username = "wahab",
            isAdmin = false,
            unreadCount = 1,
            lastMessage = "E2EE1:abc:secretcipher",
            lastMessageAtMs = 1000L
        )
        val t2 = com.ishtiaquddin.hisaab.data.ChatThreadSummary(
            username = "ali",
            isAdmin = false,
            unreadCount = 2,
            lastMessage = "E2EE1:def:secretcipher2",
            lastMessageAtMs = 2000L
        )
        val fpA = com.ishtiaquddin.hisaab.data.ChatNotificationWorker.computeUnreadFingerprint(listOf(t1, t2))
        val fpB = com.ishtiaquddin.hisaab.data.ChatNotificationWorker.computeUnreadFingerprint(listOf(t2, t1))
        assertEquals(fpA, fpB)
        assertTrue(fpA.isNotBlank())

        val (singleTitle, singleBody) = com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(t1))
        assertEquals("wahab", singleTitle)
        assertFalse(singleBody.contains("E2EE1:"))
        assertEquals("New encrypted message", singleBody)

        val (multiTitle, multiBody) = com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(t1, t2))
        assertEquals("Hisaab Chat (3)", multiTitle)
        assertTrue(multiBody.contains("wahab") && multiBody.contains("ali"))
    }

    @Test
    fun v2532_chatE2EEBytesRoundTripWorks() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()
        val sampleBytes = byteArrayOf(1, 2, 3, -120, 42, 99, 0, 127)
        val encrypted = ChatE2EECrypto.encryptBytes(
            plainBytes = sampleBytes,
            myPrivBase64 = alice.second,
            peerPubBase64 = bob.first,
            userA = "alice",
            userB = "bob"
        )
        assertTrue(encrypted.startsWith("E2EE1:"))
        val decrypted = ChatE2EECrypto.decryptBytes(
            payload = encrypted,
            myPrivBase64 = bob.second,
            peerPubBase64 = alice.first,
            userA = "bob",
            userB = "alice"
        ).getOrThrow()
        assertTrue(sampleBytes.contentEquals(decrypted))
    }

    @Test
    fun fix03_appLockRelocksOnBackgroundReturnButAllowsExternalPickersAndRotation() {
        // Returning from normal background -> must lock
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = true,
                externalFlowSuppressed = false,
                elapsedBackgroundMs = 2_000L
            )
        )
        // Rotation never sets wasBackgrounded -> must NOT lock
        assertFalse(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = false,
                externalFlowSuppressed = false,
                elapsedBackgroundMs = 0L
            )
        )
        // Returning from file picker / Google Sign-In within grace window -> must NOT lock
        assertFalse(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = true,
                externalFlowSuppressed = true,
                elapsedBackgroundMs = 30_000L
            )
        )
        // Returning long after grace window expires -> must lock even if suppressed earlier
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = true,
                externalFlowSuppressed = true,
                elapsedBackgroundMs = com.ishtiaquddin.hisaab.ui.AppLockPolicy.EXTERNAL_FLOW_GRACE_MS + 1_000L
            )
        )
    }

    @Test
    fun fix04_recycleBinSyncedTombstonesPreventOldTrashResurrectionAndRoundTripInBackup() {
        val trashEntry = KhataTrashItem("t1", "k1", "Ali", "2026-001", "2026-12-28", "10:00", "Old", debit = "100", deletedAtMs = 1_000L)
        val trashAcc = KhataAccountTrashItem("at1", "2026-002", "Deleted Acc", deletedAtMs = 2_000L)

        // Server still has old trash; local permanently deleted both at ts = 5_000L
        val server = HisaabState(
            khataTrash = listOf(trashEntry),
            khataAccountTrash = listOf(trashAcc)
        )
        val local = HisaabState(
            khataTrash = emptyList(),
            khataAccountTrash = emptyList(),
            deletedKhataTrashIds = mapOf("t1" to 5_000L),
            deletedKhataAccountTrashIds = mapOf("at1" to 5_000L)
        )
        val merged = CloudSyncManager.mergeStates(server = server, local = local, base = emptyMap())
        assertTrue("Permanently deleted entry trash must not resurrect", merged.khataTrash.isEmpty())
        assertTrue("Permanently deleted account trash must not resurrect", merged.khataAccountTrash.isEmpty())
        assertEquals(5_000L, merged.deletedKhataTrashIds["t1"])
        assertEquals(5_000L, merged.deletedKhataAccountTrashIds["at1"])

        // Verify backward-compatible JSON backup round-trip preserves tombstones
        val json = BackupManager.exportToDesktopV4Json(merged, "2026-12-29")
        val (restored, _) = BackupManager.parseDesktopV4Json(json)
        assertEquals(5_000L, restored.deletedKhataTrashIds["t1"])
        assertEquals(5_000L, restored.deletedKhataAccountTrashIds["at1"])
    }

    @Test
    fun fix05_findLockedDatesForPartyBlocksRenameOrDeleteOnLockedDates() {
        val state = HisaabState(
            settings = AppSettings(lockedDates = setOf("2026-12-28")),
            parties = listOf(Party("BranchA", "pkr", 0), Party("BranchB", "pkr", 1)),
            registerEntries = listOf(
                RegisterEntry("r1", 0, "2026-12-28", branch = "BranchA", pkr = "500"),
                RegisterEntry("r2", 1, "2026-12-29", branch = "BranchB", pkr = "300")
            )
        )
        assertEquals(listOf("2026-12-28"), HisaabRepository.findLockedDatesForParty(state, "BranchA"))
        assertTrue(HisaabRepository.findLockedDatesForParty(state, "BranchB").isEmpty())
    }

    @Test
    fun fix06_pinAttemptLimiterIncreasesLockoutDelaysAndTracksRemainingTime() {
        val now = 1_000_000L
        assertEquals(0L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(1))
        assertEquals(0L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(2))
        assertEquals(15_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(3))
        assertEquals(30_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(4))
        assertEquals(60_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(5))
        assertEquals(300_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(6))
        assertEquals(900_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.lockoutDelayMsForFailures(7))

        val (attempts3, lockoutUntil3) = com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.recordFailure(2, now)
        assertEquals(3, attempts3)
        assertEquals(now + 15_000L, lockoutUntil3)
        assertEquals(10_000L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.remainingLockoutMs(lockoutUntil3, now + 5_000L))
        assertEquals(0L, com.ishtiaquddin.hisaab.ui.PinAttemptLimiter.remainingLockoutMs(lockoutUntil3, now + 20_000L))
    }

    @Test
    fun hardening_e2eeFingerprintAndSafetyNumberAreDeterministicAndDetectKeySubstitution() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()
        val mallory = ChatE2EECrypto.generateKeyPair()

        assertTrue(ChatE2EECrypto.isValidPublicKey(alice.first))
        assertFalse(ChatE2EECrypto.isValidPublicKey("not-a-valid-key"))

        val fpBob = ChatE2EECrypto.publicKeyFingerprint(bob.first)
        val fpMallory = ChatE2EECrypto.publicKeyFingerprint(mallory.first)
        assertTrue(fpBob.isNotBlank())
        assertTrue("Substituted key must produce a different fingerprint", fpBob != fpMallory)

        val safetyAliceView = ChatE2EECrypto.safetyNumber(alice.first, bob.first, "Alice", "Bob")
        val safetyBobView = ChatE2EECrypto.safetyNumber(bob.first, alice.first, "bob", "alice")
        assertEquals("Both peers must see the exact same 60-digit safety number", safetyAliceView, safetyBobView)

        val safetyMitm = ChatE2EECrypto.safetyNumber(alice.first, mallory.first, "Alice", "Bob")
        assertTrue("MITM key substitution must change the safety number", safetyAliceView != safetyMitm)
    }

    @Test
    fun hardening_e2eePreventsDowngradeAndRejectsMalformedCiphertext() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()

        val encrypted = ChatE2EECrypto.encrypt("Salam 5000", alice.second, bob.first, "alice", "bob")
        val ok = ChatE2EECrypto.decryptWithStatus(encrypted, bob.second, alice.first, "bob", "alice", allowLegacyPlaintext = false)
        assertTrue(ok is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Encrypted)
        assertEquals("Salam 5000", (ok as com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Encrypted).plaintext)

        // Legacy plaintext is explicitly distinguished (not reported as Encrypted)
        val legacy = ChatE2EECrypto.decryptWithStatus("Old message", bob.second, alice.first, "bob", "alice", allowLegacyPlaintext = true)
        assertTrue(legacy is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.LegacyPlaintext)

        // Strict mode rejects unencrypted downgrade payloads
        val downgraded = ChatE2EECrypto.decryptWithStatus("Downgraded plain", bob.second, alice.first, "bob", "alice", allowLegacyPlaintext = false)
        assertTrue(downgraded is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed)

        // Malformed or tampered E2EE1 payload is always rejected
        val malformed = ChatE2EECrypto.decryptWithStatus("E2EE1:bad:cipher", bob.second, alice.first, "bob", "alice", allowLegacyPlaintext = true)
        assertTrue(malformed is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed)
    }

    @Test
    fun hardening_accountingRegressionRealisticMultiCurrencyDataset() {
        val state = HisaabState(
            settings = AppSettings(title = "Production Ledger", auditRate = "75.50", auditFee = "10", lockedDates = setOf("2026-12-28")),
            parties = listOf(Party("Peshawar", "pkr", 0), Party("Kabul", "afn", 1)),
            registerEntries = listOf(
                RegisterEntry("r1", 0, "2026-12-28", sender = "Ali", branch = "Peshawar", aed = "100.50", pkr = "7550"),
                RegisterEntry("r2", 1, "2026-12-29", sender = "Khan", branch = "Kabul", aed = "200.25", pkr = "15000")
            ),
            journalEntries = listOf(
                JournalEntry("j1", 0, "2026-12-29", detail = "Opening", credit = "50000"),
                JournalEntry("j2", 1, "2026-12-29", detail = "Expense", debit = "12500")
            ),
            khataAccounts = listOf(
                KhataAccount("k1", 0, "2026-001", "Peshawar Trader", currency = "pkr"),
                KhataAccount("k2", 1, "2026-002", "Dubai Gold", currency = "aed")
            ),
            khataEntries = listOf(
                KhataEntry("ke1", "k1", 0, "2026-12-28", "09:00", "Sale", debit = "100000"),
                KhataEntry("ke2", "k1", 1, "2026-12-29", "10:00", "Payment", credit = "35000"),
                KhataEntry("ke3", "k2", 2, "2026-12-29", "11:00", "AED invoice", debit = "1250.75")
            )
        )
        // Verify BigDecimal precision & backup round-trip
        val pkrBal = UrduUtils.parseAmountBigDecimal("100000").subtract(UrduUtils.parseAmountBigDecimal("35000"))
        assertEquals(0, BigDecimal("65000").compareTo(pkrBal))

        val json = BackupManager.exportToDesktopV4Json(state, "2026-12-29")
        val (restored, _) = BackupManager.parseDesktopV4Json(json)
        assertEquals(2, restored.khataAccounts.size)
        assertEquals(3, restored.khataEntries.size)
        assertEquals("1250.75", restored.khataEntries.first { it.id == "ke3" }.debit)
        assertEquals(setOf("2026-12-28"), restored.settings.lockedDates)
    }

    private class InMemoryPinStore(
        var failWrites: Boolean = false
    ) : com.ishtiaquddin.hisaab.data.PinSecretStore {
        val rawEntries = mutableMapOf<String, String>()
        val corruptedKeys = mutableSetOf<String>()

        override fun hasRawEntry(key: String): Boolean = rawEntries.containsKey(key) || key in corruptedKeys

        override fun getSecret(key: String): String? {
            if (key in corruptedKeys) return null
            return rawEntries[key] ?: ""
        }

        override fun putSecret(key: String, value: String): Result<Unit> {
            if (failWrites) return Result.failure(IllegalStateException("Simulated Keystore failure"))
            corruptedKeys.remove(key)
            if (value.isBlank()) rawEntries.remove(key) else rawEntries[key] = value
            return Result.success(Unit)
        }
    }

    @Test
    fun v2542_peerKeyPinningFirstTimeMatchChangedInvalidAndCorrupted() {
        val store = InMemoryPinStore()
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(store)
        val aliceKey = ChatE2EECrypto.generateKeyPair().first
        val bobKey1 = ChatE2EECrypto.generateKeyPair().first
        val bobKey2 = ChatE2EECrypto.generateKeyPair().first
        val snBob1 = ChatE2EECrypto.safetyNumber(aliceKey, bobKey1, "alice", "bob")

        // 1. First-time pinning returns FirstTimeTrusted (NOT Verified)
        val s1 = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey1)
        assertTrue(s1 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(s1.isUsableForEncryption)
        assertEquals(bobKey1, s1.verifiedPublicKeyOrNull)

        // 2. Matching pinned key stays FirstTimeTrusted until explicitly verified
        val s2 = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey1)
        assertTrue(s2 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)

        // 3. Explicit Safety Number verification with matching 60-digit code upgrades to Verified
        val v1 = trust.verifyPinnedPeerKey("alice", "bob", aliceKey, bobKey1, snBob1)
        assertTrue(v1 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
        val s3 = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey1)
        assertTrue(s3 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)

        // 4. Changed public key triggers KeyChanged and blocks encryption/sending
        val changed = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey2)
        assertTrue(changed is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.KeyChanged)
        assertFalse(changed.isUsableForEncryption)
        assertEquals(null, changed.verifiedPublicKeyOrNull)

        // 5. Invalid public key is rejected as InvalidKey
        val invalid = trust.verifyOrPinPeerPublicKey("alice", "bob", "not-a-valid-key!!!")
        assertTrue(invalid is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.InvalidKey)
        assertFalse(invalid.isUsableForEncryption)

        // 6. Non-P-256 EC key (secp384r1) is rejected as InvalidKey
        val kpg384 = java.security.KeyPairGenerator.getInstance("EC").apply {
            initialize(java.security.spec.ECGenParameterSpec("secp384r1"))
        }
        val key384 = java.util.Base64.getEncoder().encodeToString(kpg384.generateKeyPair().public.encoded)
        assertFalse(ChatE2EECrypto.isValidPublicKey(key384))
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "charlie", key384) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.InvalidKey)

        // 7. Corrupted stored pin is detected and NOT silently overwritten
        val encodedPinKey = "chat_pin_${com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("alice")}_${com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("bob")}"
        store.corruptedKeys.add(encodedPinKey)
        val corrupted = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey1)
        assertTrue(corrupted is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.CorruptedPin)
        assertFalse(corrupted.isUsableForEncryption)
    }

    @Test
    fun v2542_secureKeyPinStorageFailureNeverReportsTrusted() {
        val store = InMemoryPinStore(failWrites = true)
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(store)
        val aliceKey = ChatE2EECrypto.generateKeyPair().first
        val bobKey = ChatE2EECrypto.generateKeyPair().first
        val sn = ChatE2EECrypto.safetyNumber(aliceKey, bobKey, "alice", "bob")

        // First-time pin write failure MUST return StorageFailure and block sending
        val status = trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey)
        assertTrue(status is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.StorageFailure)
        assertFalse(status.isUsableForEncryption)
        assertEquals(null, status.verifiedPublicKeyOrNull)

        // Accept changed key (verified or unverified) write failure MUST return StorageFailure
        val acceptVerifiedStatus = trust.verifyAndAcceptChangedPeerPublicKey("alice", "bob", aliceKey, bobKey, sn)
        assertTrue(acceptVerifiedStatus is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.StorageFailure)
        assertFalse(acceptVerifiedStatus.isUsableForEncryption)
        val acceptUnverifiedStatus = trust.acceptChangedPeerPublicKeyUnverified("alice", "bob", bobKey)
        assertTrue(acceptUnverifiedStatus is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.StorageFailure)
        assertFalse(acceptUnverifiedStatus.isUsableForEncryption)

        // Now allow initial pin, then fail verification write
        store.failWrites = false
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bobKey) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        store.failWrites = true
        val verifyStatus = trust.verifyPinnedPeerKey("alice", "bob", aliceKey, bobKey, sn)
        assertTrue(verifyStatus is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.StorageFailure)
        assertFalse(verifyStatus.isUsableForEncryption)
    }

    @Test
    fun v2542_encryptionDowngradePreventionAndGcmAuthFailures() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()
        val mallory = ChatE2EECrypto.generateKeyPair()

        // 1. Valid encrypted message succeeds in STRICT_E2EE (default)
        val encrypted = ChatE2EECrypto.encrypt("Account settled 25000", alice.second, bob.first, "alice", "bob")
        val ok = ChatE2EECrypto.decryptWithStatus(encrypted, bob.second, alice.first, "bob", "alice")
        assertTrue(ok is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Encrypted)
        assertEquals("Account settled 25000", (ok as com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Encrypted).plaintext)

        // 2. Plaintext rejected in STRICT_E2EE
        val plainStrict = ChatE2EECrypto.decryptWithStatus(
            "Downgraded plaintext", bob.second, alice.first, "bob", "alice",
            mode = com.ishtiaquddin.hisaab.data.ChatEncryptionMode.STRICT_E2EE
        )
        assertTrue(plainStrict is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed)

        // 3. Legacy plaintext readable ONLY in explicit LEGACY_COMPAT mode
        val plainLegacy = ChatE2EECrypto.decryptWithStatus(
            "Old pre-E2EE message", bob.second, alice.first, "bob", "alice",
            mode = com.ishtiaquddin.hisaab.data.ChatEncryptionMode.LEGACY_COMPAT
        )
        assertTrue(plainLegacy is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.LegacyPlaintext)

        // 4. Tampered ciphertext fails AES-GCM authentication
        val parts = encrypted.removePrefix("E2EE1:").split(':')
        val ctBytes = java.util.Base64.getDecoder().decode(parts[1])
        ctBytes[0] = (ctBytes[0].toInt() xor 0xFF).toByte()
        val tampered = "E2EE1:${parts[0]}:${java.util.Base64.getEncoder().encodeToString(ctBytes)}"
        assertTrue(
            ChatE2EECrypto.decryptWithStatus(tampered, bob.second, alice.first, "bob", "alice", mode = com.ishtiaquddin.hisaab.data.ChatEncryptionMode.LEGACY_COMPAT)
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 5. Truncated / invalid authentication tag fails
        val shortTag = "E2EE1:${parts[0]}:${java.util.Base64.getEncoder().encodeToString(ByteArray(8))}"
        assertTrue(
            ChatE2EECrypto.decryptWithStatus(shortTag, bob.second, alice.first, "bob", "alice")
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 6. Malformed envelope rejected even in LEGACY_COMPAT
        assertTrue(
            ChatE2EECrypto.decryptWithStatus("E2EE1:not-base64!!!:abc", bob.second, alice.first, "bob", "alice", mode = com.ishtiaquddin.hisaab.data.ChatEncryptionMode.LEGACY_COMPAT)
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 7. Unsupported encryption version (E2EE2:...) rejected even in LEGACY_COMPAT
        assertTrue(
            ChatE2EECrypto.decryptWithStatus("E2EE2:AAAA:BBBB", bob.second, alice.first, "bob", "alice", mode = com.ishtiaquddin.hisaab.data.ChatEncryptionMode.LEGACY_COMPAT)
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 8. Missing peer key fails
        assertTrue(
            ChatE2EECrypto.decryptWithStatus(encrypted, bob.second, "", "bob", "alice")
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 9. Wrong peer key fails GCM authentication
        assertTrue(
            ChatE2EECrypto.decryptWithStatus(encrypted, bob.second, mallory.first, "bob", "alice")
                is com.ishtiaquddin.hisaab.data.ChatDecryptionResult.Failed
        )

        // 10. Strict conversation mode cannot be silently downgraded to LEGACY_COMPAT
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(InMemoryPinStore())
        assertEquals(com.ishtiaquddin.hisaab.data.ChatEncryptionMode.STRICT_E2EE, trust.getConversationMode("alice", "bob"))
        trust.verifyOrPinPeerPublicKey("alice", "bob", bob.first)
        assertTrue(trust.enableLegacyCompatForHistoricalConversation("alice", "bob").isFailure)
        assertEquals(com.ishtiaquddin.hisaab.data.ChatEncryptionMode.STRICT_E2EE, trust.getConversationMode("alice", "bob"))
    }

    @Test
    fun v2542_safetyNumberPayloadVerificationAndMediaSecurity() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()

        val snAlice = ChatE2EECrypto.safetyNumber(alice.first, bob.first, "Alice", "Bob")
        val payloadBob = ChatE2EECrypto.safetyNumberSharePayload(bob.first, alice.first, "bob", "alice")
        assertTrue(ChatE2EECrypto.matchesSafetyNumber(snAlice, snAlice))
        assertTrue(ChatE2EECrypto.matchesSafetyNumber(snAlice, payloadBob))
        assertFalse(ChatE2EECrypto.matchesSafetyNumber(snAlice, payloadBob.dropLast(1) + if (payloadBob.last() == '0') '1' else '0'))

        // Binary media encryption round-trip + tamper rejection + size limit enforcement
        val sampleMedia = ByteArray(4096) { (it % 251).toByte() }
        val encMedia = ChatE2EECrypto.encryptBytes(sampleMedia, alice.second, bob.first, "alice", "bob")
        val decMedia = ChatE2EECrypto.decryptBytes(encMedia, bob.second, alice.first, "bob", "alice").getOrThrow()
        assertTrue(sampleMedia.contentEquals(decMedia))

        // Oversized media rejected
        val oversized = ByteArray(ChatE2EECrypto.MAX_MEDIA_BYTES + 1)
        assertTrue(runCatching {
            ChatE2EECrypto.encryptBytes(oversized, alice.second, bob.first, "alice", "bob")
        }.isFailure)
    }

    @Test
    fun v2542_accountSwitchingIsolatesPeerKeyPinsAndVerification() {
        val store = InMemoryPinStore()
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(store)
        val userAKey = ChatE2EECrypto.generateKeyPair().first
        val peerKeyForUserA = ChatE2EECrypto.generateKeyPair().first
        val peerKeyForUserB = ChatE2EECrypto.generateKeyPair().first
        val snA = ChatE2EECrypto.safetyNumber(userAKey, peerKeyForUserA, "userA", "supplier")

        // User A pins & verifies peer "supplier"
        assertTrue(trust.verifyOrPinPeerPublicKey("userA", "supplier", peerKeyForUserA) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(trust.verifyPinnedPeerKey("userA", "supplier", userAKey, peerKeyForUserA, snA) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)

        // Switching to User B must NOT inherit User A's pin or Verified badge for "supplier"
        val userBStatus = trust.verifyOrPinPeerPublicKey("userB", "supplier", peerKeyForUserB)
        assertTrue(userBStatus is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(trust.verifyOrPinPeerPublicKey("userA", "supplier", peerKeyForUserA) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
    }

    @Test
    fun v2543_safetyNumberBlankWhitespaceInvalidLengthNonDigitAndMismatchAllRejected() {
        val store = InMemoryPinStore()
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(store)
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob1 = ChatE2EECrypto.generateKeyPair()
        val bob2 = ChatE2EECrypto.generateKeyPair()

        // Pin initial key
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob1.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        val correctSn1 = ChatE2EECrypto.safetyNumber(alice.first, bob1.first, "alice", "bob")
        val correctSn2 = ChatE2EECrypto.safetyNumber(alice.first, bob2.first, "alice", "bob")
        val wrongSn = correctSn1.filter { it in '0'..'9' }.dropLast(1) + if (correctSn1.last() == '0') '1' else '0'
        val nonDigit60 = "A" + correctSn1.filter { it in '0'..'9' }
        val shortSn = "12345 67890"
        val longSn = correctSn1.filter { it in '0'..'9' } + "9"

        val invalidCandidates = listOf("", "   \n\t  ", shortSn, longSn, "abcdef", nonDigit60, wrongSn)

        // None of the invalid/blank/mismatched inputs can verify a pinned key
        for (bad in invalidCandidates) {
            assertFalse("Input '$bad' must NOT match Safety Number", ChatE2EECrypto.matchesSafetyNumber(correctSn1, bad))
            val res = trust.verifyPinnedPeerKey("alice", "bob", alice.first, bob1.first, bad)
            assertTrue("Input '$bad' must return VerificationFailed", res is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.VerificationFailed)
            // Pin remains FirstTimeTrusted (NOT Verified)
            assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob1.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        }

        // Exact matching Safety Number DOES verify the pinned key
        val verified1 = trust.verifyPinnedPeerKey("alice", "bob", alice.first, bob1.first, correctSn1)
        assertTrue(verified1 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob1.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)

        // Now Bob's key changes — old verification MUST NOT authorize bob2
        val changed = trust.verifyOrPinPeerPublicKey("alice", "bob", bob2.first)
        assertTrue(changed is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.KeyChanged)
        assertFalse(changed.isUsableForEncryption)

        // Blank, whitespace, invalid, or old Safety Number MUST NOT accept or verify bob2
        for (bad in invalidCandidates + correctSn1) {
            val res = trust.verifyAndAcceptChangedPeerPublicKey("alice", "bob", alice.first, bob2.first, bad)
            assertTrue("Changed-key reject failed for '$bad'", res is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.VerificationFailed)
            // Stored pin must remain bob1 (untouched!)
            assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob1.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
        }

        // Accepting bob2 WITHOUT comparison MUST result in FirstTimeTrusted (NOT Verified) and clear prior Verified
        val unverifiedAccept = trust.acceptChangedPeerPublicKeyUnverified("alice", "bob", bob2.first)
        assertTrue(unverifiedAccept is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob2.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)

        // Verifying bob2 with exact matching Safety Number (or share payload) marks it Verified
        val payload2 = ChatE2EECrypto.safetyNumberSharePayload(bob2.first, alice.first, "bob", "alice")
        val verified2 = trust.verifyAndAcceptChangedPeerPublicKey("alice", "bob", alice.first, bob2.first, payload2)
        assertTrue(verified2 is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
        assertTrue(trust.verifyOrPinPeerPublicKey("alice", "bob", bob2.first) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Verified)
    }

    @Test
    fun v2543_exactP256CurveValidationRejectsOtherCurvesAndMalformedKeys() {
        // 1. Valid secp256r1 / NIST P-256 key is accepted
        val p256 = ChatE2EECrypto.generateKeyPair()
        assertTrue(ChatE2EECrypto.isValidPublicKey(p256.first))

        // 2. Non-P-256 EC curves (secp384r1, secp521r1) are rejected
        for (curve in listOf("secp384r1", "secp521r1")) {
            val kpg = java.security.KeyPairGenerator.getInstance("EC").apply {
                initialize(java.security.spec.ECGenParameterSpec(curve))
            }
            val b64 = java.util.Base64.getEncoder().encodeToString(kpg.generateKeyPair().public.encoded)
            assertFalse("Curve $curve must be rejected", ChatE2EECrypto.isValidPublicKey(b64))
        }

        // 3. RSA key (non-EC) is rejected
        val rsaKey = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().public
        val rsaB64 = java.util.Base64.getEncoder().encodeToString(rsaKey.encoded)
        assertFalse("RSA key must be rejected", ChatE2EECrypto.isValidPublicKey(rsaB64))

        // 4. Malformed / truncated / garbage Base64 keys are rejected
        assertFalse(ChatE2EECrypto.isValidPublicKey(""))
        assertFalse(ChatE2EECrypto.isValidPublicKey("   "))
        assertFalse(ChatE2EECrypto.isValidPublicKey("!!!not-base64!!!"))
        assertFalse(ChatE2EECrypto.isValidPublicKey(java.util.Base64.getEncoder().encodeToString(ByteArray(64) { 0x42 })))
        // Truncated valid P-256 key
        val rawP256 = java.util.Base64.getDecoder().decode(p256.first)
        assertFalse(ChatE2EECrypto.isValidPublicKey(java.util.Base64.getEncoder().encodeToString(rawP256.copyOf(rawP256.size - 4))))
    }

    @Test
    fun v2543_untrustedStatusesBlockBothTextAndMediaEncryption() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val untrustedStates = listOf(
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.Missing,
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.InvalidKey("bad"),
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.StorageFailure("io"),
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.VerificationFailed("mismatch"),
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.KeyChanged("bob", "OLD", "NEW", alice.first),
            com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.CorruptedPin("bob", "NEW", alice.first, "corrupt")
        )
        for (st in untrustedStates) {
            assertFalse("Untrusted status $st must block sending", st.isUsableForEncryption)
            assertEquals("Untrusted status $st must not expose a usable key", null, st.verifiedPublicKeyOrNull)
        }
        // Direct encryption with empty/invalid peer key also fails closed for both text and media
        assertTrue(runCatching { ChatE2EECrypto.encrypt("hi", alice.second, "", "alice", "bob") }.isFailure)
        assertTrue(runCatching { ChatE2EECrypto.encryptBytes(byteArrayOf(1, 2, 3), alice.second, "invalid", "alice", "bob") }.isFailure)
    }

    @Test
    fun bug1_notificationPrivacyStrictE2eeVsLegacyCompat() {
        val strictPlaintextThread = com.ishtiaquddin.hisaab.data.ChatThreadSummary(
            username = "ali",
            isAdmin = false,
            profilePhotoBase64 = "",
            unreadCount = 1,
            lastMessage = "Secret invoice 50000"
        )
        val e2eeThread = strictPlaintextThread.copy(lastMessage = "E2EE1:AAAA:BBBB")
        val unknownVersionThread = strictPlaintextThread.copy(lastMessage = "E2EE9:AAAA:BBBB")
        val emptyThread = strictPlaintextThread.copy(lastMessage = "   ")
        val photoThread = strictPlaintextThread.copy(lastMessage = "MEDIA1:image:123")
        val voiceThread = strictPlaintextThread.copy(lastMessage = "MEDIA1:voice:456")

        // Strict E2EE (default): raw plaintext, E2EE1, unknown E2EE9, and empty MUST NEVER leak
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(e2eeThread)).second)
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(strictPlaintextThread)).second)
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(unknownVersionThread)).second)
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(emptyThread)).second)
        assertEquals("📷 Sent a photo", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(photoThread)).second)
        assertEquals("🎤 Sent a voice message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(voiceThread)).second)

        // Decrypted E2EE preview shows actual message text on-device; failure falls back safely
        assertEquals(
            "Payment 25,000 received",
            com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(
                unreadThreads = listOf(e2eeThread),
                decryptPreview = { _, _, _ -> "Payment 25,000 received" }
            ).second
        )

        // Legacy compatibility mode: shows legitimate non-E2EE preview, still hides E2EE1 & unknown E2EE9
        val legacyMode = { _: String -> com.ishtiaquddin.hisaab.data.ChatEncryptionMode.LEGACY_COMPAT }
        assertEquals("Secret invoice 50000", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(strictPlaintextThread), legacyMode).second)
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(e2eeThread), legacyMode).second)
        assertEquals("New encrypted message", com.ishtiaquddin.hisaab.data.ChatNotificationWorker.formatNotificationContent(listOf(unknownVersionThread), legacyMode).second)
    }

    @Test
    fun bug2_fcmUnregisterRunsBeforeLogoutAndSurvivesNetworkFailures() = kotlinx.coroutines.runBlocking {
        // 1. Successful unregister completes strictly BEFORE performLogout clears credentials
        val events = mutableListOf<String>()
        var authActive = true
        com.ishtiaquddin.hisaab.ui.LogoutCoordinator.unregisterFcmThenLogout(
            unregisterFcm = {
                assertTrue("Auth must still be active during FCM unregister", authActive)
                kotlinx.coroutines.delay(25)
                events.add("unregister_ok")
                Result.success(Unit)
            },
            performLogout = {
                authActive = false
                events.add("logout_done")
            }
        )
        assertEquals(listOf("unregister_ok", "logout_done"), events)
        assertFalse(authActive)

        // 2. Unregister HTTP failure or network exception still completes logout safely
        var loggedOutOnFailure = false
        com.ishtiaquddin.hisaab.ui.LogoutCoordinator.unregisterFcmThenLogout(
            unregisterFcm = { Result.failure(java.io.IOException("Network unavailable")) },
            performLogout = { loggedOutOnFailure = true }
        )
        assertTrue(loggedOutOnFailure)

        var loggedOutOnThrow = false
        com.ishtiaquddin.hisaab.ui.LogoutCoordinator.unregisterFcmThenLogout(
            unregisterFcm = { throw java.net.SocketTimeoutException("Timed out") },
            performLogout = { loggedOutOnThrow = true }
        )
        assertTrue(loggedOutOnThrow)
    }

    @Test
    fun bug3_lockedDateBlocksRegisterAndJournalRestoreUndo() {
        val unlockedState = HisaabState(settings = AppSettings(lockedDates = emptySet()))
        val lockedState = HisaabState(settings = AppSettings(lockedDates = setOf("2026-12-28")))
        val regEntry = RegisterEntry(id = "r-undo", position = 0, entryDate = "2026-12-28", sender = "Ali", aed = "100", pkr = "7500")
        val jnlEntry = JournalEntry(id = "j-undo", position = 0, date = "2026-12-28", detail = "Cash", debit = "500")

        // Unlocked date allows restore
        val restoredReg = HisaabRepository.applyRestoreRegisterEntry(unlockedState, 0, regEntry)
        val restoredJnl = HisaabRepository.applyRestoreJournalEntry(unlockedState, 0, jnlEntry)
        assertEquals(1, restoredReg?.registerEntries?.size)
        assertEquals(1, restoredJnl?.journalEntries?.size)

        // Locking date after deletion blocks restore (returns null -> DB unchanged)
        assertEquals(null, HisaabRepository.applyRestoreRegisterEntry(lockedState, 0, regEntry))
        assertEquals(null, HisaabRepository.applyRestoreJournalEntry(lockedState, 0, jnlEntry))
    }

    @Test
    fun bug4_usernameNormalizationCollisionResistanceAndSafeMigration() {
        // 1. Distinct usernames that previously collided now produce distinct keys
        val kDot = com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("ali.khan")
        val kPlain = com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("alikhan")
        val kUnder = com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("ali_khan")
        val kDash = com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("ali-khan")
        val kUpper = com.ishtiaquddin.hisaab.data.AccountKeyEncoder.encode("  Ali.Khan ")

        assertEquals(kDot, kUpper) // Case & whitespace normalized
        assertEquals(4, setOf(kDot, kPlain, kUnder, kDash).size) // All 4 distinct!

        // 2. Drive account prefs remain isolated between ali.khan and alikhan
        val driveStore = mutableMapOf<String, String>()
        GoogleDriveBackupManager.bindAccountToMap(driveStore, "ali.khan", "dot@gmail.com", "Ali Dot")
        GoogleDriveBackupManager.bindAccountToMap(driveStore, "alikhan", "plain@gmail.com", "Ali Plain")
        assertEquals("dot@gmail.com", GoogleDriveBackupManager.getAccountFromMap(driveStore, "ali.khan")?.email)
        assertEquals("plain@gmail.com", GoogleDriveBackupManager.getAccountFromMap(driveStore, "alikhan")?.email)

        // 3. Safe non-destructive Drive migration preserves legacy key and blocks second account from stealing it
        val legacyDriveStore = mutableMapOf(
            "drive_email_alikhan" to "legacy@gmail.com",
            "drive_name_alikhan" to "Legacy User"
        )
        GoogleDriveBackupManager.migrateLegacyMapPrefs(legacyDriveStore, "alikhan")
        assertEquals("legacy@gmail.com", GoogleDriveBackupManager.getAccountFromMap(legacyDriveStore, "alikhan")?.email)
        assertEquals("legacy@gmail.com", legacyDriveStore["drive_email_alikhan"]) // Legacy key NOT deleted!
        GoogleDriveBackupManager.migrateLegacyMapPrefs(legacyDriveStore, "ali.khan")
        assertEquals(null, GoogleDriveBackupManager.getAccountFromMap(legacyDriveStore, "ali.khan"))

        // 4. ChatKeyTrustManager isolates pins & verification between ali.khan and alikhan and migrates safely
        val pinStore = InMemoryPinStore()
        val trust = com.ishtiaquddin.hisaab.data.ChatKeyTrustManager(pinStore)
        val peerKey1 = ChatE2EECrypto.generateKeyPair().first
        val peerKey2 = ChatE2EECrypto.generateKeyPair().first
        assertTrue(trust.verifyOrPinPeerPublicKey("ali.khan", "supplier", peerKey1) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(trust.verifyOrPinPeerPublicKey("alikhan", "supplier", peerKey2) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        // Neither account triggers KeyChanged for the other's pin
        assertTrue(trust.verifyOrPinPeerPublicKey("ali.khan", "supplier", peerKey1) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
        assertTrue(trust.verifyOrPinPeerPublicKey("alikhan", "supplier", peerKey2) is com.ishtiaquddin.hisaab.data.PeerKeyPinStatus.FirstTimeTrusted)
    }

    @Test
    fun bug5_googleDriveStreamingUploadAndBoundedValidatedDownload() {
        // 1. Small & large backup streaming round-trip + exact UTF-8 byte length
        val sampleState = HisaabState(
            settings = AppSettings(title = "Streaming Test"),
            khataAccounts = listOf(KhataAccount("k1", 0, "2026-001", "Test Party", currency = "pkr")),
            khataEntries = (1..2500).map { idx ->
                KhataEntry("ke-$idx", "k1", idx, "2026-12-29", "09:00", "Invoice #$idx سلام", debit = "$idx")
            }
        )
        val largeJson = BackupManager.exportToDesktopV4Json(sampleState, "2026-12-29")
        assertEquals(largeJson.toByteArray(Charsets.UTF_8).size.toLong(), GoogleDriveBackupManager.utf8ByteLength(largeJson))

        val out = java.io.ByteArrayOutputStream()
        val boundary = "test_boundary_123"
        val metaJson = """{"name":"backup.json"}"""
        GoogleDriveBackupManager.streamMultipartBackup(out, boundary, metaJson, largeJson)
        val streamed = out.toString(Charsets.UTF_8.name())
        assertTrue(streamed.contains(metaJson))
        assertTrue(streamed.contains(largeJson))
        assertTrue(streamed.endsWith("\r\n--$boundary--\r\n"))

        // 2. Valid backup passes bounded download + validation
        val downloaded = GoogleDriveBackupManager.readBoundedStreamText(
            java.io.ByteArrayInputStream(largeJson.toByteArray(Charsets.UTF_8)),
            maxBytes = GoogleDriveBackupManager.MAX_BACKUP_BYTES,
            expectedContentLength = largeJson.toByteArray(Charsets.UTF_8).size.toLong()
        )
        GoogleDriveBackupManager.validateDownloadedBackupJson(downloaded)

        // 3. Incomplete download rejected when fewer bytes arrive than Content-Length
        assertTrue(runCatching {
            GoogleDriveBackupManager.readBoundedStreamText(
                java.io.ByteArrayInputStream(byteArrayOf(123, 34)),
                maxBytes = 1024L,
                expectedContentLength = 500L
            )
        }.isFailure)

        // 4. Oversized download rejected without buffering unbounded data
        assertTrue(runCatching {
            GoogleDriveBackupManager.readBoundedStreamText(
                java.io.ByteArrayInputStream(ByteArray(2048) { 65 }),
                maxBytes = 1024L
            )
        }.isFailure)

        // 5. Corrupted/truncated JSON rejected by validateDownloadedBackupJson
        assertTrue(runCatching {
            GoogleDriveBackupManager.validateDownloadedBackupJson("""{"version":4,"khataAccounts":[""")
        }.isFailure)
        assertTrue(runCatching {
            GoogleDriveBackupManager.validateDownloadedBackupJson("")
        }.isFailure)
    }

    @Test
    fun whatsappReplyAndReactionE2eeRoundTrip() {
        val alice = ChatE2EECrypto.generateKeyPair()
        val bob = ChatE2EECrypto.generateKeyPair()

        // 1. Reply payload round-trip inside E2EE1
        val replyPlain = ChatE2EECrypto.encodeReplyPayload(
            targetId = "msg-101",
            sender = "yasir",
            snippet = ChatE2EECrypto.formatQuoteSnippet("MEDIA1:image:pic99:0"),
            body = "Ji bilkul theek hai"
        )
        val encReply = ChatE2EECrypto.encrypt(replyPlain, alice.second, bob.first, "alice", "bob")
        val decReply = ChatE2EECrypto.decrypt(encReply, bob.second, alice.first, "bob", "alice").getOrThrow()
        val parsedReply = ChatE2EECrypto.parseReplyPayload(decReply)
        assertEquals("msg-101", parsedReply?.targetId)
        assertEquals("yasir", parsedReply?.sender)
        assertEquals("📷 Photo", parsedReply?.snippet)
        assertEquals("Ji bilkul theek hai", parsedReply?.body)
        assertEquals("Ji bilkul theek hai", ChatE2EECrypto.formatThreadPreview(decReply))

        // 2. Reaction payload round-trip inside E2EE1
        val reactPlain = ChatE2EECrypto.encodeReactionPayload("msg-101", "❤️", "alice")
        val encReact = ChatE2EECrypto.encrypt(reactPlain, alice.second, bob.first, "alice", "bob")
        val decReact = ChatE2EECrypto.decrypt(encReact, bob.second, alice.first, "bob", "alice").getOrThrow()
        val parsedReact = ChatE2EECrypto.parseReactionPayload(decReact)
        assertEquals("msg-101", parsedReact?.targetId)
        assertEquals("❤️", parsedReact?.emoji)
        assertEquals("alice", parsedReact?.sender)
        assertEquals("Reacted ❤️", ChatE2EECrypto.formatThreadPreview(decReact))
    }

    @Test
    fun bitmapMemoryCacheComputeInSampleSizeScalesDownLargeImages() {
        assertEquals(1, com.ishtiaquddin.hisaab.util.BitmapMemoryCache.computeInSampleSize(100, 100, 192))
        assertEquals(1, com.ishtiaquddin.hisaab.util.BitmapMemoryCache.computeInSampleSize(512, 512, 512))
        assertEquals(2, com.ishtiaquddin.hisaab.util.BitmapMemoryCache.computeInSampleSize(1200, 900, 512))
        assertEquals(4, com.ishtiaquddin.hisaab.util.BitmapMemoryCache.computeInSampleSize(4000, 3000, 512))
        assertEquals(1, com.ishtiaquddin.hisaab.util.BitmapMemoryCache.computeInSampleSize(0, 0, 512))
    }

    @Test
    fun driveRetentionKeepsOnlyLatestThreeBackupsAcrossMultipleDays() {
        val nowMs = java.time.Instant.parse("2026-12-30T10:00:00Z").toEpochMilli()
        val files = listOf(
            DriveBackupFile("d1", "Hisaab-admin-devA-2026-12-30_09-00-00.json", "2026-12-30T09:00:00Z", 1000),
            DriveBackupFile("d2", "Hisaab-admin-devA-2026-12-29_09-00-00.json", "2026-12-29T09:00:00Z", 1000),
            DriveBackupFile("d3", "Hisaab-admin-devA-2026-12-28_09-00-00.json", "2026-12-28T09:00:00Z", 1000),
            DriveBackupFile("d4", "Hisaab-admin-devA-2026-12-27_09-00-00.json", "2026-12-27T09:00:00Z", 1000),
            DriveBackupFile("d5", "Hisaab-admin-devA-2026-12-26_09-00-00.json", "2026-12-26T09:00:00Z", 1000),
            // Different device & different account must NEVER be touched
            DriveBackupFile("otherDev", "Hisaab-admin-devB-2026-12-20_09-00-00.json", "2026-12-20T09:00:00Z", 1000),
            DriveBackupFile("otherAcc", "Hisaab-yasir-devA-2026-12-20_09-00-00.json", "2026-12-20T09:00:00Z", 1000)
        )
        val pruned = GoogleDriveBackupManager
            .selectFilesToPrune(files, username = "admin", deviceId = "devA", nowMs = nowMs)
            .map { it.id }
            .toSet()
        assertEquals(setOf("d4", "d5"), pruned)
    }

    @Test
    fun offlineAccessPolicyEnforcesPinProtectedFullOfflineModeAndReadOnlyFallback() {
        // 1. Expired session + Read-Only fallback -> read-only = true, showLogin = false
        assertTrue(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.isReadOnly(
                needsReLogin = true,
                offlineReadOnlyMode = true,
                offlinePinUnlocked = false,
                isLocalOfflineMode = false
            )
        )
        assertFalse(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.shouldShowLoginScreen(
                isLoggedIn = true,
                needsReLogin = true,
                offlineReadOnlyMode = true,
                offlinePinUnlocked = false,
                isLocalOfflineMode = false
            )
        )

        // 2. Expired session + PIN-verified offline full mode -> read-only = false (full accounting works!)
        assertFalse(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.isReadOnly(
                needsReLogin = true,
                offlineReadOnlyMode = false,
                offlinePinUnlocked = true,
                isLocalOfflineMode = false
            )
        )
        assertFalse(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.shouldShowLoginScreen(
                isLoggedIn = true,
                needsReLogin = true,
                offlineReadOnlyMode = false,
                offlinePinUnlocked = true,
                isLocalOfflineMode = false
            )
        )

        // 3. Fresh install / logged out + Server down -> Local PIN-protected offline mode -> writable, no login wall
        assertFalse(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.isReadOnly(
                needsReLogin = false,
                offlineReadOnlyMode = false,
                offlinePinUnlocked = false,
                isLocalOfflineMode = true
            )
        )
        assertFalse(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.shouldShowLoginScreen(
                isLoggedIn = false,
                needsReLogin = false,
                offlineReadOnlyMode = false,
                offlinePinUnlocked = false,
                isLocalOfflineMode = true
            )
        )

        // 4. Explicit cloud sign-in prompt from offline mode -> shows LoginScreen
        assertTrue(
            com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.shouldShowLoginScreen(
                isLoggedIn = false,
                needsReLogin = false,
                offlineReadOnlyMode = false,
                offlinePinUnlocked = false,
                isLocalOfflineMode = true,
                promptingCloudSignIn = true
            )
        )
    }

    @Test
    fun offlinePasswordVerifierRoundTripAndConstantTimeRejection() {
        val hash1 = com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.createHash("mussafah", "SecRet#2026")
        val hash2 = com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.createHash("mussafah", "SecRet#2026")
        // Random salt ensures two hashes for the same password are never identical
        assertTrue(hash1 != hash2)
        assertTrue(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("mussafah", "SecRet#2026", hash1))
        assertTrue(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("MUSSAFAH", "SecRet#2026", hash1))
        // Wrong password or wrong username must fail
        assertFalse(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("mussafah", "wrong-pass", hash1))
        assertFalse(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("otheruser", "SecRet#2026", hash1))
        assertFalse(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("mussafah", "SecRet#2026", ""))
        assertFalse(com.ishtiaquddin.hisaab.ui.OfflinePasswordVerifier.verify("mussafah", "SecRet#2026", "PBKDF2_V1:bad:data"))
    }

    @Test
    fun appLockAutoLockTimeoutHonorsFiveMinuteDefaultOnResumeAndColdStart() {
        val fiveMin = com.ishtiaquddin.hisaab.ui.AppLockPolicy.DEFAULT_AUTO_LOCK_TIMEOUT_MS
        assertEquals(5 * 60 * 1000L, fiveMin)

        // 1. Background resume within 5 minutes -> must NOT lock
        assertFalse(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = true,
                externalFlowSuppressed = false,
                elapsedBackgroundMs = 4 * 60 * 1000L,
                autoLockTimeoutMs = fiveMin
            )
        )
        // 2. Background resume at/after 5 minutes -> MUST lock
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnForegroundReturn(
                isLoggedIn = true,
                appLockEnabled = true,
                hasPin = true,
                wasBackgrounded = true,
                externalFlowSuppressed = false,
                elapsedBackgroundMs = fiveMin,
                autoLockTimeoutMs = fiveMin
            )
        )
        // 3. Cold start within 5 minutes of last unlocked close -> must NOT lock
        val t0 = 1_000_000L
        assertFalse(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnColdStart(
                isLoggedIn = true,
                appLockEnabled = true,
                autoLockTimeoutMs = fiveMin,
                lastUnlockedActiveMs = t0,
                nowMs = t0 + 2 * 60 * 1000L
            )
        )
        // 4. Cold start after 5 minutes (or clock rollback / missing timestamp / 0ms immediate) -> MUST lock
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnColdStart(
                isLoggedIn = true,
                appLockEnabled = true,
                autoLockTimeoutMs = fiveMin,
                lastUnlockedActiveMs = t0,
                nowMs = t0 + fiveMin
            )
        )
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnColdStart(
                isLoggedIn = true,
                appLockEnabled = true,
                autoLockTimeoutMs = fiveMin,
                lastUnlockedActiveMs = t0,
                nowMs = t0 - 1_000L
            )
        )
        assertTrue(
            com.ishtiaquddin.hisaab.ui.AppLockPolicy.shouldLockOnColdStart(
                isLoggedIn = true,
                appLockEnabled = true,
                autoLockTimeoutMs = 0L,
                lastUnlockedActiveMs = t0,
                nowMs = t0 + 1_000L
            )
        )
    }

    @Test
    fun registerDuplicateDetectorBlocksSameDateDuplicateAndAllowsDistinctDateOrEdit() {
        val existing = RegisterEntry(
            id = "reg-1",
            position = 0,
            entryDate = "2026-12-30",
            sender = "Ali Khan",
            mobile = "03001234567",
            receiver = "Yasir",
            place = "Peshawar",
            branch = "Hangu Fax",
            balance = "0",
            aed = "500",
            pkr = "38000"
        )
        val list = listOf(existing)

        // 1. Exact duplicate (even with different casing, commas, or Urdu digits) on SAME date -> MUST detect
        val dupCandidate = RegisterEntry(
            id = "reg-2",
            entryDate = "2026-12-30",
            sender = "  ali   khan ",
            mobile = "۰۳۰۰۱۲۳۴۵۶۷",
            receiver = "YASIR",
            place = "peshawar",
            branch = "hangu fax",
            balance = "0",
            aed = "500",
            pkr = "38,000"
        )
        assertEquals(
            "reg-1",
            com.ishtiaquddin.hisaab.data.RegisterDuplicateDetector.findDuplicateOnSameDate(list, dupCandidate)?.id
        )

        // 2. Editing the SAME existing entry (same id) -> MUST NOT flag itself as duplicate
        assertEquals(
            null,
            com.ishtiaquddin.hisaab.data.RegisterDuplicateDetector.findDuplicateOnSameDate(list, existing)
        )

        // 3. Identical details on a DIFFERENT date -> allowed
        assertEquals(
            null,
            com.ishtiaquddin.hisaab.data.RegisterDuplicateDetector.findDuplicateOnSameDate(
                list,
                dupCandidate.copy(entryDate = "2026-12-31")
            )
        )

        // 4. Different amount or receiver on same date -> allowed
        assertEquals(
            null,
            com.ishtiaquddin.hisaab.data.RegisterDuplicateDetector.findDuplicateOnSameDate(
                list,
                dupCandidate.copy(pkr = "39000")
            )
        )
    }

    @Test
    fun registerPrintHtmlRendersBaqayaReferenceAboveBaqayaAmountAndEscapesHtml() {
        val entries = listOf(
            RegisterEntry(
                id = "r1",
                position = 0,
                entryDate = "2026-12-30",
                sender = "Ali",
                mobile = "03001234567",
                receiver = "Yasir",
                place = "Hangu",
                branch = "Main Party",
                balance = "1250",
                balanceType = "سابقہ <Ref#1>",
                aed = "3000",
                pkr = "135000"
            ),
            RegisterEntry(
                id = "r2",
                position = 1,
                entryDate = "2026-12-30",
                sender = "Bilal",
                receiver = "Umar",
                branch = "Main Party",
                balance = "500",
                balanceType = "",
                aed = "1000",
                pkr = "50000"
            )
        )
        val html = com.ishtiaquddin.hisaab.util.HisaabPrintManager.buildRegisterHtml(
            title = "Daily Register",
            partyName = "Main Party",
            dateLabel = "30/12/2026",
            currencyCode = "pkr",
            entries = entries
        )

        // Reference text must be HTML-escaped and placed directly ABOVE the formatted Baqaya amount inside .baqaya-cell
        val expectedCell = "<td class='baqaya-cell'><div class='baqaya-ref' dir='auto'>سابقہ &lt;Ref#1&gt;</div><div class='num'>1,250</div></td>"
        assertTrue("Expected Baqaya reference stacked above Baqaya amount in HTML", html.contains(expectedCell))
        // Row without reference keeps standard numeric Baqaya cell
        assertTrue("Expected plain numeric cell when reference is empty", html.contains("<td class='num'>500</td>"))
        // Footer totals must remain exact (1,250 + 500 = 1,750 Baqaya; Net AED = 4,000 - 1,750 = 2,250)
        assertTrue("Expected exact total Baqaya 1,750", html.contains("<td class=\"num\">1,750</td>"))
        assertTrue("Expected exact Net AED 2,250", html.contains("2,250"))
    }

    @Test
    fun khataAccountOpenedDateRoundtripsInBackupAndRendersInStatement() {
        val acc = KhataAccount(
            id = "k-open-1",
            position = 0,
            code = "KH-0001",
            name = "Ishu Khan",
            mobile = "03001234567",
            address = "Mussafah",
            currency = "pkr",
            openedDate = "2026-12-31",
            openedTime = "15:12"
        )
        val state = HisaabState(khataAccounts = listOf(acc))
        val json = BackupManager.exportToDesktopV4Json(state, "2026-12-31")
        val (restored, _) = BackupManager.parseDesktopV4Json(json, state.settings)
        assertEquals("2026-12-31", restored.khataAccounts.first().openedDate)
        assertEquals("15:12", restored.khataAccounts.first().openedTime)

        val html = com.ishtiaquddin.hisaab.util.HisaabPrintManager.buildKhataHtml(
            account = acc,
            entries = emptyList()
        )
        assertTrue("Khata statement should include opening date", html.contains("تاریخِ آغاز:"))
        assertTrue("Khata statement should render formatted opening date & time", html.contains("31-12-2026 · 03:12 PM"))
    }

    @Test
    fun pinUnlockAndChatTonesRespectSilentAndVibrateRingerModes() {
        assertTrue(com.ishtiaquddin.hisaab.data.ChatSoundPlayer.isRingerNormal(android.media.AudioManager.RINGER_MODE_NORMAL))
        assertFalse(com.ishtiaquddin.hisaab.data.ChatSoundPlayer.isRingerNormal(android.media.AudioManager.RINGER_MODE_SILENT))
        assertFalse(com.ishtiaquddin.hisaab.data.ChatSoundPlayer.isRingerNormal(android.media.AudioManager.RINGER_MODE_VIBRATE))
    }

    @Test
    fun auditFix_e2eeMultilineVersionedPrefixDetected() {
        assertTrue(com.ishtiaquddin.hisaab.data.ChatE2EECrypto.hasAnyVersionedEncryptionPrefix("E2EE2:iv:ct\nline2"))
        assertTrue(com.ishtiaquddin.hisaab.data.ChatE2EECrypto.hasAnyVersionedEncryptionPrefix("E2EE1:abc:def\r\nsecond"))
        assertFalse(com.ishtiaquddin.hisaab.data.ChatE2EECrypto.hasAnyVersionedEncryptionPrefix("Hello\nE2EE2:fake"))
        assertFalse(com.ishtiaquddin.hisaab.data.ChatE2EECrypto.hasAnyVersionedEncryptionPrefix("Plain message"))
    }

    @Test
    fun auditFix_googleDriveBackupHyphenatedUsernameIsolation() {
        val aliLatest = com.ishtiaquddin.hisaab.data.DriveBackupFile(
            id = "id-ali",
            name = "Hisaab-ali-Auto-2026-12-31_10-00-00.json",
            modifiedTime = "2026-12-31T10:00:00Z",
            sizeBytes = 1000L
        )
        val aliShopLatest = com.ishtiaquddin.hisaab.data.DriveBackupFile(
            id = "id-ali-shop",
            name = "Hisaab-ali-shop-Auto-2026-12-31_12-00-00.json",
            modifiedTime = "2026-12-31T12:00:00Z",
            sizeBytes = 2000L
        )
        assertEquals(
            "ali",
            com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager.extractUsernameFromBackupName(aliLatest.name)
        )
        assertEquals(
            "ali-shop",
            com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager.extractUsernameFromBackupName(aliShopLatest.name)
        )
        val pickedForAli = com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager.selectLatestBackupForUser(
            listOf(aliShopLatest, aliLatest),
            "ali"
        )
        assertEquals("id-ali", pickedForAli?.id)
        val pickedForAliShop = com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager.selectLatestBackupForUser(
            listOf(aliShopLatest, aliLatest),
            "ali-shop"
        )
        assertEquals("id-ali-shop", pickedForAliShop?.id)
    }

    @Test
    fun auditFix_khataAccountTrashPreservesOpenedDateAndTimeInBackup() {
        val trashItem = KhataAccountTrashItem(
            id = "ak-open-1",
            code = "KH-0009",
            name = "Archived Customer",
            mobile = "03001112222",
            address = "Dubai",
            currency = "pkr",
            openedDate = "2026-01-15",
            openedTime = "09:45",
            entries = emptyList(),
            deletedAtMs = 1_700_000_000_000L
        )
        val state = HisaabState(khataAccountTrash = listOf(trashItem))
        val json = BackupManager.exportToDesktopV4Json(state, "2026-12-31")
        val (restored, _) = BackupManager.parseDesktopV4Json(json, state.settings)
        assertEquals(1, restored.khataAccountTrash.size)
        assertEquals("2026-01-15", restored.khataAccountTrash.first().openedDate)
        assertEquals("09:45", restored.khataAccountTrash.first().openedTime)
    }

    @Test
    fun auditFix_journalCsvOpeningCashRowAlignedToDetailColumn() {
        val entries = listOf(
            JournalEntry("j2", 0, "2026-12-31", detail = "Today Sale", credit = "5000")
        )
        val csv = BackupManager.exportJournalCsv(entries, openingCash = 10000.0)
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        // Header: نمبر شمار,تاریخ,تفصیل,بنام,جمع,بقایا
        // Opening row should place سابقہ کیش in column index 2 (تفصیل), not index 1 (تاریخ)
        assertEquals(",,سابقہ کیش,,,\"10,000\"", lines[1])
    }

    @Test
    fun auditFix_khataPrintPreservesOpeningBalanceRowAndEscapesHtml() {
        val acc = KhataAccount(
            id = "k-print-1",
            position = 0,
            code = "KH-0002",
            name = "O'Connor <script>",
            currency = "pkr"
        )
        val html = com.ishtiaquddin.hisaab.util.HisaabPrintManager.buildKhataHtml(
            account = acc,
            entries = emptyList(),
            openingBalance = 12500.0,
            showOpeningRow = true
        )
        assertTrue("Opening balance row must render even when filtered entries are empty", html.contains("سابقہ بیلنس"))
        assertTrue("Opening balance amount must appear", html.contains("12,500"))
        assertFalse("Raw <script> tag must be escaped in customer name", html.contains("<script>"))
        assertTrue("Single quote in customer name must be escaped", html.contains("O&#39;Connor"))
    }

    @Test
    fun auditFix_khataSummaryAggregatorUsesExactBigDecimal() {
        val acc = KhataAccount(id = "k-dec", position = 0, code = "KH-0003", name = "Decimal Test")
        val entries = List(100) { i ->
            KhataEntry(id = "d$i", khataId = "k-dec", position = i, date = "2026-12-31", debit = "0.10")
        } + List(100) { i ->
            KhataEntry(id = "c$i", khataId = "k-dec", position = 100 + i, date = "2026-12-31", credit = "0.10")
        }
        val summary = com.ishtiaquddin.hisaab.data.KhataSummaryAggregator.aggregate(listOf(acc), entries, "2026-12-31").single()
        assertEquals(0.0, summary.netBalance, 0.0)
        assertEquals(10.0, summary.totalDebit, 0.0)
        assertEquals(10.0, summary.totalCredit, 0.0)
    }

    @Test
    fun registerPrintUrduHighestUnitCompactWords() {
        assertEquals("ایک لاکھ", UrduUtils.amountToUrduHighestUnit("150,000"))
        assertEquals("دس ہزار", UrduUtils.amountToUrduHighestUnit("10560"))
        assertEquals("دس لاکھ", UrduUtils.amountToUrduHighestUnit("1050000"))
        assertEquals("ایک کروڑ", UrduUtils.amountToUrduHighestUnit("10505000"))
        assertEquals("پینتالیس ہزار", UrduUtils.amountToUrduHighestUnit("45000"))
        assertEquals("پانچ سو", UrduUtils.amountToUrduHighestUnit("500"))
        assertEquals("پچہتر", UrduUtils.amountToUrduHighestUnit("75"))
        assertEquals("صفر", UrduUtils.amountToUrduHighestUnit("0"))
        // Negatives, decimals, Urdu/Arabic digits, and invalid/empty inputs
        assertEquals("ایک لاکھ", UrduUtils.amountToUrduHighestUnit("-150000.99"))
        assertEquals("دس ہزار", UrduUtils.amountToUrduHighestUnit("۱۰٬۵۶۰"))
        assertEquals("پانچ سو", UrduUtils.amountToUrduHighestUnit("٥٠٠"))
        assertEquals("", UrduUtils.amountToUrduHighestUnit(""))
        assertEquals("", UrduUtils.amountToUrduHighestUnit("abc"))

        // Verify Register Print HTML renders compact highest-unit words
        val html = com.ishtiaquddin.hisaab.util.HisaabPrintManager.buildRegisterHtml(
            title = "Test",
            partyName = "Party",
            dateLabel = "02/01/2027",
            currencyCode = "pkr",
            entries = listOf(
                RegisterEntry(id = "r1", position = 0, entryDate = "2027-01-02", pkr = "150000")
            )
        )
        assertTrue(html.contains("<td class='col-words'>ایک لاکھ</td>"))
    }
}
