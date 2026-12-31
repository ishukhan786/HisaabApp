package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.KhataFilterTab
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish
import com.ishtiaquddin.hisaab.ui.LocalUsePakistaniCommas
import com.ishtiaquddin.hisaab.ui.MainTab
import com.ishtiaquddin.hisaab.ui.components.AutoSizeLtrText
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreen
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreenBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRed
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRedBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabGold
import com.ishtiaquddin.hisaab.ui.theme.HisaabInk
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.util.MonetaryAmount
import com.ishtiaquddin.hisaab.util.UrduUtils
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private data class DashKhataSummary(
    val account: KhataAccount,
    val netBalance: Double,
    val isOverdue30Days: Boolean
)

private data class DashChartDay(
    val iso: String,
    val label: String,
    val debit: Double,
    val credit: Double
)

private data class DashActivityItem(
    val id: String,
    val categoryKey: String,
    val category: String,
    val categoryColor: Color,
    val categoryBg: Color,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val amountColor: Color,
    val sortDate: String,
    val sortTime: String,
    val sortPos: Int,
    val onClick: () -> Unit
)

/**
 * O(N log K) bounded top-K selector using a min-heap of size [k].
 * Avoids full O(N log N) sorting and intermediate list/string allocations on 100k+ entries.
 */
private fun <T> topKRecent(items: List<T>, k: Int, comparator: Comparator<T>): List<T> {
    if (items.isEmpty() || k <= 0) return emptyList()
    if (items.size <= k) return items.sortedWith(comparator.reversed())
    val heap = java.util.PriorityQueue<T>(k + 1, comparator)
    for (item in items) {
        if (heap.size < k) {
            heap.offer(item)
        } else if (comparator.compare(item, heap.peek()) > 0) {
            heap.poll()
            heap.offer(item)
        }
    }
    val out = ArrayList<T>(heap.size)
    while (heap.isNotEmpty()) out.add(heap.poll()!!)
    out.reverse()
    return out
}

private fun customerInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    val first = parts[0].firstOrNull()?.uppercaseChar()?.toString().orEmpty()
    val second = if (parts.size > 1) parts[1].firstOrNull()?.uppercaseChar()?.toString().orEmpty() else ""
    return (first + second).ifBlank { "?" }
}

