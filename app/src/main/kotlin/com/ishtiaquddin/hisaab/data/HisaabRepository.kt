package com.ishtiaquddin.hisaab.data

import android.content.Context
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Pure atomic transaction coordinator for recycle-bin delete/restore flows.
 * Guarantees trash copy is ALWAYS persisted BEFORE original deletion, and in-memory state
 * is NEVER mutated if any database step throws (rollback).
 */
internal object AtomicTrashCoordinator {
    fun <S> executeAtomic(
        initialState: S,
        runInTransaction: () -> Unit,
        nextState: (S) -> S
    ): Result<S> = runCatching {
        runInTransaction()
        nextState(initialState)
    }
}

/** [HisaabState] together with the repository [HisaabRepository.version] it was read at. */
data class RepoSnapshot(val state: HisaabState, val version: Long)

/**
 * Opening Cash (سابقہ کیش) lookup for every date, following desktop journal.js logic: days are walked in
 * chronological order using exact [BigDecimal] arithmetic, adding each day's جمع − بنام, and a day with a
 * recorded cashCount overrides the closing balance for the next day.
 */
class CashBalanceTimeline(state: HisaabState) {

    private val dates: List<String>
    private val closing: Array<BigDecimal>

    init {
        val entriesByDate = state.journalEntries.groupBy { it.date }
        var balance = BigDecimal.ZERO
        dates = (entriesByDate.keys + state.cashCounts.keys).sorted()
        closing = Array(dates.size) { BigDecimal.ZERO }
        dates.forEachIndexed { idx, d ->
            entriesByDate[d]?.forEach {
                balance = balance
                    .add(UrduUtils.parseAmountBigDecimal(it.credit))
                    .subtract(UrduUtils.parseAmountBigDecimal(it.debit))
            }
            val counted = state.cashCounts[d]
            if (!counted.isNullOrBlank()) {
                balance = UrduUtils.parseAmountBigDecimal(counted)
            }
            closing[idx] = balance
        }
    }

    /** Exact [BigDecimal] closing balance of the last day strictly before [isoDate]; ZERO when none. */
    fun openingCashDecimal(isoDate: String): BigDecimal {
        var low = 0
        var high = dates.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (dates[mid] < isoDate) low = mid + 1 else high = mid
        }
        return if (low == 0) BigDecimal.ZERO else closing[low - 1]
    }

    /** Closing balance of the last day strictly before [isoDate]; 0 when there is none. */
    fun openingCash(isoDate: String): Double = openingCashDecimal(isoDate).toDouble()
}

/**
 * Single-pass, zero-intermediate-list Khata account balance & overdue aggregator.
 * Eliminates groupBy() intermediate List allocations across 10,000-100,000+ transactions.
 */
data class AggregatedKhataSummary(
    val account: KhataAccount,
    val totalDebit: Double,
    val totalCredit: Double,
    val netBalance: Double,
    val isOverdue30Days: Boolean,
    val lastTxDate: String?
)

object KhataSummaryAggregator {
    private class Acc {
        var debit: BigDecimal = BigDecimal.ZERO
        var credit: BigDecimal = BigDecimal.ZERO
        var lastDate: String? = null
    }

    fun aggregate(
        accounts: List<KhataAccount>,
        entries: List<KhataEntry>,
        todayIso: String
    ): List<AggregatedKhataSummary> {
        val byAccount = HashMap<String, Acc>((accounts.size * 4) / 3 + 1)
        for (e in entries) {
            val acc = byAccount.getOrPut(e.khataId) { Acc() }
            if (e.debit.isNotEmpty()) acc.debit = acc.debit.add(UrduUtils.parseAmountBigDecimal(e.debit))
            if (e.credit.isNotEmpty()) acc.credit = acc.credit.add(UrduUtils.parseAmountBigDecimal(e.credit))
            val prevDate = acc.lastDate
            if (prevDate == null || e.date > prevDate) {
                acc.lastDate = e.date
            }
        }
        val threshold = BigDecimal("0.005")
        val out = ArrayList<AggregatedKhataSummary>(accounts.size)
        for (account in accounts) {
            val acc = byAccount[account.id]
            val d = acc?.debit ?: BigDecimal.ZERO
            val c = acc?.credit ?: BigDecimal.ZERO
            val net = d.subtract(c)
            val lastDate = acc?.lastDate
            val overdue = net > threshold && lastDate != null && UrduUtils.daysBetween(lastDate, todayIso) >= 30
            out.add(AggregatedKhataSummary(account, d.toDouble(), c.toDouble(), net.toDouble(), overdue, lastDate))
        }
        return out
    }
}

class DuplicateRegisterOrderException(
    val existing: RegisterEntry,
    message: String
) : IllegalArgumentException(message)

