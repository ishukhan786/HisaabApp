package com.ishtiaquddin.hisaab

import com.ishtiaquddin.hisaab.data.AppSettings
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.CashBalanceTimeline
import com.ishtiaquddin.hisaab.data.CloudSyncManager
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.Party
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.util.UrduUtils
import org.junit.Assert.assertEquals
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
}
