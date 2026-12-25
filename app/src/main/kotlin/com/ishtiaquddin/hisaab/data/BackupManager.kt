package com.ishtiaquddin.hisaab.data

import com.ishtiaquddin.hisaab.util.UrduUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object BackupManager {

    /**
     * Exports state in the exact Desktop Hisaab v4 JSON schema (compatible with C:\Users\IshtiaqUddin\hisaab\database.js).
     */
    fun exportToDesktopV4Json(state: HisaabState, currentDate: String = UrduUtils.todayIso()): String {
        val root = JSONObject()
        root.put("version", 4)
        root.put("title", state.settings.title.take(100))
        root.put("date", if (UrduUtils.isValidIsoDate(currentDate)) currentDate else UrduUtils.todayIso())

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
                put("rows", kRows)
            })
        }
        root.put("khatas", khatasArr)

        return root.toString(2)
    }

    /**
     * Parses a Desktop Hisaab v4 JSON backup and returns the new HisaabState alongside a Restore Preview.
     */
    fun parseDesktopV4Json(rawJson: String, currentSettings: AppSettings = AppSettings()): Pair<HisaabState, BackupPreview> {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", -1)
        require(version == 4) { "Unsupported backup version (expected v4)" }

        val title = root.optString("title", "Hisaab Register").ifBlank { "Hisaab Register" }.take(100)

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
            val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            if (!seenRowIds.add(id)) continue
            val entryDate = obj.optString("entryDate", "").takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso()
            val branch = obj.optString("branch", "")
            if (branch.isNotBlank() && seenParties.add(branch)) {
                parties.add(Party(name = branch, currency = "pkr", position = parties.size))
            }
            val entry = RegisterEntry(
                id = id,
                position = registerEntries.size,
                entryDate = entryDate,
                sender = obj.optString("sender", ""),
                mobile = obj.optString("mobile", ""),
                receiver = obj.optString("receiver", ""),
                place = obj.optString("place", ""),
                branch = branch,
                balance = obj.optString("balance", ""),
                aed = obj.optString("aed", ""),
                pkr = obj.optString("pkr", ""),
                orderType = obj.optString("orderType", ""),
                balanceType = obj.optString("balanceType", "")
            )
            if (listOf(entry.sender, entry.mobile, entry.receiver, entry.place, entry.balance, entry.aed, entry.pkr).any { it.isNotBlank() }) {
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
                val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                if (!seenJIds.add(id)) continue
                val date = obj.optString("date", "").takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso()
                val detail = obj.optString("detail", "")
                val debit = obj.optString("debit", "")
                val credit = obj.optString("credit", "")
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
                    if (UrduUtils.isValidIsoDate(date) && amt.isNotBlank()) {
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
                val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                val code = obj.optString("code", "").trim().uppercase()
                val name = obj.optString("name", "").trim()
                if (code.isEmpty() || name.isEmpty()) continue
                if (!seenKIds.add(id) || !seenKCodes.add(code)) continue
                val curr = obj.optString("currency", "pkr")
                khataAccounts.add(
                    KhataAccount(
                        id = id,
                        position = khataAccounts.size,
                        code = code,
                        name = name,
                        mobile = obj.optString("mobile", ""),
                        address = obj.optString("address", ""),
                        currency = if (curr == "aed") "aed" else "pkr"
                    )
                )
                val kRows = obj.optJSONArray("rows") ?: JSONArray()
                for (j in 0 until kRows.length()) {
                    val eObj = kRows.optJSONObject(j) ?: continue
                    val rawId = eObj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                    var uniqueId = rawId
                    if (!globalSeenEIds.add(uniqueId)) {
                        uniqueId = "${id}_$rawId"
                        if (!globalSeenEIds.add(uniqueId)) {
                            uniqueId = "${id}_${rawId}_${UUID.randomUUID()}"
                            globalSeenEIds.add(uniqueId)
                        }
                    }
                    val date = eObj.optString("date", "").takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso()
                    val time = eObj.optString("time", "").trim()
                    val detail = eObj.optString("detail", "")
                    val debit = eObj.optString("debit", "")
                    val credit = eObj.optString("credit", "")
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

        val allDates = buildList {
            registerEntries.forEach { add(it.entryDate) }
            journalEntries.forEach { add(it.date) }
            khataEntries.forEach { add(it.date) }
        }.sorted()

        val dateRange = when {
            allDates.isEmpty() -> "کوئی تاریخ نہیں"
            allDates.first() == allDates.last() -> UrduUtils.formatDisplayDate(allDates.first())
            else -> "${UrduUtils.formatDisplayDate(allDates.first())} — ${UrduUtils.formatDisplayDate(allDates.last())}"
        }

        val newState = HisaabState(
            settings = currentSettings.copy(title = title, lockedDates = lockedDates),
            parties = parties,
            registerEntries = registerEntries,
            journalEntries = journalEntries,
            cashCounts = cashCounts,
            khataAccounts = khataAccounts,
            khataEntries = khataEntries
        )

        val preview = BackupPreview(
            title = title,
            dateRange = dateRange,
            partyCount = parties.size,
            registerCount = registerEntries.size,
            journalCount = journalEntries.size,
            cashCountDays = cashCounts.size,
            khataCount = khataAccounts.size
        )

        return newState to preview
    }

    fun exportRegisterCsv(entries: List<RegisterEntry>, currencyCode: String): String {
        val currLabel = UrduUtils.currencyLabel(currencyCode)
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Excel Urdu compatibility
        sb.appendLine("نمبر شمار,تاریخ,ارسال کنندہ,موبائیل نمبر,وصول کنندہ,مقام,پارٹی,بقایا,درہم,$currLabel,لفظوں")
        var totalBal = 0.0
        var totalAed = 0.0
        var totalPkr = 0.0
        entries.forEachIndexed { idx, r ->
            val bal = UrduUtils.parseAmount(r.balance)
            val aed = UrduUtils.parseAmount(r.aed)
            val pkr = UrduUtils.parseAmount(r.pkr)
            totalBal += bal
            totalAed += aed
            totalPkr += pkr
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
        sb.appendLine(",,,سابقہ کیش,,${csvEscape(UrduUtils.formatAmount(openingCash))}")
        var running = openingCash
        var totalDebit = 0.0
        var totalCredit = 0.0
        entries.forEachIndexed { idx, j ->
            val d = UrduUtils.parseAmount(j.debit)
            val c = UrduUtils.parseAmount(j.credit)
            totalDebit += d
            totalCredit += c
            running = running + c - d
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
            if (balFormatted.isNotBlank()) appendLine("بقایا: $balFormatted")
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
        val currLabel = UrduUtils.currencyLabel(account.currency)
        var totalDebit = 0.0
        var totalCredit = 0.0
        entries.forEach {
            totalDebit += UrduUtils.parseAmount(it.debit)
            totalCredit += UrduUtils.parseAmount(it.credit)
        }
        val net = totalDebit - totalCredit
        val status = when {
            net > 0.005 -> "قابلِ وصول (لینا ہے)"
            net < -0.005 -> "واجب الادا (دینا ہے)"
            else -> "حساب برابر"
        }
        val sortedDates = entries.map { it.date }.sorted()
        val period = when {
            sortedDates.isEmpty() -> "—"
            sortedDates.first() == sortedDates.last() -> UrduUtils.formatDisplayDate(sortedDates.first())
            else -> "${UrduUtils.formatDisplayDate(sortedDates.first())} تا ${UrduUtils.formatDisplayDate(sortedDates.last())}"
        }
        val words = UrduUtils.amountToUrduShort(kotlin.math.abs(net))
        return buildString {
            appendLine("📒 *کھاتہ اسٹیٹمنٹ — ${account.name}*")
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("کھاتہ کوڈ: ${account.code}")
            appendLine("موبائیل: ${account.mobile.ifBlank { "—" }}")
            appendLine("پتہ / مقام: ${account.address.ifBlank { "—" }}")
            appendLine("کرنسی: $currLabel | دورانیہ: $period")
            appendLine("━━━━━━━━━━━━━━━━━━")
            var running = 0.0
            entries.forEachIndexed { idx, e ->
                val d = UrduUtils.parseAmount(e.debit)
                val c = UrduUtils.parseAmount(e.credit)
                running += d - c
                val side = if (d > 0) "بنام: ${UrduUtils.formatAmount(d)}" else "جمع: ${UrduUtils.formatAmount(c)}"
                appendLine("${idx + 1}. ${UrduUtils.formatDisplayDate(e.date)} | ${e.detail.ifBlank { "اندراج" }} | $side | بقایا: ${UrduUtils.formatAmount(running)}")
            }
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("کل بنام: ${UrduUtils.formatAmount(totalDebit)} $currLabel")
            appendLine("کل جمع: ${UrduUtils.formatAmount(totalCredit)} $currLabel")
            appendLine("خالص بقایا: ${UrduUtils.formatAmount(kotlin.math.abs(net))} $currLabel ($status)")
            if (words.isNotBlank()) append("لفظوں میں: $words $currLabel")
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
