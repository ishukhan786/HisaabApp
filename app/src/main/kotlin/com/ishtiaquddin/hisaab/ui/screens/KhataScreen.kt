package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.HisaabRepository
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataAccountTrashItem
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.KhataTrashItem
import com.ishtiaquddin.hisaab.data.sortedChronologically
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.KhataFilterTab
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish
import com.ishtiaquddin.hisaab.ui.UiFilters
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.AutoSizeLtrText
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.HisaabDatePickerDialog
import com.ishtiaquddin.hisaab.ui.components.HisaabSearchBar
import com.ishtiaquddin.hisaab.ui.components.HisaabTimePickerDialog
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.MetricChip
import com.ishtiaquddin.hisaab.ui.components.PrintPreviewDialog
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.components.sharePlainText
import com.ishtiaquddin.hisaab.ui.theme.HisaabAmber
import com.ishtiaquddin.hisaab.ui.theme.HisaabAmberBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreen
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreenBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRed
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRedBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabGold
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class KhataSummary(
    val account: KhataAccount,
    val totalDebit: Double,
    val totalCredit: Double,
    val netBalance: Double, // positive = قابلِ وصول (لینا ہے), negative = واجب الادا (دینا ہے)
    val isOverdue30Days: Boolean
)

@Composable
fun KhataScreen(
    state: HisaabState,
    filters: UiFilters,
    viewModel: HisaabViewModel
) {
    val selectedAccount = remember(state.khataAccounts, filters.selectedKhataId) {
        state.khataAccounts.find { it.id == filters.selectedKhataId }
    }

    if (selectedAccount != null) {
        val accountEntries = remember(state.khataEntries, selectedAccount.id) {
            state.khataEntries
                .filter { it.khataId == selectedAccount.id }
                .sortedChronologically()
        }
        val accountTrash = remember(state.khataTrash, selectedAccount.id) {
            state.khataTrash.filter { it.khataId == selectedAccount.id }
        }
        KhataDetailView(
            account = selectedAccount,
            entries = accountEntries,
            trashItems = accountTrash,
            onBack = { viewModel.openKhata(null) },
            viewModel = viewModel
        )
    } else {
        KhataDirectoryView(
            state = state,
            filters = filters,
            viewModel = viewModel
        )
    }
}

