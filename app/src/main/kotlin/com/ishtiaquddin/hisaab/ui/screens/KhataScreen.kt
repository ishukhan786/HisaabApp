package com.ishtiaquddin.hisaab.ui.screens

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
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
import com.ishtiaquddin.hisaab.ui.theme.HisaabHeroGradient
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.MonetaryAmount
import com.ishtiaquddin.hisaab.util.UrduUtils
import java.math.BigDecimal
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class KhataSummary(
    val account: KhataAccount,
    val totalDebit: Double,
    val totalCredit: Double,
    val netBalance: Double, // positive = قابلِ وصول (لینا ہے), negative = واجب الادا (دینا ہے)
    val isOverdue30Days: Boolean,
    val lastTxDate: String? = null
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
        BackHandler { viewModel.openKhata(null) }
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
            isDark = state.settings.darkTheme,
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
    val today by viewModel.todayIso.collectAsStateWithLifecycle()
    var showAllTrashSheet by remember { mutableStateOf(false) }
    var showAllKhataReport by remember { mutableStateOf(false) }
    val summaries = remember(state.khataAccounts, state.khataEntries, today) {
        com.ishtiaquddin.hisaab.data.KhataSummaryAggregator
            .aggregate(state.khataAccounts, state.khataEntries, today)
            .map { KhataSummary(it.account, it.totalDebit, it.totalCredit, it.netBalance, it.isOverdue30Days, it.lastTxDate) }
    }

    val totalReceivables = remember(summaries) {
        summaries.filter { it.netBalance > 0.005 }.fold(BigDecimal.ZERO) { acc, s ->
            acc.add(BigDecimal.valueOf(s.netBalance))
        }
    }
    val totalPayables = remember(summaries) {
        summaries.filter { it.netBalance < -0.005 }.fold(BigDecimal.ZERO) { acc, s ->
            acc.add(BigDecimal.valueOf(abs(s.netBalance)))
        }
    }
    val netAll = totalReceivables.subtract(totalPayables)
    val totalReceivablesText = UrduUtils.formatAmount(totalReceivables)
    val totalPayablesText = UrduUtils.formatAmount(totalPayables)
    val netAllText = UrduUtils.formatAmount(netAll)

    val isDark = state.settings.darkTheme
    val emeraldAccent = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFFECFDF5)
    val payableOrange = if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
    val payableOrangeBg = if (isDark) Color(0xFF7C2D12).copy(alpha = 0.40f) else Color(0xFFFFF7ED)
    val negativeRed = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val negativeRedBg = if (isDark) Color(0xFF7F1D1D).copy(alpha = 0.40f) else Color(0xFFFEF2F2)
    val netColor = if (netAll < BigDecimal.ZERO) negativeRed else emeraldAccent
    val netBg = if (netAll < BigDecimal.ZERO) negativeRedBg else emeraldSoftBg

    var sortOrder by remember { mutableStateOf(0) } // 0=Default, 1=Highest Balance, 2=Recent, 3=Name A-Z
    var showSortMenu by remember { mutableStateOf(false) }

    val filtered = remember(summaries, filters.khataSearch, filters.khataFilterTab, sortOrder) {
        val q = filters.khataSearch.trim().lowercase()
        val base = summaries.filter { s ->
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
        when (sortOrder) {
            1 -> base.sortedByDescending { abs(it.netBalance) }
            2 -> base.sortedByDescending { it.lastTxDate ?: "" }
            3 -> base.sortedBy { it.account.name.trim().lowercase() }
            else -> base
        }
    }

    var showAccountDialog by remember { mutableStateOf(false) }
    val isReadOnly = LocalIsReadOnly.current

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!isReadOnly) {
                FloatingActionButton(
                    onClick = { showAccountDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color(0xFF047857),
                    contentColor = Color.White,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = tr("نیا کسٹمر کھاتہ", "Add Customer"),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Prominent Search Field + Recycle Bin Button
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
                            placeholder = tr("کسٹمر تلاش کریں (نام، کوڈ، موبائیل)...", "Search customer (name, code, mobile)...")
                        )
                    }
                    Surface(
                        onClick = { showAllTrashSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.khataAccountTrash.isNotEmpty()) negativeRedBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (state.khataAccountTrash.isNotEmpty()) negativeRed.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.RestoreFromTrash,
                                contentDescription = tr("حذف شدہ کھاتے", "Deleted Accounts"),
                                tint = if (state.khataAccountTrash.isNotEmpty()) negativeRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            if (state.khataAccountTrash.isNotEmpty()) {
                                LtrText(
                                    text = state.khataAccountTrash.size.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = negativeRed
                                )
                            }
                        }
                    }
                }
            }

            // 2. Khata Overview Hero Card (Restored Emerald Gradient Background)
            item {
                HeroGradientCard(compact = false) {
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
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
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
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroMetricTile(
                            label = tr("کل بنام", "Total Banam"),
                            value = totalReceivablesText,
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFFFECACA)
                        )
                        HeroMetricTile(
                            label = tr("کل جمع", "Total Jama"),
                            value = totalPayablesText,
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFFBBF7D0)
                        )
                        val isEnglishOverview = LocalIsEnglish.current
                        val netDrCrSuffix = if (isEnglishOverview) {
                            when {
                                netAll > BigDecimal("0.005") -> "Dr"
                                netAll < BigDecimal("-0.005") -> "Cr"
                                else -> ""
                            }
                        } else {
                            ""
                        }
                        HeroMetricTile(
                            label = tr("خالص بقایا", "Baqaya"),
                            value = UrduUtils.formatAmount(netAll.abs()),
                            modifier = Modifier.weight(1f),
                            valueColor = when {
                                netAll < BigDecimal.ZERO -> Color(0xFFBBF7D0)
                                netAll > BigDecimal.ZERO -> Color(0xFFFECACA)
                                else -> HisaabGold
                            },
                            valueFontScale = 1.06f,
                            valueSuffix = netDrCrSuffix
                        )
                    }
                }
            }

            // 3. Modern Customer Filter Chips with Category Counts
            item {
                val (recCount, payCount, overCount) = remember(summaries) {
                    var r = 0
                    var p = 0
                    var o = 0
                    for (s in summaries) {
                        if (s.netBalance > 0.005) r++
                        else if (s.netBalance < -0.005) p++
                        if (s.isOverdue30Days) o++
                    }
                    Triple(r, p, o)
                }
                val filterSpecs = listOf(
                    Triple(KhataFilterTab.ALL, tr("تمام کسٹمرز", "All Customers"), summaries.size),
                    Triple(KhataFilterTab.RECEIVABLES, tr("قابلِ وصول", "Receivable"), recCount),
                    Triple(KhataFilterTab.PAYABLES, tr("واجب الادا", "Payable"), payCount),
                    Triple(KhataFilterTab.OVERDUE, tr("30+ دن", "30+ Days"), overCount)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filterSpecs.forEach { (tab, label, count) ->
                        val selected = filters.khataFilterTab == tab
                        Surface(
                            onClick = { viewModel.setKhataFilterTab(tab) },
                            shape = RoundedCornerShape(22.dp),
                            color = if (selected) Color(0xFF047857) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color(0xFF047857) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    LtrText(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Customer Accounts Section Header + Quick Sort Chip + All Customers List Report Button
            item {
                val sortChipLabel = when (sortOrder) {
                    1 -> tr("زیادہ رقم", "Highest")
                    2 -> tr("تازہ ترین", "Recent")
                    3 -> tr("نام A–Z", "A–Z")
                    else -> tr("ترتیب", "Sort")
                }
                SectionHeader(
                    title = tr("کسٹمر کھاتے", "Customer Accounts"),
                    count = filtered.size,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box {
                                Surface(
                                    onClick = { showSortMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sortOrder != 0) emeraldSoftBg else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (sortOrder != 0) emeraldAccent.copy(alpha = 0.40f)
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.SwapVert,
                                            contentDescription = tr("ترتیب", "Sort"),
                                            tint = if (sortOrder != 0) emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = sortChipLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (sortOrder != 0) emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    listOf(
                                        0 to tr("عمومی ترتیب (Default)", "Default Order"),
                                        1 to tr("سب سے زیادہ بقایا (Highest)", "Highest Balance"),
                                        2 to tr("تازہ ترین اندراج (Recent)", "Recent Activity"),
                                        3 to tr("نام کے مطابق (A–Z)", "Name (A–Z)")
                                    ).forEach { (idx, label) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (sortOrder == idx) "✓ $label" else label,
                                                    fontWeight = if (sortOrder == idx) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (sortOrder == idx) emeraldAccent else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                sortOrder = idx
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = { showAllKhataReport = true },
                                shape = RoundedCornerShape(10.dp),
                                color = emeraldSoftBg,
                                border = BorderStroke(1.dp, emeraldAccent.copy(alpha = 0.30f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Description,
                                        contentDescription = tr("فہرست رپورٹ", "List Report"),
                                        tint = emeraldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr("رپورٹ", "Report"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = emeraldAccent
                                    )
                                }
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
                    val (badgeBg, badgeFg, statusLabel) = when {
                        item.netBalance > 0.005 -> Triple(negativeRedBg, negativeRed, tr("قابلِ وصول", "Receivable"))
                        item.netBalance < -0.005 -> Triple(emeraldSoftBg, emeraldAccent, tr("واجب الادا", "Payable"))
                        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, tr("برابر", "Settled"))
                    }
                    val avatarBg = if (item.isOverdue30Days) negativeRedBg else badgeBg
                    val avatarFg = if (item.isOverdue30Days) negativeRed else badgeFg
                    val avatarInitials = remember(item.account.name) {
                        val words = item.account.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        val firstChar = words.firstOrNull()?.firstOrNull()
                        when {
                            firstChar == null -> "?"
                            firstChar.code in 0x0600..0x06FF -> firstChar.toString()
                            words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
                            words[0].length >= 2 -> words[0].take(2).uppercase()
                            else -> firstChar.uppercaseChar().toString()
                        }
                    }
                    val smartDateLabel = remember(item.lastTxDate, today) {
                        val d = item.lastTxDate ?: return@remember null
                        val days = UrduUtils.daysBetween(d, today)
                        when {
                            days == 0L -> "Today"
                            days == 1L -> "Yesterday"
                            days in 2L..29L -> "${days}d ago"
                            else -> UrduUtils.formatDisplayDate(d)
                        }
                    }
                    val displayLastDate = when (smartDateLabel) {
                        "Today" -> tr("آج", "Today")
                        "Yesterday" -> tr("کل", "Yesterday")
                        null -> {
                            val opened = item.account.openedDate.trim()
                            if (opened.isNotBlank()) {
                                "${tr("کوئی اندراج نہیں", "No entries")} · ${tr("آغاز", "Opened")} ${UrduUtils.formatDisplayDate(opened)}"
                            } else {
                                tr("کوئی اندراج نہیں", "No entries")
                            }
                        }
                        else -> smartDateLabel
                    }
                    val cardBgColor = when {
                        item.netBalance > 0.005 -> if (isDark) Color(0xFF451A1A).copy(alpha = 0.35f) else Color(0xFFFFF5F5)
                        item.netBalance < -0.005 -> if (isDark) Color(0xFF064E3B).copy(alpha = 0.28f) else Color(0xFFF0FDF4)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val cardBorderColor = when {
                        item.isOverdue30Days -> negativeRed.copy(alpha = 0.30f)
                        item.netBalance > 0.005 -> negativeRed.copy(alpha = 0.22f)
                        item.netBalance < -0.005 -> emeraldAccent.copy(alpha = 0.22f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    }
                    Card(
                        onClick = { viewModel.openKhata(item.account.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBgColor),
                        border = BorderStroke(
                            width = 1.dp,
                            color = cardBorderColor
                        )
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: Circular Initials Avatar
                                Surface(
                                    shape = CircleShape,
                                    color = avatarBg,
                                    border = BorderStroke(1.dp, avatarFg.copy(alpha = 0.22f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = avatarInitials,
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = avatarFg,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(Modifier.width(11.dp))

                                // Center: Customer Name + Code · Last Date & Overdue Badge
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = item.account.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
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
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (item.account.code.isNotBlank()) {
                                            LtrText(
                                                text = item.account.code,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "·",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.AccessTime,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = displayLastDate,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.isOverdue30Days) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = negativeRedBg
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .background(negativeRed, CircleShape)
                                                    )
                                                    Text(
                                                        text = tr("زائد المعیاد", "Overdue"),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = negativeRed
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.width(10.dp))

                                // Right: Outstanding Balance + Status Pill
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LtrText(
                                        text = UrduUtils.formatAmount(abs(item.netBalance)),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 15.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeFg
                                    )
                                    Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.SemiBold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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
            onShareJpg = { filteredAccounts, filterLabel, fontSizePx ->
                HisaabPrintManager.shareAllKhataListJpg(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel,
                    fontSizePx = fontSizePx
                )
            },
            onSharePdf = { filteredAccounts, filterLabel, fontSizePx ->
                HisaabPrintManager.shareAllKhataListPdf(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel,
                    fontSizePx = fontSizePx
                )
            },
            onPrint = { filteredAccounts, filterLabel, fontSizePx ->
                HisaabPrintManager.printAllKhataList(
                    context = context,
                    title = state.settings.title,
                    accounts = filteredAccounts,
                    entries = state.khataEntries,
                    filterLabel = filterLabel,
                    fontSizePx = fontSizePx
                )
            }
        )
    }

    if (showAccountDialog) {
        KhataAccountDialog(
            initial = null,
            suggestedCode = UrduUtils.nextKhataCode(
                state.khataAccounts.map { it.code } + state.khataAccountTrash.map { it.code }
            ),
            onDismiss = { showAccountDialog = false },
            onSave = { acc, onErr ->
                viewModel.saveKhataAccount(acc, onSuccess = { showAccountDialog = false }, onError = onErr)
            }
        )
    }
}

@Composable
private fun KhataOverviewMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    valueFontScale: Float = 1.0f,
    valueSuffix: String? = null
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
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (valueSuffix.isNullOrBlank()) {
                AutoSizeLtrText(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = (13.5f * valueFontScale).sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor,
                    maxFontSize = (13.5f * valueFontScale).sp,
                    minFontSize = (10.5f * valueFontScale).sp
                )
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        AutoSizeLtrText(
                            text = value,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = (13.5f * valueFontScale).sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = valueColor,
                            maxFontSize = (13.5f * valueFontScale).sp,
                            minFontSize = (10.5f * valueFontScale).sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = valueSuffix,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = valueColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KhataDetailView(
    account: KhataAccount,
    entries: List<KhataEntry>,
    trashItems: List<KhataTrashItem>,
    isDark: Boolean = false,
    onBack: () -> Unit,
    viewModel: HisaabViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currLabel = UrduUtils.currencyLabel(account.currency)
    val ledgerMetrics = remember(entries) {
        val balances = DoubleArray(entries.size)
        var dSum = BigDecimal.ZERO
        var cSum = BigDecimal.ZERO
        var bal = BigDecimal.ZERO
        for (i in entries.indices) {
            val e = entries[i]
            val d = UrduUtils.parseAmountBigDecimal(e.debit)
            val c = UrduUtils.parseAmountBigDecimal(e.credit)
            dSum = dSum.add(d)
            cSum = cSum.add(c)
            bal = bal.add(d).subtract(c)
            balances[i] = bal.toDouble()
        }
        Triple(dSum.toDouble(), cSum.toDouble(), balances)
    }
    val totalDebit = ledgerMetrics.first
    val totalCredit = ledgerMetrics.second
    val runningBalances = ledgerMetrics.third
    val netBalance = totalDebit - totalCredit

    var txSearch by remember(account.id) { mutableStateOf("") }
    // Store primitive indices newest-first so 100k entries allocate 0 Pair objects during idle scrolling
    val visibleIndices = remember(entries, txSearch) {
        val q = txSearch.trim().lowercase()
        if (q.isEmpty()) {
            IntArray(entries.size) { entries.lastIndex - it }
        } else {
            val matched = ArrayList<Int>()
            for (i in entries.lastIndex downTo 0) {
                val e = entries[i]
                if (e.detail.lowercase().contains(q) ||
                    e.date.contains(q) ||
                    UrduUtils.formatDisplayDate(e.date).lowercase().contains(q) ||
                    e.debit.contains(q) ||
                    e.credit.contains(q)
                ) {
                    matched.add(i)
                }
            }
            matched.toIntArray()
        }
    }

    val emeraldAccent = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFECFDF5)
    val debitRed = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val debitSoftBg = if (isDark) Color(0xFF7F1D1D).copy(alpha = 0.36f) else Color(0xFFFEF2F2)
    val payableOrange = if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
    val payableSoftBg = if (isDark) Color(0xFF7C2D12).copy(alpha = 0.38f) else Color(0xFFFFF7ED)
    val netColor = when {
        netBalance > 0.005 -> debitRed
        netBalance < -0.005 -> emeraldAccent
        else -> emeraldAccent
    }
    val netSoftBg = when {
        netBalance > 0.005 -> debitSoftBg
        netBalance < -0.005 -> emeraldSoftBg
        else -> emeraldSoftBg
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
    val uiPrefs = remember { context.getSharedPreferences("hisaab_ui_prefs", android.content.Context.MODE_PRIVATE) }
    var ledgerFontSp by remember { mutableIntStateOf(uiPrefs.getInt("khata_ledger_font_sp", 14).coerceIn(10, 22)) }
    var showTextSizeBar by remember { mutableStateOf(false) }
    val isReadOnlyDetail = LocalIsReadOnly.current

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // 1. Unified Customer Profile Header + Financial Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Profile Header Strip (Restored Emerald Gradient Background)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HisaabHeroGradient)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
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
                                Surface(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = tr("واپس", "Back"),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = account.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 18.sp,
                                            textDirection = TextDirection.Content
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val headerOpenedIso = remember(account.openedDate, entries) {
                                        account.openedDate.ifBlank { entries.minOfOrNull { it.date }.orEmpty() }
                                    }
                                    val headerOpenedText = remember(headerOpenedIso, account.openedTime) {
                                        if (headerOpenedIso.isBlank()) ""
                                        else {
                                            val dStr = UrduUtils.formatDisplayDate(headerOpenedIso)
                                            val tStr = UrduUtils.formatDisplayTime(account.openedTime)
                                            if (account.openedDate.isNotBlank() && tStr.isNotBlank()) "$dStr · $tStr" else dStr
                                        }
                                    }
                                    LtrText(
                                        text = if (headerOpenedText.isNotBlank()) {
                                            "${tr("کوڈ:", "Code:")} ${account.code} · ${tr("آغاز:", "Opened:")} $headerOpenedText"
                                        } else {
                                            tr("کوڈ: ${account.code}", "Code: ${account.code}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HisaabGold
                                    )
                                }
                            }
                            Surface(
                                onClick = { showCustomerDetails = true },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = tr("تفصیلات", "Details"),
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = tr("تفصیلات", "Details"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        // 3-Metric Financial Summary Dashboard
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KhataOverviewMetricTile(
                                label = tr("کل بنام", "Total Banam"),
                                value = UrduUtils.formatAmount(totalDebit),
                                valueColor = debitRed,
                                containerColor = debitSoftBg,
                                modifier = Modifier.weight(1f)
                            )
                            KhataOverviewMetricTile(
                                label = tr("کل جمع", "Total Jama"),
                                value = UrduUtils.formatAmount(totalCredit),
                                valueColor = emeraldAccent,
                                containerColor = emeraldSoftBg,
                                modifier = Modifier.weight(1f)
                            )
                            KhataOverviewMetricTile(
                                label = tr("خالص بقایا", "Baqaya"),
                                value = UrduUtils.formatAmount(abs(netBalance)),
                                valueColor = netColor,
                                containerColor = netSoftBg,
                                modifier = Modifier.weight(1f),
                                valueFontScale = if (netBalance >= 0) 1.05f else 1.0f,
                                valueSuffix = when {
                                    netBalance > 0.005 -> "Dr"
                                    netBalance < -0.005 -> "Cr"
                                    else -> null
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // 2. Compact Labeled Action Toolbar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showPrintDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = emeraldSoftBg,
                        border = BorderStroke(1.dp, emeraldAccent.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = tr("رپورٹ", "Report"),
                                tint = emeraldAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tr("رپورٹ", "Report"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = emeraldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = { showTrashSheet = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (trashItems.isNotEmpty()) payableSoftBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (trashItems.isNotEmpty()) payableOrange.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.RestoreFromTrash,
                                contentDescription = tr("ری سائیکل بن", "Trash"),
                                tint = if (trashItems.isNotEmpty()) payableOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (trashItems.isNotEmpty()) {
                                    "${tr("بن", "Trash")} (${trashItems.size})"
                                } else {
                                    tr("ری سائیکل بن", "Trash")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (trashItems.isNotEmpty()) payableOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = { showTextSizeBar = !showTextSizeBar },
                        shape = RoundedCornerShape(10.dp),
                        color = if (showTextSizeBar) emeraldSoftBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (showTextSizeBar) emeraldAccent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.size(width = 44.dp, height = 36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.FormatSize,
                                contentDescription = tr("ٹیکسٹ سائز", "Text Size"),
                                tint = if (showTextSizeBar) emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { if (!isReadOnlyDetail) showDeleteAccountConfirm = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isReadOnlyDetail) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else debitSoftBg,
                        border = BorderStroke(
                            1.dp,
                            if (isReadOnlyDetail) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else debitRed.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = tr("کھاتہ حذف", "Delete"),
                                tint = if (isReadOnlyDetail) debitRed.copy(alpha = 0.35f) else debitRed,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tr("حذف", "Delete"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isReadOnlyDetail) debitRed.copy(alpha = 0.35f) else debitRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // 2.5 Collapsible Ledger Text Size Control (- / Slider / +)
            if (showTextSizeBar) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, emeraldAccent.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.FormatSize,
                                contentDescription = null,
                                tint = emeraldAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = tr("سائز", "Size"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = {
                                    val next = (ledgerFontSp - 1).coerceIn(10, 22)
                                    ledgerFontSp = next
                                    uiPrefs.edit().putInt("khata_ledger_font_sp", next).apply()
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                            }
                            Slider(
                                value = ledgerFontSp.toFloat(),
                                onValueChange = { v ->
                                    val next = v.toInt().coerceIn(10, 22)
                                    ledgerFontSp = next
                                    uiPrefs.edit().putInt("khata_ledger_font_sp", next).apply()
                                },
                                valueRange = 10f..22f,
                                steps = 11,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val next = (ledgerFontSp + 1).coerceIn(10, 22)
                                    ledgerFontSp = next
                                    uiPrefs.edit().putInt("khata_ledger_font_sp", next).apply()
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                            }
                            LtrText(
                                text = "${ledgerFontSp}sp",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = emeraldAccent
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            // 3. Compact Transaction Search (when entries exist — fast local filtering without altering running balances)
            if (entries.isNotEmpty()) {
                item {
                    HisaabSearchBar(
                        value = txSearch,
                        onValueChange = { txSearch = it },
                        placeholder = tr("اندراج تلاش کریں (تفصیل، تاریخ، رقم)...", "Search entries (details, date, amount)..."),
                        compact = true
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Description,
                        title = tr("ابھی کوئی اندراج نہیں", "No Transactions Yet"),
                        subtitle = tr("نیا بنام یا جمع اندراج شامل کرنے کے لیے نیچے بٹن دبائیں", "Tap Banam or Jama Entry below to record a transaction")
                    )
                }
            } else if (visibleIndices.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = tr("کوئی اندراج نہیں ملا", "No Matching Entries"),
                        subtitle = tr("تلاش کے الفاظ تبدیل کر کے دوبارہ کوشش کریں", "Try a different search term")
                    )
                }
            } else {
                // 4. Refined 3-Column Transaction Ledger Table Header (RTL: تفصیل | بنام | جمع)
                item {
                    val banamHeaderBg = debitRed.copy(alpha = if (isDark) 0.14f else 0.07f)
                    val jamaHeaderBg = emeraldAccent.copy(alpha = if (isDark) 0.14f else 0.07f)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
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
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = tr("تفصیل", "Details"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(banamHeaderBg)
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("بنام", "Banam"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = debitRed
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(jamaHeaderBg)
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("جمع", "Jama"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = emeraldAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // Transaction Ledger Rows
                val rowBanamBg = debitRed.copy(alpha = if (isDark) 0.10f else 0.055f)
                val rowJamaBg = emeraldAccent.copy(alpha = if (isDark) 0.10f else 0.055f)
                val rowBalRedBg = debitRed.copy(alpha = if (isDark) 0.18f else 0.10f)
                val rowBalGreenBg = emeraldAccent.copy(alpha = if (isDark) 0.18f else 0.10f)
                items(
                    count = visibleIndices.size,
                    key = { idx -> entries[visibleIndices[idx]].id },
                    contentType = { "khata_entry" }
                ) { idx ->
                    val origIdx = visibleIndices[idx]
                    val entry = entries[origIdx]
                    val runBal = runningBalances[origIdx]
                    val isLast = idx == visibleIndices.lastIndex
                    val balBg = when {
                        runBal > 0.005 -> rowBalRedBg
                        runBal < -0.005 -> rowBalGreenBg
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val balColor = when {
                        runBal > 0.005 -> debitRed
                        runBal < -0.005 -> emeraldAccent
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
                            shape = if (isLast) RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp) else RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 1. Details Column: Date/Time + Description + Running Balance Pill
                                val subFont = (ledgerFontSp - 3).coerceAtLeast(8).sp
                                Column(
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AutoSizeLtrText(
                                        text = UrduUtils.formatDisplayDateTime(entry.date, entry.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxFontSize = subFont,
                                        minFontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = ledgerFontSp.sp,
                                                lineHeight = (ledgerFontSp + 5).sp,
                                                textDirection = TextDirection.Content
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = balBg
                                    ) {
                                        AutoSizeLtrText(
                                            text = if (balSign.isNotEmpty()) {
                                                "$balPrefix ${UrduUtils.formatAmount(abs(runBal))} ($balSign)"
                                            } else {
                                                "$balPrefix 0"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            maxFontSize = subFont,
                                            minFontSize = 8.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = balColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(0.6.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                )

                                // 2. Banam Column (Soft Red Wash, Tabular Numerals)
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(rowBanamBg)
                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (entry.debit.isNotBlank()) {
                                        AutoSizeLtrText(
                                            text = UrduUtils.formatAmountString(entry.debit),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            maxFontSize = ledgerFontSp.sp,
                                            minFontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = debitRed
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(0.6.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                )

                                // 3. Jama Column (Soft Emerald Wash, Tabular Numerals)
                                Box(
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                        .background(rowJamaBg)
                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (entry.credit.isNotBlank()) {
                                        AutoSizeLtrText(
                                            text = UrduUtils.formatAmountString(entry.credit),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            maxFontSize = ledgerFontSp.sp,
                                            minFontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = emeraldAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

            // Floating Banam & Jama buttons over transparent background
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        editingEntry = null
                        entryDialogDefaultDebit = true
                        showEntryDialog = true
                    },
                    enabled = !isReadOnlyDetail,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    enabled = !isReadOnlyDetail,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF047857),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
        val effectiveOpenedIso = remember(account.openedDate, entries) {
            account.openedDate.ifBlank { entries.minOfOrNull { it.date }.orEmpty() }
        }
        CustomerDetailsBottomSheet(
            account = account,
            openedIsoDate = effectiveOpenedIso,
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
    val today = remember(account.id, entries.size) { UrduUtils.todayIso() }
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
    onShareJpg: (List<KhataAccount>, String, Int) -> Unit,
    onSharePdf: (List<KhataAccount>, String, Int) -> Unit,
    onPrint: (List<KhataAccount>, String, Int) -> Unit
) {
    val context = LocalContext.current
    var filterMode by remember { mutableStateOf(AllKhataReportFilter.ALL) }
    var fontSizePx by remember { mutableIntStateOf(HisaabPrintManager.getSavedAllKhataFontSize(context)) }

    val balancesByAccount = remember(accounts, entries) {
        val grouped = entries.groupBy { it.khataId }
        accounts.associate { acc ->
            val rows = grouped[acc.id].orEmpty()
            val net = rows.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
            acc.id to net
        }
    }

    val filteredAccounts = remember(accounts, balancesByAccount, filterMode) {
        accounts.filter { acc ->
            val net = balancesByAccount[acc.id] ?: 0.0
            when (filterMode) {
                AllKhataReportFilter.ALL -> true
                AllKhataReportFilter.RECEIVABLE -> net > 0.005
                AllKhataReportFilter.PAYABLE -> net < -0.005
            }
        }
    }

    val filterLabelUr = when (filterMode) {
        AllKhataReportFilter.ALL -> "تمام کھاتے"
        AllKhataReportFilter.RECEIVABLE -> "قابلِ وصول (لینا ہے)"
        AllKhataReportFilter.PAYABLE -> "واجب الادا (دینا ہے)"
    }

    val html = remember(title, filteredAccounts, entries, filterLabelUr, fontSizePx) {
        HisaabPrintManager.buildAllKhataListHtml(
            title = title,
            accounts = filteredAccounts,
            entries = entries,
            filterLabel = filterLabelUr,
            fontSizePx = fontSizePx
        )
    }

    PrintPreviewDialog(
        title = tr("تمام کھاتوں کی فہرست", "All Customers List Report"),
        html = html,
        onDismiss = onDismiss,
        onShareJpg = { onShareJpg(filteredAccounts, filterLabelUr, fontSizePx) },
        onSharePdf = { onSharePdf(filteredAccounts, filterLabelUr, fontSizePx) },
        onPrint = { onPrint(filteredAccounts, filterLabelUr, fontSizePx) },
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
                // Text Size Control (- / Slider / +)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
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
                            text = tr("ٹیکسٹ سائز", "Text Size"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = {
                                val next = (fontSizePx - 1).coerceIn(9, 24)
                                fontSizePx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                        }
                        Slider(
                            value = fontSizePx.toFloat(),
                            onValueChange = { v ->
                                val next = v.toInt().coerceIn(9, 24)
                                fontSizePx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            valueRange = 9f..24f,
                            steps = 14,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val next = (fontSizePx + 1).coerceIn(9, 24)
                                fontSizePx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                        }
                        LtrText(
                            text = "${fontSizePx}px",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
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
    val openedDate = remember(initial) {
        initial?.openedDate?.takeIf { UrduUtils.isValidIsoDate(it) } ?: UrduUtils.todayIso()
    }
    val openedTime = remember(initial) {
        initial?.openedTime?.takeIf { it.isNotBlank() } ?: if (initial == null) UrduUtils.nowTime24() else ""
    }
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
                            if (initial == null) Text(tr("ہر نئے کھاتے کا کوڈ خود بنتا ہے (KH-0001)", "Auto-generated code (KH-0001)"))
                        },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (initial == null || initial.openedDate.isNotBlank()) {
                        val dispOpened = buildString {
                            append(UrduUtils.formatDisplayDate(openedDate))
                            val tStr = UrduUtils.formatDisplayTime(openedTime)
                            if (tStr.isNotBlank()) {
                                append(" · ")
                                append(tStr)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tr("کھاتہ آغاز (خودکار)", "Opened (Locked)"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LtrText(
                                    text = dispOpened,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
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
                                    currency = currency,
                                    openedDate = openedDate,
                                    openedTime = openedTime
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
        val updated = applyCalcPercent(amount)
        if (updated != null) {
            amount = updated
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
                        val displayAmount = if (amount.isEmpty()) "0" else UrduUtils.formatPakistaniExpression(amount)
                        val amountScrollState = rememberScrollState()
                        LaunchedEffect(displayAmount) {
                            amountScrollState.scrollTo(amountScrollState.maxValue)
                        }
                        val amountFontSize = when {
                            displayAmount.length <= 14 -> 24.sp
                            displayAmount.length <= 19 -> 20.sp
                            displayAmount.length <= 25 -> 17.sp
                            else -> 15.sp
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(amountScrollState),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = displayAmount,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontSize = amountFontSize,
                                            lineHeight = (amountFontSize.value + 6f).sp,
                                            fontWeight = FontWeight.Bold,
                                            textDirection = TextDirection.Ltr
                                        ),
                                        color = if (amount.isEmpty()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasOperator && liveEval != null) {
                                    val liveEvalScroll = rememberScrollState()
                                    val liveEvalText = "= ${UrduUtils.formatPakistaniNumber(liveEval)}"
                                    LaunchedEffect(liveEvalText) {
                                        liveEvalScroll.scrollTo(liveEvalScroll.maxValue)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(liveEvalScroll),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        LtrText(
                                            text = liveEvalText,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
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
                val resolvedForWords = remember(amount) { evaluateAmountExpression(amount) ?: amount }
                val words = remember(resolvedForWords) { UrduUtils.amountToUrduShort(resolvedForWords) }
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
    return kotlin.math.round(value).toLong().toString()
}

/**
 * Formats an intermediate calculator number (such as percentage results like 0.02 or 7.5)
 * without prematurely rounding small decimals to 0.
 */
internal fun formatCalcDecimal(value: Double): String {
    if (!value.isFinite()) return "0"
    val bd = java.math.BigDecimal.valueOf(value)
        .setScale(6, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros()
    return if (bd.compareTo(java.math.BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
}

/**
 * Applies the `%` key like a standard accounting calculator:
 * - `10000 + 5` -> `10000+500` (= 10,500)
 * - `10000 - 10` -> `10000-1000` (= 9,000)
 * - `50000 × 2.5` -> `50000×0.025` (= 1,250)
 * - `1000 ÷ 10` -> `1000÷0.1` (= 10,000)
 * - `50` -> `0.5`
 */
internal fun applyCalcPercent(raw: String): String? {
    val trimmed = UrduUtils.normalizeDigits(raw).replace(",", "").trim()
    if (trimmed.isEmpty()) return null
    val ops = charArrayOf('+', '-', '×', '*', '÷', '/')
    val lastOpIdx = trimmed.lastIndexOfAny(ops)
    return if (lastOpIdx > 0 && lastOpIdx < trimmed.lastIndex) {
        val opChar = trimmed[lastOpIdx]
        val baseStr = trimmed.substring(0, lastOpIdx)
        val pctStr = trimmed.substring(lastOpIdx + 1)
        val baseVal = evaluateAmountExpressionRaw(baseStr) ?: return null
        val pctVal = pctStr.toDoubleOrNull() ?: return null
        val computed = if (opChar == '+' || opChar == '-') {
            baseVal * (pctVal / 100.0)
        } else {
            pctVal / 100.0
        }
        "$baseStr$opChar${formatCalcDecimal(computed)}"
    } else {
        val v = trimmed.toDoubleOrNull() ?: return null
        formatCalcDecimal(v / 100.0)
    }
}

internal fun evaluateAmountExpressionRaw(raw: String): Double? {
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
        if (!result.isFinite() || result < 0) return null
        result
    }.getOrNull()
}

internal fun evaluateAmountExpression(raw: String): String? {
    val result = evaluateAmountExpressionRaw(raw) ?: return null
    return kotlin.math.round(result).toLong().toString()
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
                val isReadOnlyTrash = LocalIsReadOnly.current
                if (items.isNotEmpty() && !isReadOnlyTrash) {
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
                                    val isReadOnlyTrashItem = LocalIsReadOnly.current
                                    Button(
                                        onClick = { itemToRestore = item },
                                        enabled = !isReadOnlyTrashItem,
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
                                        enabled = !isReadOnlyTrashItem,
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
    openedIsoDate: String,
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
                    DetailInfoRow(
                        Icons.Default.CalendarMonth,
                        tr("کھاتہ کھولنے کی تاریخ و وقت", "Account Opened"),
                        if (openedIsoDate.isNotBlank()) {
                            val d = UrduUtils.formatDisplayDate(openedIsoDate)
                            val t = UrduUtils.formatDisplayTime(account.openedTime)
                            if (account.openedDate.isNotBlank() && t.isNotBlank()) "$d · $t" else d
                        } else {
                            tr("درج نہیں", "Not provided")
                        }
                    )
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
                val isReadOnlyEditAcc = LocalIsReadOnly.current
                Button(
                    onClick = onEdit,
                    enabled = !isReadOnlyEditAcc,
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
        Dialog(onDismissRequest = { showDeleteConfirm = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Gradient Crimson Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF991B1B), Color(0xFFDC2626))
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = tr("اندراج حذف کریں؟", "Delete Entry?"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            if (account.name.isNotBlank()) {
                                Text(
                                    text = account.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Body: Entry Preview Card + 30-Day Recycle Bin Pill + Action Buttons
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Entry Summary Preview Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accentColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (isDebit) tr("بنام (Banam)", "Banam (Debit)") else tr("جمع (Jama)", "Jama (Credit)"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    val dateTimeLabel = UrduUtils.formatDisplayDateTime(entry.date, entry.time)
                                    LtrText(
                                        text = dateTimeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LtrText(
                                    text = "$currSymbol $formattedAmount",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentColor
                                )
                                if (entry.detail.isNotBlank()) {
                                    Text(
                                        text = entry.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // 30-Day Recycle Bin Guarantee Strip
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = HisaabAmberBg.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, HisaabAmber.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestoreFromTrash,
                                    contentDescription = null,
                                    tint = HisaabAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr(
                                        "یہ اندراج 30 دن تک ری سائیکل بن میں محفوظ رہے گا اور آپ اسے واپس بحال کر سکیں گے۔",
                                        "Saved in Recycle Bin for 30 days — you can restore it anytime."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = false },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Text(
                                    tr("منسوخ", "Cancel"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Button(
                                onClick = {
                                    showDeleteConfirm = false
                                    onDelete()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HisaabDebitRed,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    tr("ہاں، حذف کریں", "Yes, Delete"),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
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
                            text = formattedAmount,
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
                    val isReadOnlyEntrySheet = LocalIsReadOnly.current
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isReadOnlyEntrySheet,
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
                        enabled = !isReadOnlyEntrySheet,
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
                val isReadOnlyTrash = LocalIsReadOnly.current
                if (items.isNotEmpty() && !isReadOnlyTrash) {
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
                                            text = UrduUtils.formatAmount(abs(net)),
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
                                    val isReadOnlyAccTrashItem = LocalIsReadOnly.current
                                    Button(
                                        onClick = { itemToRestore = item },
                                        enabled = !isReadOnlyAccTrashItem,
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
                                        enabled = !isReadOnlyAccTrashItem,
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