@Composable
fun DashboardScreen(
    state: HisaabState,
    viewModel: HisaabViewModel
) {
    val today by viewModel.todayIso.collectAsStateWithLifecycle()
    val todayDisplay = remember(today) { UrduUtils.formatDisplayDate(today) }
    val isEnglish = LocalIsEnglish.current
    val usePakistaniCommas = LocalUsePakistaniCommas.current

    // 1. Khata summaries (single-pass zero-intermediate-list aggregation)
    val khataSummaries = remember(state.khataAccounts, state.khataEntries, today) {
        com.ishtiaquddin.hisaab.data.KhataSummaryAggregator
            .aggregate(state.khataAccounts, state.khataEntries, today)
            .map { DashKhataSummary(it.account, it.netBalance, it.isOverdue30Days) }
    }

    // Khata totals (exact BigDecimal arithmetic — clean numbers only, no currency label)
    val totalReceivable = remember(khataSummaries) {
        khataSummaries.filter { it.netBalance > 0.005 }.fold(BigDecimal.ZERO) { acc, s ->
            acc.add(BigDecimal.valueOf(s.netBalance))
        }
    }
    val totalPayable = remember(khataSummaries) {
        khataSummaries.filter { it.netBalance < -0.005 }.fold(BigDecimal.ZERO) { acc, s ->
            acc.add(BigDecimal.valueOf(abs(s.netBalance)))
        }
    }
    val netKhataPosition = totalReceivable.subtract(totalPayable)
    val totalReceivableText = remember(totalReceivable, usePakistaniCommas) {
        UrduUtils.formatAmount(totalReceivable)
    }
    val totalPayableText = remember(totalPayable, usePakistaniCommas) {
        UrduUtils.formatAmount(totalPayable)
    }
    val netKhataText = remember(netKhataPosition, usePakistaniCommas) {
        UrduUtils.formatAmount(netKhataPosition.abs())
    }
    val overdueAccounts = remember(khataSummaries) { khataSummaries.filter { it.isOverdue30Days } }
    val overdueTotal = remember(overdueAccounts) {
        overdueAccounts.fold(BigDecimal.ZERO) { acc, s -> acc.add(BigDecimal.valueOf(s.netBalance)) }
    }
    val overdueTotalText = remember(overdueTotal, usePakistaniCommas) {
        UrduUtils.formatAmount(overdueTotal)
    }
    val singleCurrencyNet = netKhataPosition.toDouble()
    val receivableCount = remember(khataSummaries) { khataSummaries.count { it.netBalance > 0.005 } }
    val payableCount = remember(khataSummaries) { khataSummaries.count { it.netBalance < -0.005 } }

    // 2. Today's Journal metrics
    val todayJournalEntries = remember(state.journalEntries, today) {
        state.journalEntries.filter { it.date == today }
    }
    val todayOpeningCash = remember(state.journalEntries, state.cashCounts, today) {
        viewModel.repository.computeOpeningCash(state, today)
    }
    val todayJournalDebit = remember(todayJournalEntries) {
        todayJournalEntries.sumOf { UrduUtils.parseAmount(it.debit) }
    }
    val todayJournalCredit = remember(todayJournalEntries) {
        todayJournalEntries.sumOf { UrduUtils.parseAmount(it.credit) }
    }
    val todayClosingCash = todayOpeningCash + todayJournalCredit - todayJournalDebit
    val todayCashCountRaw = state.cashCounts[today].orEmpty()
    val todayCashDiff = remember(todayCashCountRaw, todayClosingCash) {
        if (todayCashCountRaw.isBlank()) null
        else UrduUtils.parseAmount(todayCashCountRaw) - todayClosingCash
    }

    // 3. Today's Register metrics (separate PKR and AFN — NEVER add AFN into PKR!)
    val partyCurrencyMap = remember(state.parties) { state.parties.associate { it.name to it.currency } }
    val todayRegisterEntries = remember(state.registerEntries, today) {
        state.registerEntries.filter { it.entryDate == today }
    }
    val todayRegAed = remember(todayRegisterEntries) {
        UrduUtils.sumAmounts(todayRegisterEntries.map { it.aed }).toDouble()
    }
    val todayRegPkr = remember(todayRegisterEntries, partyCurrencyMap) {
        UrduUtils.sumAmounts(
            todayRegisterEntries.filter { (partyCurrencyMap[it.branch] ?: "pkr") != "afn" }.map { it.pkr }
        ).toDouble()
    }
    val todayRegAfn = remember(todayRegisterEntries, partyCurrencyMap) {
        UrduUtils.sumAmounts(
            todayRegisterEntries.filter { partyCurrencyMap[it.branch] == "afn" }.map { it.pkr }
        ).toDouble()
    }

    // 4. 7-Day Cashflow Chart data (toggle between Journal and Khata)
    var chartSource by remember { mutableStateOf("journal") } // "journal" or "khata"
    val last7Days = remember(today) {
        val fmt = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
        val base = runCatching { LocalDate.parse(today) }.getOrDefault(LocalDate.now())
        (6 downTo 0).map { offset ->
            val d = base.minusDays(offset.toLong())
            d.toString() to d.format(fmt)
        }
    }
    val chartData = remember(last7Days, chartSource, state.journalEntries, state.khataEntries) {
        val daySet = last7Days.map { it.first }.toHashSet()
        if (chartSource == "journal") {
            val grouped = HashMap<String, Pair<Double, Double>>(7)
            for (entry in state.journalEntries) {
                if (entry.date in daySet) {
                    val prev = grouped[entry.date] ?: (0.0 to 0.0)
                    grouped[entry.date] = (prev.first + UrduUtils.parseAmount(entry.debit)) to
                        (prev.second + UrduUtils.parseAmount(entry.credit))
                }
            }
            last7Days.map { (iso, lbl) ->
                val totals = grouped[iso] ?: (0.0 to 0.0)
                DashChartDay(iso = iso, label = lbl, debit = totals.first, credit = totals.second)
            }
        } else {
            val grouped = HashMap<String, Pair<Double, Double>>(7)
            for (entry in state.khataEntries) {
                if (entry.date in daySet) {
                    val prev = grouped[entry.date] ?: (0.0 to 0.0)
                    grouped[entry.date] = (prev.first + UrduUtils.parseAmount(entry.debit)) to
                        (prev.second + UrduUtils.parseAmount(entry.credit))
                }
            }
            last7Days.map { (iso, lbl) ->
                val totals = grouped[iso] ?: (0.0 to 0.0)
                DashChartDay(iso = iso, label = lbl, debit = totals.first, credit = totals.second)
            }
        }
    }

    // 5. Top Receivables (up to 5)
    val topCustomers = remember(khataSummaries) {
        val recs = khataSummaries.filter { it.netBalance > 0.005 }.sortedByDescending { it.netBalance }
        if (recs.isNotEmpty()) recs.take(5)
        else khataSummaries.filter { abs(it.netBalance) > 0.005 }.sortedByDescending { abs(it.netBalance) }.take(5)
    }

    val isDark = state.settings.darkTheme
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFE1F3EB)
    val successGreen = if (isDark) Color(0xFF34D399) else Color(0xFF16834E)
    val successSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFECFDF5)
    val dangerRed = if (isDark) Color(0xFFF87171) else Color(0xFFC43B42)
    val dangerSoftBg = if (isDark) Color(0xFF7F1D1D).copy(alpha = 0.38f) else Color(0xFFFEF2F2)
    val warningAmber = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val warningSoftBg = if (isDark) Color(0xFF78350F).copy(alpha = 0.38f) else Color(0xFFFEF3C7)
    val slateAccent = if (isDark) Color(0xFF94A3B8) else Color(0xFF334155)
    val slateSoftBg = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)

    // 6. Recent Activity (O(N) top-8 extraction across Khata, Journal, Register + category filter)
    var activityFilter by remember { mutableStateOf("all") } // "all", "khata", "journal", "register"
    val allRecentActivity = remember(state.khataEntries, state.khataAccounts, state.journalEntries, state.registerEntries, state.parties, isEnglish, usePakistaniCommas, emeraldPrimary, dangerRed, successGreen, warningAmber, slateAccent) {
        val accMap = state.khataAccounts.associateBy { it.id }
        val partyCurrencyMap = state.parties.associate { it.name to it.currency }
        val items = ArrayList<DashActivityItem>(24)

        val khataComp = Comparator<com.ishtiaquddin.hisaab.data.KhataEntry> { a, b ->
            val dCmp = a.date.compareTo(b.date)
            if (dCmp != 0) dCmp
            else {
                val tCmp = a.time.compareTo(b.time)
                if (tCmp != 0) tCmp else a.position.compareTo(b.position)
            }
        }
        topKRecent(state.khataEntries, 8, khataComp).forEach { e ->
            val acc = accMap[e.khataId]
            val d = UrduUtils.parseAmount(e.debit)
            val c = UrduUtils.parseAmount(e.credit)
            val isDebit = d >= c
            val amt = if (isDebit) d else c
            items += DashActivityItem(
                id = "k_${e.id}",
                categoryKey = "khata",
                category = if (isEnglish) "Khata" else "کھاتہ",
                categoryColor = emeraldPrimary,
                categoryBg = emeraldSoftBg,
                title = acc?.name ?: e.detail.ifBlank { if (isEnglish) "Khata Entry" else "کھاتہ اندراج" },
                subtitle = listOf(e.detail, UrduUtils.formatDisplayDateTime(e.date, e.time)).filter { it.isNotBlank() }.joinToString(" · "),
                amountText = "${if (isDebit) "−" else "+"}${UrduUtils.formatAmount(amt)}",
                amountColor = if (isDebit) dangerRed else successGreen,
                sortDate = e.date,
                sortTime = UrduUtils.normalizeTime24(e.time).ifBlank { "00:00" },
                sortPos = e.position,
                onClick = {
                    if (acc != null) {
                        viewModel.openKhata(acc.id)
                        viewModel.selectTab(MainTab.KHATA)
                    } else {
                        viewModel.selectTab(MainTab.KHATA)
                    }
                }
            )
        }

        val journalComp = Comparator<com.ishtiaquddin.hisaab.data.JournalEntry> { a, b ->
            val dCmp = a.date.compareTo(b.date)
            if (dCmp != 0) dCmp else a.position.compareTo(b.position)
        }
        topKRecent(state.journalEntries, 8, journalComp).forEach { j ->
            val d = UrduUtils.parseAmount(j.debit)
            val c = UrduUtils.parseAmount(j.credit)
            val isDebit = d >= c
            val amt = if (isDebit) d else c
            items += DashActivityItem(
                id = "j_${j.id}",
                categoryKey = "journal",
                category = if (isEnglish) "Roznamcha" else "روزنامچہ",
                categoryColor = warningAmber,
                categoryBg = warningSoftBg,
                title = j.detail.ifBlank { if (isEnglish) "Roznamcha Entry" else "روزنامچہ اندراج" },
                subtitle = UrduUtils.formatDisplayDate(j.date),
                amountText = "${if (isDebit) "−" else "+"}${UrduUtils.formatAmount(amt)}",
                amountColor = if (isDebit) dangerRed else successGreen,
                sortDate = j.date,
                sortTime = "12:00",
                sortPos = j.position,
                onClick = {
                    viewModel.setJournalDate(j.date)
                    viewModel.selectTab(MainTab.JOURNAL)
                }
            )
        }

        val regComp = Comparator<com.ishtiaquddin.hisaab.data.RegisterEntry> { a, b ->
            val dCmp = a.entryDate.compareTo(b.entryDate)
            if (dCmp != 0) dCmp else a.position.compareTo(b.position)
        }
        topKRecent(state.registerEntries, 8, regComp).forEach { r ->
            val titleText = listOf(r.sender, r.receiver).filter { it.isNotBlank() }.joinToString(" → ")
                .ifBlank { r.branch.ifBlank { if (isEnglish) "Register Order" else "رجسٹر آرڈر" } }
            val aedVal = UrduUtils.parseAmount(r.aed)
            val pkrVal = UrduUtils.parseAmount(r.pkr)
            val partyCurCode = (partyCurrencyMap[r.branch] ?: "pkr").uppercase(java.util.Locale.ENGLISH)
            val amtDisplay = when {
                aedVal > 0.005 -> "${UrduUtils.formatAmount(aedVal)} AED"
                pkrVal > 0.005 -> "${UrduUtils.formatAmount(pkrVal)} $partyCurCode"
                else -> "0"
            }
            items += DashActivityItem(
                id = "r_${r.id}",
                categoryKey = "register",
                category = if (isEnglish) "Register" else "رجسٹر",
                categoryColor = slateAccent,
                categoryBg = slateSoftBg,
                title = titleText,
                subtitle = listOf(r.branch, UrduUtils.formatDisplayDate(r.entryDate)).filter { it.isNotBlank() }.joinToString(" · "),
                amountText = amtDisplay,
                amountColor = emeraldPrimary,
                sortDate = r.entryDate,
                sortTime = "11:00",
                sortPos = r.position,
                onClick = {
                    viewModel.setRegisterDate(r.entryDate)
                    viewModel.selectTab(MainTab.REGISTER)
                }
            )
        }

        items.sortedWith(
            compareByDescending<DashActivityItem> { it.sortDate }
                .thenByDescending { it.sortTime }
                .thenByDescending { it.sortPos }
        )
    }
    val recentActivity = remember(allRecentActivity, activityFilter) {
        val filtered = if (activityFilter == "all") allRecentActivity
        else allRecentActivity.filter { it.categoryKey == activityFilter }
        filtered.take(8)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. MASTER FINANCIAL HERO CARD (Restored Emerald Gradient Hero)
        item {
            val isBanam = singleCurrencyNet > 0.005
            val isJama = singleCurrencyNet < -0.005
            val posLabel = when {
                isBanam -> tr("بنام (لینا ہے)", "Banam (Receivable)")
                isJama -> tr("جمع (دینا ہے)", "Jama (Payable)")
                else -> tr("برابر", "Settled")
            }
            val posAmountColor = when {
                isJama -> Color(0xFF86EFAC)   // Crisp light emerald green on hero (Jama, no minus sign)
                isBanam -> Color(0xFFFCA5A5)  // Crisp light red on hero (Banam)
                else -> Color.White
            }

            HeroGradientCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = HisaabGold,
                                modifier = Modifier.size(13.dp)
                            )
                            LtrText(
                                text = todayDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = posLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = posAmountColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Primary Financial Hierarchy: Net Khata Position (No '-' sign; Green for Jama, Red for Banam)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("خالص کھاتہ بیلنس", "Net Khata Position"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    AutoSizeLtrText(
                        text = netKhataText,
                        maxFontSize = 28.sp,
                        minFontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = posAmountColor
                    )
                }

                // 3 Glass Metric Tiles
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroMetricTile(
                        label = tr("کل بنام", "Total Banam"),
                        value = totalReceivableText,
                        modifier = Modifier.weight(1f),
                        valueColor = Color(0xFFFCA5A5)
                    )
                    HeroMetricTile(
                        label = tr("کل جمع", "Total Jama"),
                        value = totalPayableText,
                        modifier = Modifier.weight(1f),
                        valueColor = Color(0xFF86EFAC)
                    )
                    HeroMetricTile(
                        label = tr("آج کیش", "Today Cash"),
                        value = UrduUtils.formatAmount(todayClosingCash),
                        modifier = Modifier.weight(1f),
                        valueColor = HisaabGold
                    )
                }
            }
        }

        // 2. ENHANCED QUICK ACTIONS ROW (4 Premium Tactile Fintech Cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.People,
                    label = tr("کھاتہ", "Khata"),
                    gradTop = Color(0xFF10B981),
                    gradBottom = Color(0xFF047857),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.openKhata(null)
                        viewModel.setKhataFilterTab(KhataFilterTab.ALL)
                        viewModel.selectTab(MainTab.KHATA)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.AccountBalanceWallet,
                    label = tr("روزنامچہ", "Roznamcha"),
                    gradTop = Color(0xFF0D9488),
                    gradBottom = Color(0xFF0F766E),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.setJournalDate(today)
                        viewModel.selectTab(MainTab.JOURNAL)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.Book,
                    label = tr("رجسٹر", "Register"),
                    gradTop = Color(0xFF059669),
                    gradBottom = Color(0xFF065F46),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.setRegisterDate(today)
                        viewModel.selectTab(MainTab.REGISTER)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.Schedule,
                    label = tr("30+ دن", "Overdue"),
                    badgeCount = overdueAccounts.size,
                    gradTop = if (overdueAccounts.isNotEmpty()) Color(0xFFEF4444) else Color(0xFF10B981),
                    gradBottom = if (overdueAccounts.isNotEmpty()) Color(0xFFB91C1C) else Color(0xFF047857),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.openKhata(null)
                        viewModel.setKhataFilterTab(KhataFilterTab.OVERDUE)
                        viewModel.selectTab(MainTab.KHATA)
                    }
                )
            }
        }

        // 3. TODAY'S BUSINESS SNAPSHOT (2x2 Unified Fintech Grid)
        item {
            SectionHeader(title = tr("آج کا کاروباری خلاصہ", "Today's Snapshot"))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Card A: Today's Register
                    BentoSnapshotCard(
                        icon = Icons.Default.Book,
                        iconTint = emeraldPrimary,
                        iconBg = emeraldSoftBg,
                        title = tr("آج کا رجسٹر", "Today's Register"),
                        primaryValue = "${todayRegisterEntries.size} ${tr("آرڈرز", "Orders")}",
                        subtitle1 = "AED: ${UrduUtils.formatAmount(todayRegAed)}",
                        subtitle2 = if (todayRegAfn > 0.005) {
                            "PKR: ${UrduUtils.formatAmount(todayRegPkr)} · AFN: ${UrduUtils.formatAmount(todayRegAfn)}"
                        } else {
                            "PKR: ${UrduUtils.formatAmount(todayRegPkr)}"
                        },
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.setRegisterDate(today)
                            viewModel.selectTab(MainTab.REGISTER)
                        }
                    )
                    // Card B: Today's Journal
                    val journalStatus = when {
                        todayCashDiff == null -> tr("کیش اندراج باقی", "Cash not counted")
                        abs(todayCashDiff) < 0.01 -> tr("کیش برابر ہے", "Cash Matched ✓")
                        else -> "${tr("فرق:", "Diff:")} ${UrduUtils.formatAmount(todayCashDiff)}"
                    }
                    BentoSnapshotCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        iconTint = emeraldPrimary,
                        iconBg = emeraldSoftBg,
                        title = tr("آج کا روزنامچہ", "Today's Roznamcha"),
                        primaryValue = "${todayJournalEntries.size} ${tr("اندراجات", "Entries")}",
                        subtitle1 = "${tr("جمع:", "Credit:")} ${UrduUtils.formatAmount(todayJournalCredit)}",
                        subtitle2 = journalStatus,
                        subtitle2Color = when {
                            todayCashDiff != null && abs(todayCashDiff) < 0.01 -> successGreen
                            todayCashDiff != null -> dangerRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.setJournalDate(today)
                            viewModel.selectTab(MainTab.JOURNAL)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Card C: Customer Accounts
                    BentoSnapshotCard(
                        icon = Icons.Default.People,
                        iconTint = emeraldPrimary,
                        iconBg = emeraldSoftBg,
                        title = tr("کسٹمر کھاتے", "Customer Accounts"),
                        primaryValue = "${state.khataAccounts.size} ${tr("کھاتے", "Total")}",
                        subtitle1 = "${tr("وصول:", "Recv:")} $receivableCount · ${tr("ادا:", "Pay:")} $payableCount",
                        subtitle2 = "${state.khataEntries.size} ${tr("کل اندراجات", "total entries")}",
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.openKhata(null)
                            viewModel.setKhataFilterTab(KhataFilterTab.ALL)
                            viewModel.selectTab(MainTab.KHATA)
                        }
                    )
                    // Card D: 30+ Days Overdue Alert
                    val hasOverdue = overdueAccounts.isNotEmpty()
                    BentoSnapshotCard(
                        icon = if (hasOverdue) Icons.Default.Warning else Icons.Default.CheckCircle,
                        iconTint = if (hasOverdue) dangerRed else successGreen,
                        iconBg = if (hasOverdue) dangerSoftBg else successSoftBg,
                        title = tr("30+ دن بقایا", "30+ Days Overdue"),
                        primaryValue = if (hasOverdue) "${overdueAccounts.size} ${tr("کھاتے", "Accounts")}" else tr("سب کلیئر", "All Clear"),
                        primaryColor = if (hasOverdue) dangerRed else successGreen,
                        subtitle1 = if (hasOverdue) overdueTotalText else tr("کوئی پرانا بقایا نہیں", "No overdue balances"),
                        subtitle2 = if (hasOverdue) tr("جائزہ لیں →", "Tap to review →") else tr("بہترین ریکارڈ", "Healthy ledger"),
                        borderColor = if (hasOverdue) dangerRed.copy(alpha = 0.30f) else null,
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.openKhata(null)
                            viewModel.setKhataFilterTab(KhataFilterTab.OVERDUE)
                            viewModel.selectTab(MainTab.KHATA)
                        }
                    )
                }
            }
        }

        // 4. 7-DAY CASHFLOW CHART
        item {
            SectionHeader(
                title = tr("7 دن کا لین دین", "7-Day Cashflow"),
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("journal" to tr("روزنامچہ", "Roznamcha"), "khata" to tr("کھاتہ", "Khata")).forEach { (key, lbl) ->
                                val sel = chartSource == key
                                Surface(
                                    onClick = { chartSource = key },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sel) Color(0xFF08745D) else Color.Transparent
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
        item {
            SevenDayCashflowCard(
                days = chartData,
                todayIso = today,
                isDark = isDark,
                jamaColor = successGreen,
                banamColor = dangerRed,
                emeraldSoftBg = emeraldSoftBg,
                emeraldPrimary = emeraldPrimary,
                onOpenDay = { iso ->
                    if (chartSource == "journal") {
                        viewModel.setJournalDate(iso)
                        viewModel.selectTab(MainTab.JOURNAL)
                    } else {
                        viewModel.openKhata(null)
                        viewModel.selectTab(MainTab.KHATA)
                    }
                }
            )
        }

        // 5. TOP CUSTOMERS PRIORITY LIST (Consistent Semantic Colors + Avatar + Currency + Share Bar)
        if (topCustomers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = tr("نمایاں کسٹمرز", "Top Customers"),
                    count = topCustomers.size,
                    trailing = {
                        Text(
                            text = tr("سب دیکھیں", "View All"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = emeraldPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.openKhata(null)
                                    val targetTab = if (khataSummaries.any { it.netBalance > 0.005 }) {
                                        KhataFilterTab.RECEIVABLES
                                    } else {
                                        KhataFilterTab.ALL
                                    }
                                    viewModel.setKhataFilterTab(targetTab)
                                    viewModel.selectTab(MainTab.KHATA)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                )
            }
            item {
                val maxTopAbs = remember(topCustomers) {
                    max(1.0, topCustomers.maxOfOrNull { abs(it.netBalance) } ?: 1.0)
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        topCustomers.forEachIndexed { idx, summary ->
                            // Consistent with Hero Card & KhataScreen: Receivable (Banam) = Red, Payable (Jama) = Green
                            val isRecv = summary.netBalance > 0.005
                            val fg = if (isRecv) dangerRed else successGreen
                            val bg = if (isRecv) dangerSoftBg else successSoftBg
                            val tagLabel = if (isRecv) tr("بنام", "Dr") else tr("جمع", "Cr")
                            val shareFraction = (abs(summary.netBalance) / maxTopAbs).toFloat().coerceIn(0.06f, 1f)
                            val initials = remember(summary.account.name) { customerInitials(summary.account.name) }

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.openKhata(summary.account.id)
                                            viewModel.selectTab(MainTab.KHATA)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Customer Initials Avatar
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(emeraldSoftBg)
                                            .border(1.dp, emeraldPrimary.copy(alpha = 0.25f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initials,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = emeraldPrimary,
                                            maxLines = 1
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = summary.account.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 15.sp,
                                                textDirection = TextDirection.Content
                                            ),
                                            textAlign = TextAlign.Left,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (summary.account.code.isNotBlank()) {
                                                Text(
                                                    text = "#${summary.account.code}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.5.sp,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (summary.isOverdue30Days) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = dangerSoftBg
                                                ) {
                                                    Text(
                                                        text = tr("30+ دن بقایا", "Overdue 30+d"),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = dangerRed,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Subtle Balance Share Progress Bar
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.5.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(shareFraction)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(50))
                                                    .background(fg.copy(alpha = 0.72f))
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                LtrText(
                                                    text = UrduUtils.formatAmount(abs(summary.netBalance)),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = fg
                                                )
                                                Text(
                                                    text = tagLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = fg.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (idx < topCustomers.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. RECENT ACTIVITY TIMELINE (Filter Chips + Tabular Numbers)
        if (allRecentActivity.isNotEmpty()) {
            item {
                SectionHeader(
                    title = tr("حالیہ سرگرمیاں", "Recent Activity"),
                    count = recentActivity.size
                )
            }
            item {
                val filterChips = listOf(
                    "all" to tr("سب", "All"),
                    "khata" to tr("کھاتہ", "Khata"),
                    "journal" to tr("روزنامچہ", "Roznamcha"),
                    "register" to tr("رجسٹر", "Register")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    filterChips.forEach { (key, label) ->
                        val selected = activityFilter == key
                        Surface(
                            onClick = { activityFilter = key },
                            shape = RoundedCornerShape(50),
                            color = if (selected) emeraldPrimary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) emeraldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    if (recentActivity.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("اس قسم میں کوئی حالیہ سرگرمی نہیں", "No recent activity in this category"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            recentActivity.forEachIndexed { idx, act ->
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = act.onClick)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = act.categoryBg
                                                ) {
                                                    Text(
                                                        text = act.category,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = act.categoryColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Text(
                                                    text = act.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        textDirection = TextDirection.Content
                                                    ),
                                                    textAlign = TextAlign.Start,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Text(
                                                text = act.subtitle,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        LtrText(
                                            text = act.amountText,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = act.amountColor
                                        )
                                    }
                                }
                                if (idx < recentActivity.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashOverviewMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, valueColor.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AutoSizeLtrText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                minFontSize = 10.sp
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    gradTop: Color,
    gradBottom: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val iconBrush = remember(gradTop, gradBottom) {
        Brush.linearGradient(listOf(gradTop, gradBottom))
    }
    val medallionShape = remember { RoundedCornerShape(13.dp) }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, gradBottom.copy(alpha = if (isDark) 0.35f else 0.22f)),
        shadowElevation = if (isDark) 0.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 11.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = medallionShape,
                    color = Color.Transparent,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(iconBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFDC2626),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 6.dp)
                ) {
                    LtrText(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoSnapshotCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    primaryValue: String,
    subtitle1: String,
    subtitle2: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    primaryColor: Color? = null,
    subtitle2Color: Color? = null,
    borderColor: Color? = null,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = primaryColor ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subtitle1,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle2,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = subtitle2Color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SevenDayCashflowCard(
    days: List<DashChartDay>,
    todayIso: String,
    isDark: Boolean,
    jamaColor: Color,
    banamColor: Color,
    emeraldSoftBg: Color,
    emeraldPrimary: Color,
    onOpenDay: (String) -> Unit
) {
    val totalCredit = remember(days) { days.sumOf { it.credit } }
    val totalDebit = remember(days) { days.sumOf { it.debit } }
    val hasAnyData = totalCredit > 0.005 || totalDebit > 0.005
    val maxVal = remember(days) {
        max(1.0, days.maxOfOrNull { max(it.debit, it.credit) } ?: 1.0)
    }
    var selectedDayIso by remember(days) { mutableStateOf<String?>(null) }
    val selectedDay = remember(days, selectedDayIso) { days.find { it.iso == selectedDayIso } }

    val jamaBrush = remember(jamaColor) {
        Brush.verticalGradient(listOf(jamaColor, jamaColor.copy(alpha = 0.72f)))
    }
    val banamBrush = remember(banamColor) {
        Brush.verticalGradient(listOf(banamColor, banamColor.copy(alpha = 0.72f)))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        if (!hasAnyData) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(emeraldSoftBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = emeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("پچھلے 7 دنوں میں کوئی لین دین نہیں", "No cashflow activity in the last 7 days"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = tr("اندراج شامل کرنے پر یہاں 7 دن کا گراف نظر آئے گا", "Transactions will appear here automatically"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Card
        }

        val activeCredit = selectedDay?.credit ?: totalCredit
        val activeDebit = selectedDay?.debit ?: totalDebit
        val activeNet = activeCredit - activeDebit
        val netIsPos = activeNet >= -0.005

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Legend + 7-day totals + Net Cashflow pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(jamaColor)
                        )
                        Text(
                            text = "${tr("جمع:", "Jama:")} ${UrduUtils.formatAmount(activeCredit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = jamaColor
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(banamColor)
                        )
                        Text(
                            text = "${tr("بنام:", "Banam:")} ${UrduUtils.formatAmount(activeDebit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = banamColor
                        )
                    }
                }

                // 7-Day / Selected-Day Net Cashflow Badge
                val netColor = if (abs(activeNet) < 0.005) MaterialTheme.colorScheme.onSurfaceVariant
                else if (netIsPos) jamaColor else banamColor
                val netBg = if (abs(activeNet) < 0.005) MaterialTheme.colorScheme.surfaceVariant
                else if (netIsPos) jamaColor.copy(alpha = 0.14f) else banamColor.copy(alpha = 0.14f)
                val netSign = when {
                    activeNet > 0.005 -> "+"
                    activeNet < -0.005 -> "−"
                    else -> ""
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = netBg
                ) {
                    LtrText(
                        text = "Net: $netSign${UrduUtils.formatAmount(abs(activeNet))}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = netColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Scaled Animated Gradient Bars with Today Highlight & Tap-to-Inspect
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(106.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        days.forEach { day ->
                            val isSelected = selectedDayIso == day.iso
                            val isToday = day.iso == todayIso
                            val targetCreditFrac = if (day.credit > 0.005) max(0.07f, (day.credit / maxVal).toFloat().coerceIn(0f, 1f)) else 0.025f
                            val targetDebitFrac = if (day.debit > 0.005) max(0.07f, (day.debit / maxVal).toFloat().coerceIn(0f, 1f)) else 0.025f
                            val animCredit by animateFloatAsState(
                                targetValue = targetCreditFrac,
                                animationSpec = tween(durationMillis = 360),
                                label = "bar_credit_${day.iso}"
                            )
                            val animDebit by animateFloatAsState(
                                targetValue = targetDebitFrac,
                                animationSpec = tween(durationMillis = 360),
                                label = "bar_debit_${day.iso}"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> emeraldSoftBg.copy(alpha = 0.72f)
                                            isToday -> emeraldSoftBg.copy(alpha = 0.30f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isSelected || isToday) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = emeraldPrimary.copy(alpha = if (isSelected) 0.55f else 0.25f),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        } else Modifier
                                    )
                                    .clickable {
                                        selectedDayIso = if (isSelected) null else day.iso
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(98.dp)
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(11.dp)
                                            .fillMaxHeight(animCredit)
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .then(
                                                if (day.credit > 0.005) Modifier.background(jamaBrush)
                                                else Modifier.background(MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                                            )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(11.dp)
                                            .fillMaxHeight(animDebit)
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .then(
                                                if (day.debit > 0.005) Modifier.background(banamBrush)
                                                else Modifier.background(MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                                            )
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = if (isToday) tr("آج", "Today") else day.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected || isToday) emeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Selected-Day Inspection Strip + 1-Tap "Open Day"
            if (selectedDay != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = emeraldSoftBg.copy(alpha = if (isDark) 0.55f else 0.70f),
                    border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            LtrText(
                                text = UrduUtils.formatDisplayDate(selectedDay.iso),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = emeraldPrimary
                            )
                            Text(
                                text = "${tr("جمع", "Jama")} ${UrduUtils.formatAmount(selectedDay.credit)} · ${tr("بنام", "Banam")} ${UrduUtils.formatAmount(selectedDay.debit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            onClick = { onOpenDay(selectedDay.iso) },
                            shape = RoundedCornerShape(8.dp),
                            color = emeraldPrimary
                        ) {
                            Text(
                                text = tr("کھولیں →", "Open →"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
