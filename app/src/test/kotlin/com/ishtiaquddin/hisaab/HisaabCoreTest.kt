package com.ishtiaquddin.hisaab

import com.ishtiaquddin.hisaab.data.AppSettings
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.CashBalanceTimeline
import com.ishtiaquddin.hisaab.data.CloudSyncManager
import com.ishtiaquddin.hisaab.data.DriveDirtyTracker
import com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager
import com.ishtiaquddin.hisaab.data.HisaabRepository
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.Party
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.data.RepoSnapshot
import com.ishtiaquddin.hisaab.ui.LogoutCoordinator
import com.ishtiaquddin.hisaab.ui.PerDateDebouncer
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.UrduUtils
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
        assertEquals("دو لاکھ", UrduUtils.amountToUrduShort("250000"))
        assertEquals("ایک کروڑ", UrduUtils.amountToUrduShort("10000000"))
    }

    @Test
    fun khataCodesAutoGenerateInYearSequenceFormat() {
        assertEquals("2026-001", UrduUtils.nextKhataCode(emptyList(), 2026))
        assertEquals("2026-002", UrduUtils.nextKhataCode(listOf("2026-001"), 2026))
        assertEquals("2026-010", UrduUtils.nextKhataCode(listOf("2026-009", "2026-003", "K-101"), 2026))
        // New year restarts the sequence
        assertEquals("2027-001", UrduUtils.nextKhataCode(listOf("2026-001", "2026-002"), 2027))
        // Never reuses a number even if there is a gap
        assertEquals("2026-006", UrduUtils.nextKhataCode(listOf("2026-001", "2026-005"), 2026))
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

    // --- Fix #6: Auto backup rejects older/smaller data & keeps versioned per-device copies ---

    @Test
    fun fix06_autoBackupGuardsAgainstSmallerOrOlderDataAndVersionsPerDevice() {
        // Empty or shrunk auto-backup must be rejected
        assertFalse(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 0,
                candidateSizeBytes = 200L,
                candidateTimestampMs = 2000L,
                lastGoodRecordCount = 50,
                lastGoodSizeBytes = 12000L,
                lastGoodTimestampMs = 1000L
            )
        )
        assertFalse(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 40,
                candidateSizeBytes = 9000L,
                candidateTimestampMs = 2000L,
                lastGoodRecordCount = 50,
                lastGoodSizeBytes = 12000L,
                lastGoodTimestampMs = 1000L
            )
        )
        // Older timestamp must be rejected
        assertFalse(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 55,
                candidateSizeBytes = 13000L,
                candidateTimestampMs = 900L,
                lastGoodRecordCount = 50,
                lastGoodSizeBytes = 12000L,
                lastGoodTimestampMs = 1000L
            )
        )
        // Newer + equal/larger record count is allowed
        assertTrue(
            GoogleDriveBackupManager.shouldAllowAutoBackup(
                candidateRecordCount = 51,
                candidateSizeBytes = 12500L,
                candidateTimestampMs = 2000L,
                lastGoodRecordCount = 50,
                lastGoodSizeBytes = 12000L,
                lastGoodTimestampMs = 1000L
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
}