/**
 * Detects duplicate Register orders on the exact same [RegisterEntry.entryDate]
 * using canonical normalized text, digits, and monetary values.
 */
object RegisterDuplicateDetector {
    private fun normText(s: String): String =
        s.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ENGLISH)

    private fun normDigitsText(s: String): String =
        UrduUtils.normalizeDigits(s).trim().replace(Regex("\\s+"), "")

    private fun normAmountKey(s: String): String {
        val trimmed = s.trim()
        if (trimmed.isEmpty()) return ""
        val bd = UrduUtils.parseAmountStrict(trimmed, allowNegative = true, maxDecimalPlaces = 6).getOrNull()
            ?: return normDigitsText(trimmed)
        val stripped = bd.stripTrailingZeros()
        return if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
    }

    fun findDuplicateOnSameDate(
        existingEntries: List<RegisterEntry>,
        candidate: RegisterEntry
    ): RegisterEntry? {
        val cDate = candidate.entryDate.trim()
        val cBranch = normText(candidate.branch)
        val cSender = normText(candidate.sender)
        val cReceiver = normText(candidate.receiver)
        val cMobile = normDigitsText(candidate.mobile)
        val cPlace = normText(candidate.place)
        val cBalance = normAmountKey(candidate.balance)
        val cBalanceType = normText(candidate.balanceType)
        val cAed = normAmountKey(candidate.aed)
        val cPkr = normAmountKey(candidate.pkr)
        val cOrderType = normText(candidate.orderType)

        return existingEntries.firstOrNull { e ->
            e.id != candidate.id &&
                e.entryDate.trim() == cDate &&
                normText(e.branch) == cBranch &&
                normText(e.sender) == cSender &&
                normText(e.receiver) == cReceiver &&
                normDigitsText(e.mobile) == cMobile &&
                normText(e.place) == cPlace &&
                normAmountKey(e.balance) == cBalance &&
                normText(e.balanceType) == cBalanceType &&
                normAmountKey(e.aed) == cAed &&
                normAmountKey(e.pkr) == cPkr &&
                normText(e.orderType) == cOrderType
        }
    }
}

class HisaabRepository(context: Context) {

    private val db = HisaabDbHelper(context.applicationContext)
    private val writeMutex = Mutex()

    private val _state = MutableStateFlow(HisaabState())
    val state: StateFlow<HisaabState> = _state.asStateFlow()

    /**
     * Bumped on every local change. State applied by sync does not bump it, so comparing versions tells
     * whether the user edited something while a sync request was in flight.
     */
    @Volatile var version: Long = 0
        private set

