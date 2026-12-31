package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import com.ishtiaquddin.hisaab.data.CashBalanceTimeline
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.UiFilters
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.DateNavigatorRow
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.MetricChip
import com.ishtiaquddin.hisaab.ui.components.PrintPreviewDialog
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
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

@Composable
fun JournalScreen(
    state: HisaabState,
    filters: UiFilters,
    viewModel: HisaabViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEn = LocalIsEnglish.current
    val isReadOnly = LocalIsReadOnly.current
    val snackbarHostState = remember { SnackbarHostState() }

    val dayEntries = remember(state.journalEntries, filters.journalDate) {
        state.journalEntries.filter { it.date == filters.journalDate }
    }
    val cashTimeline = remember(state.journalEntries, state.cashCounts) {
        CashBalanceTimeline(state)
    }
    val openingCashDec = remember(cashTimeline, filters.journalDate) {
        cashTimeline.openingCashDecimal(filters.journalDate)
    }
    val openingCash = openingCashDec.toDouble()

    val (totalDebitDec, totalCreditDec, runningBalances) = remember(dayEntries, openingCashDec) {
        var dSum = java.math.BigDecimal.ZERO
        var cSum = java.math.BigDecimal.ZERO
        var bal = openingCashDec
        val runs = ArrayList<Double>(dayEntries.size)
        for (e in dayEntries) {
            val d = UrduUtils.parseAmountBigDecimal(e.debit)
            val c = UrduUtils.parseAmountBigDecimal(e.credit)
            dSum = dSum.add(d)
            cSum = cSum.add(c)
            bal = bal.add(c).subtract(d)
            runs.add(bal.toDouble())
        }
        Triple(dSum, cSum, runs)
    }
    val totalDebit = totalDebitDec.toDouble()
    val totalCredit = totalCreditDec.toDouble()
    val expectedBalance = openingCashDec.add(totalCreditDec).subtract(totalDebitDec).toDouble()

    val savedCashCount = state.cashCounts[filters.journalDate].orEmpty()
    var cashCountInput by remember(filters.journalDate) { mutableStateOf(savedCashCount) }
    var lastLocalCashCount by remember(filters.journalDate) { mutableStateOf(savedCashCount) }
    LaunchedEffect(filters.journalDate, savedCashCount) {
        if (savedCashCount != lastLocalCashCount && UrduUtils.normalizeNumericInput(cashCountInput) != savedCashCount) {
            cashCountInput = savedCashCount
            lastLocalCashCount = savedCashCount
        }
    }

    var editingEntry by remember { mutableStateOf<JournalEntry?>(null) }
    var entryToDelete by remember { mutableStateOf<JournalEntry?>(null) }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showReportPreview by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!isReadOnly) {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        showEntryDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "نیا روزنامچہ اندراج")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Date Navigator
            item {
                DateNavigatorRow(
                    isoDate = filters.journalDate,
                    onPrevDay = { viewModel.shiftJournalDate(-1) },
                    onNextDay = { viewModel.shiftJournalDate(1) },
                    onToday = { viewModel.setJournalDate(UrduUtils.todayIso()) },
                    onDatePicked = { viewModel.setJournalDate(it) }
                )
            }

            // 2. Daily Cash Overview Hero Banner (Expected Closing + Opening / Credit / Debit)
            item {
                HeroGradientCard(compact = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            tr("حسابی اختتامی بیلنس", "Expected Closing Balance"),
                            style = MaterialTheme.typography.labelMedium,
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                        )
                        LtrText(
                            text = UrduUtils.formatAmount(expectedBalance),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = HisaabGold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroMetricTile(
                            label = tr("سابقہ کیش", "Opening"),
                            value = UrduUtils.formatAmount(openingCash),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = tr("ٹوٹل جمع", "Total Credit"),
                            value = UrduUtils.formatAmount(totalCredit),
                            modifier = Modifier.weight(1f),
                            valueColor = androidx.compose.ui.graphics.Color(0xFFBBF7D0)
                        )
                        HeroMetricTile(
                            label = tr("ٹوٹل بنام", "Total Debit"),
                            value = UrduUtils.formatAmount(totalDebit),
                            modifier = Modifier.weight(1f),
                            valueColor = androidx.compose.ui.graphics.Color(0xFFFECACA)
                        )
                    }
                }
            }

            // 2.5 Report Button below Green Card (opens live Preview with JPG, PDF & Print)
            item {
                Surface(
                    onClick = { showReportPreview = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = tr("رپورٹ", "Report"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tr("رپورٹ", "Report"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Entries Section Header
            item {
                SectionHeader(
                    title = tr("روزنامچہ اندراجات", "Roznamcha Entries"),
                    count = dayEntries.size
                )
            }

            // 4. Entries List
            if (dayEntries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = tr("اس تاریخ کا کوئی روزنامچہ اندراج نہیں", "No Roznamcha Entries for This Date"),
                        subtitle = tr("بنام میں ادائیگی اور جمع میں وصولی درج کرنے کے لیے + دبائیں", "Tap + to record a debit or credit entry")
                    )
                }
            } else {
                itemsIndexed(dayEntries, key = { _, e -> e.id }) { index, entry ->
                    val runBal = runningBalances[index]
                    JournalEntryCard(
                        serialNo = index + 1,
                        entry = entry,
                        runningBalance = runBal,
                        onEdit = {
                            editingEntry = entry
                            showEntryDialog = true
                        },
                        onDelete = { entryToDelete = entry }
                    )
                }
            }

            // 5. Cash Reconciliation (نقدی کی تصدیق)
            item {
                SectionHeader(title = tr("نقدی کی تصدیق", "Cash Reconciliation"))
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = cashCountInput,
                            onValueChange = {
                                if (!isReadOnly) {
                                    cashCountInput = it
                                    lastLocalCashCount = UrduUtils.normalizeNumericInput(it)
                                    viewModel.setCashCount(filters.journalDate, it)
                                }
                            },
                            enabled = !isReadOnly,
                            readOnly = isReadOnly,
                            label = { Text(tr("موجودہ نقد بیلنس (Cash in Hand)", "Cash in Hand")) },
                            placeholder = { Text(tr("نقدی گن کر درج کریں...", "Enter physical cash count...")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (cashCountInput.isNotBlank()) {
                            val counted = UrduUtils.parseAmount(cashCountInput)
                            val diff = counted - expectedBalance
                            val (bg, fg, label) = when {
                                abs(diff) < 0.01 -> Triple(HisaabCreditGreenBg, HisaabCreditGreen, tr("✓ کیش بالکل برابر ہے (فرق: 0)", "✓ Cash balanced (Diff: 0)"))
                                diff > 0 -> Triple(HisaabAmberBg, HisaabAmber, tr("زیادتی: +${UrduUtils.formatAmount(diff)}", "Excess: +${UrduUtils.formatAmount(diff)}"))
                                else -> Triple(HisaabDebitRedBg, HisaabDebitRed, tr("کمی: ${UrduUtils.formatAmount(diff)}", "Short: ${UrduUtils.formatAmount(diff)}"))
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = bg
                            ) {
                                Text(
                                    text = label,
                                    color = fg,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }

                        Text(
                            tr(
                                "نقدی گن کر درج کریں؛ یہی موجودہ نقد بیلنس اگلے دن کا سابقہ کیش بنے گا۔",
                                "Count physical cash; this becomes tomorrow's Opening Cash."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    entryToDelete?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { entryToDelete = null },
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("اندراج حذف کریں؟", "Delete Entry?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    tr(
                        "کیا آپ واقعی روزنامچہ کا یہ اندراج (${target.detail.ifBlank { tr("اندراج", "Entry") }}) حذف کرنا چاہتے ہیں؟",
                        "Are you sure you want to delete this roznamcha entry (${target.detail.ifBlank { "Entry" }})?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delId = target.id
                        entryToDelete = null
                        viewModel.deleteJournalEntry(delId)
                        scope.launch {
                            try {
                                val res = snackbarHostState.showSnackbar(
                                    message = tr(isEn, "اندراج حذف ہو گیا", "Entry deleted"),
                                    actionLabel = tr(isEn, "واپس لائیں", "Undo"),
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.undoJournalDelete(delId)
                                }
                            } finally {
                                viewModel.discardJournalUndo(delId)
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

    if (showReportPreview) {
        var journalFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedJournalFontSize(context)) }
        val journalHtml = remember(filters.journalDate, openingCash, cashCountInput, dayEntries, journalFontPx) {
            HisaabPrintManager.buildJournalHtml(
                dateIso = filters.journalDate,
                openingCash = openingCash,
                cashCount = cashCountInput,
                entries = dayEntries,
                fontSizePx = journalFontPx
            )
        }
        PrintPreviewDialog(
            title = "${tr("روزنامچہ رپورٹ", "Roznamcha Report")} — ${UrduUtils.formatDisplayDate(filters.journalDate)}",
            html = journalHtml,
            onDismiss = { showReportPreview = false },
            onShareJpg = {
                HisaabPrintManager.shareJournalJpg(
                    context = context,
                    dateIso = filters.journalDate,
                    openingCash = openingCash,
                    cashCount = cashCountInput,
                    entries = dayEntries,
                    fontSizePx = journalFontPx
                )
            },
            onSharePdf = {
                HisaabPrintManager.shareJournalPdf(
                    context = context,
                    dateIso = filters.journalDate,
                    openingCash = openingCash,
                    cashCount = cashCountInput,
                    entries = dayEntries,
                    fontSizePx = journalFontPx
                )
            },
            onPrint = {
                HisaabPrintManager.printJournal(
                    context = context,
                    dateIso = filters.journalDate,
                    openingCash = openingCash,
                    cashCount = cashCountInput,
                    entries = dayEntries,
                    fontSizePx = journalFontPx
                )
            },
            headerContent = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.FormatSize,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("ٹیکسٹ سائز", "Text Size"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                LtrText(
                                    text = "${journalFontPx}px",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = (journalFontPx - 1).coerceIn(9, 24)
                                    journalFontPx = next
                                    HisaabPrintManager.saveJournalFontSize(context, next)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(16.dp))
                            }
                            Slider(
                                value = journalFontPx.toFloat(),
                                onValueChange = { v ->
                                    val next = v.toInt().coerceIn(9, 24)
                                    if (next != journalFontPx) {
                                        journalFontPx = next
                                        HisaabPrintManager.saveJournalFontSize(context, next)
                                    }
                                },
                                valueRange = 9f..24f,
                                steps = 14,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val next = (journalFontPx + 1).coerceIn(9, 24)
                                    journalFontPx = next
                                    HisaabPrintManager.saveJournalFontSize(context, next)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        )
    }

    if (showEntryDialog) {
        JournalEntryDialog(
            initial = editingEntry,
            defaultDate = filters.journalDate,
            onDismiss = { showEntryDialog = false },
            onSave = { entry, onError ->
                viewModel.saveJournalEntry(
                    entry = entry,
                    onSuccess = { showEntryDialog = false },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun JournalEntryCard(
    serialNo: Int,
    entry: JournalEntry,
    runningBalance: Double,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    Text(
                        text = entry.detail.ifBlank { tr("بغیر تفصیل", "No Description") },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val isReadOnly = LocalIsReadOnly.current
                if (!isReadOnly) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = tr("ترمیم", "Edit"), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = tr("حذف", "Delete"), tint = HisaabDebitRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip(
                    label = tr("بنام (ادائیگی)", "Debit (Paid)"),
                    value = UrduUtils.formatAmountString(entry.debit).ifBlank { "—" },
                    modifier = Modifier.weight(1f),
                    valueColor = if (entry.debit.isNotBlank()) HisaabDebitRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetricChip(
                    label = tr("جمع (وصولی)", "Credit (Received)"),
                    value = UrduUtils.formatAmountString(entry.credit).ifBlank { "—" },
                    modifier = Modifier.weight(1f),
                    valueColor = if (entry.credit.isNotBlank()) HisaabCreditGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetricChip(
                    label = tr("بقایا", "Balance"),
                    value = UrduUtils.formatAmount(runningBalance),
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalEntryDialog(
    initial: JournalEntry?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (JournalEntry, onError: (String) -> Unit) -> Unit
) {
    var detail by remember { mutableStateOf(initial?.detail.orEmpty()) }
    var debit by remember { mutableStateOf(initial?.debit.orEmpty()) }
    var credit by remember { mutableStateOf(initial?.credit.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val entryDate = remember { initial?.date ?: defaultDate }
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
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (initial == null) tr("نیا روزنامچہ اندراج", "New Roznamcha Entry") else tr("روزنامچہ ترمیم", "Edit Roznamcha Entry"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tr("ادائیگی (بنام) یا وصولی (جمع) درج کریں", "Enter payment (Debit) or receipt (Credit)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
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

            // Detail Card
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
                        tr("تفصیل", "Description"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it; errorMsg = null },
                        label = { Text(tr("لین دین کی تفصیل", "Transaction Details")) },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Amounts Card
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
                        tr("رقم (بنام / جمع)", "Amount (Debit / Credit)"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = debit,
                            onValueChange = { debit = it; errorMsg = null },
                            label = { Text(tr("بنام (ادائیگی)", "Debit (Paid)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = credit,
                            onValueChange = { credit = it; errorMsg = null },
                            label = { Text(tr("جمع (وصولی)", "Credit (Received)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val activeAmt = debit.ifBlank { credit }
                    val words = UrduUtils.amountToUrduShort(activeAmt)
                    if (words.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "${tr("لفظوں میں:", "In words:")} $words",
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
                val isEn = LocalIsEnglish.current
                Button(
                    onClick = {
                        if (detail.isBlank() && debit.isBlank() && credit.isBlank()) {
                            errorMsg = tr(isEn, "تفصیل یا رقم درج کریں", "Please enter description or amount")
                        } else {
                            onSave(
                                JournalEntry(
                                    id = initial?.id.orEmpty(),
                                    position = initial?.position ?: 0,
                                    date = entryDate,
                                    detail = detail.trim(),
                                    debit = debit.trim(),
                                    credit = credit.trim()
                                ),
                                { err -> errorMsg = err }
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
