package com.ishtiaquddin.hisaab

import com.ishtiaquddin.hisaab.data.CashBalanceTimeline
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.Party
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.util.UrduUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.system.measureNanoTime

/**
 * Production performance regression & scale benchmarks for HisaabApp across
 * 1,000 / 10,000 / 50,000 / 100,000 transaction volumes.
 */
class PerformanceBenchmarkTest {

    private fun buildKhataDataset(entryCount: Int, accountCount: Int = 500): Pair<List<KhataAccount>, List<KhataEntry>> {
        val baseDate = LocalDate.of(2025, 1, 1)
        val accounts = List(accountCount) { idx ->
            KhataAccount(
                id = "acc-$idx",
                position = idx,
                code = "2025-%04d".format(idx + 1),
                name = "Customer $idx",
                mobile = "0300%07d".format(idx),
                currency = if (idx % 3 == 0) "aed" else "pkr"
            )
        }
        val entries = List(entryCount) { idx ->
            val accIdx = idx % accountCount
            val isDebit = (idx and 1) == 0
            val date = baseDate.plusDays((idx % 365).toLong()).toString()
            KhataEntry(
                id = "ke-$idx",
                khataId = "acc-$accIdx",
                position = idx,
                date = date,
                time = "10:30",
                detail = "Invoice #$idx",
                debit = if (isDebit) "${(idx % 500 + 1) * 100}" else "",
                credit = if (!isDebit) "${(idx % 450 + 1) * 100}" else ""
            )
        }
        return accounts to entries
    }

    private fun buildJournalDataset(entryCount: Int): List<JournalEntry> {
        val baseDate = LocalDate.of(2024, 1, 1)
        return List(entryCount) { idx ->
            val isDebit = (idx and 1) == 0
            JournalEntry(
                id = "je-$idx",
                position = idx,
                date = baseDate.plusDays((idx % 730).toLong()).toString(),
                detail = "Cash entry #$idx",
                debit = if (isDebit) "${(idx % 300 + 1) * 50}" else "",
                credit = if (!isDebit) "${(idx % 350 + 1) * 50}" else ""
            )
        }
    }

    private fun buildRegisterDataset(entryCount: Int): Pair<List<Party>, List<RegisterEntry>> {
        val parties = List(20) { idx ->
            Party(name = "Party-$idx", currency = if (idx % 4 == 0) "afn" else "pkr", position = idx)
        }
        val baseDate = LocalDate.of(2025, 1, 1)
        val entries = List(entryCount) { idx ->
            RegisterEntry(
                id = "re-$idx",
                position = idx,
                entryDate = baseDate.plusDays((idx % 365).toLong()).toString(),
                sender = "Sender $idx",
                mobile = "0301%07d".format(idx % 10000),
                receiver = "Receiver $idx",
                place = "City ${idx % 10}",
                branch = "Party-${idx % 20}",
                balance = "${(idx % 100) * 10}",
                aed = "${(idx % 200 + 1) * 25}",
                pkr = "${(idx % 500 + 1) * 1000}"
            )
        }
        return parties to entries
    }

    @Test
    fun benchmarkAmountParsingAcrossVolumes() {
        // Warmup JIT
        repeat(2_000) {
            UrduUtils.parseAmount("12500")
            UrduUtils.parseAmountBigDecimal("54000.50")
        }

        for (n in listOf(1_000, 10_000, 50_000, 100_000)) {
            val samples = List(n) { i -> if (i % 10 == 0) "" else "${(i % 9000 + 1) * 100}" }
            var doubleSum = 0.0
            val doubleNs = measureNanoTime {
                for (s in samples) {
                    doubleSum += UrduUtils.parseAmount(s)
                }
            }
            var bdSum = BigDecimal.ZERO
            val bdNs = measureNanoTime {
                for (s in samples) {
                    bdSum = bdSum.add(UrduUtils.parseAmountBigDecimal(s))
                }
            }
            assertTrue(doubleSum > 0.0)
            assertTrue(bdSum > BigDecimal.ZERO)
            assertEquals(doubleSum, bdSum.toDouble(), 0.01)
            println("BENCH parseAmount[$n]: double=${doubleNs / 1_000_000.0}ms, bigDecimal=${bdNs / 1_000_000.0}ms")
        }
    }