    suspend fun load() = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val cutoff = System.currentTimeMillis() - KHATA_TRASH_RETENTION_MS
            db.purgeExpiredKhataTrash(cutoff)
            db.purgeExpiredKhataAccountTrash(cutoff)
            _state.value = db.loadState()
        }
    }

    /** State and [version] read together under the write lock. */
    suspend fun snapshot(): RepoSnapshot = writeMutex.withLock { RepoSnapshot(_state.value, version) }

    /** Publishes a local change: makes it visible and marks it newer than anything already synced. */
    private fun publish(updated: HisaabState) {
        _state.value = updated
        version++
    }

    private suspend fun commit(transform: (HisaabState) -> HisaabState) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val updated = transform(_state.value)
            db.saveFullState(updated)
            publish(updated)
        }
    }

    private suspend fun commitSettings(transform: (AppSettings) -> AppSettings) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val updatedSettings = transform(_state.value.settings)
            db.saveSettingsOnly(updatedSettings)
            publish(_state.value.copy(settings = updatedSettings))
        }
    }

    /**
     * Replaces local state with state derived from the server, but only if nothing was edited locally since
     * [expectedVersion] (see [snapshot]); otherwise returns false and the caller must retry from a fresh snapshot.
     */
    suspend fun applyRemote(expectedVersion: Long, newState: HisaabState): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            if (version != expectedVersion) return@withLock false
            val hasTrashOrTombstones = newState.khataTrash.isNotEmpty() ||
                newState.khataAccountTrash.isNotEmpty() ||
                newState.deletedKhataTrashIds.isNotEmpty() ||
                newState.deletedKhataAccountTrashIds.isNotEmpty()
            db.saveFullState(newState, replaceTrash = hasTrashOrTombstones)
            _state.value = if (hasTrashOrTombstones) {
                newState
            } else {
                newState.copy(
                    khataTrash = _state.value.khataTrash,
                    khataAccountTrash = _state.value.khataAccountTrash,
                    deletedKhataTrashIds = _state.value.deletedKhataTrashIds,
                    deletedKhataAccountTrashIds = _state.value.deletedKhataAccountTrashIds
                )
            }
            true
        }
    }

    /** Ids of everything that the server and this device had in common at the last successful sync, per collection. */
    suspend fun loadSyncedIds(): Map<String, Set<String>> = withContext(Dispatchers.IO) { db.readSyncedIds() }

    suspend fun saveSyncedIds(ids: Map<String, Set<String>>) = withContext(Dispatchers.IO) { db.replaceSyncedIds(ids) }

    // --- Parties ---

    suspend fun addParty(name: String, currency: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("پارٹی کا نام درج کریں"))
        writeMutex.withLock {
            val s = _state.value
            if (s.parties.any { it.name.equals(trimmed, ignoreCase = true) }) {
                return@withLock Result.failure(IllegalArgumentException("یہ پارٹی پہلے سے موجود ہے"))
            }
            val updated = s.copy(
                parties = s.parties + Party(
                    name = trimmed,
                    currency = if (currency == "afn") "afn" else "pkr",
                    position = s.parties.size
                )
            )
            db.saveFullState(updated)
            publish(updated)
            Result.success(Unit)
        }
    }

    suspend fun updateParty(oldName: String, newName: String, newCurrency: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("پارٹی کا نام خالی نہیں ہو سکتا"))
        writeMutex.withLock {
            val s = _state.value
            if (!oldName.equals(trimmed, ignoreCase = true) && s.parties.any { it.name.equals(trimmed, ignoreCase = true) }) {
                return@withLock Result.failure(IllegalArgumentException("اس نام کی پارٹی پہلے سے موجود ہے"))
            }
            if (oldName != trimmed) {
                val lockedHit = findLockedDatesForParty(s, oldName)
                if (lockedHit.isNotEmpty()) {
                    return@withLock Result.failure(
                        IllegalStateException(
                            "لاک شدہ تاریخ (${lockedHit.joinToString(", ")}) کے اندراجات کی وجہ سے پارٹی کا نام تبدیل نہیں کیا جا سکتا"
                        )
                    )
                }
            }
            val updatedParties = s.parties.map { p ->
                if (p.name == oldName) p.copy(name = trimmed, currency = if (newCurrency == "afn") "afn" else "pkr") else p
            }
            val updatedRows = if (oldName != trimmed) {
                s.registerEntries.map { r -> if (r.branch == oldName) r.copy(branch = trimmed) else r }
            } else s.registerEntries
            val updated = s.copy(parties = updatedParties, registerEntries = updatedRows)
            db.saveFullState(updated)
            publish(updated)
            Result.success(Unit)
        }
    }

    suspend fun deleteParty(name: String): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val s = _state.value
            val lockedHit = findLockedDatesForParty(s, name)
            if (lockedHit.isNotEmpty()) {
                return@withLock Result.failure(
                    IllegalStateException(
                        "لاک شدہ تاریخ (${lockedHit.joinToString(", ")}) کے اندراجات کی وجہ سے پارٹی حذف نہیں کی جا سکتی"
                    )
                )
            }
            val updated = s.copy(
                parties = s.parties.filterNot { it.name == name },
                registerEntries = s.registerEntries.map { r -> if (r.branch == name) r.copy(branch = "") else r }
            )
            db.saveFullState(updated)
            publish(updated)
            Result.success(Unit)
        }
    }

    // --- Register Entries ---

    suspend fun upsertRegisterEntry(entry: RegisterEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val normBalance = UrduUtils.validateAndNormalizeAmount(entry.balance, fieldLabelUr = "بقایا رقم", allowNegative = true)
            .getOrElse { return@withContext Result.failure(it) }
        val normAed = UrduUtils.validateAndNormalizeAmount(entry.aed, fieldLabelUr = "درہم رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        val normPkr = UrduUtils.validateAndNormalizeAmount(entry.pkr, fieldLabelUr = "روپیہ رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        val rawId = entry.id.ifBlank { UUID.randomUUID().toString() }
        writeMutex.withLock {
            val current = _state.value
            val existing = current.registerEntries.find { it.id == rawId }
            // A locked day stays read-only wherever the change comes from: neither the old nor the new date may be locked
            val existingDate = existing?.entryDate
            if (current.settings.lockedDates.any { it == existingDate || it == entry.entryDate }) {
                return@withLock Result.failure(IllegalArgumentException(LOCKED_DAY_MESSAGE))
            }
            val normalized = entry.copy(
                id = rawId,
                position = existing?.position ?: ((current.registerEntries.maxOfOrNull { it.position } ?: -1) + 1),
                mobile = UrduUtils.normalizeDigits(entry.mobile),
                balance = normBalance,
                balanceType = entry.balanceType.trim(),
                aed = normAed,
                pkr = normPkr
            )
            val duplicate = RegisterDuplicateDetector.findDuplicateOnSameDate(current.registerEntries, normalized)
            if (duplicate != null) {
                val dispDate = UrduUtils.formatDisplayDate(normalized.entryDate)
                return@withLock Result.failure(
                    DuplicateRegisterOrderException(
                        existing = duplicate,
                        message = "اس تاریخ ($dispDate) میں بالکل یہی آرڈر پہلے سے محفوظ ہے — ڈپلیکیٹ اندراج روک دیا گیا ہے"
                    )
                )
            }
            db.upsertRegisterRow(normalized)
            val list = if (existing != null) {
                current.registerEntries.map { if (it.id == rawId) normalized else it }
            } else {
                current.registerEntries + normalized
            }
            publish(current.copy(registerEntries = list))
            Result.success(Unit)
        }
    }

    suspend fun deleteRegisterEntry(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val target = current.registerEntries.find { it.id == id } ?: return@withLock Result.success(Unit)
            if (target.entryDate in current.settings.lockedDates) {
                return@withLock Result.failure(IllegalArgumentException(LOCKED_DAY_MESSAGE))
            }
            db.deleteRegisterRow(id)
            publish(current.copy(registerEntries = current.registerEntries.filterNot { it.id == id }))
            Result.success(Unit)
        }
    }

    /** Puts a deleted entry back at its old position. Returns false if the entry is already back or its date is locked. */
    suspend fun restoreRegisterEntry(index: Int, entry: RegisterEntry): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val updated = applyRestoreRegisterEntry(_state.value, index, entry) ?: return@withLock false
            db.upsertRegisterRow(entry)
            publish(updated)
            true
        }
    }

    suspend fun toggleLockDate(isoDate: String) {
        commitSettings { settings ->
            val next = settings.lockedDates.toMutableSet()
            if (!next.add(isoDate)) next.remove(isoDate)
            settings.copy(lockedDates = next)
        }
    }

    // --- Journal Entries & Cash Counts ---

    suspend fun upsertJournalEntry(entry: JournalEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val normDebit = UrduUtils.validateAndNormalizeAmount(entry.debit, fieldLabelUr = "بنام رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        val normCredit = UrduUtils.validateAndNormalizeAmount(entry.credit, fieldLabelUr = "جمع رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        if (normDebit.isNotBlank() && normCredit.isNotBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ایک اندراج میں صرف بنام یا جمع درج کریں"))
        }
        val rawId = entry.id.ifBlank { UUID.randomUUID().toString() }
        writeMutex.withLock {
            val current = _state.value
            val existing = current.journalEntries.find { it.id == rawId }
            val existingDate = existing?.date
            if (current.settings.lockedDates.any { it == existingDate || it == entry.date }) {
                return@withLock Result.failure(IllegalArgumentException(LOCKED_DAY_MESSAGE))
            }
            val normalized = entry.copy(
                id = rawId,
                position = existing?.position ?: ((current.journalEntries.maxOfOrNull { it.position } ?: -1) + 1),
                debit = normDebit,
                credit = normCredit
            )
            db.upsertJournalRow(normalized)
            val list = if (existing != null) {
                current.journalEntries.map { if (it.id == rawId) normalized else it }
            } else {
                current.journalEntries + normalized
            }
            publish(current.copy(journalEntries = list))
            Result.success(Unit)
        }
    }

    suspend fun deleteJournalEntry(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val target = current.journalEntries.find { it.id == id } ?: return@withLock Result.success(Unit)
            if (target.date in current.settings.lockedDates) {
                return@withLock Result.failure(IllegalArgumentException(LOCKED_DAY_MESSAGE))
            }
            db.deleteJournalRow(id)
            publish(current.copy(journalEntries = current.journalEntries.filterNot { it.id == id }))
            Result.success(Unit)
        }
    }

    /** Puts a deleted entry back at its old position. Returns false if the entry is already back or its date is locked. */
    suspend fun restoreJournalEntry(index: Int, entry: JournalEntry): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val updated = applyRestoreJournalEntry(_state.value, index, entry) ?: return@withLock false
            db.upsertJournalRow(entry)
            publish(updated)
            true
        }
    }

    suspend fun setCashCount(isoDate: String, amount: String): Result<Unit> = withContext(Dispatchers.IO) {
        val norm = UrduUtils.validateAndNormalizeAmount(amount, fieldLabelUr = "نقدی رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        writeMutex.withLock {
            if (isoDate in _state.value.settings.lockedDates) {
                return@withLock Result.failure(IllegalArgumentException(LOCKED_DAY_MESSAGE))
            }
            db.upsertCashCount(isoDate, norm)
            val map = _state.value.cashCounts.toMutableMap()
            if (norm.isBlank()) map.remove(isoDate) else map[isoDate] = norm
            publish(_state.value.copy(cashCounts = map))
            Result.success(Unit)
        }
    }

    /**
     * Computes Opening Cash (سابقہ کیش) for a given date following desktop journal.js logic:
     * Iterates all dates strictly before [isoDate] in chronological order;
     * if a day has a recorded cashCount, that overrides the closing balance for the next day.
     */
    fun computeOpeningCash(state: HisaabState, isoDate: String): Double =
        CashBalanceTimeline(state).openingCash(isoDate)

    // --- Khata Accounts & Entries ---

    suspend fun upsertKhataAccount(account: KhataAccount): Result<Unit> = withContext(Dispatchers.IO) {
        val name = account.name.trim()
        if (name.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("کسٹمر کا نام ضروری ہے"))
        }
        writeMutex.withLock {
            val current = _state.value
            val existing = if (account.id.isNotBlank()) current.khataAccounts.find { it.id == account.id } else null
            val isNewAccount = existing == null
            // Strict uniqueness rule:
            // - New accounts ALWAYS get the next unused sequential code (YYYY-NNN).
            // - Existing accounts keep their original unique code (or a verified unique normalized code).
            val code = if (isNewAccount) {
                UrduUtils.nextKhataCode(
                    current.khataAccounts.map { it.code } + current.khataAccountTrash.map { it.code }
                )
            } else {
                UrduUtils.normalizeDigits(existing.code).trim().uppercase()
                    .ifBlank { UrduUtils.normalizeDigits(account.code).trim().uppercase() }
            }
            if (code.isEmpty()) {
                return@withLock Result.failure(IllegalArgumentException("کھاتہ کوڈ ضروری ہے"))
            }
            val duplicateCode = current.khataAccounts.any {
                UrduUtils.normalizeDigits(it.code).trim().equals(code, ignoreCase = true) && it.id != account.id
            }
            if (duplicateCode) {
                return@withLock Result.failure(IllegalArgumentException("یہ اکاؤنٹ نمبر پہلے سے موجود ہے — ایک نمبر پر دو کھاتے نہیں بن سکتے"))
            }
            val rawId = existing?.id ?: UUID.randomUUID().toString()
            // Opening date & time are immutable once created (auto-stamped on creation, never editable).
            val resolvedOpenedDate = if (isNewAccount) {
                account.openedDate.trim().takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso()
            } else {
                existing.openedDate
            }
            val resolvedOpenedTime = if (isNewAccount) {
                account.openedTime.trim().ifBlank { UrduUtils.nowTime24() }
            } else {
                existing.openedTime
            }
            val normalized = account.copy(
                id = rawId,
                position = existing?.position ?: ((current.khataAccounts.maxOfOrNull { it.position } ?: -1) + 1),
                code = code,
                name = name,
                mobile = UrduUtils.normalizeDigits(account.mobile),
                currency = if (account.currency == "aed") "aed" else "pkr",
                openedDate = resolvedOpenedDate,
                openedTime = resolvedOpenedTime
            )
            try {
                db.upsertKhataAccountRow(normalized)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                return@withLock Result.failure(IllegalArgumentException("یہ اکاؤنٹ نمبر پہلے سے موجود ہے — ایک نمبر پر دو کھاتے نہیں بن سکتے"))
            }
            val list = if (existing != null) {
                current.khataAccounts.map { if (it.id == rawId) normalized else it }
            } else {
                current.khataAccounts + normalized
            }
            publish(current.copy(khataAccounts = list))
            Result.success(Unit)
        }
    }

    suspend fun deleteKhataAccount(id: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val target = current.khataAccounts.find { it.id == id } ?: return@withLock
            val targetEntries = current.khataEntries.filter { it.khataId == id }
            val nowMs = System.currentTimeMillis()
            val cutoff = nowMs - KHATA_TRASH_RETENTION_MS
            val trashItem = KhataAccountTrashItem(
                id = target.id,
                code = target.code,
                name = target.name,
                mobile = target.mobile,
                address = target.address,
                currency = target.currency,
                openedDate = target.openedDate,
                openedTime = target.openedTime,
                entries = targetEntries,
                deletedAtMs = nowMs
            )
            val updated = AtomicTrashCoordinator.executeAtomic(
                initialState = current,
                runInTransaction = { db.moveKhataAccountToTrashTransaction(id, trashItem, cutoff) },
                nextState = { s ->
                    val updatedAccountTrash = listOf(trashItem) + s.khataAccountTrash
                        .filter { it.id != id && it.deletedAtMs >= cutoff }
                    s.copy(
                        khataAccounts = s.khataAccounts.filterNot { it.id == id },
                        khataEntries = s.khataEntries.filterNot { it.khataId == id },
                        khataAccountTrash = updatedAccountTrash
                    )
                }
            ).getOrThrow()
            publish(updated)
        }
    }

    suspend fun restoreKhataAccountFromTrash(trashId: String): Result<String> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val item = current.khataAccountTrash.find { it.id == trashId }
                ?: return@withLock Result.failure(IllegalArgumentException("کھاتہ ری سائیکل بن میں نہیں ملا"))
            if (current.khataAccounts.any { it.id == item.id }) {
                db.deleteKhataAccountTrashRow(trashId)
                publish(current.copy(khataAccountTrash = current.khataAccountTrash.filterNot { it.id == trashId }))
                return@withLock Result.success(item.name)
            }
            val normalizedCode = UrduUtils.normalizeDigits(item.code).trim().uppercase()
            val codeTaken = normalizedCode.isBlank() || current.khataAccounts.any {
                UrduUtils.normalizeDigits(it.code).trim().equals(normalizedCode, ignoreCase = true)
            }
            val finalCode = if (codeTaken) {
                UrduUtils.nextKhataCode(
                    current.khataAccounts.map { it.code } + current.khataAccountTrash.map { it.code }
                )
            } else {
                normalizedCode
            }
            val restoredAccount = KhataAccount(
                id = item.id,
                position = current.khataAccounts.size,
                code = finalCode,
                name = item.name,
                mobile = item.mobile,
                address = item.address,
                currency = if (item.currency == "aed") "aed" else "pkr",
                openedDate = item.openedDate,
                openedTime = item.openedTime
            )
            val basePos = current.khataEntries.size
            val existingEntryIds = current.khataEntries.map { it.id }.toSet()
            val restoredEntries = item.entries
                .filterNot { it.id in existingEntryIds }
                .mapIndexed { idx, e ->
                    e.copy(
                        id = e.id.ifBlank { UUID.randomUUID().toString() },
                        khataId = restoredAccount.id,
                        position = basePos + idx
                    )
                }
            try {
                db.restoreKhataAccountTransaction(restoredAccount, restoredEntries, trashId)
            } catch (e: Exception) {
                return@withLock Result.failure(IllegalArgumentException(e.message ?: "کھاتہ بحال نہ ہو سکا"))
            }
            publish(
                current.copy(
                    khataAccounts = current.khataAccounts + restoredAccount,
                    khataEntries = current.khataEntries + restoredEntries,
                    khataAccountTrash = current.khataAccountTrash.filterNot { it.id == trashId }
                )
            )
            Result.success(restoredAccount.name)
        }
    }

    suspend fun permanentlyDeleteKhataAccountTrash(trashId: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val nowMs = System.currentTimeMillis()
            db.permanentlyDeleteKhataAccountTrashAtomic(trashId, nowMs)
            val current = _state.value
            publish(
                current.copy(
                    khataAccountTrash = current.khataAccountTrash.filterNot { it.id == trashId },
                    deletedKhataAccountTrashIds = current.deletedKhataAccountTrashIds + (trashId to nowMs)
                )
            )
        }
    }

    suspend fun emptyKhataAccountTrash(recordTombstones: Boolean = true) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val nowMs = System.currentTimeMillis()
            val idsToTombstone = if (recordTombstones) current.khataAccountTrash.map { it.id } else emptyList()
            db.clearKhataAccountTrashAtomic(idsToTombstone, nowMs)
            val nextTombstones = if (idsToTombstone.isNotEmpty()) {
                current.deletedKhataAccountTrashIds + idsToTombstone.associateWith { nowMs }
            } else current.deletedKhataAccountTrashIds
            val next = current.copy(
                khataAccountTrash = emptyList(),
                deletedKhataAccountTrashIds = nextTombstones
            )
            if (recordTombstones) publish(next) else _state.value = next
        }
    }

    suspend fun upsertKhataEntry(entry: KhataEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val normDebit = UrduUtils.validateAndNormalizeAmount(entry.debit, fieldLabelUr = "بنام رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        val normCredit = UrduUtils.validateAndNormalizeAmount(entry.credit, fieldLabelUr = "جمع رقم", allowNegative = false)
            .getOrElse { return@withContext Result.failure(it) }
        if (normDebit.isNotBlank() && normCredit.isNotBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ایک اندراج میں صرف بنام یا جمع درج کریں"))
        }
        if (normDebit.isBlank() && normCredit.isBlank() && entry.detail.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("تفصیل یا رقم درج کریں"))
        }
        writeMutex.withLock {
            val current = _state.value
            if (current.khataAccounts.none { it.id == entry.khataId }) {
                return@withLock Result.failure(IllegalArgumentException("متعلقہ کھاتہ موجود نہیں رہا"))
            }
            val rawId = entry.id.ifBlank { UUID.randomUUID().toString() }
            val existing = current.khataEntries.find { it.id == rawId }
            val normalized = entry.copy(
                id = rawId,
                position = existing?.position ?: ((current.khataEntries.maxOfOrNull { it.position } ?: -1) + 1),
                time = UrduUtils.normalizeTime24(entry.time),
                debit = normDebit,
                credit = normCredit
            )
            try {
                db.upsertKhataEntryRow(normalized)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                return@withLock Result.failure(IllegalArgumentException("کھاتہ اندراج محفوظ نہ ہو سکا"))
            }
            val list = if (existing != null) {
                current.khataEntries.map { if (it.id == rawId) normalized else it }
            } else {
                current.khataEntries + normalized
            }
            publish(current.copy(khataEntries = list))
            Result.success(Unit)
        }
    }

    suspend fun deleteKhataEntry(id: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val target = current.khataEntries.find { it.id == id } ?: return@withLock
            val nowMs = System.currentTimeMillis()
            val cutoff = nowMs - KHATA_TRASH_RETENTION_MS
            val acc = current.khataAccounts.find { it.id == target.khataId }
            val trashItem = KhataTrashItem(
                id = target.id,
                khataId = target.khataId,
                khataName = acc?.name.orEmpty(),
                khataCode = acc?.code.orEmpty(),
                date = target.date,
                time = target.time,
                detail = target.detail,
                debit = target.debit,
                credit = target.credit,
                deletedAtMs = nowMs
            )
            val updated = AtomicTrashCoordinator.executeAtomic(
                initialState = current,
                runInTransaction = { db.moveKhataEntryToTrashTransaction(id, trashItem, cutoff) },
                nextState = { s ->
                    val updatedTrash = listOf(trashItem) + s.khataTrash
                        .filter { it.id != id && it.deletedAtMs >= cutoff }
                    s.copy(
                        khataEntries = s.khataEntries.filterNot { it.id == id },
                        khataTrash = updatedTrash
                    )
                }
            ).getOrThrow()
            publish(updated)
        }
    }

    /**
     * Puts a deleted entry back at its old position. Returns false if the entry is already back or its
     * account was deleted in the meantime.
     */
    suspend fun restoreKhataEntry(index: Int, entry: KhataEntry): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            if (current.khataEntries.any { it.id == entry.id }) return@withLock false
            if (current.khataAccounts.none { it.id == entry.khataId }) return@withLock false
            val list = current.khataEntries.toMutableList()
            list.add(index.coerceIn(0, list.size), entry)
            val updated = current.copy(
                khataEntries = list,
                khataTrash = current.khataTrash.filterNot { it.id == entry.id }
            )
            db.restoreKhataEntryFromTrashTransaction(entry, entry.id)
            publish(updated)
            true
        }
    }

    suspend fun restoreKhataFromTrash(trashId: String): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val item = current.khataTrash.find { it.id == trashId }
                ?: return@withLock Result.failure(IllegalArgumentException("اندراج ری سائیکل بن میں نہیں ملا"))
            if (current.khataAccounts.none { it.id == item.khataId }) {
                return@withLock Result.failure(IllegalArgumentException("اس اندراج کا کھاتہ اب موجود نہیں"))
            }
            if (current.khataEntries.any { it.id == item.id }) {
                db.deleteKhataTrashRow(trashId)
                publish(current.copy(khataTrash = current.khataTrash.filterNot { it.id == trashId }))
                return@withLock Result.success(Unit)
            }
            val restored = KhataEntry(
                id = item.id,
                khataId = item.khataId,
                position = current.khataEntries.size,
                date = item.date,
                time = item.time,
                detail = item.detail,
                debit = item.debit,
                credit = item.credit
            )
            val updated = AtomicTrashCoordinator.executeAtomic(
                initialState = current,
                runInTransaction = { db.restoreKhataEntryFromTrashTransaction(restored, trashId) },
                nextState = { s ->
                    s.copy(
                        khataEntries = s.khataEntries + restored,
                        khataTrash = s.khataTrash.filterNot { it.id == trashId }
                    )
                }
            ).getOrElse { err ->
                return@withLock Result.failure(IllegalArgumentException(err.message ?: "اندراج بحال نہ ہو سکا"))
            }
            publish(updated)
            Result.success(Unit)
        }
    }

    suspend fun permanentlyDeleteKhataTrash(trashId: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val nowMs = System.currentTimeMillis()
            db.permanentlyDeleteKhataTrashAtomic(trashId, nowMs)
            val current = _state.value
            publish(
                current.copy(
                    khataTrash = current.khataTrash.filterNot { it.id == trashId },
                    deletedKhataTrashIds = current.deletedKhataTrashIds + (trashId to nowMs)
                )
            )
        }
    }

    suspend fun emptyKhataTrash(khataId: String? = null, recordTombstones: Boolean = true) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = _state.value
            val nowMs = System.currentTimeMillis()
            val removedIds = if (recordTombstones) {
                current.khataTrash
                    .filter { khataId.isNullOrBlank() || it.khataId == khataId }
                    .map { it.id }
            } else emptyList()
            db.clearKhataTrashAtomic(khataId, removedIds, nowMs)
            val nextTombstones = if (removedIds.isNotEmpty()) {
                current.deletedKhataTrashIds + removedIds.associateWith { nowMs }
            } else current.deletedKhataTrashIds
            val next = current.copy(
                khataTrash = if (khataId.isNullOrBlank()) emptyList()
                else current.khataTrash.filterNot { it.khataId == khataId },
                deletedKhataTrashIds = nextTombstones
            )
            if (recordTombstones) publish(next) else _state.value = next
        }
    }

    // --- Settings & Backup ---

    suspend fun updateTitle(title: String) {
        val clean = title.trim().ifBlank { "Hisaab Register" }.take(100)
        commitSettings { it.copy(title = clean) }
    }

    suspend fun toggleDarkTheme() {
        commitSettings { it.copy(darkTheme = !it.darkTheme) }
    }

    suspend fun updateProfilePhoto(base64: String) {
        commitSettings { it.copy(profilePhotoBase64 = base64.take(120_000)) }
    }

    suspend fun updateAuditParams(rate: String, fee: String): Result<Unit> {
        val normRate = UrduUtils.validateAndNormalizeAmount(rate, fieldLabelUr = "آڈٹ ریٹ", allowNegative = false, maxDecimalPlaces = 4)
            .getOrElse { return Result.failure(it) }
        val normFee = UrduUtils.validateAndNormalizeAmount(fee, fieldLabelUr = "آڈٹ فیس", allowNegative = false, maxDecimalPlaces = 2)
            .getOrElse { return Result.failure(it) }
        commitSettings {
            it.copy(
                auditRate = normRate,
                auditFee = normFee
            )
        }
        return Result.success(Unit)
    }

    /**
     * Records the local backup timestamp WITHOUT incrementing [version] and WITHOUT triggering cloud sync.
     * `lastBackupAt` is device-local metadata, not an accounting mutation.
     */
    suspend fun markBackupCompleted() = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        writeMutex.withLock {
            val next = applyBackupTimestampWithoutBumpingVersion(RepoSnapshot(_state.value, version), now)
            db.saveSettingsOnly(next.state.settings)
            _state.value = next.state
        }
    }

    suspend fun restoreState(newState: HisaabState, replaceTrash: Boolean = false) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            db.saveFullState(newState, replaceTrash = replaceTrash)
            val published = if (replaceTrash) {
                newState
            } else {
                newState.copy(
                    khataTrash = _state.value.khataTrash,
                    khataAccountTrash = _state.value.khataAccountTrash,
                    deletedKhataTrashIds = _state.value.deletedKhataTrashIds,
                    deletedKhataAccountTrashIds = _state.value.deletedKhataAccountTrashIds
                )
            }
            publish(published)
        }
    }

    companion object {
        internal const val LOCKED_DAY_MESSAGE = "یہ دن لاک ہے — پہلے اسے کھلا کریں"
        const val KHATA_TRASH_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L // 30 days (1 month)

        internal fun applyRestoreRegisterEntry(
            current: HisaabState,
            index: Int,
            entry: RegisterEntry
        ): HisaabState? {
            if (entry.entryDate in current.settings.lockedDates) return null
            if (current.registerEntries.any { it.id == entry.id }) return null
            val list = current.registerEntries.toMutableList()
            list.add(index.coerceIn(0, list.size), entry)
            return current.copy(registerEntries = list)
        }

        internal fun applyRestoreJournalEntry(
            current: HisaabState,
            index: Int,
            entry: JournalEntry
        ): HisaabState? {
            if (entry.date in current.settings.lockedDates) return null
            if (current.journalEntries.any { it.id == entry.id }) return null
            val list = current.journalEntries.toMutableList()
            list.add(index.coerceIn(0, list.size), entry)
            return current.copy(journalEntries = list)
        }

        /** Returns sorted locked ISO dates that contain register entries for [partyName]. */
        internal fun findLockedDatesForParty(state: HisaabState, partyName: String): List<String> {
            val locked = state.settings.lockedDates
            if (locked.isEmpty()) return emptyList()
            return state.registerEntries
                .asSequence()
                .filter { it.branch == partyName && it.entryDate in locked }
                .map { it.entryDate }
                .distinct()
                .sorted()
                .toList()
        }

        /** Pure version-preserving transition used by [markBackupCompleted]. */
        internal fun applyBackupTimestampWithoutBumpingVersion(
            snapshot: RepoSnapshot,
            timestamp: String
        ): RepoSnapshot = RepoSnapshot(
            state = snapshot.state.copy(settings = snapshot.state.settings.copy(lastBackupAt = timestamp)),
            version = snapshot.version
        )
    }
}
