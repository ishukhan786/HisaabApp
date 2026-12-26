package com.ishtiaquddin.hisaab.data

import com.ishtiaquddin.hisaab.util.UrduUtils

data class Party(
    val name: String,
    val currency: String = "pkr", // "pkr" or "afn"
    val position: Int = 0
)

data class RegisterEntry(
    val id: String,
    val position: Int = 0,
    val entryDate: String = UrduUtils.todayIso(),
    val sender: String = "",
    val mobile: String = "",
    val receiver: String = "",
    val place: String = "",
    val branch: String = "",
    val balance: String = "",
    val aed: String = "",
    val pkr: String = "",
    val orderType: String = "", // "", "bank", "city"
    val balanceType: String = ""
)

data class JournalEntry(
    val id: String,
    val position: Int = 0,
    val date: String = UrduUtils.todayIso(),
    val detail: String = "",
    val debit: String = "",
    val credit: String = ""
)

data class KhataAccount(
    val id: String,
    val position: Int = 0,
    val code: String,
    val name: String,
    val mobile: String = "",
    val address: String = "",
    val currency: String = "pkr" // "pkr" or "aed"
)

data class KhataEntry(
    val id: String,
    val khataId: String,
    val position: Int = 0,
    val date: String = UrduUtils.todayIso(),
    val time: String = "",
    val detail: String = "",
    val debit: String = "",
    val credit: String = ""
)

/**
 * Sorts khata entries in chronological order: Date (YYYY-MM-DD) -> Time (24h HH:mm) -> insertion position.
 * Ensures editing an entry's date or time immediately repositions it and recalculates running balances accurately.
 */
fun List<KhataEntry>.sortedChronologically(): List<KhataEntry> =
    sortedWith(compareBy<KhataEntry>({ it.date }, { it.time }, { it.position }))

data class AppSettings(
    val title: String = "Hisaab Register",
    val darkTheme: Boolean = false,
    val lockedDates: Set<String> = emptySet(),
    val auditRate: String = "",
    val auditFee: String = "10",
    val lastBackupAt: String = ""
)

data class KhataTrashItem(
    val id: String,
    val khataId: String,
    val khataName: String = "",
    val khataCode: String = "",
    val date: String,
    val time: String = "",
    val detail: String = "",
    val debit: String = "",
    val credit: String = "",
    val deletedAtMs: Long
)

data class KhataAccountTrashItem(
    val id: String,
    val code: String,
    val name: String,
    val mobile: String = "",
    val address: String = "",
    val currency: String = "pkr",
    val entries: List<KhataEntry> = emptyList(),
    val deletedAtMs: Long
)

data class HisaabState(
    val settings: AppSettings = AppSettings(),
    val parties: List<Party> = emptyList(),
    val registerEntries: List<RegisterEntry> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val cashCounts: Map<String, String> = emptyMap(),
    val khataAccounts: List<KhataAccount> = emptyList(),
    val khataEntries: List<KhataEntry> = emptyList(),
    val khataTrash: List<KhataTrashItem> = emptyList(),
    val khataAccountTrash: List<KhataAccountTrashItem> = emptyList()
)

data class BackupPreview(
    val title: String,
    val dateRange: String,
    val partyCount: Int,
    val registerCount: Int,
    val journalCount: Int,
    val cashCountDays: Int,
    val khataCount: Int
)

data class DailySummaryRow(
    val date: String,
    val count: Int,
    val totalBalance: Double,
    val totalAed: Double,
    val totalPkr: Double
)