    @Test
    fun benchmarkKhataSummariesAndRunningBalancesAcrossVolumes() {
        val today = "2026-06-01"
        for (n in listOf(1_000, 10_000, 50_000, 100_000)) {
            val (accounts, entries) = buildKhataDataset(n, accountCount = 500)
            var totalNet = 0.0
            val summaryNs = measureNanoTime {
                val summaries = com.ishtiaquddin.hisaab.data.KhataSummaryAggregator.aggregate(accounts, entries, today)
                for (s in summaries) {
                    totalNet += s.netBalance
                }
            }
            var finalBal = 0.0
            val runningNs = measureNanoTime {
                val balances = DoubleArray(entries.size)
                var bal = 0.0
                for (i in entries.indices) {
                    val e = entries[i]
                    bal += UrduUtils.parseAmount(e.debit) - UrduUtils.parseAmount(e.credit)
                    balances[i] = bal
                }
                finalBal = balances.lastOrNull() ?: 0.0
            }
            assertEquals(totalNet, finalBal, 0.01)
            println("BENCH khata[$n]: summaries=${summaryNs / 1_000_000.0}ms, runningBal=${runningNs / 1_000_000.0}ms")
        }
    }

    @Test
    fun verifyFastPathAccountingAccuracyMatchesStrictParser() {
        val cases = listOf(
            "", "   ", "0", "-0", "12500", "-4500", "999999999999",
            "123.45", "-123.456789", "0.5", ".5", "1,23,456", "1,234,567.89",
            "۱۲۵۰۰", "١٢٥٠٠", "abc", "12..34", "100.1234567", "--50"
        )
        for (raw in cases) {
            val expectedBd = if (raw.isBlank()) BigDecimal.ZERO
            else UrduUtils.parseAmountStrict(raw, allowNegative = true, maxDecimalPlaces = 6).getOrNull() ?: BigDecimal.ZERO
            val actualBd = UrduUtils.parseAmountBigDecimal(raw)
            assertEquals("BigDecimal mismatch for '$raw'", 0, expectedBd.compareTo(actualBd))
            assertEquals("Double mismatch for '$raw'", expectedBd.toDouble(), UrduUtils.parseAmount(raw), 0.000001)
        }
    }

    @Test
    fun benchmarkCashBalanceTimelineAcrossVolumes() {
        for (n in listOf(1_000, 10_000, 50_000, 100_000)) {
            val entries = buildJournalDataset(n)
            val state = HisaabState(journalEntries = entries, cashCounts = mapOf("2024-06-15" to "50000"))
            lateinit var timeline: CashBalanceTimeline
            val buildNs = measureNanoTime {
                timeline = CashBalanceTimeline(state)
            }
            var lookupSum = 0.0
            val lookupNs = measureNanoTime {
                for (day in 1..30) {
                    lookupSum += timeline.openingCash("2025-05-%02d".format(day))
                }
            }
            assertTrue(lookupSum != 0.0)
            println("BENCH journalTimeline[$n]: build=${buildNs / 1_000_000.0}ms, 30xLookup=${lookupNs / 1_000_000.0}ms")
        }
    }

    @Test
    fun benchmarkRegisterFilteringAndTotalsAcrossVolumes() {
        for (n in listOf(1_000, 10_000, 50_000, 100_000)) {
            val (_, entries) = buildRegisterDataset(n)
            var aed = 0.0
            var pkr = 0.0
            var count = 0
            val ns = measureNanoTime {
                for (r in entries) {
                    if (r.entryDate == "2025-03-15" && r.branch == "Party-1") {
                        aed += UrduUtils.parseAmount(r.aed)
                        pkr += UrduUtils.parseAmount(r.pkr)
                        count++
                    }
                }
            }
            assertTrue(count >= 0 && aed >= 0.0 && pkr >= 0.0)
            println("BENCH registerFilter[$n]: time=${ns / 1_000_000.0}ms (matched=$count)")
        }
    }
}
