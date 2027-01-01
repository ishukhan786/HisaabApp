package com.ishtiaquddin.hisaab.data

import com.ishtiaquddin.hisaab.util.UrduUtils
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.security.MessageDigest
import java.util.UUID

/** Warning surfaced when a candidate restore backup has significantly fewer records than current local state. */
data class RestoreSafetyWarning(
    val currentRecords: Int,
    val backupRecords: Int,
    val message: String
)

object BackupManager {

    private const val INTEGRITY_FORMAT_CANONICAL_V1 = "canonical-v1"

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Recursively serializes a JSON value in deterministic canonical form with lexicographically
     * sorted object keys, ensuring identical hashes regardless of JSONObject map iteration order.
     */
    internal fun canonicalizeJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> {
            val keys = value.keys().asSequence().toList().sorted()
            keys.joinToString(separator = ",", prefix = "{", postfix = "}") { k ->
                "${JSONObject.quote(k)}:${canonicalizeJson(value.opt(k))}"
            }
        }
        is JSONArray -> {
            (0 until value.length()).joinToString(separator = ",", prefix = "[", postfix = "]") { idx ->
                canonicalizeJson(value.opt(idx))
            }
        }
        is String -> JSONObject.quote(value)
        is Boolean, is Int, is Long, is Double, is Float, is Number -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    /** Computes a SHA-256 digest over the canonical sorted-key JSON representation (excluding `integrity`). */
    internal fun computeCanonicalDigest(root: JSONObject): String {
        val copy = JSONObject()
        val keys = root.keys().asSequence().toList().sorted()
        for (k in keys) {
            if (k == "integrity") continue
            copy.put(k, root.opt(k))
        }
        return sha256Hex(canonicalizeJson(copy))
    }

    /** Legacy v2.4.2 payload digest kept strictly for backward compatibility with backups created before canonical-v1. */
    internal fun computePayloadDigest(root: JSONObject): String {
        val canonical = buildString {
            append("v=").append(root.optInt("version", -1))
            append("|title=").append(root.optString("title", ""))
            append("|branches=").append(root.optJSONArray("branches")?.length() ?: 0)
            append("|rows=").append(root.optJSONArray("rows")?.length() ?: 0)
            append("|jRows=").append(root.optJSONObject("journal")?.optJSONArray("rows")?.length() ?: 0)
            append("|cash=").append(root.optJSONObject("journal")?.optJSONObject("cashCounts")?.length() ?: 0)
            append("|khatas=").append(root.optJSONArray("khatas")?.length() ?: 0)
            append("|khataTrash=").append(root.optJSONArray("khataTrash")?.length() ?: 0)
            append("|khataAccountTrash=").append(root.optJSONArray("khataAccountTrash")?.length() ?: 0)
            // Include actual serialized accounting arrays so any byte-level tampering is detected
            append("|rowsData=").append(root.optJSONArray("rows")?.toString().orEmpty())
            append("|journalData=").append(root.optJSONObject("journal")?.toString().orEmpty())
            append("|khatasData=").append(root.optJSONArray("khatas")?.toString().orEmpty())
        }
        return sha256Hex(canonical)
    }

    /** Counts total user accounting records in [state] for restore-safety checks. */
    fun countRecords(state: HisaabState): Int =
        state.parties.size +
            state.registerEntries.size +
            state.journalEntries.size +
            state.cashCounts.size +
            state.khataAccounts.size +
            state.khataEntries.size

    /**
     * Checks whether restoring [candidate] over [current] risks overwriting a newer/larger dataset
     * with an older/smaller backup.
     */
    fun validateRestoreSafety(current: HisaabState, candidate: HisaabState): RestoreSafetyWarning? {
        val curCount = countRecords(current)
        val candCount = countRecords(candidate)
        if (curCount > 0 && candCount < curCount) {
            return RestoreSafetyWarning(
                currentRecords = curCount,
                backupRecords = candCount,
                message = "انتباہ: اس بیک اَپ میں موجودہ ڈیٹا ($curCount ریکارڈز) سے کم ریکارڈز ($candCount) ہیں۔ بحال کرنے سے پہلے موجودہ ڈیٹا کا بیک اَپ محفوظ کر لیں۔"
            )
        }
        return null
    }