@Composable
private fun KhataDirectoryView(
    state: HisaabState,
    filters: UiFilters,
    viewModel: HisaabViewModel
) {
    val context = LocalContext.current
    val today = remember { UrduUtils.todayIso() }
    var showAllTrashSheet by remember { mutableStateOf(false) }
    var showAllKhataReport by remember { mutableStateOf(false) }
    val summaries = remember(state.khataAccounts, state.khataEntries) {
        val grouped = state.khataEntries.groupBy { it.khataId }
        state.khataAccounts.map { acc ->
            val rows = grouped[acc.id].orEmpty()
            val d = rows.sumOf { UrduUtils.parseAmount(it.debit) }
            val c = rows.sumOf { UrduUtils.parseAmount(it.credit) }
            val net = d - c
            val lastDate = rows.maxOfOrNull { it.date }
            val overdue = net > 0.005 && lastDate != null && UrduUtils.daysBetween(lastDate, today) >= 30
            KhataSummary(acc, d, c, net, overdue)
        }
    }

    val hasMixedCurrencies = remember(summaries) {
        summaries.map { it.account.currency }.distinct().size > 1
    }
    var summaryCurrency by remember { mutableStateOf("pkr") }
    val activeSummaryCurrency = if (hasMixedCurrencies) {
        summaryCurrency
    } else {
        summaries.firstOrNull()?.account?.currency ?: "pkr"
    }
    val currSummaries = remember(summaries, activeSummaryCurrency) {
        summaries.filter { it.account.currency == activeSummaryCurrency }
    }
    val totalReceivables = remember(currSummaries) { currSummaries.filter { it.netBalance > 0.005 }.sumOf { it.netBalance } }
    val totalPayables = remember(currSummaries) { currSummaries.filter { it.netBalance < -0.005 }.sumOf { abs(it.netBalance) } }
    val netAll = totalReceivables - totalPayables
    val summaryCurrLabel = UrduUtils.currencyLabel(activeSummaryCurrency)

    val filtered = remember(summaries, filters.khataSearch, filters.khataFilterTab) {
        val q = filters.khataSearch.trim().lowercase()
        summaries.filter { s ->
            val tabOk = when (filters.khataFilterTab) {
                KhataFilterTab.ALL -> true
                KhataFilterTab.RECEIVABLES -> s.netBalance > 0.005
                KhataFilterTab.PAYABLES -> s.netBalance < -0.005
                KhataFilterTab.OVERDUE -> s.isOverdue30Days
            }
            val searchOk = q.isEmpty() ||
                s.account.name.lowercase().contains(q) ||
                s.account.code.lowercase().contains(q) ||
                s.account.mobile.lowercase().contains(q) ||
                s.account.address.lowercase().contains(q)
            tabOk && searchOk
        }
    }

    var showAccountDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAccountDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "نیا کسٹمر کھاتہ")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Search + Deleted Accounts Recycle Bin
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        HisaabSearchBar(
                            value = filters.khataSearch,
                            onValueChange = { viewModel.setKhataSearch(it) },
                            placeholder = tr("کھاتے دار تلاش کریں (نام، کوڈ، موبائیل)...", "Search customer (name, code, mobile)...")
                        )
                    }
                    Surface(
                        onClick = { showAllTrashSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.khataAccountTrash.isNotEmpty()) HisaabDebitRedBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (state.khataAccountTrash.isNotEmpty()) HisaabDebitRed.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
                        ),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.RestoreFromTrash,
                                contentDescription = tr("حذف شدہ کھاتے", "Deleted Accounts"),
                                tint = if (state.khataAccountTrash.isNotEmpty()) HisaabDebitRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            if (state.khataAccountTrash.isNotEmpty()) {
                                LtrText(
                                    text = state.khataAccountTrash.size.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = HisaabDebitRed
                                )
                            }
                        }
                    }
                }
            }

            // 2. Compact Khata Summary Hero Card
            item {
                HeroGradientCard(compact = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr("کھاتوں کا خلاصہ", "Khata Overview"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${summaries.size} ${tr("کسٹمرز", "Customers")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (hasMixedCurrencies) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("pkr" to "PKR", "aed" to "AED").forEach { (code, lbl) ->
                                    val sel = activeSummaryCurrency == code
                                    Surface(
                                        onClick = { summaryCurrency = code },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (sel) HisaabGold else Color.White.copy(alpha = 0.15f)
                                    ) {
                                        LtrText(
                                            text = lbl,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sel) Color(0xFF0F291E) else Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                LtrText(
                                    text = activeSummaryCurrency.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = HisaabGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroMetricTile(
                            label = tr("قابلِ وصول", "Receivable"),
                            value = UrduUtils.formatAmount(totalReceivables),
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFFFECACA)
                        )
                        HeroMetricTile(
                            label = tr("واجب الادا", "Payable"),
                            value = UrduUtils.formatAmount(totalPayables),
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFFBBF7D0)
                        )
                        HeroMetricTile(
                            label = tr("خالص بقایا", "Net Balance"),
                            value = UrduUtils.formatAmount(netAll),
                            modifier = Modifier.weight(1f),
                            valueColor = HisaabGold
                        )
                    }
                }
            }

            // 3. Compact Filter Pills (no wasted touch-target gap)
            item {
                val recCount = summaries.count { it.netBalance > 0.005 }
                val payCount = summaries.count { it.netBalance < -0.005 }
                val overCount = summaries.count { it.isOverdue30Days }
                val filterSpecs = listOf(
                    KhataFilterTab.ALL to tr("تمام (${summaries.size})", "All (${summaries.size})"),
                    KhataFilterTab.RECEIVABLES to tr("قابلِ وصول ($recCount)", "Receivable ($recCount)"),
                    KhataFilterTab.PAYABLES to tr("واجب الادا ($payCount)", "Payable ($payCount)"),
                    KhataFilterTab.OVERDUE to tr("30+ دن ($overCount)", "30+ Days ($overCount)")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filterSpecs.forEach { (tab, label) ->
                        val selected = filters.khataFilterTab == tab
                        Surface(
                            onClick = { viewModel.setKhataFilterTab(tab) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 4. Customer Accounts Section Header + All Customers List Report Button
            item {
                SectionHeader(
                    title = tr("کسٹمر کھاتے", "Customer Accounts"),
                    count = filtered.size,
                    trailing = {
                        Surface(
                            onClick = { showAllKhataReport = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = tr("فہرست رپورٹ", "List Report"),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = tr("فہرست رپورٹ", "List Report"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = tr("کوئی کسٹمر کھاتہ موجود نہیں", "No Customer Ledgers Found"),
                        subtitle = tr("نیا کسٹمر کھاتہ بنانے کے لیے نیچے + بٹن دبائیں", "Tap + below to create a new customer account")
                    )
                }
            } else {
                items(filtered, key = { it.account.id }) { item ->
                    val currLabel = if (LocalIsEnglish.current) item.account.currency.uppercase() else UrduUtils.currencyLabel(item.account.currency)
                    val (badgeBg, badgeFg, statusLabel) = when {
                        item.netBalance > 0.005 -> Triple(HisaabDebitRedBg, HisaabDebitRed, tr("لینا ہے", "Receivable"))
                        item.netBalance < -0.005 -> Triple(HisaabCreditGreenBg, HisaabCreditGreen, tr("دینا ہے", "Payable"))
                        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, tr("برابر", "Settled"))
                    }
                    val initialChar = item.account.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•"
                    Card(
                        onClick = { viewModel.openKhata(item.account.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = badgeBg,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = initialChar,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = badgeFg
                                        )
                                    }
                                }
                                Text(
                                    text = item.account.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDirection = TextDirection.Content
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                LtrText(
                                    text = "${UrduUtils.formatAmount(abs(item.netBalance))} $currLabel",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = badgeFg
                                )
                                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAllTrashSheet) {
        KhataAccountRecycleBinSheet(
            items = state.khataAccountTrash,
            onRestore = { viewModel.restoreKhataAccountFromTrash(it.id) },
            onDeleteForever = { viewModel.permanentlyDeleteKhataAccountTrash(it.id) },
            onEmptyAll = { viewModel.emptyKhataAccountTrash() },
            onDismiss = { showAllTrashSheet = false }
        )
    }

    if (showAllKhataReport) {
        AllKhataListReportDialog(
            title = state.settings.title,
            accounts = state.khataAccounts,
            entries = state.khataEntries,
            onDismiss = { showAllKhataReport = false },
            onShareJpg = { filteredAccounts, filterLabel ->
                HisaabPrintManager.shareAllKhataListJpg(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel
                )
            },
            onSharePdf = { filteredAccounts, filterLabel ->
                HisaabPrintManager.shareAllKhataListPdf(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel
                )
            },
            onPrint = { filteredAccounts, filterLabel ->
                HisaabPrintManager.printAllKhataList(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel
                )
            }
        )
    }

    if (showAccountDialog) {
        KhataAccountDialog(
            initial = null,
            suggestedCode = UrduUtils.nextKhataCode(state.khataAccounts.map { it.code }),
            onDismiss = { showAccountDialog = false },
            onSave = { acc, onErr ->
                viewModel.saveKhataAccount(acc, onSuccess = { showAccountDialog = false }, onError = onErr)
            }
        )
    }
}

@Composable
private fun KhataDetailView(
    account: KhataAccount,
    entries: List<KhataEntry>,
    trashItems: List<KhataTrashItem>,
    onBack: () -> Unit,
    viewModel: HisaabViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currLabel = UrduUtils.currencyLabel(account.currency)
    val totalDebit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.debit) } }
    val totalCredit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.credit) } }
    val netBalance = totalDebit - totalCredit

    val runningBalances = remember(entries) {
        var bal = 0.0
        entries.map { e ->
            bal += UrduUtils.parseAmount(e.debit) - UrduUtils.parseAmount(e.credit)
            bal
        }
    }
    val entriesNewestFirst = remember(entries, runningBalances) {
        entries.zip(runningBalances).asReversed()
    }

    var showEditAccount by remember { mutableStateOf(false) }
    var showCustomerDetails by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<KhataEntry?>(null) }
    var actionTargetEntry by remember { mutableStateOf<KhataEntry?>(null) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var entryDialogDefaultDebit by remember { mutableStateOf(true) }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Compact Header Card: Customer Name + Code + Details trigger + Compact 3-Metric Row
            item {
                HeroGradientCard(compact = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showCustomerDetails = true }
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr("واپس", "Back"),
                                    tint = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    account.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LtrText(
                                    text = tr("کوڈ: ${account.code}", "Code: ${account.code}"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HisaabGold
                                )
                            }
                        }
                        Surface(
                            onClick = { showCustomerDetails = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = tr("تفصیلات", "Details"),
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tr("تفصیلات", "Details"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactKhataMetricTile(
                            label = tr("کل بنام", "Total Debit"),
                            value = UrduUtils.formatAmount(totalDebit),
                            modifier = Modifier.weight(1f)
                        )
                        CompactKhataMetricTile(
                            label = tr("کل جمع", "Total Credit"),
                            value = UrduUtils.formatAmount(totalCredit),
                            modifier = Modifier.weight(1f)
                        )
                        CompactKhataMetricTile(
                            label = if (netBalance >= 0) {
                                tr("لینا ہے ($currLabel)", "Receivable (${account.currency.uppercase()})")
                            } else {
                                tr("دینا ہے ($currLabel)", "Payable (${account.currency.uppercase()})")
                            },
                            value = UrduUtils.formatAmount(abs(netBalance)),
                            modifier = Modifier.weight(1f),
                            valueColor = HisaabGold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // Dedicated Action Buttons Bar below Customer Details
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showPrintDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = tr("رپورٹ", "Report"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = { showTrashSheet = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.RestoreFromTrash,
                                contentDescription = tr("ری سائیکل بن", "Recycle Bin"),
                                tint = if (trashItems.isNotEmpty()) HisaabAmber else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (trashItems.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = HisaabAmber,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                            ) {
                                LtrText(
                                    text = trashItems.size.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { showDeleteAccountConfirm = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = tr("حذف", "Delete"),
                            tint = HisaabDebitRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            if (entries.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr("اس کھاتے میں ابھی کوئی اندراج نہیں۔", "No entries in this account yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                // 3-Column Khatabook-Style Table Header (Right -> Left: تفصیل | بنام | جمع)
                item {
                    val banamBg = HisaabDebitRed.copy(alpha = 0.08f)
                    val jamaBg = HisaabCreditGreen.copy(alpha = 0.08f)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = tr("تفصیل", "Details"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(banamBg)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("بنام", "Banam"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = HisaabDebitRed
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(jamaBg)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("جمع", "Jama"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = HisaabCreditGreen
                                    )
                                }
                            }
                        }
                    }
                }

                // Entry Rows (Right: تفصیل + Date + Balance Pill | Middle: بنام light-red | Left: جمع light-green)
                val rowBanamBg = HisaabDebitRed.copy(alpha = 0.08f)
                val rowJamaBg = HisaabCreditGreen.copy(alpha = 0.08f)
                val rowBalRedBg = HisaabDebitRed.copy(alpha = 0.11f)
                val rowBalGreenBg = HisaabCreditGreen.copy(alpha = 0.11f)
                val currShort = if (account.currency == "aed") "AED" else "Rs"
                itemsIndexed(
                    items = entriesNewestFirst,
                    key = { _, (e, _) -> e.id },
                    contentType = { _, _ -> "khata_entry" }
                ) { idx, (entry, runBal) ->
                    val banamBg = rowBanamBg
                    val jamaBg = rowJamaBg
                    val isLast = idx == entriesNewestFirst.lastIndex
                    val balBg = when {
                        runBal > 0.005 -> rowBalRedBg
                        runBal < -0.005 -> rowBalGreenBg
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val balColor = when {
                        runBal > 0.005 -> HisaabDebitRed
                        runBal < -0.005 -> HisaabCreditGreen
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val balPrefix = tr("بقایا:", "Bal.")
                    val balSign = when {
                        runBal > 0.005 -> tr("بنام", "Dr")
                        runBal < -0.005 -> tr("جمع", "Cr")
                        else -> ""
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actionTargetEntry = entry },
                            shape = if (isLast) RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp) else RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 1. Right Column: تفصیل (Date + Time + Description + Running Balance Pill)
                                Column(
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    AutoSizeLtrText(
                                        text = UrduUtils.formatDisplayDateTime(entry.date, entry.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxFontSize = 11.sp,
                                        minFontSize = 8.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 13.5.sp,
                                                lineHeight = 18.sp,
                                                textDirection = TextDirection.Content
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = balBg
                                    ) {
                                        AutoSizeLtrText(
                                            text = if (balSign.isNotEmpty()) {
                                                "$balPrefix $currShort ${UrduUtils.formatAmount(abs(runBal))} ($balSign)"
                                            } else {
                                                "$balPrefix $currShort 0"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            maxFontSize = 11.sp,
                                            minFontSize = 8.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = balColor,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                // 2. Middle Column: بنام (Light Red Background)
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(banamBg)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (entry.debit.isNotBlank()) {
                                        AutoSizeLtrText(
                                            text = UrduUtils.formatAmountString(entry.debit),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxFontSize = 13.5.sp,
                                            minFontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HisaabDebitRed
                                        )
                                    }
                                }

                                // 3. Left Column: جمع (Light Green Background)
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(jamaBg)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (entry.credit.isNotBlank()) {
                                        AutoSizeLtrText(
                                            text = UrduUtils.formatAmountString(entry.credit),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxFontSize = 13.5.sp,
                                            minFontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HisaabCreditGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

            // Floating compact Banam / Jama buttons on fully transparent background
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        editingEntry = null
                        entryDialogDefaultDebit = true
                        showEntryDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = tr("بنام اندراج", "Banam Entry"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = {
                        editingEntry = null
                        entryDialogDefaultDebit = false
                        showEntryDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabCreditGreen,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = tr("جمع اندراج", "Jama Entry"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }

    actionTargetEntry?.let { target ->
        val isTargetDebit = target.debit.isNotBlank()
        val deletedMsg = tr("اندراج ری سائیکل بن میں منتقل ہو گیا", "Moved to Recycle Bin")
        val undoLabel = tr("واپس لائیں", "Undo")
        KhataEntryDetailSheet(
            account = account,
            entry = target,
            onDismiss = { actionTargetEntry = null },
            onEdit = {
                editingEntry = target
                entryDialogDefaultDebit = isTargetDebit
                actionTargetEntry = null
                showEntryDialog = true
            },
            onDelete = {
                val delId = target.id
                actionTargetEntry = null
                viewModel.deleteKhataEntry(delId)
                scope.launch {
                    try {
                        val res = snackbarHostState.showSnackbar(
                            message = deletedMsg,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            viewModel.undoKhataDelete(delId)
                        }
                    } finally {
                        viewModel.discardKhataUndo(delId)
                    }
                }
            }
        )
    }

    if (showCustomerDetails) {
        CustomerDetailsBottomSheet(
            account = account,
            entriesCount = entries.size,
            totalDebit = totalDebit,
            totalCredit = totalCredit,
            netBalance = netBalance,
            onEdit = {
                showCustomerDetails = false
                showEditAccount = true
            },
            onDismiss = { showCustomerDetails = false }
        )
    }

    if (showTrashSheet) {
        KhataRecycleBinSheet(
            items = trashItems,
            showCustomerInfo = false,
            onRestore = { viewModel.restoreKhataFromTrash(it.id) },
            onDeleteForever = { viewModel.permanentlyDeleteKhataTrash(it.id) },
            onEmptyAll = { viewModel.emptyKhataTrash(account.id) },
            onDismiss = { showTrashSheet = false }
        )
    }

    if (showEditAccount) {
        KhataAccountDialog(
            initial = account,
            suggestedCode = "",
            onDismiss = { showEditAccount = false },
            onSave = { acc, onErr ->
                viewModel.saveKhataAccount(acc, onSuccess = { showEditAccount = false }, onError = onErr)
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HisaabDebitRedBg,
                    border = BorderStroke(1.dp, HisaabDebitRed.copy(alpha = 0.3f))
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = tr("کھاتہ حذف کریں؟", "Delete Account?"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LtrText(
                                text = "${account.code} · ${entries.size} ${tr("اندراجات", "entries")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = tr(
                            "کیا آپ واقعی یہ کھاتہ اور اس کے تمام اندراجات حذف کرنا چاہتے ہیں؟ یہ کھاتہ 30 دن تک کسٹمر ری سائیکل بن میں محفوظ رہے گا اور آپ اسے واپس بحال کر سکیں گے۔",
                            "Are you sure you want to delete this account and all its entries? It will stay recoverable in the Customer Recycle Bin for 30 days."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountConfirm = false
                        viewModel.deleteKhataAccount(account.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("حذف کریں", "Delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteAccountConfirm = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showEntryDialog) {
        KhataEntryDialog(
            khataId = account.id,
            currencyCode = account.currency,
            initial = editingEntry,
            defaultIsDebit = entryDialogDefaultDebit,
            onDismiss = { showEntryDialog = false },
            onSave = { entry, onErr ->
                viewModel.saveKhataEntry(entry, onSuccess = { showEntryDialog = false }, onError = onErr)
            }
        )
    }

    if (showPrintDialog) {
        KhataReportPreviewDialog(
            account = account,
            entries = entries,
            onDismiss = { showPrintDialog = false },
            onShareJpg = { filtered, openingBal, showOpening, fontPx ->
                HisaabPrintManager.shareKhataJpg(context, account, filtered, openingBal, showOpening, fontPx)
            },
            onSharePdf = { filtered, openingBal, showOpening, fontPx ->
                HisaabPrintManager.shareKhataPdf(context, account, filtered, openingBal, showOpening, fontPx)
            },
            onPrint = { filtered, openingBal, showOpening, fontPx ->
                HisaabPrintManager.printKhataStatement(context, account, filtered, openingBal, showOpening, fontPx)
            }
        )
    }
}

@Composable
private fun KhataReportPreviewDialog(
    account: KhataAccount,
    entries: List<KhataEntry>,
    onDismiss: () -> Unit,
    onShareJpg: (List<KhataEntry>, Double, Boolean, Int) -> Unit,
    onSharePdf: (List<KhataEntry>, Double, Boolean, Int) -> Unit,
    onPrint: (List<KhataEntry>, Double, Boolean, Int) -> Unit
) {
    val context = LocalContext.current
    val today = remember { UrduUtils.todayIso() }
    var fontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedKhataFontSize(context)) }
    var mode by remember { mutableStateOf(KhataPrintMode.ALL) }
    var singleDate by remember { mutableStateOf(entries.lastOrNull()?.date ?: today) }
    var rangeFrom by remember { mutableStateOf(entries.firstOrNull()?.date ?: today) }
    var rangeTo by remember { mutableStateOf(entries.lastOrNull()?.date ?: today) }
    var pickingSingle by remember { mutableStateOf(false) }
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    if (pickingSingle) {
        HisaabDatePickerDialog(
            initialIsoDate = singleDate,
            onDismiss = { pickingSingle = false },
            onDateSelected = { singleDate = it }
        )
    }
    if (pickingFrom) {
        HisaabDatePickerDialog(
            initialIsoDate = rangeFrom,
            onDismiss = { pickingFrom = false },
            onDateSelected = {
                rangeFrom = it
                if (rangeFrom > rangeTo) rangeTo = rangeFrom
            }
        )
    }
    if (pickingTo) {
        HisaabDatePickerDialog(
            initialIsoDate = rangeTo,
            onDismiss = { pickingTo = false },
            onDateSelected = {
                rangeTo = it
                if (rangeTo < rangeFrom) rangeFrom = rangeTo
            }
        )
    }

    val filtered = remember(entries, mode, singleDate, rangeFrom, rangeTo) {
        when (mode) {
            KhataPrintMode.ALL -> entries
            KhataPrintMode.SINGLE_DATE -> entries.filter { it.date == singleDate }
            KhataPrintMode.DATE_RANGE -> entries.filter { it.date >= rangeFrom && it.date <= rangeTo }
        }
    }
    val (openingBalance, showOpeningRow) = remember(entries, mode, singleDate, rangeFrom) {
        when (mode) {
            KhataPrintMode.ALL -> 0.0 to false
            KhataPrintMode.SINGLE_DATE -> {
                val prior = entries.filter { it.date < singleDate }
                val bal = prior.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
                bal to prior.isNotEmpty()
            }
            KhataPrintMode.DATE_RANGE -> {
                val prior = entries.filter { it.date < rangeFrom }
                val bal = prior.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
                bal to prior.isNotEmpty()
            }
        }
    }
    val html = remember(account, filtered, openingBalance, showOpeningRow, fontPx) {
        HisaabPrintManager.buildKhataHtml(account, filtered, openingBalance, showOpeningRow, fontPx)
    }

    PrintPreviewDialog(
        title = "${tr("رپورٹ", "Report")} — ${account.name}",
        html = html,
        onDismiss = onDismiss,
        onShareJpg = { onShareJpg(filtered, openingBalance, showOpeningRow, fontPx) },
        onSharePdf = { onSharePdf(filtered, openingBalance, showOpeningRow, fontPx) },
        onPrint = { onPrint(filtered, openingBalance, showOpeningRow, fontPx) },
        headerContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = listOf(
                        KhataPrintMode.ALL to tr("مکمل", "All"),
                        KhataPrintMode.SINGLE_DATE to tr("مخصوص تاریخ", "Single Date"),
                        KhataPrintMode.DATE_RANGE to tr("دورانیہ", "Date Range")
                    )
                    modes.forEach { (m, label) ->
                        val selected = mode == m
                        Surface(
                            onClick = { mode = m },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (mode == KhataPrintMode.SINGLE_DATE) {
                    Surface(
                        onClick = { pickingSingle = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("منتخب تاریخ:", "Selected Date:"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LtrText(UrduUtils.formatDisplayDate(singleDate), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (mode == KhataPrintMode.DATE_RANGE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { pickingFrom = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("از:", "From:"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrText(UrduUtils.formatDisplayDate(rangeFrom), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Surface(
                            onClick = { pickingTo = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("تا:", "To:"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrText(UrduUtils.formatDisplayDate(rangeTo), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                // Live Text Size Control (9px - 24px, persisted)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.FormatSize,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("سائز", "Size"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = {
                                val next = (fontPx - 1).coerceIn(9, 24)
                                fontPx = next
                                HisaabPrintManager.saveKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(15.dp))
                        }
                        Slider(
                            value = fontPx.toFloat(),
                            onValueChange = { v ->
                                val next = v.toInt().coerceIn(9, 24)
                                if (next != fontPx) {
                                    fontPx = next
                                    HisaabPrintManager.saveKhataFontSize(context, next)
                                }
                            },
                            valueRange = 9f..24f,
                            steps = 14,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val next = (fontPx + 1).coerceIn(9, 24)
                                fontPx = next
                                HisaabPrintManager.saveKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(15.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            LtrText(
                                text = "${fontPx}px",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    )
}

private enum class KhataPrintMode { ALL, SINGLE_DATE, DATE_RANGE }

private enum class AllKhataReportFilter { ALL, RECEIVABLE, PAYABLE }

@Composable
private fun AllKhataListReportDialog(
    title: String,
    accounts: List<KhataAccount>,
    entries: List<KhataEntry>,
    onDismiss: () -> Unit,
    onShareJpg: (List<KhataAccount>, String) -> Unit,
    onSharePdf: (List<KhataAccount>, String) -> Unit,
    onPrint: (List<KhataAccount>, String) -> Unit
) {
    var filterMode by remember { mutableStateOf(AllKhataReportFilter.ALL) }
    val distinctCurrencies = remember(accounts) {
        accounts.map { it.currency.lowercase() }.distinct()
    }
    var currencyFilter by remember { mutableStateOf("all") } // "all", "pkr", "aed"

    val balancesByAccount = remember(accounts, entries) {
        val grouped = entries.groupBy { it.khataId }
        accounts.associate { acc ->
            val rows = grouped[acc.id].orEmpty()
            val net = rows.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
            acc.id to net
        }
    }

    val filteredAccounts = remember(accounts, balancesByAccount, filterMode, currencyFilter) {
        accounts.filter { acc ->
            val net = balancesByAccount[acc.id] ?: 0.0
            val statusOk = when (filterMode) {
                AllKhataReportFilter.ALL -> true
                AllKhataReportFilter.RECEIVABLE -> net > 0.005
                AllKhataReportFilter.PAYABLE -> net < -0.005
            }
            val currOk = currencyFilter == "all" || acc.currency.equals(currencyFilter, ignoreCase = true)
            statusOk && currOk
        }
    }

    val filterLabelUr = buildString {
        append(
            when (filterMode) {
                AllKhataReportFilter.ALL -> "تمام کھاتے"
                AllKhataReportFilter.RECEIVABLE -> "قابلِ وصول (لینا ہے)"
                AllKhataReportFilter.PAYABLE -> "واجب الادا (دینا ہے)"
            }
        )
        if (currencyFilter != "all") {
            append(" · ${currencyFilter.uppercase()}")
        }
    }

    val html = remember(title, filteredAccounts, entries, filterLabelUr) {
        HisaabPrintManager.buildAllKhataListHtml(
            title = title,
            accounts = filteredAccounts,
            entries = entries,
            filterLabel = filterLabelUr
        )
    }

    PrintPreviewDialog(
        title = tr("تمام کھاتوں کی فہرست", "All Customers List Report"),
        html = html,
        onDismiss = onDismiss,
        onShareJpg = { onShareJpg(filteredAccounts, filterLabelUr) },
        onSharePdf = { onSharePdf(filteredAccounts, filterLabelUr) },
        onPrint = { onPrint(filteredAccounts, filterLabelUr) },
        headerContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = listOf(
                        AllKhataReportFilter.ALL to tr("تمام", "All"),
                        AllKhataReportFilter.RECEIVABLE to tr("قابلِ وصول", "Receivable"),
                        AllKhataReportFilter.PAYABLE to tr("واجب الادا", "Payable")
                    )
                    modes.forEach { (m, label) ->
                        val selected = filterMode == m
                        Surface(
                            onClick = { filterMode = m },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (distinctCurrencies.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val currOptions = listOf(
                            "all" to tr("تمام کرنسی", "All Currencies"),
                            "pkr" to "PKR",
                            "aed" to "AED"
                        )
                        currOptions.forEach { (code, label) ->
                            val selected = currencyFilter == code
                            Surface(
                                onClick = { currencyFilter = code },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataPrintFilterDialog(
    entries: List<KhataEntry>,
    onDismiss: () -> Unit,
    onPreview: (List<KhataEntry>, Double, Boolean) -> Unit,
    onPrint: (List<KhataEntry>, Double, Boolean) -> Unit,
    onSharePdf: (List<KhataEntry>, Double, Boolean) -> Unit
) {
    val today = UrduUtils.todayIso()
    var mode by remember { mutableStateOf(KhataPrintMode.ALL) }
    var singleDate by remember { mutableStateOf(entries.lastOrNull()?.date ?: today) }
    var rangeFrom by remember { mutableStateOf(entries.firstOrNull()?.date ?: today) }
    var rangeTo by remember { mutableStateOf(entries.lastOrNull()?.date ?: today) }
    var pickingSingle by remember { mutableStateOf(false) }
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    if (pickingSingle) {
        HisaabDatePickerDialog(
            initialIsoDate = singleDate,
            onDismiss = { pickingSingle = false },
            onDateSelected = { singleDate = it }
        )
    }
    if (pickingFrom) {
        HisaabDatePickerDialog(
            initialIsoDate = rangeFrom,
            onDismiss = { pickingFrom = false },
            onDateSelected = {
                rangeFrom = it
                if (rangeFrom > rangeTo) rangeTo = rangeFrom
            }
        )
    }
    if (pickingTo) {
        HisaabDatePickerDialog(
            initialIsoDate = rangeTo,
            onDismiss = { pickingTo = false },
            onDateSelected = {
                rangeTo = it
                if (rangeTo < rangeFrom) rangeFrom = rangeTo
            }
        )
    }

    val filtered = remember(entries, mode, singleDate, rangeFrom, rangeTo) {
        when (mode) {
            KhataPrintMode.ALL -> entries
            KhataPrintMode.SINGLE_DATE -> entries.filter { it.date == singleDate }
            KhataPrintMode.DATE_RANGE -> entries.filter { it.date >= rangeFrom && it.date <= rangeTo }
        }
    }
    val (openingBalance, showOpeningRow) = remember(entries, mode, singleDate, rangeFrom) {
        when (mode) {
            KhataPrintMode.ALL -> 0.0 to false
            KhataPrintMode.SINGLE_DATE -> {
                val prior = entries.filter { it.date < singleDate }
                val bal = prior.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
                bal to prior.isNotEmpty()
            }
            KhataPrintMode.DATE_RANGE -> {
                val prior = entries.filter { it.date < rangeFrom }
                val bal = prior.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
                bal to prior.isNotEmpty()
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            Icons.Default.Print,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = tr("اسٹیٹمنٹ پرنٹ / PDF", "Statement Print / PDF"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = tr("تاریخ منتخب کریں، پری ویو دیکھیں یا شیئر کریں", "Select date range, preview, share or print"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "بند کریں")
                }
            }

            // Segmented Date Mode Selector
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val modes = listOf(
                        KhataPrintMode.ALL to tr("مکمل", "All"),
                        KhataPrintMode.SINGLE_DATE to tr("مخصوص تاریخ", "Single Date"),
                        KhataPrintMode.DATE_RANGE to tr("دورانیہ", "Date Range")
                    )
                    modes.forEach { (m, label) ->
                        val selected = mode == m
                        Surface(
                            onClick = { mode = m },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            when (mode) {
                KhataPrintMode.ALL -> Unit
                KhataPrintMode.SINGLE_DATE -> {
                    OutlinedButton(
                        onClick = { pickingSingle = true },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        LtrText(
                            text = "تاریخ: ${UrduUtils.formatDisplayDate(singleDate)}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                KhataPrintMode.DATE_RANGE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { pickingFrom = true },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            LtrText(
                                text = "از: ${UrduUtils.formatDisplayDate(rangeFrom)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { pickingTo = true },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            LtrText(
                                text = "تا: ${UrduUtils.formatDisplayDate(rangeTo)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (filtered.isEmpty()) HisaabDebitRedBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (filtered.isEmpty()) HisaabDebitRed.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                )
            ) {
                Text(
                    text = if (filtered.isEmpty()) {
                        "منتخب تاریخ میں کوئی اندراج موجود نہیں"
                    } else {
                        "کل اندراجات برائے پرنٹ: ${filtered.size}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (filtered.isEmpty()) HisaabDebitRed else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onPreview(filtered, openingBalance, showOpeningRow) },
                    enabled = filtered.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onSharePdf(filtered, openingBalance, showOpeningRow) },
                    enabled = filtered.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("PDF شیئر", "Share PDF"), maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
            }

            Button(
                onClick = { onPrint(filtered, openingBalance, showOpeningRow) },
                enabled = filtered.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    tr("پرنٹ / PDF محفوظ کریں", "Print / Save PDF"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataAccountDialog(
    initial: KhataAccount?,
    suggestedCode: String,
    onDismiss: () -> Unit,
    onSave: (KhataAccount, (String) -> Unit) -> Unit
) {
    val code = initial?.code ?: suggestedCode
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var mobile by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var currency by remember { mutableStateOf(initial?.currency ?: "pkr") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        Icons.Default.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = if (initial == null) tr("نیا کسٹمر کھاتہ", "New Customer Account") else tr("کھاتہ ترمیم", "Edit Account"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tr("کسٹمر کی تفصیلات درج کر کے کھاتہ بنائیں", "Enter customer details to create an account"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Identity Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr("کھاتہ شناخت", "Account Identity"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        label = { Text(tr("کسٹمر / پارٹی کا نام", "Customer / Party Name")) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (initial == null) tr("کھاتہ کوڈ (خودکار)", "Account Code (Auto)") else tr("کھاتہ کوڈ", "Account Code")) },
                        supportingText = {
                            if (initial == null) Text(tr("ہر نئے کھاتے کا کوڈ خود بنتا ہے (سال-نمبر)", "Auto-generated code (Year-Number)"))
                        },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Contact Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr("رابطہ اور مقام", "Contact & Address"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text(tr("موبائیل نمبر", "Mobile Number")) },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(tr("پتہ / مقام", "Address / Location")) },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Currency Segmented Selector
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr("کرنسی", "Currency"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("pkr" to tr("روپیہ (PKR)", "PKR"), "aed" to tr("درہم (AED)", "AED")).forEach { (code2, label) ->
                            val selected = currency == code2
                            Surface(
                                onClick = { currency = code2 },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = HisaabDebitRedBg
                ) {
                    Text(
                        errorMsg!!,
                        color = HisaabDebitRed,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.38f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(tr("منسوخ", "Cancel"))
                    }
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            errorMsg = null
                            onSave(
                                KhataAccount(
                                    id = initial?.id.orEmpty(),
                                    position = initial?.position ?: 0,
                                    code = code.trim().uppercase(),
                                    name = name.trim(),
                                    mobile = mobile.trim(),
                                    address = address.trim(),
                                    currency = currency
                                )
                            ) { err ->
                                isSaving = false
                                errorMsg = err
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(0.62f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            tr("محفوظ کریں", "Save"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataEntryDialog(
    khataId: String,
    currencyCode: String = "aed",
    initial: KhataEntry?,
    defaultIsDebit: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (KhataEntry, (String) -> Unit) -> Unit
) {
    var date by remember { mutableStateOf(initial?.date ?: UrduUtils.todayIso()) }
    var time by remember {
        mutableStateOf(initial?.time?.takeIf { it.isNotBlank() } ?: UrduUtils.nowTime24())
    }
    var detail by remember { mutableStateOf(initial?.detail.orEmpty()) }
    val isDebit = remember(initial, defaultIsDebit) {
        if (initial != null) initial.credit.isNullOrBlank() else defaultIsDebit
    }
    val accentColor = if (isDebit) HisaabDebitRed else HisaabCreditGreen
    val accentDeep = if (isDebit) Color(0xFF991B1B) else Color(0xFF0F5132)
    val currencySymbol = if (currencyCode == "aed") "AED" else "Rs"

    var amount by remember {
        mutableStateOf(if (isDebit) initial?.debit.orEmpty() else initial?.credit.orEmpty())
    }
    var calcMemory by remember { mutableDoubleStateOf(0.0) }
    var showCalcKeypad by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val detailFocusRequester = remember { FocusRequester() }

    if (showDatePicker) {
        HisaabDatePickerDialog(
            initialIsoDate = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date = it }
        )
    }

    if (showTimePicker) {
        HisaabTimePickerDialog(
            initialTime24 = time,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { time = it }
        )
    }

    fun appendDigitOrDot(ch: String) {
        errorMsg = null
        if (ch == ".") {
            val lastSeg = amount.split('+', '-', '×', '*', '÷', '/').lastOrNull().orEmpty()
            if (lastSeg.contains(".")) return
            amount = if (lastSeg.isEmpty()) "${amount}0." else "$amount."
        } else {
            amount = if (amount == "0") ch else "$amount$ch"
        }
    }

    fun appendOperator(op: String) {
        errorMsg = null
        val trimmed = amount.trimEnd()
        if (trimmed.isEmpty()) return
        val ops = setOf('+', '-', '×', '*', '÷', '/')
        amount = if (trimmed.last() in ops) {
            trimmed.dropLast(1) + op
        } else {
            "$trimmed$op"
        }
    }

    fun applyPercent() {
        errorMsg = null
        val trimmed = amount.trimEnd()
        if (trimmed.isEmpty()) return
        // Find last operator to support "1000 + 10%" -> "1000 + 100"
        val ops = charArrayOf('+', '-', '×', '*', '÷', '/')
        val lastOpIdx = trimmed.lastIndexOfAny(ops)
        if (lastOpIdx > 0 && lastOpIdx < trimmed.lastIndex) {
            val opChar = trimmed[lastOpIdx]
            val baseStr = trimmed.substring(0, lastOpIdx)
            val pctStr = trimmed.substring(lastOpIdx + 1)
            val baseVal = evaluateAmountExpression(baseStr)?.toDoubleOrNull() ?: return
            val pctVal = pctStr.toDoubleOrNull() ?: return
            val computed = if (opChar == '+' || opChar == '-') {
                baseVal * (pctVal / 100.0)
            } else {
                pctVal / 100.0
            }
            val formatted = formatCalcNumber(computed)
            amount = "$baseStr$opChar$formatted"
        } else {
            val v = trimmed.toDoubleOrNull() ?: return
            amount = formatCalcNumber(v / 100.0)
        }
    }

    fun evaluateNow() {
        errorMsg = null
        val res = evaluateAmountExpression(amount)
        if (res != null) {
            amount = res
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Stunning Gradient Header Banner (Red for Banam, Green for Jama)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(accentDeep, accentColor))
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                initial == null && isDebit -> tr("نیا بنام اندراج", "New Banam Entry")
                                initial == null -> tr("نیا جمع اندراج", "New Jama Entry")
                                isDebit -> tr("بنام اندراج ترمیم", "Edit Banam Entry")
                                else -> tr("جمع اندراج ترمیم", "Edit Jama Entry")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (isDebit) {
                                tr("بنام (لینا ہے) کی رقم اور تفصیل", "Banam (Debit) amount & details")
                            } else {
                                tr("جمع (وصولی) کی رقم اور تفصیل", "Jama (Credit) amount & details")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = tr("بند کریں", "Close"),
                            tint = Color.White,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                }
            }

            // 2. Form Fields Area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Tappable Amount Box (opens built-in calculator keyboard instead of system keyboard)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            showCalcKeypad = true
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (showCalcKeypad) 2.dp else 1.dp,
                        color = if (showCalcKeypad) accentColor else MaterialTheme.colorScheme.outline
                    ),
                    shadowElevation = if (showCalcKeypad) 2.dp else 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accentColor.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = currencySymbol,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = if (amount.isEmpty()) "0" else UrduUtils.formatPakistaniExpression(amount),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        textDirection = TextDirection.Ltr
                                    ),
                                    color = if (amount.isEmpty()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        errorMsg = null
                                        if (amount.isNotEmpty()) amount = amount.dropLast(1)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = accentColor.copy(alpha = 0.85f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        val liveEval = remember(amount) { evaluateAmountExpression(amount) }
                        val hasOperator = amount.any { it == '+' || it == '-' || it == '×' || it == '*' || it == '÷' || it == '/' }
                        if ((hasOperator && liveEval != null) || calcMemory != 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasOperator && liveEval != null) {
                                    LtrText(
                                        text = "= ${UrduUtils.formatPakistaniNumber(liveEval)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }
                                if (calcMemory != 0.0) {
                                    Surface(
                                        onClick = {
                                            val memStr = formatCalcNumber(calcMemory)
                                            amount = if (amount.isEmpty() || amount.last() in listOf('+', '-', '×', '*', '÷', '/')) {
                                                "$amount$memStr"
                                            } else {
                                                memStr
                                            }
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        LtrText(
                                            text = "M: ${formatCalcNumber(calcMemory)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Urdu words pill (when amount entered)
                val resolvedForWords = evaluateAmountExpression(amount) ?: amount
                val words = UrduUtils.amountToUrduShort(resolvedForWords)
                if (words.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.09f)
                    ) {
                        Text(
                            text = "${tr("لفظوں میں:", "In words:")} $words",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Description field (tapping hides custom calculator & opens normal keyboard)
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it; errorMsg = null },
                    label = { Text(tr("تفصیل درج کریں...", "Enter details...")) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(detailFocusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                showCalcKeypad = false
                            }
                        }
                )

                // Date & Time Row (tappable to change date or time when creating or editing)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = tr("تاریخ", "Date"),
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            LtrText(
                                text = UrduUtils.formatDisplayDate(date),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = tr("وقت", "Time"),
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            LtrText(
                                text = UrduUtils.formatDisplayTime(time),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = HisaabDebitRedBg
                    ) {
                        Text(
                            errorMsg!!,
                            color = HisaabDebitRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Prominent Pill Save Button (just like screenshot!)
                Button(
                    onClick = {
                        val finalAmount = (evaluateAmountExpression(amount) ?: amount).trim()
                        onSave(
                            KhataEntry(
                                id = initial?.id.orEmpty(),
                                khataId = khataId,
                                position = initial?.position ?: 0,
                                date = date,
                                time = time,
                                detail = detail.trim(),
                                debit = if (isDebit) finalAmount else "",
                                credit = if (!isDebit) finalAmount else ""
                            )
                        ) { errorMsg = it }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text(
                        text = if (isDebit) tr("بنام محفوظ کریں", "Save Banam") else tr("جمع محفوظ کریں", "Save Jama"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 3. Stunning Built-In Custom Calculator Keypad
            AnimatedVisibility(
                visible = showCalcKeypad,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                HisaabCalculatorKeypad(
                    accentColor = accentColor,
                    onClearAll = {
                        errorMsg = null
                        if (amount.isEmpty()) {
                            calcMemory = 0.0
                        } else {
                            amount = ""
                        }
                    },
                    onMemoryPlus = {
                        val v = evaluateAmountExpression(amount)?.toDoubleOrNull()
                        if (v != null) calcMemory += v
                    },
                    onMemoryMinus = {
                        val v = evaluateAmountExpression(amount)?.toDoubleOrNull()
                        if (v != null) calcMemory -= v
                    },
                    onBackspace = {
                        errorMsg = null
                        if (amount.isNotEmpty()) amount = amount.dropLast(1)
                    },
                    onPercent = { applyPercent() },
                    onOperator = { op -> appendOperator(op) },
                    onDigit = { d -> appendDigitOrDot(d) },
                    onEquals = { evaluateNow() },
                    onNext = {
                        evaluateNow()
                        showCalcKeypad = false
                        runCatching { detailFocusRequester.requestFocus() }
                    }
                )
            }

            if (!showCalcKeypad) {
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun HisaabCalculatorKeypad(
    accentColor: Color,
    onClearAll: () -> Unit,
    onMemoryPlus: () -> Unit,
    onMemoryMinus: () -> Unit,
    onBackspace: () -> Unit,
    onPercent: () -> Unit,
    onOperator: (String) -> Unit,
    onDigit: (String) -> Unit,
    onEquals: () -> Unit,
    onNext: () -> Unit
) {
    val keyGap = 6.dp
    val keyHeight = 48.dp
    val doubleHeight = keyHeight * 2 + keyGap
    val mutedKeyBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    val digitKeyBg = MaterialTheme.colorScheme.surface
    val keyBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val digitText = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                // Row 1: AC | M+ | M- | Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    CalcKey("AC", Modifier.weight(1f).height(keyHeight), mutedKeyBg, accentColor, keyBorder, fontSize = 15, bold = true, onClick = onClearAll)
                    CalcKey("M+", Modifier.weight(1f).height(keyHeight), mutedKeyBg, mutedText, keyBorder, fontSize = 15, bold = true, onClick = onMemoryPlus)
                    CalcKey("M-", Modifier.weight(1f).height(keyHeight), mutedKeyBg, mutedText, keyBorder, fontSize = 15, bold = true, onClick = onMemoryMinus)
                    Surface(
                        onClick = onBackspace,
                        modifier = Modifier.weight(1f).height(keyHeight),
                        shape = RoundedCornerShape(12.dp),
                        color = mutedKeyBg,
                        border = BorderStroke(0.5.dp, keyBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = digitText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Row 2: % | ÷ | × | -
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    CalcKey("%", Modifier.weight(1f).height(keyHeight), mutedKeyBg, digitText, keyBorder, fontSize = 18, bold = true, onClick = onPercent)
                    CalcKey("÷", Modifier.weight(1f).height(keyHeight), mutedKeyBg, digitText, keyBorder, fontSize = 21, bold = true) { onOperator("÷") }
                    CalcKey("×", Modifier.weight(1f).height(keyHeight), mutedKeyBg, digitText, keyBorder, fontSize = 20, bold = true) { onOperator("×") }
                    CalcKey("−", Modifier.weight(1f).height(keyHeight), mutedKeyBg, digitText, keyBorder, fontSize = 22, bold = true) { onOperator("-") }
                }

                // Row 3: 7 | 8 | 9 | +
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    CalcKey("7", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("7") }
                    CalcKey("8", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("8") }
                    CalcKey("9", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("9") }
                    CalcKey("+", Modifier.weight(1f).height(keyHeight), mutedKeyBg, digitText, keyBorder, fontSize = 22, bold = true) { onOperator("+") }
                }

                // Row 4: 4 | 5 | 6 | =
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    CalcKey("4", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("4") }
                    CalcKey("5", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("5") }
                    CalcKey("6", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("6") }
                    CalcKey("=", Modifier.weight(1f).height(keyHeight), accentColor.copy(alpha = 0.16f), accentColor, accentColor.copy(alpha = 0.35f), fontSize = 22, bold = true, onClick = onEquals)
                }

                // Rows 5 & 6: [1 2 3 / 0 .] + tall [→] key
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    Column(
                        modifier = Modifier.weight(3f),
                        verticalArrangement = Arrangement.spacedBy(keyGap)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(keyGap)
                        ) {
                            CalcKey("1", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("1") }
                            CalcKey("2", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("2") }
                            CalcKey("3", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("3") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(keyGap)
                        ) {
                            CalcKey("0", Modifier.weight(2f).height(keyHeight), digitKeyBg, digitText, keyBorder, elevation = 1.dp) { onDigit("0") }
                            CalcKey(".", Modifier.weight(1f).height(keyHeight), digitKeyBg, digitText, keyBorder, fontSize = 22, bold = true, elevation = 1.dp) { onDigit(".") }
                        }
                    }
                    Surface(
                        onClick = onNext,
                        modifier = Modifier
                            .weight(1f)
                            .height(doubleHeight),
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Next",
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    modifier: Modifier,
    bgColor: Color,
    textColor: Color,
    borderColor: Color,
    fontSize: Int = 19,
    bold: Boolean = false,
    elevation: androidx.compose.ui.unit.Dp = 0.dp,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(0.5.dp, borderColor),
        shadowElevation = elevation
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = fontSize.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

private fun formatCalcNumber(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun evaluateAmountExpression(raw: String): String? {
    val cleaned = UrduUtils.normalizeDigits(raw)
        .replace(",", "")
        .replace(" ", "")
        .replace('×', '*')
        .replace('÷', '/')
    if (cleaned.isEmpty()) return null
    val expr = cleaned.trimEnd('+', '-', '*', '/')
    if (expr.isEmpty()) return null
    return runCatching {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            val ch = expr[i]
            if (ch in listOf('+', '-', '*', '/')) {
                tokens.add(ch.toString())
                i++
            } else {
                val start = i
                while (i < expr.length && expr[i] !in listOf('+', '-', '*', '/')) i++
                tokens.add(expr.substring(start, i))
            }
        }
        if (tokens.isEmpty()) return null
        // First pass: * and /
        val afterMulDiv = mutableListOf<String>()
        var idx = 0
        while (idx < tokens.size) {
            val tok = tokens[idx]
            if ((tok == "*" || tok == "/") && afterMulDiv.isNotEmpty() && idx + 1 < tokens.size) {
                val left = afterMulDiv.removeAt(afterMulDiv.lastIndex).toDoubleOrNull() ?: return null
                val right = tokens[idx + 1].toDoubleOrNull() ?: return null
                if (tok == "/" && right == 0.0) return null
                val res = if (tok == "*") left * right else left / right
                afterMulDiv.add(res.toString())
                idx += 2
            } else {
                afterMulDiv.add(tok)
                idx++
            }
        }
        // Second pass: + and -
        var result = afterMulDiv.firstOrNull()?.toDoubleOrNull() ?: return null
        var k = 1
        while (k + 1 < afterMulDiv.size) {
            val op = afterMulDiv[k]
            val right = afterMulDiv[k + 1].toDoubleOrNull() ?: return null
            result = if (op == "+") result + right else if (op == "-") result - right else return null
            k += 2
        }
        if (result < 0) return null
        if (result == result.toLong().toDouble()) {
            result.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", result).trimEnd('0').trimEnd('.')
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataRecycleBinSheet(
    items: List<KhataTrashItem>,
    showCustomerInfo: Boolean,
    onRestore: (KhataTrashItem) -> Unit,
    onDeleteForever: (KhataTrashItem) -> Unit,
    onEmptyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var itemToRestore by remember { mutableStateOf<KhataTrashItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.RestoreFromTrash,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = tr("ری سائیکل بن (30 دن)", "Recycle Bin (30 Days)"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr("حذف شدہ اندراجات 1 ماہ (30 دن) تک محفوظ رہتے ہیں", "Deleted entries stay recoverable for 30 days"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = { showEmptyConfirm = true }) {
                        Text(
                            tr("خالی کریں", "Empty"),
                            color = HisaabDebitRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.RestoreFromTrash,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = tr("ری سائیکل بن خالی ہے", "Recycle Bin is Empty"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr("کوئی بھی حذف شدہ کھاتہ اندراج یہاں 30 دن تک محفوظ رہے گا", "Any deleted ledger entry will remain here for 30 days"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val nowMs = System.currentTimeMillis()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        val isDebit = item.debit.isNotBlank()
                        val remainingMs = (item.deletedAtMs + HisaabRepository.KHATA_TRASH_RETENTION_MS - nowMs).coerceAtLeast(0L)
                        val daysLeft = ((remainingMs + 86_399_999L) / 86_400_000L).toInt().coerceIn(1, 30)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (showCustomerInfo && item.khataName.isNotBlank()) {
                                            Text(
                                                text = "${item.khataName}${if (item.khataCode.isNotBlank()) " (${item.khataCode})" else ""}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = item.detail.ifBlank { if (isDebit) tr("بنام اندراج", "Banam Entry") else tr("جمع اندراج", "Jama Entry") },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        LtrText(
                                            text = UrduUtils.formatDisplayDate(item.date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        LtrText(
                                            text = if (isDebit) {
                                                "${tr("بنام", "Banam")} ${UrduUtils.formatAmountString(item.debit)}"
                                            } else {
                                                "${tr("جمع", "Jama")} ${UrduUtils.formatAmountString(item.credit)}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDebit) HisaabDebitRed else HisaabCreditGreen
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = HisaabAmberBg
                                        ) {
                                            Text(
                                                text = tr("$daysLeft دن باقی", "${daysLeft}d left"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HisaabAmber,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { itemToRestore = item },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = HisaabCreditGreen,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("واپس بحال کریں", "Restore Entry"), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onDeleteForever(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, HisaabDebitRed.copy(alpha = 0.4f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = tr("مستقل حذف", "Delete Forever"), tint = HisaabDebitRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    itemToRestore?.let { target ->
        val isDebit = target.debit.isNotBlank()
        AlertDialog(
            onDismissRequest = { itemToRestore = null },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HisaabCreditGreenBg
                ) {
                    Icon(
                        Icons.Default.RestoreFromTrash,
                        contentDescription = null,
                        tint = HisaabCreditGreen,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("اندراج بحال کریں؟", "Restore Entry?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = target.detail.ifBlank { if (isDebit) tr("بنام اندراج", "Banam Entry") else tr("جمع اندراج", "Jama Entry") },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            LtrText(
                                text = UrduUtils.formatDisplayDateTime(target.date, target.time),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrText(
                                text = if (isDebit) {
                                    "${tr("بنام:", "Banam:")} ${UrduUtils.formatAmountString(target.debit)}"
                                } else {
                                    "${tr("جمع:", "Jama:")} ${UrduUtils.formatAmountString(target.credit)}"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDebit) HisaabDebitRed else HisaabCreditGreen
                            )
                        }
                    }
                    Text(
                        text = tr(
                            "کیا آپ واقعی یہ اندراج واپس کھاتے میں بحال کرنا چاہتے ہیں؟",
                            "Are you sure you want to restore this entry back to the khata?"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val restoreTarget = target
                        itemToRestore = null
                        onRestore(restoreTarget)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabCreditGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("ہاں، بحال کریں", "Yes, Restore"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { itemToRestore = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text(tr("ری سائیکل بن خالی کریں؟", "Empty Recycle Bin?"), fontWeight = FontWeight.Bold) },
            text = { Text(tr("تمام حذف شدہ اندراجات مستقل طور پر مٹ جائیں گے اور واپس نہیں آ سکیں گے۔", "All deleted entries in the bin will be permanently erased.")) },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyConfirm = false
                        onEmptyAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HisaabDebitRed, contentColor = Color.White)
                ) {
                    Text(tr("ہاں، خالی کریں", "Yes, Empty"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun CompactKhataMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LtrText(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailsBottomSheet(
    account: KhataAccount,
    entriesCount: Int,
    totalDebit: Double,
    totalCredit: Double,
    netBalance: Double,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currFull = if (account.currency == "aed") tr("درہم (AED)", "UAE Dirham (AED)") else tr("پاکستانی روپیہ (PKR)", "Pakistani Rupee (PKR)")
    val (statusLabel, statusColor, statusBg) = when {
        netBalance > 0.005 -> Triple(tr("قابلِ وصول (لینا ہے)", "Receivable"), HisaabDebitRed, HisaabDebitRedBg)
        netBalance < -0.005 -> Triple(tr("واجب الادا (دینا ہے)", "Payable"), HisaabCreditGreen, HisaabCreditGreenBg)
        else -> Triple(tr("حساب برابر", "Settled"), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        LtrText(
                            text = "${tr("کھاتہ کوڈ:", "Code:")} ${account.code}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailInfoRow(Icons.Default.Phone, tr("موبائیل نمبر", "Mobile"), account.mobile.ifBlank { tr("درج نہیں", "Not provided") })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    DetailInfoRow(Icons.Default.LocationOn, tr("پتہ / مقام", "Address"), account.address.ifBlank { tr("درج نہیں", "Not provided") })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    DetailInfoRow(Icons.Default.Description, tr("کرنسی", "Currency"), currFull)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    DetailInfoRow(Icons.Default.People, tr("کل اندراجات", "Total Entries"), entriesCount.toString())
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip(tr("کل بنام", "Total Banam"), UrduUtils.formatAmount(totalDebit), Modifier.weight(1f), HisaabDebitRedBg, HisaabDebitRed)
                MetricChip(tr("کل جمع", "Total Jama"), UrduUtils.formatAmount(totalCredit), Modifier.weight(1f), HisaabCreditGreenBg, HisaabCreditGreen)
                MetricChip(tr("خالص بقایا", "Net Balance"), UrduUtils.formatAmount(abs(netBalance)), Modifier.weight(1f), statusBg, statusColor)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.42f)
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("بند کریں", "Close"))
                }
                Button(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(0.58f)
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("کھاتہ ترمیم کریں", "Edit Account"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataEntryDetailSheet(
    account: KhataAccount,
    entry: KhataEntry,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isDebit = entry.debit.isNotBlank()
    val accentColor = if (isDebit) HisaabDebitRed else HisaabCreditGreen
    val accentDeep = if (isDebit) Color(0xFF991B1B) else Color(0xFF0F5132)
    val rawAmount = if (isDebit) entry.debit else entry.credit
    val formattedAmount = UrduUtils.formatAmountString(rawAmount).ifBlank { "0" }
    val currSymbol = if (account.currency == "aed") "AED" else "Rs"
    val words = UrduUtils.amountToUrduShort(rawAmount)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HisaabDebitRedBg
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("اندراج حذف کریں؟", "Delete Entry?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    tr(
                        "کیا آپ واقعی یہ اندراج ($currSymbol $formattedAmount) حذف کرنا چاہتے ہیں؟ یہ 30 دن تک ری سائیکل بن میں محفوظ رہے گا۔",
                        "Are you sure you want to delete this entry ($currSymbol $formattedAmount)? It will stay in the Recycle Bin for 30 days."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("ہاں، حذف کریں", "Yes, Delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteConfirm = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Gradient Top Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(accentDeep, accentColor)))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isDebit) tr("بنام اندراج", "Banam Entry") else tr("جمع اندراج", "Jama Entry"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        LtrText(
                            text = "$currSymbol $formattedAmount",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (words.isNotBlank()) {
                            Text(
                                text = words,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.18f)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = tr("بند کریں", "Close"),
                            tint = Color.White,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                }
            }

            // Details Card & Action Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailInfoRow(
                            Icons.Default.Description,
                            tr("تفصیل", "Details"),
                            entry.detail.ifBlank { tr("کوئی تفصیل نہیں", "No description") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        DetailInfoRow(
                            Icons.Default.CalendarMonth,
                            tr("تاریخ اور وقت", "Date & Time"),
                            UrduUtils.formatDisplayDateTime(entry.date, entry.time)
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        DetailInfoRow(
                            Icons.Default.Person,
                            tr("کسٹمر", "Customer"),
                            "${account.name} (${account.code})"
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HisaabDebitRed.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = HisaabDebitRedBg,
                            contentColor = HisaabDebitRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("حذف کریں", "Delete"), fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("ترمیم کریں", "Edit"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataAccountRecycleBinSheet(
    items: List<KhataAccountTrashItem>,
    onRestore: (KhataAccountTrashItem) -> Unit,
    onDeleteForever: (KhataAccountTrashItem) -> Unit,
    onEmptyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var itemToRestore by remember { mutableStateOf<KhataAccountTrashItem?>(null) }
    var itemToDeleteForever by remember { mutableStateOf<KhataAccountTrashItem?>(null) }
    val isEnglish = LocalIsEnglish.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.RestoreFromTrash,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = tr("حذف شدہ کھاتے (30 دن)", "Deleted Accounts (30 Days)"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr("حذف شدہ کسٹمر کھاتے 30 دن تک محفوظ رہتے ہیں", "Deleted customer accounts stay recoverable for 30 days"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = { showEmptyConfirm = true }) {
                        Text(
                            tr("خالی کریں", "Empty"),
                            color = HisaabDebitRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.RestoreFromTrash,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = tr("کوئی حذف شدہ کھاتہ نہیں", "No Deleted Accounts"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr("کوئی بھی حذف شدہ کسٹمر کھاتہ یہاں 30 دن تک محفوظ رہے گا", "Any deleted customer khata will remain here for 30 days"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val nowMs = System.currentTimeMillis()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        val remainingMs = (item.deletedAtMs + HisaabRepository.KHATA_TRASH_RETENTION_MS - nowMs).coerceAtLeast(0L)
                        val daysLeft = ((remainingMs + 86_399_999L) / 86_400_000L).toInt().coerceIn(1, 30)
                        val totalDebit = item.entries.sumOf { UrduUtils.parseAmount(it.debit) }
                        val totalCredit = item.entries.sumOf { UrduUtils.parseAmount(it.credit) }
                        val net = totalDebit - totalCredit
                        val currLabel = if (isEnglish) item.currency.uppercase() else UrduUtils.currencyLabel(item.currency)
                        val netColor = when {
                            net > 0.005 -> HisaabDebitRed
                            net < -0.005 -> HisaabCreditGreen
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                LtrText(
                                                    text = item.code,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        LtrText(
                                            text = "${item.entries.size} ${tr("اندراجات", "entries")}${if (item.mobile.isNotBlank()) " · ${item.mobile}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        LtrText(
                                            text = "${UrduUtils.formatAmount(abs(net))} $currLabel",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = netColor
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = HisaabAmberBg
                                        ) {
                                            Text(
                                                text = tr("$daysLeft دن باقی", "${daysLeft}d left"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HisaabAmber,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { itemToRestore = item },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = HisaabCreditGreen,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("کھاتہ بحال کریں", "Restore Account"), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { itemToDeleteForever = item },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, HisaabDebitRed.copy(alpha = 0.4f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = tr("مستقل حذف", "Delete Forever"),
                                            tint = HisaabDebitRed,
                                            modifier = Modifier.size(16.dp)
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

    itemToRestore?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToRestore = null },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HisaabCreditGreenBg
                ) {
                    Icon(
                        Icons.Default.RestoreFromTrash,
                        contentDescription = null,
                        tint = HisaabCreditGreen,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("کھاتہ بحال کریں؟", "Restore Account?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = target.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            LtrText(
                                text = "${target.code} · ${target.entries.size} ${tr("اندراجات", "entries")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = tr(
                            "کیا آپ واقعی یہ کسٹمر کھاتہ اور اس کے تمام اندراجات واپس بحال کرنا چاہتے ہیں؟",
                            "Are you sure you want to restore this customer account and all its entries?"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val restoreTarget = target
                        itemToRestore = null
                        onRestore(restoreTarget)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabCreditGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("ہاں، بحال کریں", "Yes, Restore"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { itemToRestore = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    itemToDeleteForever?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToDeleteForever = null },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HisaabDebitRedBg
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("مستقل طور پر حذف کریں؟", "Delete Permanently?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = tr(
                        "کیا آپ «${target.name}» (${target.code}) کو مستقل طور پر مٹانا چاہتے ہیں؟ یہ واپس نہیں آ سکے گا۔",
                        "Permanently erase \"${target.name}\" (${target.code})? This cannot be undone."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deleteTarget = target
                        itemToDeleteForever = null
                        onDeleteForever(deleteTarget)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("مستقل حذف کریں", "Delete Forever"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { itemToDeleteForever = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text(tr("ری سائیکل بن خالی کریں؟", "Empty Recycle Bin?"), fontWeight = FontWeight.Bold) },
            text = { Text(tr("تمام حذف شدہ کسٹمر کھاتے مستقل طور پر مٹ جائیں گے اور واپس نہیں آ سکیں گے۔", "All deleted customer accounts in the bin will be permanently erased.")) },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyConfirm = false
                        onEmptyAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HisaabDebitRed, contentColor = Color.White)
                ) {
                    Text(tr("ہاں، خالی کریں", "Yes, Empty"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}
