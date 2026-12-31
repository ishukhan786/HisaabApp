package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.DailySummaryRow
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.Party
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.data.UNASSIGNED_PARTY_KEY
import com.ishtiaquddin.hisaab.ui.DateFilterMode
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.UiFilters
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.DateNavigatorRow
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.HisaabDatePickerDialog
import com.ishtiaquddin.hisaab.ui.components.HisaabSearchBar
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
import com.ishtiaquddin.hisaab.ui.theme.HisaabInk
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun RegisterScreen(
    state: HisaabState,
    filters: UiFilters,
    viewModel: HisaabViewModel
) {
    val context = LocalContext.current
    val isReadOnly = LocalIsReadOnly.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val knownPartyNamesTop = remember(state.parties) { state.parties.map { it.name }.toSet() }
    val hasUnassignedTop = remember(state.registerEntries, knownPartyNamesTop) {
        state.registerEntries.any { it.branch.isBlank() || it.branch !in knownPartyNamesTop }
    }
    val activeParty = remember(state.parties, filters.selectedParty, hasUnassignedTop) {
        when {
            filters.selectedParty == UNASSIGNED_PARTY_KEY && hasUnassignedTop -> UNASSIGNED_PARTY_KEY
            state.parties.any { it.name == filters.selectedParty } -> filters.selectedParty
            state.parties.isNotEmpty() -> state.parties.first().name
            hasUnassignedTop -> UNASSIGNED_PARTY_KEY
            else -> null
        }
    }
    LaunchedEffect(activeParty, filters.selectedParty) {
        if (activeParty != filters.selectedParty) {
            viewModel.selectParty(activeParty)
        }
    }

    val filteredEntries = remember(state.registerEntries, state.parties, filters) {
        viewModel.filteredRegisterEntries(state, filters)
    }
    val currencyCode = remember(state.parties, activeParty) {
        viewModel.activeCurrencyCode(state, activeParty)
    }
    val currLabel = if (LocalIsEnglish.current) currencyCode.uppercase() else UrduUtils.currencyLabel(currencyCode)
    val isDayLocked = filters.dateFilterMode == DateFilterMode.DAY &&
        state.settings.lockedDates.contains(filters.registerDate)

    var editingEntry by remember { mutableStateOf<RegisterEntry?>(null) }
    var entryToDelete by remember { mutableStateOf<RegisterEntry?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showPartyManager by remember { mutableStateOf(false) }
    var showSummaryDialog by remember { mutableStateOf(false) }
    var showRangeDialog by remember { mutableStateOf(false) }
    var showAuditPanel by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showPrintFontDialog by remember { mutableStateOf(false) }

    if (showDatePicker) {
        HisaabDatePickerDialog(
            initialIsoDate = filters.registerDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { viewModel.setRegisterDate(it) }
        )
    }

    val registerTotals = remember(filteredEntries) {
        var bal = java.math.BigDecimal.ZERO
        var aed = java.math.BigDecimal.ZERO
        var pkr = java.math.BigDecimal.ZERO
        for (r in filteredEntries) {
            if (r.balance.isNotEmpty()) bal = bal.add(UrduUtils.parseAmountBigDecimal(r.balance))
            if (r.aed.isNotEmpty()) aed = aed.add(UrduUtils.parseAmountBigDecimal(r.aed))
            if (r.pkr.isNotEmpty()) pkr = pkr.add(UrduUtils.parseAmountBigDecimal(r.pkr))
        }
        Triple(bal.toDouble(), aed.toDouble(), pkr.toDouble())
    }
    val totalBalance = registerTotals.first
    val totalAed = registerTotals.second
    val totalPkr = registerTotals.third
    val dateScopedEntries = remember(state.registerEntries, filters.dateFilterMode, filters.registerDate, filters.rangeFrom, filters.rangeTo) {
        state.registerEntries.filter { r ->
            when (filters.dateFilterMode) {
                DateFilterMode.ALL -> true
                DateFilterMode.DAY -> r.entryDate == filters.registerDate
                DateFilterMode.RANGE -> r.entryDate >= filters.rangeFrom && r.entryDate <= filters.rangeTo
            }
        }
    }
    val knownPartyNames = knownPartyNamesTop
    val hasAnyUnassigned = hasUnassignedTop
    val partyCounts = remember(dateScopedEntries, knownPartyNames) {
        dateScopedEntries.groupingBy { r ->
            if (r.branch.isBlank() || r.branch !in knownPartyNames) UNASSIGNED_PARTY_KEY else r.branch
        }.eachCount()
    }
    val allTimePartyCounts = remember(state.registerEntries) {
        state.registerEntries.groupingBy { it.branch }.eachCount()
    }
    val feePerEntry = UrduUtils.parseAmount(state.settings.auditFee)
    val totalFee = filteredEntries.size * feePerEntry
    val netAed = totalAed - totalFee

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!isDayLocked && !isReadOnly) {
                val noPartyMsg = tr("پہلے پارٹی بنائیں، پھر اندراج شامل کریں", "Create a party first before adding an entry")
                val pickPartyMsg = tr("نیا اندراج شامل کرنے کے لیے اوپر سے پارٹی منتخب کریں", "Select a party from the top bar first")
                FloatingActionButton(
                    onClick = {
                        when {
                            state.parties.isEmpty() -> {
                                scope.launch { snackbarHostState.showSnackbar(noPartyMsg) }
                                showPartyManager = true
                            }
                            activeParty == null || activeParty == UNASSIGNED_PARTY_KEY -> {
                                scope.launch { snackbarHostState.showSnackbar(pickPartyMsg) }
                            }
                            else -> {
                                editingEntry = null
                                showAddDialog = true
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "نیا اندراج")
                }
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
            // 1. Sleek Borderless Party Strip (horizontal pills + compact Manage button)
            item {
                if (state.parties.isEmpty() && !hasAnyUnassigned) {
                    Surface(
                        onClick = { if (!isReadOnly) showPartyManager = true },
                        enabled = !isReadOnly,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = tr("کوئی پارٹی موجود نہیں — نئی پارٹی بنانے کے لیے یہاں کلک کریں", "No party yet — tap here to create one"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.parties.forEach { party ->
                                val pCount = partyCounts[party.name] ?: 0
                                PartyPillItem(
                                    name = party.name,
                                    count = pCount,
                                    currencyTag = if (party.currency == "afn") "افغانی" else null,
                                    selected = activeParty == party.name,
                                    onClick = { viewModel.selectParty(party.name) }
                                )
                            }
                            if (hasAnyUnassigned) {
                                PartyPillItem(
                                    name = tr("بغیر پارٹی", "Unassigned"),
                                    count = partyCounts[UNASSIGNED_PARTY_KEY] ?: 0,
                                    currencyTag = null,
                                    selected = activeParty == UNASSIGNED_PARTY_KEY,
                                    onClick = { viewModel.selectParty(UNASSIGNED_PARTY_KEY) }
                                )
                            }
                        }
                        Surface(
                            onClick = { showPartyManager = true },
                            enabled = !isReadOnly,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = tr("پارٹیاں سنبھالیں", "Manage Parties"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(7.dp).size(18.dp)
                            )
                        }
                    }
                }
            }

            // 2. Compact Totals Hero Banner
            item {
                HeroGradientCard(compact = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (activeParty) {
                                UNASSIGNED_PARTY_KEY -> tr("بغیر پارٹی (محفوظ اندراجات)", "Unassigned Entries")
                                null -> tr("کل مجموعہ حساب", "Total Summary")
                                else -> activeParty
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = HisaabGold
                        ) {
                            Text(
                                text = tr("آرڈرز: ${filteredEntries.size}", "Orders: ${filteredEntries.size}"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = HisaabInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroMetricTile(
                            label = tr("بقایا", "Baqaya"),
                            value = UrduUtils.formatAmount(totalBalance),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = tr("درہم", "AED"),
                            value = UrduUtils.formatAmount(totalAed),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = currLabel,
                            value = UrduUtils.formatAmount(totalPkr),
                            modifier = Modifier.weight(1f),
                            valueColor = HisaabGold
                        )
                    }
                }
            }

            // 3. Single-Layer Compact Date & Mode Card (no nested box-in-box!)
            item {
                val isEn = LocalIsEnglish.current
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Inline Date Stepper Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                onClick = { viewModel.shiftRegisterDate(-1) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isEn) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                                        contentDescription = tr("پچھلا دن", "Previous Day"),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(9.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    LtrText(
                                        text = UrduUtils.formatDisplayDate(filters.registerDate),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Surface(
                                    onClick = { viewModel.shiftRegisterDate(1) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (isEn) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                                            contentDescription = tr("اگلا دن", "Next Day"),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { viewModel.setRegisterDate(UrduUtils.todayIso()) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = tr("آج", "Today"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // 3-Segment Date Mode Pill
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val modes = listOf(
                                    DateFilterMode.DAY to tr("منتخب دن", "Selected Day"),
                                    DateFilterMode.ALL to tr("تمام تاریخیں", "All Dates"),
                                    DateFilterMode.RANGE to if (filters.dateFilterMode == DateFilterMode.RANGE) {
                                        "${UrduUtils.formatDisplayDate(filters.rangeFrom).take(5)}–${UrduUtils.formatDisplayDate(filters.rangeTo).take(5)}"
                                    } else {
                                        tr("دورانیہ", "Range")
                                    }
                                )
                                modes.forEach { (mode, label) ->
                                    val selected = filters.dateFilterMode == mode
                                    Surface(
                                        onClick = {
                                            if (mode == DateFilterMode.RANGE) showRangeDialog = true
                                            else viewModel.setDateFilterMode(mode)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Clean Compact Action Toolbar (Print/PDF · Summary · Audit · Lock · Search)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showPrintFontDialog = true },
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("رپورٹ", "Report"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = { showSummaryDialog = true },
                        modifier = Modifier.weight(1.15f),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("خلاصہ", "Summary"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = { showAuditPanel = !showAuditPanel },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (showAuditPanel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (showAuditPanel) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("آڈٹ", "Audit"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (showAuditPanel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (showAuditPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                    if (filters.dateFilterMode == DateFilterMode.DAY) {
                        Surface(
                            onClick = { viewModel.toggleLockDate(filters.registerDate) },
                            enabled = !isReadOnly,
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDayLocked) HisaabAmberBg else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isDayLocked) HisaabAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            )
                        ) {
                            Icon(
                                if (isDayLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (isDayLocked) tr("دن لاک", "Locked") else tr("دن کھلا", "Unlocked"),
                                tint = if (isDayLocked) HisaabAmber else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(8.dp).size(16.dp)
                            )
                        }
                    }
                    val searchActive = showSearchBar || filters.registerSearch.isNotEmpty()
                    Surface(
                        onClick = {
                            if (searchActive && filters.registerSearch.isEmpty()) showSearchBar = false
                            else showSearchBar = !showSearchBar
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (searchActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (searchActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = tr("تلاش", "Search"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).size(16.dp)
                        )
                    }
                }
            }

            // 5. Expandable Search Bar (only shown when Search toggled or active)
            if (showSearchBar || filters.registerSearch.isNotEmpty()) {
                item {
                    HisaabSearchBar(
                        value = filters.registerSearch,
                        onValueChange = { viewModel.setRegisterSearch(it) },
                        placeholder = tr("تلاش کریں (نام، موبائیل، مقام)...", "Search (name, mobile, location)...")
                    )
                }
            }

            // 6. Expandable Audit & Rate Verification Card
            if (showAuditPanel) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        tr("جانچ پڑتال و ریٹ تصدیق", "Audit & Rate Verification"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { showAuditPanel = false },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            AuditPanelContent(
                                entryCount = filteredEntries.size,
                                totalAed = totalAed,
                                netAed = netAed,
                                totalFee = totalFee,
                                actualPkr = totalPkr,
                                currLabel = currLabel,
                                rateText = state.settings.auditRate,
                                feeText = state.settings.auditFee,
                                onUpdateParams = { r, f -> viewModel.updateAuditParams(r, f) }
                            )
                        }
                    }
                }
            }

            // 7. Entries Section Header
            item {
                SectionHeader(
                    title = tr("رجسٹر اندراجات", "Register Entries"),
                    count = filteredEntries.size
                )
            }

            // 7. Entries List
            if (filteredEntries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = if (state.parties.isEmpty()) tr("کوئی پارٹی موجود نہیں", "No Parties Found") else tr("کوئی اندراج موجود نہیں", "No Entries Found"),
                        subtitle = if (state.parties.isEmpty()) {
                            tr("اندراج شامل کرنے کے لیے پہلے نئی پارٹی بنائیں", "Create a party first before adding entries")
                        } else {
                            tr("نیا اندراج شامل کرنے کے لیے نیچے + بٹن دبائیں", "Tap + below to add a new entry")
                        }
                    )
                }
            } else {
                val partyCurrencyByName = state.parties.associate { it.name to it.currency }
                itemsIndexed(filteredEntries, key = { _, item -> item.id }) { index, entry ->
                    val rowCurr = if (entry.branch.isNotBlank()) {
                        partyCurrencyByName[entry.branch] ?: currencyCode
                    } else currencyCode
                    val entryLocked = state.settings.lockedDates.contains(entry.entryDate)
                    RegisterEntryCard(
                        serialNo = index + 1,
                        entry = entry,
                        showDate = filters.dateFilterMode != DateFilterMode.DAY,
                        showParty = false,
                        currencyCode = rowCurr,
                        isLocked = entryLocked,
                        onEdit = {
                            editingEntry = entry
                            showAddDialog = true
                        },
                        onShareReceipt = {
                            val receipt = BackupManager.formatRegisterReceiptText(
                                title = state.settings.title,
                                serialNo = index + 1,
                                entry = entry,
                                currencyCode = rowCurr
                            )
                            sharePlainText(context, "حساب رسید #${index + 1}", receipt)
                        },
                        onDelete = { entryToDelete = entry }
                    )
                }
            }
        }
    }

    entryToDelete?.let { target ->
        val deletedMsg = tr("اندراج حذف ہو گیا", "Entry deleted")
        val undoLabel = tr("واپس لائیں", "Undo")
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("اندراج حذف کریں؟", "Delete Entry?"), fontWeight = FontWeight.Bold) },
            text = {
                val label = listOf(target.sender, target.receiver).filter { it.isNotBlank() }.joinToString(" → ")
                    .ifBlank { tr("رجسٹر اندراج", "Register Entry") }
                Text(
                    tr(
                        "کیا آپ واقعی رجسٹر کا یہ اندراج ($label) حذف کرنا چاہتے ہیں؟",
                        "Are you sure you want to delete this register entry ($label)?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delId = target.id
                        entryToDelete = null
                        viewModel.deleteRegisterEntry(delId)
                        scope.launch {
                            try {
                                val res = snackbarHostState.showSnackbar(
                                    message = deletedMsg,
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.undoRegisterDelete(delId)
                                }
                            } finally {
                                viewModel.discardRegisterUndo(delId)
                            }
                        }
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(tr("ہاں، حذف کریں", "Yes, Delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { entryToDelete = null }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showAddDialog) {
        RegisterEntryDialog(
            initial = editingEntry,
            defaultDate = filters.registerDate,
            defaultBranch = activeParty.orEmpty(),
            parties = state.parties,
            onDismiss = { showAddDialog = false },
            onSave = { entry, onError, onDuplicate ->
                // The sheet stays open on a rejected save (locked day or duplicate order) so the alert/reason is shown
                viewModel.saveRegisterEntry(
                    entry = entry,
                    onSuccess = { showAddDialog = false },
                    onError = onError,
                    onDuplicate = onDuplicate
                )
            }
        )
    }

    if (showPartyManager) {
        PartyManagerDialog(
            parties = state.parties,
            partyEntryCounts = allTimePartyCounts,
            onAdd = { name, curr, onOk, onErr -> viewModel.addParty(name, curr, onOk, onErr) },
            onUpdate = { old, new, curr, onErr -> viewModel.updateParty(old, new, curr, onErr) },
            onDelete = { viewModel.deleteParty(it) },
            onDismiss = { showPartyManager = false }
        )
    }

    if (showSummaryDialog) {
        val summaryRows = remember(state.registerEntries, state.parties, activeParty) {
            viewModel.computeDailySummary(state, activeParty)
        }
        RegisterSummarySheet(
            rows = summaryRows,
            partyName = activeParty,
            currLabel = currLabel,
            initialDate = filters.registerDate,
            onSelectDate = { iso ->
                viewModel.setRegisterDate(iso)
                showSummaryDialog = false
            },
            onSelectRange = { from, to ->
                viewModel.setDateRange(from, to)
                showSummaryDialog = false
            },
            onDismiss = { showSummaryDialog = false }
        )
    }

    if (showRangeDialog) {
        DateRangeFilterDialog(
            initialFrom = filters.rangeFrom,
            initialTo = filters.rangeTo,
            onApply = { from, to ->
                viewModel.setDateRange(from, to)
                showRangeDialog = false
            },
            onDismiss = { showRangeDialog = false }
        )
    }

    if (showPrintFontDialog) {
        var regFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedRegisterFontSize(context)) }
        val dateLabel = when (filters.dateFilterMode) {
            DateFilterMode.ALL -> "تمام تاریخیں"
            DateFilterMode.DAY -> UrduUtils.formatDisplayDate(filters.registerDate)
            DateFilterMode.RANGE -> "${UrduUtils.formatDisplayDate(filters.rangeFrom)} - ${UrduUtils.formatDisplayDate(filters.rangeTo)}"
        }
        val previewHtml = remember(state.settings.title, activeParty, dateLabel, currencyCode, filteredEntries, regFontPx) {
            HisaabPrintManager.buildRegisterHtml(
                title = state.settings.title,
                partyName = activeParty,
                dateLabel = dateLabel,
                currencyCode = currencyCode,
                entries = filteredEntries,
                fontSizePx = regFontPx,
                forPreview = true
            )
        }
        PrintPreviewDialog(
            title = "${tr("رجسٹر رپورٹ", "Register Report")}${activeParty?.let { " — $it" } ?: ""}",
            html = previewHtml,
            viewportWidth = 1123,
            onDismiss = { showPrintFontDialog = false },
            onShareJpg = {
                HisaabPrintManager.shareRegisterJpg(
                    context = context,
                    title = state.settings.title,
                    partyName = activeParty,
                    dateLabel = dateLabel,
                    currencyCode = currencyCode,
                    entries = filteredEntries,
                    fontSizePx = regFontPx
                )
            },
            onSharePdf = {
                HisaabPrintManager.shareRegisterPdf(
                    context = context,
                    title = state.settings.title,
                    partyName = activeParty,
                    dateLabel = dateLabel,
                    currencyCode = currencyCode,
                    entries = filteredEntries,
                    fontSizePx = regFontPx
                )
            },
            onPrint = {
                HisaabPrintManager.printRegister(
                    context = context,
                    title = state.settings.title,
                    partyName = activeParty,
                    dateLabel = dateLabel,
                    currencyCode = currencyCode,
                    entries = filteredEntries,
                    fontSizePx = regFontPx
                )
            },
            headerContent = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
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
                                val next = (regFontPx - 1).coerceIn(8, 22)
                                regFontPx = next
                                HisaabPrintManager.saveRegisterFontSize(context, next)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(15.dp))
                        }
                        Slider(
                            value = regFontPx.toFloat(),
                            onValueChange = { v ->
                                val next = v.toInt().coerceIn(8, 22)
                                if (next != regFontPx) {
                                    regFontPx = next
                                    HisaabPrintManager.saveRegisterFontSize(context, next)
                                }
                            },
                            valueRange = 8f..22f,
                            steps = 13,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val next = (regFontPx + 1).coerceIn(8, 22)
                                regFontPx = next
                                HisaabPrintManager.saveRegisterFontSize(context, next)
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
                                text = "${regFontPx}px",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun PartyPillItem(
    name: String,
    count: Int,
    currencyTag: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            if (currencyTag != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) HisaabGold else MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = currencyTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) HisaabInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (selected) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface
            ) {
                LtrText(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun AuditPanelContent(
    entryCount: Int,
    totalAed: Double,
    netAed: Double,
    totalFee: Double,
    actualPkr: Double,
    currLabel: String,
    rateText: String,
    feeText: String,
    onUpdateParams: (String, String) -> Unit
) {
    val isReadOnly = LocalIsReadOnly.current
    var localRate by remember(rateText) { mutableStateOf(rateText) }
    var localFee by remember(feeText) { mutableStateOf(feeText) }

    val rate = UrduUtils.parseAmount(localRate)
    val calculatedPkr = if (rate > 0) netAed * rate else null
    val diff = calculatedPkr?.let { actualPkr - it }

    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = localRate,
                onValueChange = {
                    if (!isReadOnly) {
                        localRate = it
                        onUpdateParams(it, localFee)
                    }
                },
                enabled = !isReadOnly,
                label = { Text(tr("ریٹ (Rate)", "Rate")) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            OutlinedTextField(
                value = localFee,
                onValueChange = {
                    if (!isReadOnly) {
                        localFee = it
                        onUpdateParams(localRate, it)
                    }
                },
                enabled = !isReadOnly,
                label = { Text(tr("فیس / انٹری (درہم)", "Fee / Entry (AED)")) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricChip(tr("منہا فیس", "Total Fee"), "${UrduUtils.formatAmount(totalFee)} ${tr("درہم", "AED")}", Modifier.weight(1f))
            MetricChip(tr("خالص درہم", "Net AED"), UrduUtils.formatAmount(netAed), Modifier.weight(1f))
            MetricChip(
                "${tr("حسابی", "Expected")} $currLabel",
                calculatedPkr?.let { UrduUtils.formatAmount(it) } ?: "—",
                Modifier.weight(1f)
            )
        }
        if (diff != null) {
            val isBalanced = abs(diff) < 1.0
            val bg = if (isBalanced) HisaabCreditGreenBg else HisaabAmberBg
            val fg = if (isBalanced) HisaabCreditGreen else HisaabAmber
            val statusMsg = when {
                isBalanced -> tr("حساب بالکل درست ہے ($entryCount انٹریاں)", "Balanced perfectly ($entryCount entries)")
                diff > 0 -> tr("رجسٹر میں زیادتی: +${UrduUtils.formatAmount(diff)} $currLabel", "Surplus in Register: +${UrduUtils.formatAmount(diff)} $currLabel")
                else -> tr("رجسٹر میں کمی: ${UrduUtils.formatAmount(diff)} $currLabel", "Shortage in Register: ${UrduUtils.formatAmount(diff)} $currLabel")
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = bg
            ) {
                Text(
                    text = statusMsg,
                    color = fg,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun RegisterEntryCard(
    serialNo: Int,
    entry: RegisterEntry,
    showDate: Boolean,
    showParty: Boolean,
    currencyCode: String,
    isLocked: Boolean,
    onEdit: () -> Unit,
    onShareReceipt: () -> Unit,
    onDelete: () -> Unit
) {
    val currLabel = if (LocalIsEnglish.current) currencyCode.uppercase() else UrduUtils.currencyLabel(currencyCode)
    val urduWords = remember(entry.pkr) { UrduUtils.amountToUrduShort(entry.pkr) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        LtrText(
                            text = "#$serialNo",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (showParty) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = entry.branch,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (showDate) {
                        LtrText(
                            text = UrduUtils.formatDisplayDate(entry.entryDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShareReceipt, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "رسید شیئر کریں",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val isReadOnly = LocalIsReadOnly.current
                    if (!isLocked && !isReadOnly) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "ترمیم",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "حذف",
                                tint = HisaabDebitRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (entry.sender.isNotBlank() || entry.receiver.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (entry.sender.isNotBlank()) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("ارسال کنندہ", "Sender"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(entry.sender, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (entry.receiver.isNotBlank()) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("وصول کنندہ", "Receiver"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(entry.receiver, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (entry.mobile.isNotBlank() || entry.place.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (entry.mobile.isNotBlank()) {
                        LtrText(
                            text = "📞 ${entry.mobile}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.place.isNotBlank()) {
                        Text(
                            text = "📍 ${entry.place}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entry.balance.isNotBlank() || entry.balanceType.isNotBlank()) {
                    if (entry.balanceType.isBlank()) {
                        MetricChip(
                            label = tr("بقایا", "Baqaya"),
                            value = UrduUtils.formatAmountString(entry.balance),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tr("بقایا", "Baqaya"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.balanceType,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                if (entry.balance.isNotBlank()) {
                                    LtrText(
                                        text = UrduUtils.formatAmountString(entry.balance),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                MetricChip(
                    label = tr("درہم", "AED"),
                    value = UrduUtils.formatAmountString(entry.aed).ifBlank { "0" },
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = if (LocalIsEnglish.current) currencyCode.uppercase() else currLabel,
                    value = UrduUtils.formatAmountString(entry.pkr).ifBlank { "0" },
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.primary
                )
            }

            if (urduWords.isNotBlank()) {
                Text(
                    text = "لفظوں میں: $urduWords $currLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegisterEntryDialog(
    initial: RegisterEntry?,
    defaultDate: String,
    defaultBranch: String,
    parties: List<Party>,
    onDismiss: () -> Unit,
    onSave: (RegisterEntry, onError: (String) -> Unit, onDuplicate: (RegisterEntry) -> Unit) -> Unit
) {
    var sender by remember { mutableStateOf(initial?.sender.orEmpty()) }
    var mobile by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var receiver by remember { mutableStateOf(initial?.receiver.orEmpty()) }
    var place by remember { mutableStateOf(initial?.place.orEmpty()) }
    val branch = remember(initial, defaultBranch, parties) {
        when {
            initial != null && initial.branch.isNotBlank() && parties.any { it.name == initial.branch } -> initial.branch
            defaultBranch.isNotBlank() && defaultBranch != UNASSIGNED_PARTY_KEY -> defaultBranch
            initial != null && initial.branch.isNotBlank() -> initial.branch
            else -> parties.firstOrNull()?.name.orEmpty()
        }
    }
    var balance by remember { mutableStateOf(initial?.balance.orEmpty()) }
    var balanceType by remember { mutableStateOf(initial?.balanceType.orEmpty()) }
    var aed by remember { mutableStateOf(initial?.aed.orEmpty()) }
    var pkr by remember { mutableStateOf(initial?.pkr.orEmpty()) }
    var entryDate by remember { mutableStateOf(initial?.entryDate ?: defaultDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var duplicateAlertEntry by remember { mutableStateOf<RegisterEntry?>(null) }

    val activeCurr = parties.find { it.name == branch }?.currency ?: "pkr"
    val currLabelUr = UrduUtils.currencyLabel(activeCurr)
    val currLabel = if (LocalIsEnglish.current) activeCurr.uppercase() else currLabelUr
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (showDatePicker) {
        HisaabDatePickerDialog(
            initialIsoDate = entryDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { entryDate = it }
        )
    }

    if (duplicateAlertEntry != null) {
        val dup = duplicateAlertEntry!!
        val dispDate = UrduUtils.formatDisplayDate(dup.entryDate)
        val partyText = dup.branch.ifBlank { "—" }
        val namesText = listOf(dup.sender, dup.receiver).filter { it.isNotBlank() }.joinToString(" → ")
        val amtParts = buildList {
            if (dup.aed.isNotBlank()) add("AED ${UrduUtils.formatAmountString(dup.aed)}")
            if (dup.pkr.isNotBlank()) add("$currLabel ${UrduUtils.formatAmountString(dup.pkr)}")
            if (dup.balance.isNotBlank() || dup.balanceType.isNotBlank()) {
                val refTag = if (dup.balanceType.isNotBlank()) " (${dup.balanceType})" else ""
                val balVal = if (dup.balance.isNotBlank()) " ${UrduUtils.formatAmountString(dup.balance)}" else ""
                add("${tr("بقایا", "Baqaya")}$refTag$balVal")
            }
        }.joinToString(" · ")

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { duplicateAlertEntry = null },
            title = {
                Text(
                    text = tr("⚠️ ڈپلیکیٹ آرڈر موجود ہے", "⚠️ Duplicate Order Detected"),
                    fontWeight = FontWeight.ExtraBold,
                    color = HisaabDebitRed
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr(
                            "اس تاریخ ($dispDate) اور پارٹی ($partyText) میں بالکل یہی آرڈر پہلے سے محفوظ ہے:",
                            "An identical order already exists on $dispDate for party \"$partyText\":"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (namesText.isNotBlank()) {
                        Text(
                            text = "• $namesText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (amtParts.isNotBlank()) {
                        LtrText(
                            text = "• $amtParts",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = tr(
                            "ڈبل اندراج سے بچنے کے لیے یہ آرڈر دوبارہ محفوظ نہیں کیا گیا۔",
                            "To prevent duplicate records, this order was not saved again."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = HisaabDebitRed
                    )
                }
            },
            confirmButton = {
                Button(onClick = { duplicateAlertEntry = null }) {
                    Text(tr("ٹھیک ہے", "OK"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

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
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (initial == null) tr("نیا رجسٹر اندراج", "New Register Entry") else tr("اندراج میں ترمیم", "Edit Entry"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (branch.isNotBlank()) {
                            tr("پارٹی: $branch · تفصیلات درج کریں", "Party: $branch · Enter details & save")
                        } else {
                            tr("تفصیلات درج کر کے محفوظ کریں", "Enter details and save")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = "تاریخ",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        LtrText(
                            text = UrduUtils.formatDisplayDate(entryDate),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Section 1: People & Location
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
                        tr("افراد اور مقام", "People & Location"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = sender,
                        onValueChange = { sender = it; errorMsg = null },
                        label = { Text(tr("ارسال کنندہ", "Sender")) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = receiver,
                        onValueChange = { receiver = it; errorMsg = null },
                        label = { Text(tr("وصول کنندہ", "Receiver")) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it; errorMsg = null },
                            label = { Text(tr("موبائیل نمبر", "Mobile")) },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.1f)
                        )
                        OutlinedTextField(
                            value = place,
                            onValueChange = { place = it; errorMsg = null },
                            label = { Text(tr("مقام", "Location")) },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }

            // Section 2: Amounts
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
                        tr("رقم کا حساب", "Amounts"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = balanceType,
                        onValueChange = { balanceType = it; errorMsg = null },
                        label = { Text(tr("بقایا حوالہ (بقایا کے اوپر ٹیکسٹ)", "Baqaya Reference (above amount)")) },
                        placeholder = { Text(tr("مثلاً: سابقہ / حوالہ نوٹ...", "e.g. Previous / reference note...")) },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        textStyle = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = aed,
                            onValueChange = { aed = it; errorMsg = null },
                            label = { Text(tr("درہم", "AED")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = balance,
                            onValueChange = { balance = it; errorMsg = null },
                            label = { Text(tr("بقایا", "Baqaya")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = pkr,
                        onValueChange = { pkr = it; errorMsg = null },
                        label = { Text(currLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val words = UrduUtils.amountToUrduShort(pkr)
                    if (words.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "لفظوں میں: $words $currLabelUr",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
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
                        style = MaterialTheme.typography.bodySmall,
                        color = HisaabDebitRed,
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
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@Button
                        val hasContent = listOf(sender, mobile, receiver, place, balance, balanceType, aed, pkr).any { it.isNotBlank() }
                        if (branch.isBlank()) {
                            errorMsg = "اندراج کے لیے پارٹی منتخب کرنا لازمی ہے"
                        } else if (!hasContent) {
                            errorMsg = "کم از کم ایک خانہ (نام یا رقم) درج کریں"
                        } else {
                            isSaving = true
                            errorMsg = null
                            onSave(
                                RegisterEntry(
                                    id = initial?.id.orEmpty(),
                                    position = initial?.position ?: 0,
                                    entryDate = entryDate,
                                    sender = sender.trim(),
                                    mobile = mobile.trim(),
                                    receiver = receiver.trim(),
                                    place = place.trim(),
                                    branch = branch,
                                    balance = balance.trim(),
                                    aed = aed.trim(),
                                    pkr = pkr.trim(),
                                    orderType = initial?.orderType.orEmpty(),
                                    balanceType = balanceType.trim().replace(Regex("\\s+"), " ")
                                ),
                                { err ->
                                    isSaving = false
                                    errorMsg = err
                                },
                                { dup ->
                                    isSaving = false
                                    duplicateAlertEntry = dup
                                }
                            )
                        }
                    },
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

@Composable
fun PartyManagerDialog(
    parties: List<Party>,
    partyEntryCounts: Map<String, Int> = emptyMap(),
    onAdd: (String, String, () -> Unit, (String) -> Unit) -> Unit,
    onUpdate: (String, String, String, (String) -> Unit) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newCurrency by remember { mutableStateOf("pkr") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var partyPendingDelete by remember { mutableStateOf<Party?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("پارٹیاں سنبھالیں", "Manage Parties")) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        newName = it
                        errorMsg = null
                    },
                    label = { Text(tr("نئی پارٹی کا نام", "New Party Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = newCurrency == "pkr",
                        onClick = { newCurrency = "pkr" },
                        label = { Text(tr("درہم + روپیہ (PKR)", "AED + PKR")) }
                    )
                    FilterChip(
                        selected = newCurrency == "afn",
                        onClick = { newCurrency = "afn" },
                        label = { Text(tr("درہم + افغانی (AFN)", "AED + AFN")) }
                    )
                }
                Button(
                    onClick = {
                        onAdd(
                            newName,
                            newCurrency,
                            { newName = ""; errorMsg = null },
                            { errorMsg = it }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr("＋ پارٹی شامل کریں", "+ Add Party"))
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = HisaabDebitRed, style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()

                if (parties.isEmpty()) {
                    Text(tr("ابھی کوئی پارٹی نہیں بنی۔", "No parties created yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    parties.forEach { party ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(party.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (party.currency == "afn") tr("افغانی (AFN)", "Afghani (AFN)") else tr("پاکستانی روپیہ (PKR)", "Pakistani Rupee (PKR)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    TextButton(onClick = {
                                        val toggled = if (party.currency == "afn") "pkr" else "afn"
                                        onUpdate(party.name, party.name, toggled) { errorMsg = it }
                                    }) {
                                        Text(if (party.currency == "afn") tr("PKR کریں", "Set PKR") else tr("AFN کریں", "Set AFN"))
                                    }
                                    IconButton(onClick = { partyPendingDelete = party }) {
                                        Icon(Icons.Default.Delete, contentDescription = tr("حذف", "Delete"), tint = HisaabDebitRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("بند کریں", "Close")) }
        }
    )

    partyPendingDelete?.let { target ->
        val count = partyEntryCounts[target.name] ?: 0
        AlertDialog(
            onDismissRequest = { partyPendingDelete = null },
            title = { Text(tr("پارٹی حذف کریں؟", "Delete Party?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (count > 0) {
                        tr(
                            "پارٹی «${target.name}» میں $count اندراجات موجود ہیں۔ حذف کرنے پر یہ اندراجات ضائع نہیں ہوں گے بلکہ «بغیر پارٹی» سیکشن میں محفوظ رہیں گے۔ کیا آپ واقعی حذف کرنا چاہتے ہیں؟",
                            "Party \"${target.name}\" has $count register entries. Deleting it will NOT erase those entries — they will remain visible under \"Unassigned\". Delete this party?"
                        )
                    } else {
                        tr(
                            "کیا آپ واقعی پارٹی «${target.name}» حذف کرنا چاہتے ہیں؟",
                            "Are you sure you want to delete party \"${target.name}\"?"
                        )
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = target.name
                        partyPendingDelete = null
                        onDelete(name)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(tr("ہاں، حذف کریں", "Yes, Delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { partyPendingDelete = null }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}

private enum class SummaryViewTab { DAILY, MONTHLY, DATE_WISE }

private data class MonthlySummaryGroup(
    val ym: String,
    val label: String,
    val startIso: String,
    val endIso: String,
    val daysCount: Int,
    val totalCount: Int,
    val totalBalance: Double,
    val totalAed: Double,
    val totalPkr: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegisterSummarySheet(
    rows: List<DailySummaryRow>,
    partyName: String?,
    currLabel: String,
    initialDate: String,
    onSelectDate: (String) -> Unit,
    onSelectRange: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(SummaryViewTab.DAILY) }
    var rangeFrom by remember {
        mutableStateOf(rows.lastOrNull()?.date ?: initialDate)
    }
    var rangeTo by remember {
        mutableStateOf(rows.firstOrNull()?.date ?: initialDate)
    }
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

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

    val displayedDailyRows = remember(rows, activeTab, rangeFrom, rangeTo) {
        if (activeTab == SummaryViewTab.DATE_WISE) {
            rows.filter { it.date >= rangeFrom && it.date <= rangeTo }
        } else {
            rows
        }
    }

    val monthlyGroups = remember(rows) {
        val urduMonths = listOf(
            "جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون",
            "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر"
        )
        rows.groupBy { it.date.take(7) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, list) ->
                val parsed = runCatching { YearMonth.parse(ym) }.getOrNull()
                val label = if (parsed != null) {
                    "${urduMonths[parsed.monthValue - 1]} ${parsed.year}"
                } else ym
                val startIso = parsed?.atDay(1)?.toString() ?: "$ym-01"
                val endIso = parsed?.atEndOfMonth()?.toString() ?: "$ym-31"
                MonthlySummaryGroup(
                    ym = ym,
                    label = label,
                    startIso = startIso,
                    endIso = endIso,
                    daysCount = list.size,
                    totalCount = list.sumOf { it.count },
                    totalBalance = list.sumOf { it.totalBalance },
                    totalAed = list.sumOf { it.totalAed },
                    totalPkr = list.sumOf { it.totalPkr }
                )
            }
    }

    val grandTotals = remember(displayedDailyRows) {
        var c = 0
        var b = java.math.BigDecimal.ZERO
        var a = java.math.BigDecimal.ZERO
        var p = java.math.BigDecimal.ZERO
        for (row in displayedDailyRows) {
            c += row.count
            b = b.add(java.math.BigDecimal.valueOf(row.totalBalance))
            a = a.add(java.math.BigDecimal.valueOf(row.totalAed))
            p = p.add(java.math.BigDecimal.valueOf(row.totalPkr))
        }
        Pair(c, doubleArrayOf(b.toDouble(), a.toDouble(), p.toDouble()))
    }
    val grandCount = grandTotals.first
    val grandBal = grandTotals.second[0]
    val grandAed = grandTotals.second[1]
    val grandNetAed = grandAed - grandBal
    val grandPkr = grandTotals.second[2]

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                        Icons.Default.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = tr("خلاصہ حساب", "Account Summary") + (partyName?.let { " — $it" } ?: ""),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = tr("روزانہ، ماہانہ اور تاریخ کے مطابق مکمل حساب", "Daily, monthly & date-wise breakdown"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "بند کریں")
                }
            }

            // 3-Tab Segmented Selector (روزانہ | ماہانہ | تاریخ کے مطابق)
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
                    val tabs = listOf(
                        SummaryViewTab.DAILY to tr("روزانہ", "Daily"),
                        SummaryViewTab.MONTHLY to tr("ماہانہ", "Monthly"),
                        SummaryViewTab.DATE_WISE to tr("تاریخ کے مطابق", "Date-Wise")
                    )
                    tabs.forEach { (tab, label) ->
                        val selected = activeTab == tab
                        Surface(
                            onClick = { activeTab = tab },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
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

            // Date-Wise Range Controls
            if (activeTab == SummaryViewTab.DATE_WISE) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { pickingFrom = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                LtrText(
                                    text = "${tr("از:", "From:")} ${UrduUtils.formatDisplayDate(rangeFrom)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = { pickingTo = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                LtrText(
                                    text = "${tr("تا:", "To:")} ${UrduUtils.formatDisplayDate(rangeTo)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val today = UrduUtils.todayIso()
                            val todayParsed = runCatching { LocalDate.parse(today) }.getOrNull() ?: LocalDate.now()
                            val presets = listOf(
                                tr("آج", "Today") to (today to today),
                                tr("7 دن", "7 Days") to (todayParsed.minusDays(6).toString() to today),
                                tr("اس مہینے", "This Month") to (todayParsed.withDayOfMonth(1).toString() to todayParsed.withDayOfMonth(todayParsed.lengthOfMonth()).toString()),
                                tr("تمام", "All") to ((rows.lastOrNull()?.date ?: today) to (rows.firstOrNull()?.date ?: today))
                            )
                            presets.forEach { (label, pair) ->
                                FilterChip(
                                    selected = rangeFrom == pair.first && rangeTo == pair.second,
                                    onClick = {
                                        rangeFrom = pair.first
                                        rangeTo = pair.second
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Button(
                            onClick = { onSelectRange(rangeFrom, rangeTo) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("اس دورانیے کو رجسٹر میں کھولیں", "Open Date Range in Register"))
                        }
                    }
                }
            }

            // Grand Total Hero Card
            HeroGradientCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (activeTab) {
                            SummaryViewTab.DAILY -> tr("مجموعی خلاصہ (${rows.size} دن)", "Total Summary (${rows.size} days)")
                            SummaryViewTab.MONTHLY -> tr("مجموعی خلاصہ (${monthlyGroups.size} مہینے)", "Total Summary (${monthlyGroups.size} months)")
                            SummaryViewTab.DATE_WISE -> tr("منتخب دورانیہ (${displayedDailyRows.size} دن)", "Selected Range (${displayedDailyRows.size} days)")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                    Surface(shape = RoundedCornerShape(20.dp), color = HisaabGold) {
                        Text(
                            text = "${tr("آرڈرز:", "Orders:")} $grandCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HisaabInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroMetricTile(tr("بقایا", "Baqaya"), UrduUtils.formatAmount(grandBal), Modifier.weight(1f))
                    HeroMetricTile(tr("موجودہ درہم", "Net AED"), UrduUtils.formatAmount(grandNetAed), Modifier.weight(1f))
                    HeroMetricTile(currLabel, UrduUtils.formatAmount(grandPkr), Modifier.weight(1f), HisaabGold)
                }
            }

            // Scrollable List
            if (rows.isEmpty() || (activeTab == SummaryViewTab.DATE_WISE && displayedDailyRows.isEmpty())) {
                EmptyStateCard(
                    icon = Icons.Default.Assessment,
                    title = tr("کوئی ریکارڈ موجود نہیں", "No Records Found"),
                    subtitle = tr("منتخب مدت کے لیے کوئی اندراج نہیں ملا", "No entries found for the selected period")
                )
            } else {
                val balLbl = tr("بقایا", "Baqaya")
                val netAedLbl = tr("موجودہ درہم", "Net AED")
                val daysLbl = tr("دن", "days")
                val ordersLbl = tr("آرڈرز", "orders")
                val entriesLbl = tr("اندراجات", "entries")
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == SummaryViewTab.MONTHLY) {
                        itemsIndexed(monthlyGroups, key = { _, g -> g.ym }) { _, grp ->
                            val grpNetAed = grp.totalAed - grp.totalBalance
                            Card(
                                onClick = { onSelectRange(grp.startIso, grp.endIso) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = grp.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "${grp.daysCount} $daysLbl · ${grp.totalCount} $ordersLbl",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MetricChip(balLbl, UrduUtils.formatAmount(grp.totalBalance), Modifier.weight(1f))
                                        MetricChip(netAedLbl, UrduUtils.formatAmount(grpNetAed), Modifier.weight(1f))
                                        MetricChip(currLabel, UrduUtils.formatAmount(grp.totalPkr), Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(displayedDailyRows, key = { _, r -> r.date }) { _, row ->
                            val rowNetAed = row.totalAed - row.totalBalance
                            Card(
                                onClick = { onSelectDate(row.date) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LtrText(
                                            text = UrduUtils.formatDisplayDate(row.date),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "${row.count} $entriesLbl",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MetricChip(balLbl, UrduUtils.formatAmount(row.totalBalance), Modifier.weight(1f))
                                        MetricChip(netAedLbl, UrduUtils.formatAmount(rowNetAed), Modifier.weight(1f))
                                        MetricChip(currLabel, UrduUtils.formatAmount(row.totalPkr), Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                                    }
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
private fun DateRangeFilterDialog(
    initialFrom: String,
    initialTo: String,
    onApply: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var from by remember { mutableStateOf(initialFrom) }
    var to by remember { mutableStateOf(initialTo) }
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    if (pickingFrom) {
        HisaabDatePickerDialog(
            initialIsoDate = from,
            onDismiss = { pickingFrom = false },
            onDateSelected = { from = it }
        )
    }
    if (pickingTo) {
        HisaabDatePickerDialog(
            initialIsoDate = to,
            onDismiss = { pickingTo = false },
            onDateSelected = { to = it }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("تاریخ کا دورانیہ فلٹر", "Date Range Filter")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickingFrom = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${tr("تاریخ سے:", "From:")} ${UrduUtils.formatDisplayDate(from)}")
                }
                OutlinedButton(onClick = { pickingTo = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${tr("تاریخ تک:", "To:")} ${UrduUtils.formatDisplayDate(to)}")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (from <= to) onApply(from, to) else onApply(to, from)
            }) {
                Text(tr("فلٹر لگائیں", "Apply Filter"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("منسوخ", "Cancel")) }
        }
    )
}

@Composable
private fun RegisterPrintFontDialog(
    initialSizePx: Int,
    onDismiss: () -> Unit,
    onPrint: (Int) -> Unit,
    onSharePdf: (Int) -> Unit
) {
    var fontSizePx by remember { mutableStateOf(initialSizePx.coerceIn(8, 22)) }
    val presets = listOf(9, 10, 11, 12, 14, 16)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.FormatSize,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(tr("رجسٹر پرنٹ فونٹ سائز", "Register Print Font Size"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (fontSizePx > 8) fontSizePx -= 1 },
                        enabled = fontSizePx > 8,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "کم کریں", modifier = Modifier.size(18.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        LtrText(
                            text = "$fontSizePx px",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { if (fontSizePx < 22) fontSizePx += 1 },
                        enabled = fontSizePx < 22,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "زیادہ کریں", modifier = Modifier.size(18.dp))
                    }
                }

                Slider(
                    value = fontSizePx.toFloat(),
                    onValueChange = { fontSizePx = it.toInt().coerceIn(8, 22) },
                    valueRange = 8f..22f,
                    steps = 13
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = fontSizePx == preset,
                            onClick = { fontSizePx = preset },
                            label = {
                                LtrText(
                                    text = if (preset == HisaabPrintManager.DEFAULT_REGISTER_FONT_PX) "$preset (${tr("ڈیفالٹ", "Default")})" else "$preset",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("نمونہ تحریر (Preview):", "Preview:"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = tr("محمد علی — 150,000 روپے (ایک لاکھ پچاس ہزار)", "Muhammad Ali — 150,000 PKR"),
                            fontSize = fontSizePx.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSharePdf(fontSizePx) }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("PDF شیئر", "Share PDF"))
                }
                Button(onClick = { onPrint(fontSizePx) }) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("پرنٹ", "Print"))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("منسوخ", "Cancel")) }
        }
    )
}
