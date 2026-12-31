package com.ishtiaquddin.hisaab.data

import androidx.compose.runtime.Immutable
import com.ishtiaquddin.hisaab.util.UrduUtils

@Immutable
data class Party(
    val name: String,
    val currency: String = "pkr", // "pkr" or "afn"
    val position: Int = 0
)

@Immutable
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

@Immutable
data class JournalEntry(
    val id: String,
    val position: Int = 0,
    val date: String = UrduUtils.todayIso(),
    val detail: String = "",
    val debit: String = "",
    val credit: String = ""
)

@Immutable
data class KhataAccount(
    val id: String,
    val position: Int = 0,
    val code: String,
    val name: String,
    val mobile: String = "",
    val address: String = "",
    val currency: String = "pkr", // "pkr" or "aed"
    val openedDate: String = "",
    val openedTime: String = ""
)

@Immutable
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

/** Sentinel branch selector for Register entries whose party was deleted or does not exist locally. */
const val UNASSIGNED_PARTY_KEY = "__UNASSIGNED__"

/** Sentinel Khata account id for orphaned entries whose account was deleted on another device during sync. */
const val ORPHAN_KHATA_ID = "__ORPHAN_KHATA__"

/**
 * Sorts khata entries in chronological order: Date (YYYY-MM-DD) -> normalized Time (24h HH:mm) -> position -> id.
 * Ensures "9:00" sorts before "10:00" and editing date/time immediately repositions the entry.
 */
fun List<KhataEntry>.sortedChronologically(): List<KhataEntry> =
    sortedWith(compareBy<KhataEntry>({ it.date }, { UrduUtils.normalizeTime24(it.time) }, { it.position }, { it.id }))

@Immutable
data class AppSettings(
    val title: String = "Hisaab Register",
    val darkTheme: Boolean = false,
    val lockedDates: Set<String> = emptySet(),
    val auditRate: String = "",
    val auditFee: String = "10",
    val lastBackupAt: String = "",
    val profilePhotoBase64: String = ""
)

@Immutable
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

@Immutable
data class KhataAccountTrashItem(
    val id: String,
    val code: String,
    val name: String,
    val mobile: String = "",
    val address: String = "",
    val currency: String = "pkr",
    val openedDate: String = "",
    val openedTime: String = "",
    val entries: List<KhataEntry> = emptyList(),
    val deletedAtMs: Long
)

@Immutable
data class HisaabState(
    val settings: AppSettings = AppSettings(),
    val parties: List<Party> = emptyList(),
    val registerEntries: List<RegisterEntry> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val cashCounts: Map<String, String> = emptyMap(),
    val khataAccounts: List<KhataAccount> = emptyList(),
    val khataEntries: List<KhataEntry> = emptyList(),
    val khataTrash: List<KhataTrashItem> = emptyList(),
    val khataAccountTrash: List<KhataAccountTrashItem> = emptyList(),
    val deletedKhataTrashIds: Map<String, Long> = emptyMap(),
    val deletedKhataAccountTrashIds: Map<String, Long> = emptyMap()
)

@Immutable
data class BackupPreview(
    val title: String,
    val dateRange: String,
    val partyCount: Int,
    val registerCount: Int,
    val journalCount: Int,
    val cashCountDays: Int,
    val khataCount: Int,
    val sourceFileName: String = "",
    val sourceUsername: String = "",
    val renamedCodes: Int = 0,
    val reassignedIds: Int = 0,
    val flaggedDates: Int = 0,
    val flaggedAmounts: Int = 0,
    val warnings: List<String> = emptyList()
)

data class DailySummaryRow(
    val date: String,
    val count: Int,
    val totalBalance: Double,
    val totalAed: Double,
    val totalPkr: Double
)
