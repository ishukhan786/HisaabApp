package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    val category: String,
    val categoryColor: Color,
    val categoryBg: Color,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val amountColor: Color,
    val sortKey: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    state: HisaabState,
    viewModel: HisaabViewModel
) {
    val today = remember { UrduUtils.todayIso() }
    val todayDisplay = remember(today) { UrduUtils.formatDisplayDate(today) }
    val isEnglish = LocalIsEnglish.current
    val usePakistaniCommas = LocalUsePakistaniCommas.current

    // 1. Khata summaries (memoized for zero-lag scrolling)
    val khataSummaries = remember(state.khataAccounts, state.khataEntries, today) {
        val grouped = state.khataEntries.groupBy { it.khataId }
        state.khataAccounts.map { acc ->
            val rows = grouped[acc.id].orEmpty()
            val d = rows.sumOf { UrduUtils.parseAmount(it.debit) }
            val c = rows.sumOf { UrduUtils.parseAmount(it.credit) }
            val net = d - c
            val lastDate = rows.maxOfOrNull { it.date }
            val overdue = net > 0.005 && lastDate != null && UrduUtils.daysBetween(lastDate, today) >= 30
            DashKhataSummary(acc, net, overdue)
        }
    }

    // Per-currency Khata totals using MonetaryAmount (NEVER mix PKR and AED!)
    val receivableByCurrency = remember(khataSummaries) {
        UrduUtils.sumByCurrency(
            khataSummaries.filter { it.netBalance > 0.005 }.map {
                MonetaryAmount(BigDecimal.valueOf(it.netBalance), it.account.currency)
            }
        )
    }
    val payableByCurrency = remember(khataSummaries) {
        UrduUtils.sumByCurrency(
            khataSummaries.filter { it.netBalance < -0.005 }.map {
                MonetaryAmount(BigDecimal.valueOf(abs(it.netBalance)), it.account.currency)
            }
        )
    }
    val netByCurrency = remember(khataSummaries) {
        UrduUtils.sumByCurrency(
            khataSummaries.map {
                MonetaryAmount(BigDecimal.valueOf(it.netBalance), it.account.currency)
            }
        )
    }
    val totalReceivableText = remember(receivableByCurrency, usePakistaniCommas) {
        UrduUtils.formatCurrencyTotals(receivableByCurrency, useAbs = true)
    }
    val totalPayableText = remember(payableByCurrency, usePakistaniCommas) {
        UrduUtils.formatCurrencyTotals(payableByCurrency, useAbs = true)
    }
    val netKhataText = remember(netByCurrency, usePakistaniCommas) {
        UrduUtils.formatCurrencyTotals(netByCurrency, useAbs = false)
    }
    val overdueAccounts = remember(khataSummaries) { khataSummaries.filter { it.isOverdue30Days } }
    val overdueByCurrency = remember(overdueAccounts) {
        UrduUtils.sumByCurrency(
            overdueAccounts.map { MonetaryAmount(BigDecimal.valueOf(it.netBalance), it.account.currency) }
        )
    }
    val overdueTotalText = remember(overdueByCurrency, usePakistaniCommas) {
        UrduUtils.formatCurrencyTotals(overdueByCurrency, useAbs = true)
    }
    val singleCurrencyNet = if (netByCurrency.size == 1) netByCurrency.values.first().amount.toDouble() else 0.0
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
        last7Days.map { (iso, lbl) ->
            if (chartSource == "journal") {
                val rows = state.journalEntries.filter { it.date == iso }
                DashChartDay(
                    iso = iso,
                    label = lbl,
                    debit = rows.sumOf { UrduUtils.parseAmount(it.debit) },
                    credit = rows.sumOf { UrduUtils.parseAmount(it.credit) }
                )
            } else {
                val rows = state.khataEntries.filter { it.date == iso }
                DashChartDay(
                    iso = iso,
                    label = lbl,
                    debit = rows.sumOf { UrduUtils.parseAmount(it.debit) },
                    credit = rows.sumOf { UrduUtils.parseAmount(it.credit) }
                )
            }
        }
    }

    // 5. Top Receivables (up to 5)
    val topCustomers = remember(khataSummaries) {
        val recs = khataSummaries.filter { it.netBalance > 0.005 }.sortedByDescending { it.netBalance }
        if (recs.isNotEmpty()) recs.take(5)
        else khataSummaries.filter { abs(it.netBalance) > 0.005 }.sortedByDescending { abs(it.netBalance) }.take(5)
    }

    // 6. Recent Activity (last 6 across Khata, Journal, Register)
    val recentActivity = remember(state.khataEntries, state.khataAccounts, state.journalEntries, state.registerEntries, isEnglish, usePakistaniCommas) {
        val accMap = state.khataAccounts.associateBy { it.id }
        val items = mutableListOf<DashActivityItem>()

        // Sort by date/time descending FIRST, then take top 10 from each source
        state.khataEntries
            .sortedByDescending { "${it.date}_${UrduUtils.normalizeTime24(it.time).ifBlank { "00:00" }}_${it.position.toString().padStart(6, '0')}" }
            .take(10)
            .forEach { e ->
            val acc = accMap[e.khataId]
            val d = UrduUtils.parseAmount(e.debit)
            val c = UrduUtils.parseAmount(e.credit)
            val isDebit = d >= c
            val amt = if (isDebit) d else c
            items += DashActivityItem(
                id = "k_${e.id}",
                category = if (isEnglish) "Khata" else "کھاتہ",
                categoryColor = Color(0xFF047857),
                categoryBg = Color(0xFFD1FAE5),
                title = acc?.name ?: e.detail.ifBlank { if (isEnglish) "Khata Entry" else "کھاتہ اندراج" },
                subtitle = listOf(e.detail, UrduUtils.formatDisplayDateTime(e.date, e.time)).filter { it.isNotBlank() }.joinToString(" · "),
                amountText = "${if (isDebit) "−" else "+"}${UrduUtils.formatAmount(amt)}",
                amountColor = if (isDebit) HisaabDebitRed else HisaabCreditGreen,
                sortKey = "${e.date}_${e.time.ifBlank { "00:00" }}_${e.position.toString().padStart(6, '0')}",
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

        state.journalEntries
            .sortedByDescending { "${it.date}_${it.position.toString().padStart(6, '0')}" }
            .take(10)
            .forEach { j ->
            val d = UrduUtils.parseAmount(j.debit)
            val c = UrduUtils.parseAmount(j.credit)
            val isDebit = d >= c
            val amt = if (isDebit) d else c
            items += DashActivityItem(
                id = "j_${j.id}",
                category = if (isEnglish) "Journal" else "روزنامچہ",
                categoryColor = Color(0xFFB45309),
                categoryBg = Color(0xFFFEF3C7),
                title = j.detail.ifBlank { if (isEnglish) "Journal Entry" else "روزنامچہ اندراج" },
                subtitle = UrduUtils.formatDisplayDate(j.date),
                amountText = "${if (isDebit) "−" else "+"}${UrduUtils.formatAmount(amt)}",
                amountColor = if (isDebit) HisaabDebitRed else HisaabCreditGreen,
                sortKey = "${j.date}_12:00_${j.position.toString().padStart(6, '0')}",
                onClick = {
                    viewModel.setJournalDate(j.date)
                    viewModel.selectTab(MainTab.JOURNAL)
                }
            )
        }

        state.registerEntries
            .sortedByDescending { "${it.entryDate}_${it.position.toString().padStart(6, '0')}" }
            .take(10)
            .forEach { r ->
            val titleText = listOf(r.sender, r.receiver).filter { it.isNotBlank() }.joinToString(" → ")
                .ifBlank { r.branch.ifBlank { if (isEnglish) "Register Order" else "رجسٹر آرڈر" } }
            val aedVal = UrduUtils.parseAmount(r.aed)
            val pkrVal = UrduUtils.parseAmount(r.pkr)
            val amtDisplay = when {
                aedVal > 0.005 -> "${UrduUtils.formatAmount(aedVal)} AED"
                pkrVal > 0.005 -> "${UrduUtils.formatAmount(pkrVal)} PKR"
                else -> "0"
            }
            items += DashActivityItem(
                id = "r_${r.id}",
                category = if (isEnglish) "Register" else "رجسٹر",
                categoryColor = Color(0xFF1D4ED8),
                categoryBg = Color(0xFFDBEAFE),
                title = titleText,
                subtitle = listOf(r.branch, UrduUtils.formatDisplayDate(r.entryDate)).filter { it.isNotBlank() }.joinToString(" · "),
                amountText = amtDisplay,
                amountColor = Color(0xFF1D4ED8),
                sortKey = "${r.entryDate}_11:00_${r.position.toString().padStart(6, '0')}",
                onClick = {
                    viewModel.setRegisterDate(r.entryDate)
                    viewModel.selectTab(MainTab.REGISTER)
                }
            )
        }

        items.sortedByDescending { it.sortKey }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. MASTER FINANCIAL HERO CARD
        item {
            HeroGradientCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
                    }
                }

                // Big Net Position Headline
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr("خالص کھاتہ بیلنس", "Net Khata Position"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        val posLabel = when {
                            netByCurrency.size > 1 -> tr("کرنسی وار", "By Currency")
                            singleCurrencyNet > 0.005 -> tr("لینا ہے", "Receivable")
                            singleCurrencyNet < -0.005 -> tr("دینا ہے", "Payable")
                            else -> tr("برابر", "Settled")
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = posLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = HisaabGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    AutoSizeLtrText(
                        text = netKhataText,
                        maxFontSize = 26.sp,
                        minFontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                // 3 Glass Metric Tiles
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroMetricTile(
                        label = tr("لینا ہے", "Receivable"),
                        value = totalReceivableText,
                        modifier = Modifier.weight(1f),
                        valueColor = Color(0xFFFCA5A5)
                    )
                    HeroMetricTile(
                        label = tr("دینا ہے", "Payable"),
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

        // 2. QUICK ACTIONS ROW (4 Tactile 1-Tap Buttons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.People,
                    label = tr("کھاتہ", "Khata"),
                    accentTop = Color(0xFF10B981),
                    accentBottom = Color(0xFF047857),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.openKhata(null)
                        viewModel.setKhataFilterTab(KhataFilterTab.ALL)
                        viewModel.selectTab(MainTab.KHATA)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.AccountBalanceWallet,
                    label = tr("روزنامچہ", "Journal"),
                    accentTop = Color(0xFFF59E0B),
                    accentBottom = Color(0xFFD97706),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.setJournalDate(today)
                        viewModel.selectTab(MainTab.JOURNAL)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.Book,
                    label = tr("رجسٹر", "Register"),
                    accentTop = Color(0xFF3B82F6),
                    accentBottom = Color(0xFF1D4ED8),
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
                    accentTop = Color(0xFFEF4444),
                    accentBottom = Color(0xFFB91C1C),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.openKhata(null)
                        viewModel.setKhataFilterTab(KhataFilterTab.OVERDUE)
                        viewModel.selectTab(MainTab.KHATA)
                    }
                )
            }
        }

        // 3. TODAY'S BUSINESS SNAPSHOT (2x2 Bento Grid)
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
                        iconTint = Color(0xFF2563EB),
                        iconBg = Color(0xFFDBEAFE),
                        title = tr("آج کا رجسٹر", "Today's Register"),
                        primaryValue = "${todayRegisterEntries.size} ${tr("آرڈرز", "Orders")}",
                        subtitle1 = "AED: ${UrduUtils.formatAmount(todayRegAed)}",
                        subtitle2 = if (todayRegAfn > 0.005) {
                            "PKR: ${UrduUtils.formatAmount(todayRegPkr)} · AFN: ${UrduUtils.formatAmount(todayRegAfn)}"
                        } else {
                            "PKR: ${UrduUtils.formatAmount(todayRegPkr)}"
                        },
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
                        iconTint = Color(0xFFD97706),
                        iconBg = Color(0xFFFEF3C7),
                        title = tr("آج کا روزنامچہ", "Today's Journal"),
                        primaryValue = "${todayJournalEntries.size} ${tr("اندراجات", "Entries")}",
                        subtitle1 = "${tr("جمع:", "Cr:")} ${UrduUtils.formatAmount(todayJournalCredit)}",
                        subtitle2 = journalStatus,
                        subtitle2Color = when {
                            todayCashDiff != null && abs(todayCashDiff) < 0.01 -> HisaabCreditGreen
                            todayCashDiff != null -> HisaabDebitRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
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
                        iconTint = Color(0xFF059669),
                        iconBg = Color(0xFFD1FAE5),
                        title = tr("کسٹمر کھاتے", "Customer Accounts"),
                        primaryValue = "${state.khataAccounts.size} ${tr("کھاتے", "Total")}",
                        subtitle1 = "${tr("لینا:", "Recv:")} $receivableCount  ·  ${tr("دینا:", "Pay:")} $payableCount",
                        subtitle2 = "${state.khataEntries.size} ${tr("کل اندراجات", "total entries")}",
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
                        iconTint = if (hasOverdue) HisaabDebitRed else HisaabCreditGreen,
                        iconBg = if (hasOverdue) HisaabDebitRedBg else HisaabCreditGreenBg,
                        title = tr("30+ دن بقایا", "30+ Days Overdue"),
                        primaryValue = if (hasOverdue) "${overdueAccounts.size} ${tr("کھاتے", "Accounts")}" else tr("سب کلیئر", "All Clear"),
                        primaryColor = if (hasOverdue) HisaabDebitRed else HisaabCreditGreen,
                        subtitle1 = if (hasOverdue) overdueTotalText else tr("کوئی پرانا بقایا نہیں", "No overdue balances"),
                        subtitle2 = if (hasOverdue) tr("دیکھنے کے لیے کلک کریں", "Tap to review") else tr("بہترین ریکارڈ", "Healthy ledger"),
                        borderColor = if (hasOverdue) HisaabDebitRed.copy(alpha = 0.35f) else null,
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
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("journal" to tr("روزنامچہ", "Journal"), "khata" to tr("کھاتہ", "Khata")).forEach { (key, lbl) ->
                                val sel = chartSource == key
                                Surface(
                                    onClick = { chartSource = key },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
        item {
            SevenDayCashflowCard(days = chartData)
        }

        // 5. TOP RECEIVABLES / ATTENTION NEEDED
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
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.openKhata(null)
                                    viewModel.setKhataFilterTab(KhataFilterTab.RECEIVABLES)
                                    viewModel.selectTab(MainTab.KHATA)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        topCustomers.forEachIndexed { idx, summary ->
                            val isRecv = summary.netBalance > 0.005
                            val fg = if (isRecv) HisaabDebitRed else HisaabCreditGreen
                            val bg = if (isRecv) HisaabDebitRedBg else HisaabCreditGreenBg
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.openKhata(summary.account.id)
                                            viewModel.selectTab(MainTab.KHATA)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = summary.account.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                textDirection = TextDirection.Content
                                            ),
                                            textAlign = TextAlign.Left,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (summary.isOverdue30Days) {
                                            Text(
                                                text = tr("30+ دن سے بقایا", "Overdue 30+ days"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HisaabDebitRed
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                                            LtrText(
                                                text = UrduUtils.formatAmount(abs(summary.netBalance)),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = fg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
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
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. RECENT ACTIVITY FEED
        if (recentActivity.isNotEmpty()) {
            item {
                SectionHeader(
                    title = tr("حالیہ سرگرمیاں", "Recent Activity"),
                    count = recentActivity.size
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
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
                                                    style = MaterialTheme.typography.labelSmall,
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
                                                textAlign = TextAlign.Left,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Text(
                                            text = act.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    LtrText(
                                        text = act.amountText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = act.amountColor
                                    )
                                }
                            }
                            if (idx < recentActivity.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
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

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accentTop: Color,
    accentBottom: Color,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val grad = remember(accentTop, accentBottom) {
        Brush.linearGradient(listOf(accentTop, accentBottom))
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        shadowElevation = 1.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 11.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(grad),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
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
                    color = HisaabDebitRed,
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
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                        modifier = Modifier.size(17.dp)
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
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
private fun SevenDayCashflowCard(days: List<DashChartDay>) {
    val maxVal = remember(days) {
        max(1.0, days.maxOfOrNull { max(it.debit, it.credit) } ?: 1.0)
    }
    val totalCredit = remember(days) { days.sumOf { it.credit } }
    val totalDebit = remember(days) { days.sumOf { it.debit } }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Legend + 7-day totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(HisaabCreditGreen)
                        )
                        Text(
                            text = "${tr("جمع:", "Jama:")} ${UrduUtils.formatAmount(totalCredit)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HisaabCreditGreen
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(HisaabDebitRed)
                        )
                        Text(
                            text = "${tr("بنام:", "Banam:")} ${UrduUtils.formatAmount(totalDebit)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HisaabDebitRed
                        )
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Bars
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    days.forEach { day ->
                        val creditFrac = (day.credit / maxVal).toFloat().coerceIn(0f, 1f)
                        val debitFrac = (day.debit / maxVal).toFloat().coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(9.dp)
                                        .fillMaxHeight(if (creditFrac > 0f) max(0.07f, creditFrac) else 0.04f)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (day.credit > 0.0) HisaabCreditGreen
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .width(9.dp)
                                        .fillMaxHeight(if (debitFrac > 0f) max(0.07f, debitFrac) else 0.04f)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (day.debit > 0.0) HisaabDebitRed
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                        )
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = day.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