    /**
     * Exports state in the exact Desktop Hisaab v4 JSON schema (compatible with C:\Users\IshtiaqUddin\hisaab\database.js).
     */
    fun exportToDesktopV4Json(state: HisaabState, currentDate: String = UrduUtils.todayIso()): String {
        val root = JSONObject()
        root.put("version", 4)
        root.put("title", state.settings.title.take(100))
        root.put("date", if (UrduUtils.isValidIsoDate(currentDate)) currentDate else UrduUtils.todayIso())
        if (state.settings.auditRate.isNotBlank()) root.put("auditRate", state.settings.auditRate)
        if (state.settings.auditFee.isNotBlank()) root.put("auditFee", state.settings.auditFee)
        if (state.settings.profilePhotoBase64.isNotBlank()) root.put("profilePhotoBase64", state.settings.profilePhotoBase64)

        val branches = JSONArray()
        val partyCurrencies = JSONObject()
        state.parties.forEach { party ->
            branches.put(party.name)
            partyCurrencies.put(party.name, if (party.currency == "afn") "afn" else "pkr")
        }
        root.put("branches", branches)
        if (partyCurrencies.length() > 0) {
            root.put("partyCurrencies", partyCurrencies)
        }

        val lockedArr = JSONArray()
        state.settings.lockedDates.sorted().forEach { lockedArr.put(it) }
        root.put("lockedDates", lockedArr)

        val rowsArr = JSONArray()
        state.registerEntries.forEach { r ->
            rowsArr.put(JSONObject().apply {
                put("id", r.id)
                put("entryDate", r.entryDate)
                put("sender", r.sender)
                put("mobile", r.mobile)
                put("receiver", r.receiver)
                put("place", r.place)
                put("branch", r.branch)
                put("balance", r.balance)
                put("aed", r.aed)
                put("pkr", r.pkr)
                if (r.orderType.isNotEmpty()) put("orderType", r.orderType)
                if (r.balanceType.isNotEmpty()) put("balanceType", r.balanceType)
            })
        }
        root.put("rows", rowsArr)
        root.put("trash", JSONArray())

        val journalObj = JSONObject()
        journalObj.put("date", if (UrduUtils.isValidIsoDate(currentDate)) currentDate else UrduUtils.todayIso())
        val jRowsArr = JSONArray()
        state.journalEntries.forEach { j ->
            jRowsArr.put(JSONObject().apply {
                put("id", j.id)
                put("date", j.date)
                put("detail", j.detail)
                put("debit", j.debit)
                put("credit", j.credit)
            })
        }
        journalObj.put("rows", jRowsArr)
        val cashCountsObj = JSONObject()
        state.cashCounts.forEach { (d, amt) ->
            if (UrduUtils.isValidIsoDate(d) && amt.isNotBlank()) {
                cashCountsObj.put(d, amt)
            }
        }
        journalObj.put("cashCounts", cashCountsObj)
        root.put("journal", journalObj)

        val entriesByKhata = state.khataEntries.groupBy { it.khataId }
        val khatasArr = JSONArray()
        state.khataAccounts.forEach { k ->
            val kRows = JSONArray()
            entriesByKhata[k.id].orEmpty().forEach { e ->
                kRows.put(JSONObject().apply {
                    put("id", e.id)
                    put("date", e.date)
                    if (e.time.isNotBlank()) put("time", e.time)
                    put("detail", e.detail)
                    put("debit", e.debit)
                    put("credit", e.credit)
                })
            }
            khatasArr.put(JSONObject().apply {
                put("id", k.id)
                put("code", k.code.trim().uppercase())
                put("name", k.name.trim())
                put("mobile", k.mobile)
                put("address", k.address)
                put("currency", if (k.currency == "aed") "aed" else "pkr")
                if (k.openedDate.isNotBlank()) put("openedDate", k.openedDate)
                if (k.openedTime.isNotBlank()) put("openedTime", k.openedTime)
                put("rows", kRows)
            })
        }
        root.put("khatas", khatasArr)

        // Preserve recycle-bin items (backward-compatible optional arrays for v4 consumers)
        if (state.khataTrash.isNotEmpty()) {
            val ktArr = JSONArray()
            state.khataTrash.forEach { t ->
                ktArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("khataId", t.khataId)
                    put("khataName", t.khataName)
                    put("khataCode", t.khataCode)
                    put("date", t.date)
                    if (t.time.isNotBlank()) put("time", t.time)
                    put("detail", t.detail)
                    put("debit", t.debit)
                    put("credit", t.credit)
                    put("deletedAtMs", t.deletedAtMs)
                })
            }
            root.put("khataTrash", ktArr)
        }
        if (state.khataAccountTrash.isNotEmpty()) {
            val katArr = JSONArray()
            state.khataAccountTrash.forEach { t ->
                val eArr = JSONArray()
                t.entries.forEach { e ->
                    eArr.put(JSONObject().apply {
                        put("id", e.id)
                        put("khataId", e.khataId)
                        put("position", e.position)
                        put("date", e.date)
                        if (e.time.isNotBlank()) put("time", e.time)
                        put("detail", e.detail)
                        put("debit", e.debit)
                        put("credit", e.credit)
                    })
                }
                katArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("code", t.code)
                    put("name", t.name)
                    put("mobile", t.mobile)
                    put("address", t.address)
                    put("currency", if (t.currency == "aed") "aed" else "pkr")
                    if (t.openedDate.isNotBlank()) put("openedDate", t.openedDate)
                    if (t.openedTime.isNotBlank()) put("openedTime", t.openedTime)
                    put("entries", eArr)
                    put("deletedAtMs", t.deletedAtMs)
                })
            }
            root.put("khataAccountTrash", katArr)
        }
        if (state.deletedKhataTrashIds.isNotEmpty()) {
            val tombObj = JSONObject()
            state.deletedKhataTrashIds.forEach { (id, ts) -> tombObj.put(id, ts) }
            root.put("deletedKhataTrashIds", tombObj)
        }
        if (state.deletedKhataAccountTrashIds.isNotEmpty()) {
            val tombObj = JSONObject()
            state.deletedKhataAccountTrashIds.forEach { (id, ts) -> tombObj.put(id, ts) }
            root.put("deletedKhataAccountTrashIds", tombObj)
        }

        // SHA-256 canonical sorted-key integrity block (optional on parse for backward compatibility)
        root.put("integrity", JSONObject().apply {
            put("algorithm", "SHA-256")
            put("format", INTEGRITY_FORMAT_CANONICAL_V1)
            put("recordCount", countRecords(state))
            put("sha256", computeCanonicalDigest(root))
        })

        return root.toString(2)
    }

    /**
     * Parses a Desktop Hisaab v4 JSON backup and returns the new HisaabState alongside a Restore Preview.
     */
    fun parseDesktopV4Json(
        rawJson: String,
        currentSettings: AppSettings = AppSettings(),
        sourceFileName: String = "",
        sourceUsername: String = ""
    ): Pair<HisaabState, BackupPreview> {
        require(rawJson.isNotBlank()) { "بیک اَپ فائل خالی ہے" }
        val root = runCatching { JSONObject(rawJson) }.getOrElse {
            throw IllegalArgumentException("بیک اَپ فائل خراب یا نامکمل ہے (درست JSON نہیں)")
        }
        val version = root.optInt("version", -1)
        require(version == 4) { "Unsupported backup version (expected v4)" }

        // Verify SHA-256 integrity if present:
        // - No `integrity` block -> legacy v4 backup (allowed).
        // - `format == "canonical-v1"` -> verify sorted-key canonical SHA-256.
        // - Missing `format` (early v2.4.2 backup) -> accept if matching canonical OR legacy payload digest.
        val integrityObj = root.optJSONObject("integrity")
        if (integrityObj != null) {
            val expectedHash = integrityObj.optString("sha256", "")
            if (expectedHash.isNotBlank()) {
                val format = integrityObj.optString("format", "")
                val matches = when (format) {
                    INTEGRITY_FORMAT_CANONICAL_V1 ->
                        expectedHash.equals(computeCanonicalDigest(root), ignoreCase = true)
                    else ->
                        expectedHash.equals(computeCanonicalDigest(root), ignoreCase = true) ||
                            expectedHash.equals(computePayloadDigest(root), ignoreCase = true)
                }
                require(matches) {
                    "بیک اَپ فائل خراب یا تبدیل شدہ ہے (Integrity checksum mismatch)"
                }
            }
        }

        val title = root.optString("title", "Hisaab Register").ifBlank { "Hisaab Register" }.take(100)
        val auditRate = if (root.has("auditRate")) root.optString("auditRate", "") else currentSettings.auditRate
        val auditFee = if (root.has("auditFee")) root.optString("auditFee", "10") else currentSettings.auditFee
        val profilePhotoBase64 = if (root.has("profilePhotoBase64")) {
            root.optString("profilePhotoBase64", "").take(120_000)
        } else {
            currentSettings.profilePhotoBase64
        }

        var renamedCodes = 0
        var reassignedIds = 0
        var flaggedDates = 0
        var flaggedAmounts = 0
        val warnings = mutableListOf<String>()

        fun parseDatePreservingInvalid(rawDate: String): String {
            val trimmed = rawDate.trim()
            if (UrduUtils.isValidIsoDate(trimmed)) return trimmed
            flaggedDates++
            return trimmed // Never silently overwrite with today's date!
        }

        fun flagIfInvalidAmount(raw: String) {
            if (UrduUtils.isInvalidStoredAmount(raw)) flaggedAmounts++
        }

        val partyCurrenciesObj = root.optJSONObject("partyCurrencies")
        val branchesArr = root.optJSONArray("branches") ?: JSONArray()
        val parties = mutableListOf<Party>()
        val seenParties = mutableSetOf<String>()
        for (i in 0 until branchesArr.length()) {
            val name = branchesArr.optString(i, "").trim()
            if (name.isNotEmpty() && seenParties.add(name)) {
                val curr = partyCurrenciesObj?.optString(name, "pkr") ?: "pkr"
                parties.add(Party(name = name, currency = if (curr == "afn") "afn" else "pkr", position = parties.size))
            }
        }

        val lockedDates = mutableSetOf<String>()
        val lockedArr = root.optJSONArray("lockedDates")
        if (lockedArr != null) {
            for (i in 0 until lockedArr.length()) {
                val d = lockedArr.optString(i, "")
                if (UrduUtils.isValidIsoDate(d)) lockedDates.add(d)
            }
        }

        val rowsArr = root.optJSONArray("rows") ?: JSONArray()
        val registerEntries = mutableListOf<RegisterEntry>()
        val seenRowIds = mutableSetOf<String>()
        for (i in 0 until rowsArr.length()) {
            val obj = rowsArr.optJSONObject(i) ?: continue
            var id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            if (!seenRowIds.add(id)) {
                reassignedIds++
                id = "${id}_dup_$i"
                while (!seenRowIds.add(id)) {
                    id = "${id}_${UUID.randomUUID().toString().take(6)}"
                }
            }
            val entryDate = parseDatePreservingInvalid(obj.optString("entryDate", ""))
            val branch = obj.optString("branch", "")
            if (branch.isNotBlank() && seenParties.add(branch)) {
                parties.add(Party(name = branch, currency = "pkr", position = parties.size))
            }
            val balance = obj.optString("balance", "")
            val aed = obj.optString("aed", "")
            val pkr = obj.optString("pkr", "")
            flagIfInvalidAmount(balance)
            flagIfInvalidAmount(aed)
            flagIfInvalidAmount(pkr)
            val entry = RegisterEntry(
                id = id,
                position = registerEntries.size,
                entryDate = entryDate,
                sender = obj.optString("sender", ""),
                mobile = obj.optString("mobile", ""),
                receiver = obj.optString("receiver", ""),
                place = obj.optString("place", ""),
                branch = branch,
                balance = balance,
                aed = aed,
                pkr = pkr,
                orderType = obj.optString("orderType", ""),
                balanceType = obj.optString("balanceType", "")
            )
            if (listOf(entry.sender, entry.mobile, entry.receiver, entry.place, entry.balance, entry.balanceType, entry.aed, entry.pkr).any { it.isNotBlank() }) {
                registerEntries.add(entry)
            }
        }

        val journalObj = root.optJSONObject("journal")
        val journalEntries = mutableListOf<JournalEntry>()
        val cashCounts = mutableMapOf<String, String>()
        if (journalObj != null) {
            val jRows = journalObj.optJSONArray("rows") ?: JSONArray()
            val seenJIds = mutableSetOf<String>()
            for (i in 0 until jRows.length()) {
                val obj = jRows.optJSONObject(i) ?: continue
                var id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                if (!seenJIds.add(id)) {
                    reassignedIds++
                    id = "${id}_dup_$i"
                    while (!seenJIds.add(id)) {
                        id = "${id}_${UUID.randomUUID().toString().take(6)}"
                    }
                }
                val date = parseDatePreservingInvalid(obj.optString("date", ""))
                val detail = obj.optString("detail", "")
                val debit = obj.optString("debit", "")
                val credit = obj.optString("credit", "")
                flagIfInvalidAmount(debit)
                flagIfInvalidAmount(credit)
                if (detail.isNotBlank() || debit.isNotBlank() || credit.isNotBlank()) {
                    journalEntries.add(JournalEntry(id = id, position = journalEntries.size, date = date, detail = detail, debit = debit, credit = credit))
                }
            }
            val ccObj = journalObj.optJSONObject("cashCounts")
            if (ccObj != null) {
                val keys = ccObj.keys()
                while (keys.hasNext()) {
                    val date = keys.next()
                    val amt = ccObj.optString(date, "")
                    if (amt.isNotBlank()) {
                        if (!UrduUtils.isValidIsoDate(date)) flaggedDates++
                        flagIfInvalidAmount(amt)
                        cashCounts[date] = amt
                    }
                }
            }
        }

        val khataAccounts = mutableListOf<KhataAccount>()
        val khataEntries = mutableListOf<KhataEntry>()
        val khatasArr = root.optJSONArray("khatas")
        if (khatasArr != null) {
            val seenKIds = mutableSetOf<String>()
            val seenKCodes = mutableSetOf<String>()
            val globalSeenEIds = mutableSetOf<String>()
            for (i in 0 until khatasArr.length()) {
                val obj = khatasArr.optJSONObject(i) ?: continue
                var id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                if (!seenKIds.add(id)) {
                    reassignedIds++
                    id = "${id}_dup_$i"
                    while (!seenKIds.add(id)) {
                        id = "${id}_${UUID.randomUUID().toString().take(6)}"
                    }
                }
                var code = obj.optString("code", "").trim().uppercase()
                if (code.isEmpty() || !seenKCodes.add(code)) {
                    code = UrduUtils.nextKhataCode(seenKCodes.toList())
                    seenKCodes.add(code)
                    renamedCodes++
                }
                val name = obj.optString("name", "").trim().ifBlank { "کھاتہ $code" }
                val curr = obj.optString("currency", "pkr")
                val openedDate = obj.optString("openedDate", "").trim()
                val openedTime = obj.optString("openedTime", "").trim()
                khataAccounts.add(
                    KhataAccount(
                        id = id,
                        position = khataAccounts.size,
                        code = code,
                        name = name,
                        mobile = obj.optString("mobile", ""),
                        address = obj.optString("address", ""),
                        currency = if (curr == "aed") "aed" else "pkr",
                        openedDate = openedDate,
                        openedTime = openedTime
                    )
                )
                val kRows = obj.optJSONArray("rows") ?: JSONArray()
                for (j in 0 until kRows.length()) {
                    val eObj = kRows.optJSONObject(j) ?: continue
                    val rawId = eObj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                    var uniqueId = rawId
                    if (!globalSeenEIds.add(uniqueId)) {
                        reassignedIds++
                        uniqueId = "${id}_$rawId"
                        if (!globalSeenEIds.add(uniqueId)) {
                            uniqueId = "${id}_${rawId}_${UUID.randomUUID()}"
                            globalSeenEIds.add(uniqueId)
                        }
                    }
                    val date = parseDatePreservingInvalid(eObj.optString("date", ""))
                    val time = UrduUtils.normalizeTime24(eObj.optString("time", "").trim())
                    val detail = eObj.optString("detail", "")
                    val debit = eObj.optString("debit", "")
                    val credit = eObj.optString("credit", "")
                    flagIfInvalidAmount(debit)
                    flagIfInvalidAmount(credit)
                    if (detail.isNotBlank() || debit.isNotBlank() || credit.isNotBlank()) {
                        khataEntries.add(
                            KhataEntry(
                                id = uniqueId,
                                khataId = id,
                                position = khataEntries.size,
                                date = date,
                                time = time,
                                detail = detail,
                                debit = debit,
                                credit = credit
                            )
                        )
                    }
                }
            }
        }

        if (renamedCodes > 0) warnings.add("ڈپلیکیٹ کھاتہ کوڈز تبدیل کیے گئے: $renamedCodes (کوئی کھاتہ حذف نہیں ہوا)")
        if (reassignedIds > 0) warnings.add("ڈپلیکیٹ آئی ڈیز کو نیا یونیک آئی ڈی دیا گیا: $reassignedIds")
        if (flaggedDates > 0) warnings.add("غلط تاریخ والے ریکارڈز (نشان زدہ): $flaggedDates")
        if (flaggedAmounts > 0) warnings.add("غلط رقم والے ریکارڈز (نشان زدہ): $flaggedAmounts")

        val allDates = buildList {
            registerEntries.forEach { if (UrduUtils.isValidIsoDate(it.entryDate)) add(it.entryDate) }
            journalEntries.forEach { if (UrduUtils.isValidIsoDate(it.date)) add(it.date) }
            khataEntries.forEach { if (UrduUtils.isValidIsoDate(it.date)) add(it.date) }
        }.sorted()

        val dateRange = when {
            allDates.isEmpty() -> "کوئی تاریخ نہیں"
            allDates.first() == allDates.last() -> UrduUtils.formatDisplayDate(allDates.first())
            else -> "${UrduUtils.formatDisplayDate(allDates.first())} — ${UrduUtils.formatDisplayDate(allDates.last())}"
        }

        val khataTrash = mutableListOf<KhataTrashItem>()
        val ktArr = root.optJSONArray("khataTrash")
        if (ktArr != null) {
            val seenTrashIds = mutableSetOf<String>()
            for (i in 0 until ktArr.length()) {
                val o = ktArr.optJSONObject(i) ?: continue
                val tid = o.optString("id", "").ifBlank { continue }
                if (!seenTrashIds.add(tid)) continue
                khataTrash.add(
                    KhataTrashItem(
                        id = tid,
                        khataId = o.optString("khataId", ""),
                        khataName = o.optString("khataName", ""),
                        khataCode = o.optString("khataCode", ""),
                        date = o.optString("date", "").takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso(),
                        time = o.optString("time", ""),
                        detail = o.optString("detail", ""),
                        debit = o.optString("debit", ""),
                        credit = o.optString("credit", ""),
                        deletedAtMs = o.optLong("deletedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val khataAccountTrash = mutableListOf<KhataAccountTrashItem>()
        val katArr = root.optJSONArray("khataAccountTrash")
        if (katArr != null) {
            val seenAccTrashIds = mutableSetOf<String>()
            for (i in 0 until katArr.length()) {
                val o = katArr.optJSONObject(i) ?: continue
                val tid = o.optString("id", "").ifBlank { continue }
                if (!seenAccTrashIds.add(tid)) continue
                val entries = mutableListOf<KhataEntry>()
                val eArr = o.optJSONArray("entries")
                if (eArr != null) {
                    for (j in 0 until eArr.length()) {
                        val eo = eArr.optJSONObject(j) ?: continue
                        entries.add(
                            KhataEntry(
                                id = eo.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                                khataId = eo.optString("khataId", tid),
                                position = eo.optInt("position", j),
                                date = eo.optString("date", "").takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso(),
                                time = eo.optString("time", ""),
                                detail = eo.optString("detail", ""),
                                debit = eo.optString("debit", ""),
                                credit = eo.optString("credit", "")
                            )
                        )
                    }
                }
                khataAccountTrash.add(
                    KhataAccountTrashItem(
                        id = tid,
                        code = o.optString("code", ""),
                        name = o.optString("name", ""),
                        mobile = o.optString("mobile", ""),
                        address = o.optString("address", ""),
                        currency = if (o.optString("currency", "pkr") == "aed") "aed" else "pkr",
                        openedDate = o.optString("openedDate", "").trim(),
                        openedTime = o.optString("openedTime", "").trim(),
                        entries = entries,
                        deletedAtMs = o.optLong("deletedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val deletedKhataTrashIds = LinkedHashMap<String, Long>()
        root.optJSONObject("deletedKhataTrashIds")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (k.isNotBlank() && v > 0L) deletedKhataTrashIds[k] = v
            }
        }
        val deletedKhataAccountTrashIds = LinkedHashMap<String, Long>()
        root.optJSONObject("deletedKhataAccountTrashIds")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (k.isNotBlank() && v > 0L) deletedKhataAccountTrashIds[k] = v
            }
        }

        val newState = HisaabState(
            settings = currentSettings.copy(
                title = title,
                lockedDates = lockedDates,
                auditRate = auditRate,
                auditFee = auditFee,
                profilePhotoBase64 = profilePhotoBase64
            ),
            parties = parties,
            registerEntries = registerEntries,
            journalEntries = journalEntries,
            cashCounts = cashCounts,
            khataAccounts = khataAccounts,
            khataEntries = khataEntries,
            khataTrash = khataTrash,
            khataAccountTrash = khataAccountTrash,
            deletedKhataTrashIds = deletedKhataTrashIds,
            deletedKhataAccountTrashIds = deletedKhataAccountTrashIds
        )

        val preview = BackupPreview(
            title = title,
            dateRange = dateRange,
            partyCount = parties.size,
            registerCount = registerEntries.size,
            journalCount = journalEntries.size,
            cashCountDays = cashCounts.size,
            khataCount = khataAccounts.size,
            sourceFileName = sourceFileName,
            sourceUsername = sourceUsername,
            renamedCodes = renamedCodes,
            reassignedIds = reassignedIds,
            flaggedDates = flaggedDates,
            flaggedAmounts = flaggedAmounts,
            warnings = warnings
        )

        return newState to preview
    }

    fun exportRegisterCsv(entries: List<RegisterEntry>, currencyCode: String): String {
        val currLabel = UrduUtils.currencyLabel(currencyCode)
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Excel Urdu compatibility
        sb.appendLine("نمبر شمار,تاریخ,ارسال کنندہ,موبائیل نمبر,وصول کنندہ,مقام,پارٹی,بقایا,درہم,$currLabel,لفظوں")
        var totalBal = BigDecimal.ZERO
        var totalAed = BigDecimal.ZERO
        var totalPkr = BigDecimal.ZERO
        entries.forEachIndexed { idx, r ->
            totalBal = totalBal.add(UrduUtils.parseAmountBigDecimal(r.balance))
            totalAed = totalAed.add(UrduUtils.parseAmountBigDecimal(r.aed))
            totalPkr = totalPkr.add(UrduUtils.parseAmountBigDecimal(r.pkr))
            val words = UrduUtils.amountToUrduShort(r.pkr)
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    r.entryDate,
                    r.sender,
                    r.mobile,
                    r.receiver,
                    r.place,
                    r.branch,
                    r.balance,
                    r.aed,
                    r.pkr,
                    words
                ).joinToString(",") { csvEscape(it) }
            )
        }
        sb.appendLine(
            listOf(
                "کل مجموعہ",
                "",
                "آرڈرز: ${entries.size}",
                "",
                "",
                "",
                "",
                UrduUtils.formatAmount(totalBal),
                UrduUtils.formatAmount(totalAed),
                UrduUtils.formatAmount(totalPkr),
                UrduUtils.amountToUrduShort(totalPkr)
            ).joinToString(",") { csvEscape(it) }
        )
        return sb.toString()
    }

    fun exportJournalCsv(entries: List<JournalEntry>, openingCash: Double): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("نمبر شمار,تاریخ,تفصیل,بنام,جمع,بقایا")
        sb.appendLine(",,سابقہ کیش,,,${csvEscape(UrduUtils.formatAmount(openingCash))}")
        var running = BigDecimal.valueOf(openingCash)
        var totalDebit = BigDecimal.ZERO
        var totalCredit = BigDecimal.ZERO
        entries.forEachIndexed { idx, j ->
            val d = UrduUtils.parseAmountBigDecimal(j.debit)
            val c = UrduUtils.parseAmountBigDecimal(j.credit)
            totalDebit = totalDebit.add(d)
            totalCredit = totalCredit.add(c)
            running = running.add(c).subtract(d)
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    j.date,
                    j.detail,
                    j.debit,
                    j.credit,
                    UrduUtils.formatAmount(running)
                ).joinToString(",") { csvEscape(it) }
            )
        }
        sb.appendLine(
            listOf(
                "کل حساب",
                "",
                "",
                UrduUtils.formatAmount(totalDebit),
                UrduUtils.formatAmount(totalCredit),
                UrduUtils.formatAmount(running)
            ).joinToString(",") { csvEscape(it) }
        )
        return sb.toString()
    }

    fun formatRegisterReceiptText(
        title: String,
        serialNo: Int,
        entry: RegisterEntry,
        currencyCode: String
    ): String {
        val currLabel = UrduUtils.currencyLabel(currencyCode)
        val pkrFormatted = UrduUtils.formatAmountString(entry.pkr).ifBlank { "0" }
        val aedFormatted = UrduUtils.formatAmountString(entry.aed).ifBlank { "0" }
        val balFormatted = UrduUtils.formatAmountString(entry.balance)
        val urduWords = UrduUtils.amountToUrduShort(entry.pkr)
        return buildString {
            appendLine("🧾 *$title — رسید*")
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("نمبر شمار: #$serialNo")
            appendLine("تاریخ: ${UrduUtils.formatDisplayDate(entry.entryDate)}")
            if (entry.branch.isNotBlank()) appendLine("پارٹی: ${entry.branch}")
            if (entry.sender.isNotBlank()) appendLine("ارسال کنندہ: ${entry.sender}")
            if (entry.receiver.isNotBlank()) appendLine("وصول کنندہ: ${entry.receiver}")
            if (entry.mobile.isNotBlank()) appendLine("موبائیل: ${entry.mobile}")
            if (entry.place.isNotBlank()) appendLine("مقام: ${entry.place}")
            appendLine("━━━━━━━━━━━━━━━━━━")
            val balRef = entry.balanceType.trim()
            when {
                balRef.isNotBlank() && balFormatted.isNotBlank() -> appendLine("بقایا ($balRef): $balFormatted")
                balFormatted.isNotBlank() -> appendLine("بقایا: $balFormatted")
                balRef.isNotBlank() -> appendLine("بقایا حوالہ: $balRef")
            }
            appendLine("درہم: $aedFormatted")
            appendLine("$currLabel: $pkrFormatted")
            if (urduWords.isNotBlank()) appendLine("لفظوں میں: $urduWords $currLabel")
            appendLine("━━━━━━━━━━━━━━━━━━")
            append("حساب ایپ (Hisaab)")
        }
    }

    fun formatKhataStatementText(
        account: KhataAccount,
        entries: List<KhataEntry>
    ): String {
        var totalDebit = BigDecimal.ZERO
        var totalCredit = BigDecimal.ZERO
        entries.forEach {
            totalDebit = totalDebit.add(UrduUtils.parseAmountBigDecimal(it.debit))
            totalCredit = totalCredit.add(UrduUtils.parseAmountBigDecimal(it.credit))
        }
        val net = totalDebit.subtract(totalCredit)
        val threshold = BigDecimal("0.005")
        val negThreshold = BigDecimal("-0.005")
        val status = when {
            net > threshold -> "قابلِ وصول (لینا ہے)"
            net < negThreshold -> "واجب الادا (دینا ہے)"
            else -> "حساب برابر"
        }
        val sortedDates = entries.map { it.date }.sorted()
        val period = when {
            sortedDates.isEmpty() -> "—"
            sortedDates.first() == sortedDates.last() -> UrduUtils.formatDisplayDate(sortedDates.first())
            else -> "${UrduUtils.formatDisplayDate(sortedDates.first())} تا ${UrduUtils.formatDisplayDate(sortedDates.last())}"
        }
        val words = UrduUtils.amountToUrduShort(net.abs())
        return buildString {
            appendLine("📒 *کھاتہ اسٹیٹمنٹ — ${account.name}*")
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("کھاتہ کوڈ: ${account.code}")
            appendLine("موبائیل: ${account.mobile.ifBlank { "—" }}")
            appendLine("پتہ / مقام: ${account.address.ifBlank { "—" }}")
            appendLine("دورانیہ: $period")
            appendLine("━━━━━━━━━━━━━━━━━━")
            var running = BigDecimal.ZERO
            entries.forEachIndexed { idx, e ->
                val d = UrduUtils.parseAmountBigDecimal(e.debit)
                val c = UrduUtils.parseAmountBigDecimal(e.credit)
                running = running.add(d).subtract(c)
                val side = if (d > BigDecimal.ZERO) "بنام: ${UrduUtils.formatAmount(d)}" else "جمع: ${UrduUtils.formatAmount(c)}"
                val detailPart = e.detail.trim().takeIf { it.isNotEmpty() }?.let { " | $it" }.orEmpty()
                appendLine("${idx + 1}. ${UrduUtils.formatDisplayDate(e.date)}$detailPart | $side | بقایا: ${UrduUtils.formatAmount(running)}")
            }
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("کل بنام: ${UrduUtils.formatAmount(totalDebit)}")
            appendLine("کل جمع: ${UrduUtils.formatAmount(totalCredit)}")
            appendLine("خالص بقایا: ${UrduUtils.formatAmount(net.abs())} ($status)")
            if (words.isNotBlank()) append("لفظوں میں: $words")
        }
    }

    private fun csvEscape(value: String): String {
        // Cells starting with these are executed as formulas by Excel/Sheets; prefixing keeps them text.
        // A leading '-' followed by a digit is a plain negative number and is left alone.
        val first = value.firstOrNull()
        val startsLikeFormula = first != null && (
            first in "=+@\t\r" ||
                (first == '-' && value.getOrNull(1)?.isDigit() != true && value.getOrNull(1) != '.')
            )
        val safe = if (startsLikeFormula) "'$value" else value
        val needsQuotes = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        return if (needsQuotes) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
