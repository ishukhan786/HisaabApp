package com.ishtiaquddin.hisaab.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.RegisterEntry
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil

object HisaabPrintManager {

    // Retain a reference while the WebView loads, so it is not collected before the print hand-off
    private var activeWebView: WebView? = null
    // Background I/O executor so PDF serialization and JPEG compression never stall the main thread
    private val reportIoExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "HisaabReportIO").apply { isDaemon = true }
    }

    private const val CALIBRI_FONT_CSS = """
              @font-face {
                font-family: 'Calibri';
                src: url('file:///android_asset/fonts/calibri.ttf') format('truetype');
                font-weight: 400;
                font-style: normal;
              }
              @font-face {
                font-family: 'Calibri';
                src: url('file:///android_asset/fonts/calibri_bold.ttf') format('truetype');
                font-weight: 700;
                font-style: normal;
              }
              *, html, body, table, th, td, div, span, h1, p, b {
                font-family: 'Calibri', sans-serif !important;
                -webkit-text-size-adjust: none !important;
                text-size-adjust: none !important;
                max-height: 999999px;
              }
    """

    private const val PREFS_NAME = "hisaab_print_prefs"
    private const val KEY_REGISTER_FONT_PX = "register_font_size_px"
    private const val KEY_JOURNAL_FONT_PX = "journal_font_size_px"
    private const val KEY_KHATA_FONT_PX = "khata_font_size_px"
    private const val KEY_ALL_KHATA_FONT_PX = "all_khata_font_size_px"
    const val DEFAULT_REGISTER_FONT_PX = 11
    const val DEFAULT_JOURNAL_FONT_PX = 15
    const val DEFAULT_KHATA_FONT_PX = 13
    const val DEFAULT_ALL_KHATA_FONT_PX = 14

    fun getSavedRegisterFontSize(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_REGISTER_FONT_PX, DEFAULT_REGISTER_FONT_PX)
            .coerceIn(8, 22)

    fun saveRegisterFontSize(context: Context, sizePx: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REGISTER_FONT_PX, sizePx.coerceIn(8, 22))
            .apply()
    }

    fun getSavedJournalFontSize(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_JOURNAL_FONT_PX, DEFAULT_JOURNAL_FONT_PX)
            .coerceIn(9, 24)

    fun saveJournalFontSize(context: Context, sizePx: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_JOURNAL_FONT_PX, sizePx.coerceIn(9, 24))
            .apply()
    }

    fun getSavedKhataFontSize(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_KHATA_FONT_PX, DEFAULT_KHATA_FONT_PX)
            .coerceIn(9, 24)

    fun saveKhataFontSize(context: Context, sizePx: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_KHATA_FONT_PX, sizePx.coerceIn(9, 24))
            .apply()
    }

    fun getSavedAllKhataFontSize(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_ALL_KHATA_FONT_PX, DEFAULT_ALL_KHATA_FONT_PX)
            .coerceIn(9, 24)

    fun saveAllKhataFontSize(context: Context, sizePx: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ALL_KHATA_FONT_PX, sizePx.coerceIn(9, 24))
            .apply()
    }

    private fun registerPdfBaseName(partyName: String?, dateLabel: String): String {
        val safeParty = partyName
            .orEmpty()
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(50)
        val safeDate = dateLabel
            .trim()
            .replace("/", "-")
            .replace(Regex("[\\\\:*?\"<>|\\r\\n\\t]+"), "-")
            .replace(Regex("\\s+"), " ")
            .trim()
        return listOf(safeParty, safeDate)
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .ifBlank { "Hisaab-Register" }
    }

    fun printRegister(
        context: Context,
        title: String,
        partyName: String?,
        dateLabel: String,
        currencyCode: String,
        entries: List<RegisterEntry>,
        fontSizePx: Int = getSavedRegisterFontSize(context)
    ) {
        val html = buildRegisterHtml(title, partyName, dateLabel, currencyCode, entries, fontSizePx)
        val jobName = registerPdfBaseName(partyName, dateLabel)
        printHtml(context, jobName, html, landscape = true)
    }

    fun printJournal(
        context: Context,
        dateIso: String,
        openingCash: Double,
        cashCount: String,
        entries: List<JournalEntry>,
        fontSizePx: Int = getSavedJournalFontSize(context)
    ) {
        val html = buildJournalHtml(dateIso, openingCash, cashCount, entries, fontSizePx)
        val jobName = "Hisaab-Journal-$dateIso"
        printHtml(context, jobName, html, landscape = false)
    }

    private fun khataPdfBaseName(account: KhataAccount): String {
        val safeName = account.name
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(50)
        val safeCode = account.code
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "-")
            .trim()
        return listOf(safeName, safeCode).filter { it.isNotBlank() }.joinToString(" - ")
            .ifBlank { "Hisaab-Khata" }
    }

    fun printKhataStatement(
        context: Context,
        account: KhataAccount,
        entries: List<KhataEntry>,
        openingBalance: Double = 0.0,
        showOpeningRow: Boolean = false,
        fontSizePx: Int = getSavedKhataFontSize(context)
    ) {
        val html = buildKhataHtml(account, entries, openingBalance, showOpeningRow, fontSizePx)
        val jobName = khataPdfBaseName(account)
        printHtml(context, jobName, html, landscape = false)
    }

    fun shareRegisterPdf(
        context: Context,
        title: String,
        partyName: String?,
        dateLabel: String,
        currencyCode: String,
        entries: List<RegisterEntry>,
        fontSizePx: Int = getSavedRegisterFontSize(context)
    ) {
        val html = buildRegisterHtml(title, partyName, dateLabel, currencyCode, entries, fontSizePx)
        shareHtmlAsPdf(context, registerPdfBaseName(partyName, dateLabel), html, landscape = true)
    }

    fun shareRegisterJpg(
        context: Context,
        title: String,
        partyName: String?,
        dateLabel: String,
        currencyCode: String,
        entries: List<RegisterEntry>,
        fontSizePx: Int = getSavedRegisterFontSize(context)
    ) {
        val html = buildRegisterHtml(title, partyName, dateLabel, currencyCode, entries, fontSizePx, forPreview = true)
        shareHtmlAsJpg(context, registerPdfBaseName(partyName, dateLabel), html, landscape = true)
    }

    fun shareJournalPdf(
        context: Context,
        dateIso: String,
        openingCash: Double,
        cashCount: String,
        entries: List<JournalEntry>,
        fontSizePx: Int = getSavedJournalFontSize(context)
    ) {
        val html = buildJournalHtml(dateIso, openingCash, cashCount, entries, fontSizePx)
        shareHtmlAsPdf(context, "Hisaab-Journal-$dateIso", html, landscape = false)
    }

    fun shareJournalJpg(
        context: Context,
        dateIso: String,
        openingCash: Double,
        cashCount: String,
        entries: List<JournalEntry>,
        fontSizePx: Int = getSavedJournalFontSize(context)
    ) {
        val html = buildJournalHtml(dateIso, openingCash, cashCount, entries, fontSizePx)
        shareHtmlAsJpg(context, "Hisaab-Journal-$dateIso", html, landscape = false)
    }

    fun shareKhataPdf(
        context: Context,
        account: KhataAccount,
        entries: List<KhataEntry>,
        openingBalance: Double = 0.0,
        showOpeningRow: Boolean = false,
        fontSizePx: Int = getSavedKhataFontSize(context)
    ) {
        val html = buildKhataHtml(account, entries, openingBalance, showOpeningRow, fontSizePx)
        shareHtmlAsPdf(context, khataPdfBaseName(account), html, landscape = false)
    }

    fun shareKhataJpg(
        context: Context,
        account: KhataAccount,
        entries: List<KhataEntry>,
        openingBalance: Double = 0.0,
        showOpeningRow: Boolean = false,
        fontSizePx: Int = getSavedKhataFontSize(context)
    ) {
        val html = buildKhataHtml(account, entries, openingBalance, showOpeningRow, fontSizePx)
        shareHtmlAsJpg(context, khataPdfBaseName(account), html, landscape = false)
    }

    fun printAllKhataList(
        context: Context,
        title: String,
        accounts: List<KhataAccount>,
        entries: List<KhataEntry>,
        filterLabel: String = "تمام کھاتے",
        fontSizePx: Int = DEFAULT_ALL_KHATA_FONT_PX
    ) {
        val html = buildAllKhataListHtml(title, accounts, entries, filterLabel, fontSizePx)
        val today = UrduUtils.todayIso()
        printHtml(context, "Hisaab-All-Khatas-$today", html, landscape = false)
    }

    fun shareAllKhataListPdf(
        context: Context,
        title: String,
        accounts: List<KhataAccount>,
        entries: List<KhataEntry>,
        filterLabel: String = "تمام کھاتے",
        fontSizePx: Int = DEFAULT_ALL_KHATA_FONT_PX
    ) {
        val html = buildAllKhataListHtml(title, accounts, entries, filterLabel, fontSizePx)
        val today = UrduUtils.todayIso()
        shareHtmlAsPdf(context, "Hisaab-Khata-List-$today", html, landscape = false)
    }

    fun shareAllKhataListJpg(
        context: Context,
        title: String,
        accounts: List<KhataAccount>,
        entries: List<KhataEntry>,
        filterLabel: String = "تمام کھاتے",
        fontSizePx: Int = DEFAULT_ALL_KHATA_FONT_PX
    ) {
        val html = buildAllKhataListHtml(title, accounts, entries, filterLabel, fontSizePx)
        val today = UrduUtils.todayIso()
        shareHtmlAsJpg(context, "Hisaab-Khata-List-$today", html, landscape = false)
    }

    private fun shareHtmlAsPdf(
        context: Context,
        fileName: String,
        html: String,
        landscape: Boolean
    ) {
        if (activeWebView != null) {
            android.widget.Toast.makeText(context, "پچھلی رپورٹ تیار ہو رہی ہے، چند سیکنڈ انتظار کریں", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        WebView.enableSlowWholeDocumentDraw()
        val pageWidthPt = if (landscape) 842 else 595   // A4 in points (72 dpi)
        val pageHeightPt = if (landscape) 595 else 842
        val cssWidth = if (landscape) 1123 else 794     // A4 at standard 96 CSS dpi (matches Android PrintManager)
        val cssHeight = if (landscape) 794 else 1123
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val viewWidthPx = (cssWidth * density).toInt()
        val viewHeightPx = (cssHeight * density).toInt()
        val scaleToPdfPt = pageWidthPt.toFloat() / viewWidthPx.toFloat()
        val webView = WebView(context).apply {
            settings.allowFileAccess = true
            settings.javaScriptEnabled = true
            settings.textZoom = 100
            settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
        }
        activeWebView = webView
        var handedOff = false
        val mainHandlerPdf = Handler(Looper.getMainLooper())
        val releaseWebViewPdf: () -> Unit = {
            if (activeWebView === webView) activeWebView = null
            runCatching { webView.destroy() }
        }
        val safetyTimeoutPdf = Runnable {
            if (!handedOff) {
                handedOff = true
                releaseWebViewPdf()
            }
        }
        mainHandlerPdf.postDelayed(safetyTimeoutPdf, 15_000L)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                if (request?.isForMainFrame != false && !handedOff) {
                    handedOff = true
                    mainHandlerPdf.removeCallbacks(safetyTimeoutPdf)
                    releaseWebViewPdf()
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                handedOff = true
                mainHandlerPdf.removeCallbacks(safetyTimeoutPdf)
                releaseWebViewPdf()
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (handedOff) return
                handedOff = true
                mainHandlerPdf.removeCallbacks(safetyTimeoutPdf)
                val widthSpec = View.MeasureSpec.makeMeasureSpec(viewWidthPx, View.MeasureSpec.EXACTLY)
                val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                view.measure(widthSpec, heightSpec)
                view.layout(0, 0, viewWidthPx, view.measuredHeight.coerceAtLeast(viewHeightPx))

                Handler(Looper.getMainLooper()).postDelayed({
                    val js = """
                        (function() {
                          var thead = document.querySelector('table thead');
                          var thRect = thead ? thead.getBoundingClientRect() : null;
                          var rows = Array.prototype.slice.call(document.querySelectorAll('table tbody tr, table tfoot tr:not(.tfoot-gap)')).map(function(tr) {
                            var r = tr.getBoundingClientRect();
                            return { top: r.top, bottom: r.bottom };
                          });
                          var table = document.querySelector('table');
                          var tblBottom = table ? table.getBoundingClientRect().bottom : 0;
                          var extraEls = document.querySelectorAll('.summary-box, .foot, .words-line');
                          var extraBottom = 0;
                          for (var i = 0; i < extraEls.length; i++) {
                            var er = extraEls[i].getBoundingClientRect();
                            if (er.height > 1 && er.bottom > extraBottom) extraBottom = er.bottom;
                          }
                          var trueBottom = Math.max(tblBottom, extraBottom);
                          if (trueBottom <= 0) {
                            trueBottom = document.body.scrollHeight;
                          }
                          return JSON.stringify({
                            docHeight: trueBottom,
                            extraBottom: extraBottom,
                            theadTop: thRect ? thRect.top : -1,
                            theadBottom: thRect ? thRect.bottom : -1,
                            rows: rows
                          });
                        })();
                    """.trimIndent()
                    view.evaluateJavascript(js) { rawResult ->
                        try {
                            val contentH = view.measuredHeight.coerceAtLeast(1)
                            val topMarginNextPagePx = (24f * density) // ~0.63 cm top margin on page 2+
                            val bottomMarginPx = topMarginNextPagePx  // exact same clean bottom margin as page 2 top margin

                            var theadTopPx = -1f
                            var theadBottomPx = -1f
                            val rowBoundsPx = mutableListOf<Pair<Float, Float>>()
                            var docBottomPx = contentH.toFloat()
                            var extraBottomPx = 0f

                            runCatching {
                                if (!rawResult.isNullOrBlank() && rawResult != "null") {
                                    // evaluateJavascript returns a JSON-encoded string literal
                                    val unescaped = JSONObject("{\"v\":$rawResult}").getString("v")
                                    val obj = JSONObject(unescaped)
                                    val dh = obj.optDouble("docHeight", 0.0).toFloat() * density
                                    if (dh > 0f) docBottomPx = dh
                                    val eb = obj.optDouble("extraBottom", 0.0).toFloat() * density
                                    if (eb > 0f) extraBottomPx = eb
                                    val tt = obj.optDouble("theadTop", -1.0).toFloat()
                                    val tb = obj.optDouble("theadBottom", -1.0).toFloat()
                                    if (tt >= 0f && tb > tt) {
                                        theadTopPx = tt * density
                                        theadBottomPx = tb * density
                                    }
                                    val arr = obj.optJSONArray("rows")
                                    if (arr != null) {
                                        for (i in 0 until arr.length()) {
                                            val r = arr.getJSONObject(i)
                                            val rt = r.optDouble("top", 0.0).toFloat() * density
                                            val rb = r.optDouble("bottom", 0.0).toFloat() * density
                                            if (rb > rt) rowBoundsPx.add(rt to rb)
                                        }
                                    }
                                }
                            }

                            val maxRowBottom = rowBoundsPx.maxOfOrNull { it.second } ?: 0f
                            docBottomPx = maxOf(docBottomPx, maxRowBottom + 2f * density)
                            // Ensure the WebView is laid out tall enough to draw the very last row (e.g. tfoot total) without clipping
                            val neededViewH = ceil(docBottomPx + 8f * density).toInt().coerceAtLeast(viewHeightPx)
                            if (neededViewH > view.height) {
                                view.measure(
                                    View.MeasureSpec.makeMeasureSpec(viewWidthPx, View.MeasureSpec.EXACTLY),
                                    View.MeasureSpec.makeMeasureSpec(neededViewH, View.MeasureSpec.EXACTLY)
                                )
                                view.layout(0, 0, viewWidthPx, neededViewH)
                            }

                            data class PdfSlice(
                                val srcTop: Float,
                                val srcBottom: Float,
                                val destTop: Float,
                                val repeatThead: Boolean
                            )

                            val slices = mutableListOf<PdfSlice>()
                            val hasTableRows = rowBoundsPx.isNotEmpty()
                            val theadH = if (theadTopPx >= 0f && theadBottomPx > theadTopPx) (theadBottomPx - theadTopPx) else 0f
                            val usablePage1Bottom = viewHeightPx - bottomMarginPx
                            val usableNextBottom = viewHeightPx - bottomMarginPx

                            if (hasTableRows && (docBottomPx > usablePage1Bottom || maxRowBottom > usablePage1Bottom)) {
                                // Page 1: starts at 0, ends at the last row bottom that fits above the 1cm bottom margin
                                val firstOverflowIdx = rowBoundsPx.indexOfFirst { it.second > usablePage1Bottom }
                                if (firstOverflowIdx == 0) {
                                    // Row 1 itself exceeds page 1 -> fall back to full multi-page vertical slicing
                                    val usableH = (viewHeightPx - bottomMarginPx).coerceAtLeast(200f)
                                    var y = 0f
                                    while (y < docBottomPx - 4f) {
                                        val end = (y + usableH).coerceAtMost(docBottomPx)
                                        slices.add(PdfSlice(y, end, if (y == 0f) 0f else topMarginNextPagePx, false))
                                        y = end
                                    }
                                } else if (firstOverflowIdx == -1) {
                                    // All table rows fit on page 1, but footer/summary box overflows onto page 2+
                                    val page1End = rowBoundsPx.last().second.coerceAtMost(usablePage1Bottom)
                                    slices.add(PdfSlice(0f, page1End, 0f, false))
                                    val usableH = (usableNextBottom - topMarginNextPagePx).coerceAtLeast(200f)
                                    var y = page1End
                                    val targetEnd = maxOf(docBottomPx, extraBottomPx)
                                    while (y < targetEnd - 4f) {
                                        val end = (y + usableH).coerceAtMost(targetEnd)
                                        slices.add(PdfSlice(y, end, topMarginNextPagePx, false))
                                        y = end
                                    }
                                } else {
                                    val page1End = rowBoundsPx[firstOverflowIdx - 1].second
                                    slices.add(PdfSlice(0f, page1End, 0f, false))

                                    var idx = firstOverflowIdx
                                    while (idx < rowBoundsPx.size) {
                                        val repeatHead = theadH > 0f
                                        val destStart = topMarginNextPagePx + (if (repeatHead) theadH else 0f)
                                        val availH = (usableNextBottom - destStart).coerceAtLeast(100f)
                                        val sliceStart = rowBoundsPx[idx].first
                                        var lastIdx = idx
                                        while (lastIdx + 1 < rowBoundsPx.size &&
                                            (rowBoundsPx[lastIdx + 1].second - sliceStart) <= availH
                                        ) {
                                            lastIdx++
                                        }
                                        val isFinalBatch = lastIdx == rowBoundsPx.lastIndex
                                        val sliceEnd = if (isFinalBatch && (docBottomPx - sliceStart) <= availH) {
                                            docBottomPx
                                        } else {
                                            rowBoundsPx[lastIdx].second
                                        }
                                        slices.add(PdfSlice(sliceStart, sliceEnd, destStart, repeatHead))
                                        idx = lastIdx + 1
                                    }
                                    // Only add a trailing page if an actual footer/summary box exists below the last table row
                                    val lastRendered = slices.last().srcBottom
                                    if (extraBottomPx - lastRendered > 8f * density) {
                                        slices.add(PdfSlice(lastRendered, extraBottomPx + 2f * density, topMarginNextPagePx, false))
                                    }
                                }
                            } else {
                                // Fits on a single page (or non-table document)
                                val usableH = (viewHeightPx - bottomMarginPx).coerceAtLeast(200f)
                                var y = 0f
                                while (y < docBottomPx - 4f) {
                                    val end = (y + usableH).coerceAtMost(docBottomPx)
                                    slices.add(PdfSlice(y, end, if (y == 0f) 0f else topMarginNextPagePx, false))
                                    y = end
                                }
                            }
                            if (slices.isEmpty()) {
                                slices.add(PdfSlice(0f, docBottomPx.coerceAtMost(usablePage1Bottom), 0f, false))
                            }

                            val pdfDoc = PdfDocument()
                            var handedOffToIo = false
                            try {
                                slices.forEachIndexed { pageIdx, slice ->
                                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageIdx + 1).create()
                                    val page = pdfDoc.startPage(pageInfo)
                                    val canvas = page.canvas
                                    canvas.drawColor(Color.WHITE)

                                    // 1. Draw repeating table header on page 2+
                                    if (slice.repeatThead && theadH > 0f) {
                                        canvas.save()
                                        canvas.scale(scaleToPdfPt, scaleToPdfPt)
                                        canvas.clipRect(
                                            0f,
                                            topMarginNextPagePx,
                                            viewWidthPx.toFloat(),
                                            topMarginNextPagePx + theadH + 1f
                                        )
                                        canvas.translate(0f, topMarginNextPagePx - theadTopPx)
                                        view.draw(canvas)
                                        canvas.restore()
                                    }

                                    // 2. Draw exact row slice clipped cleanly above the 1cm bottom margin
                                    val sliceH = (slice.srcBottom - slice.srcTop).coerceAtLeast(1f)
                                    canvas.save()
                                    canvas.scale(scaleToPdfPt, scaleToPdfPt)
                                    canvas.clipRect(
                                        0f,
                                        slice.destTop,
                                        viewWidthPx.toFloat(),
                                        (slice.destTop + sliceH + 1f).coerceAtMost(viewHeightPx - bottomMarginPx + 2f)
                                    )
                                    canvas.translate(0f, slice.destTop - slice.srcTop)
                                    view.draw(canvas)
                                    canvas.restore()

                                    pdfDoc.finishPage(page)
                                }
                                val appCtx = context.applicationContext
                                val mainHandler = Handler(Looper.getMainLooper())
                                handedOffToIo = true
                                reportIoExecutor.execute {
                                    val outFile = try {
                                        val pdfDir = File(appCtx.cacheDir, "pdfs").apply { mkdirs() }
                                        val file = File(pdfDir, "$fileName.pdf")
                                        FileOutputStream(file).use { pdfDoc.writeTo(it) }
                                        file
                                    } catch (_: Throwable) {
                                        null
                                    } finally {
                                        pdfDoc.close()
                                    }
                                    if (outFile != null) {
                                        mainHandler.post {
                                            val uri = FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", outFile)
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, fileName)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            val chooser = Intent.createChooser(shareIntent, "PDF شیئر کریں").apply {
                                                if (context !is android.app.Activity) {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            }
                                            runCatching { context.startActivity(chooser) }
                                        }
                                    }
                                }
                            } finally {
                                if (!handedOffToIo) pdfDoc.close()
                            }
                        } finally {
                            activeWebView = null
                            view.destroy()
                        }
                    }
                }, 320L)
            }
        }
        webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null)
    }

    private const val MAX_JPG_BITMAP_BYTES = 16L * 1024L * 1024L // 16 MB max per ARGB_8888 bitmap

    internal data class JpgPageSlice(
        val srcTopPx: Int,
        val srcHeightPx: Int,
        val bmpWidth: Int,
        val bmpHeight: Int,
        val scale: Float
    ) {
        val estimatedBytes: Long get() = bmpWidth.toLong() * bmpHeight.toLong() * 4L
    }

    /**
     * Plans memory-safe JPG page slices so no single ARGB_8888 bitmap ever exceeds [maxBitmapBytes],
     * and whenever [rowBottomsPx] are provided, splits pages cleanly on table row boundaries
     * so no row is ever cut in half.
     */
    internal fun planJpgPages(
        viewWidthPx: Int,
        fullContentHeightPx: Int,
        targetBitmapWidth: Int,
        maxBitmapBytes: Long = MAX_JPG_BITMAP_BYTES,
        rowBottomsPx: List<Int> = emptyList(),
        lastContentBottomPx: Int = 0
    ): List<JpgPageSlice> {
        val safeViewW = viewWidthPx.coerceAtLeast(1)
        val safeContentH = fullContentHeightPx.coerceAtLeast(1)
        val bmpW = targetBitmapWidth.coerceAtLeast(720)
        val scale = bmpW.toFloat() / safeViewW.toFloat()
        val maxBmpH = (maxBitmapBytes / (bmpW.toLong() * 4L)).toInt().coerceAtLeast(400)
        val maxSrcSliceH = (maxBmpH / scale).toInt().coerceAtLeast(1)
        val sortedRowBottoms = rowBottomsPx.filter { it in 1..safeContentH }.distinct().sorted()
        val effectiveContentEnd = if (lastContentBottomPx > 0) {
            lastContentBottomPx.coerceAtMost(safeContentH)
        } else {
            safeContentH
        }

        val pages = mutableListOf<JpgPageSlice>()
        var y = 0
        while (y < safeContentH) {
            // Never emit a trailing slice that only contains empty bottom margin/padding
            if (pages.isNotEmpty() && y >= effectiveContentEnd) break

            val remaining = safeContentH - y
            val sliceSrcH = if (remaining <= maxSrcSliceH) {
                remaining
            } else if (effectiveContentEnd - y <= maxSrcSliceH) {
                // All remaining real content fits on this page; avoid spawning an empty trailing page
                maxSrcSliceH.coerceAtMost(remaining)
            } else {
                val limitY = y + maxSrcSliceH
                val bestBoundary = sortedRowBottoms.lastOrNull { it > y && it <= limitY }
                if (bestBoundary != null && bestBoundary > y) bestBoundary - y else maxSrcSliceH
            }.coerceAtLeast(1)
            val sliceBmpH = (sliceSrcH * scale).toInt().coerceIn(1, maxBmpH)
            pages.add(
                JpgPageSlice(
                    srcTopPx = y,
                    srcHeightPx = sliceSrcH,
                    bmpWidth = bmpW,
                    bmpHeight = sliceBmpH,
                    scale = scale
                )
            )
            y += sliceSrcH
        }
        return pages
    }

    private fun isBitmapBlank(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return true
        val stepX = (w / 48).coerceAtLeast(8)
        val stepY = (h / 48).coerceAtLeast(8)
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (r < 248 || g < 248 || b < 248) return false
                x += stepX
            }
            y += stepY
        }
        return true
    }

    private fun shareHtmlAsJpg(
        context: Context,
        fileName: String,
        html: String,
        landscape: Boolean
    ) {
        if (activeWebView != null) {
            android.widget.Toast.makeText(context, "پچھلی رپورٹ تیار ہو رہی ہے، چند سیکنڈ انتظار کریں", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        WebView.enableSlowWholeDocumentDraw()
        val cssWidth = if (landscape) 1123 else 794
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        // Render at high resolution (~2160-2400px wide, 3x crisp Full HD+) so text stays razor-sharp without blur
        val targetBitmapWidth = if (landscape) 2480 else 2160
        val viewWidthPx = (cssWidth * density).toInt()
        val webView = WebView(context).apply {
            settings.allowFileAccess = true
            settings.javaScriptEnabled = true
            settings.textZoom = 100
            settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
        }
        activeWebView = webView
        var handedOff = false
        val mainHandlerJpg = Handler(Looper.getMainLooper())
        val releaseWebViewJpg: () -> Unit = {
            if (activeWebView === webView) activeWebView = null
            runCatching { webView.destroy() }
        }
        val safetyTimeoutJpg = Runnable {
            if (!handedOff) {
                handedOff = true
                releaseWebViewJpg()
            }
        }
        mainHandlerJpg.postDelayed(safetyTimeoutJpg, 15_000L)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                if (request?.isForMainFrame != false && !handedOff) {
                    handedOff = true
                    mainHandlerJpg.removeCallbacks(safetyTimeoutJpg)
                    releaseWebViewJpg()
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                handedOff = true
                mainHandlerJpg.removeCallbacks(safetyTimeoutJpg)
                releaseWebViewJpg()
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (handedOff) return
                handedOff = true
                mainHandlerJpg.removeCallbacks(safetyTimeoutJpg)
                val widthSpec = View.MeasureSpec.makeMeasureSpec(viewWidthPx, View.MeasureSpec.EXACTLY)
                // Use a compact initial viewport height so documentElement.scrollHeight is never inflated to an empty full page
                val initHeight = (100 * density).toInt().coerceAtLeast(100)
                view.measure(widthSpec, View.MeasureSpec.makeMeasureSpec(initHeight, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, viewWidthPx, initHeight)

                val mainHandler = Handler(Looper.getMainLooper())
                mainHandler.postDelayed({
                    val measureJs = """
                        (function() {
                          var contentBottom = 0;
                          var nodes = document.querySelectorAll('body > *, table, tfoot, tbody tr');
                          for (var i = 0; i < nodes.length; i++) {
                            var r = nodes[i].getBoundingClientRect();
                            if (r.height > 0 && r.bottom > contentBottom) contentBottom = Math.ceil(r.bottom);
                          }
                          var bodyStyle = document.body ? window.getComputedStyle(document.body) : null;
                          var padBottom = bodyStyle ? (parseFloat(bodyStyle.paddingBottom) || 0) : 0;
                          var h = contentBottom > 0
                            ? Math.ceil(contentBottom + padBottom + 16)
                            : Math.ceil(document.body ? document.body.scrollHeight : 0);
                          var rowBottoms = [];
                          var trs = document.querySelectorAll('tbody tr, tfoot tr:not(.tfoot-gap)');
                          for (var j = 0; j < trs.length; j++) {
                            var tr = trs[j].getBoundingClientRect();
                            if (tr.height > 0) rowBottoms.push(Math.ceil(tr.bottom));
                          }
                          return JSON.stringify({
                            height: h,
                            contentBottom: Math.ceil(contentBottom),
                            rowBottoms: rowBottoms
                          });
                        })();
                    """.trimIndent()
                    view.evaluateJavascript(measureJs) { rawResult ->
                        var jsCssHeight = 0f
                        var jsContentBottom = 0f
                        val rowBottomsPx = mutableListOf<Int>()
                        runCatching {
                            val unescaped = JSONObject("{\"v\":$rawResult}").getString("v")
                            val obj = JSONObject(unescaped)
                            jsCssHeight = obj.optDouble("height", 0.0).toFloat()
                            jsContentBottom = obj.optDouble("contentBottom", 0.0).toFloat()
                            val arr = obj.optJSONArray("rowBottoms")
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    rowBottomsPx.add((arr.optDouble(i, 0.0) * density).toInt())
                                }
                            }
                        }
                        val fromJsPx = (jsCssHeight * density).toInt()
                        val lastContentBottomPx = (jsContentBottom * density).toInt()
                        @Suppress("DEPRECATION")
                        val fromContentPx = (view.contentHeight * density).toInt()
                        // Prefer actual JS content height so stale WebView viewport height never inflates into a blank 2nd JPG
                        val fullContentH = (if (fromJsPx > 0) fromJsPx else fromContentPx)
                            .coerceAtLeast((200 * density).toInt())

                        // Re-layout WebView to the full measured document height so Chromium paints every row
                        view.measure(
                            View.MeasureSpec.makeMeasureSpec(viewWidthPx, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(fullContentH, View.MeasureSpec.EXACTLY)
                        )
                        view.layout(0, 0, viewWidthPx, fullContentH)

                        mainHandler.postDelayed({
                            val capturedBitmaps = ArrayList<Pair<Int, Bitmap>>()
                            try {
                                val pages = planJpgPages(
                                    viewWidthPx = viewWidthPx,
                                    fullContentHeightPx = fullContentH,
                                    targetBitmapWidth = targetBitmapWidth,
                                    maxBitmapBytes = MAX_JPG_BITMAP_BYTES,
                                    rowBottomsPx = rowBottomsPx,
                                    lastContentBottomPx = lastContentBottomPx
                                )
                                // Draw WebView frames on main thread (required by Android View), then compress & write on IO thread
                                pages.forEachIndexed { idx, slice ->
                                    val bitmap = Bitmap.createBitmap(slice.bmpWidth, slice.bmpHeight, Bitmap.Config.ARGB_8888)
                                    val canvas = Canvas(bitmap)
                                    canvas.drawColor(Color.WHITE)
                                    canvas.scale(slice.scale, slice.scale)
                                    canvas.translate(0f, -slice.srcTopPx.toFloat())
                                    view.draw(canvas)
                                    capturedBitmaps.add(idx to bitmap)
                                }
                            } catch (t: Throwable) {
                                capturedBitmaps.forEach { (_, bmp) -> runCatching { bmp.recycle() } }
                                capturedBitmaps.clear()
                            } finally {
                                if (activeWebView === view) activeWebView = null
                                runCatching { view.destroy() }
                            }

                            if (capturedBitmaps.isEmpty()) return@postDelayed
                            val totalPages = capturedBitmaps.size
                            reportIoExecutor.execute {
                                val outDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
                                val uris = ArrayList<android.net.Uri>(totalPages)
                                try {
                                    capturedBitmaps.forEach { (idx, bitmap) ->
                                        try {
                                            if (idx > 0 && isBitmapBlank(bitmap)) return@forEach
                                            val outName = if (totalPages == 1) "$fileName.jpg" else "$fileName-p${uris.size + 1}.jpg"
                                            val outFile = File(outDir, outName)
                                            FileOutputStream(outFile).use { fos ->
                                                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
                                            }
                                            uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile))
                                        } finally {
                                            runCatching { bitmap.recycle() }
                                        }
                                    }
                                    if (uris.isNotEmpty()) {
                                        val shareIntent = if (uris.size == 1) {
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "image/jpeg"
                                                putExtra(Intent.EXTRA_STREAM, uris.first())
                                                putExtra(Intent.EXTRA_SUBJECT, fileName)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                        } else {
                                            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                                type = "image/jpeg"
                                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                                putExtra(Intent.EXTRA_SUBJECT, fileName)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                        }
                                        val chooser = Intent.createChooser(shareIntent, "JPG شیئر کریں").apply {
                                            if (context !is android.app.Activity) {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        }
                                        mainHandler.post { runCatching { context.startActivity(chooser) } }
                                    }
                                } finally {
                                    capturedBitmaps.forEach { (_, bmp) -> if (!bmp.isRecycled) runCatching { bmp.recycle() } }
                                }
                            }
                        }, 160L)
                    }
                }, 350L)
            }
        }
        webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null)
    }

    private fun printHtml(context: Context, jobName: String, html: String, landscape: Boolean) {
        if (activeWebView != null) {
            android.widget.Toast.makeText(context, "پچھلی رپورٹ تیار ہو رہی ہے، چند سیکنڈ انتظار کریں", android.widget.Toast.LENGTH_SHORT).show()
            return
        } // A print document is already being prepared
        val webView = WebView(context).apply {
            settings.allowFileAccess = true
            settings.textZoom = 100
            settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
        }
        activeWebView = webView
        var handedOff = false
        val mainHandlerPrint = Handler(Looper.getMainLooper())
        val releaseWebViewPrint: () -> Unit = {
            if (activeWebView === webView) activeWebView = null
            runCatching { webView.destroy() }
        }
        val safetyTimeoutPrint = Runnable {
            if (!handedOff) {
                handedOff = true
                releaseWebViewPrint()
            }
        }
        mainHandlerPrint.postDelayed(safetyTimeoutPrint, 15_000L)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                if (request?.isForMainFrame != false && !handedOff) {
                    handedOff = true
                    mainHandlerPrint.removeCallbacks(safetyTimeoutPrint)
                    releaseWebViewPrint()
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                handedOff = true
                mainHandlerPrint.removeCallbacks(safetyTimeoutPrint)
                releaseWebViewPrint()
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (handedOff) return // Some devices fire this callback more than once
                handedOff = true
                mainHandlerPrint.removeCallbacks(safetyTimeoutPrint)
                activeWebView = null
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager == null) {
                    view.destroy()
                    return
                }
                val adapter = view.createPrintDocumentAdapter(jobName)
                val mediaSize = if (landscape) {
                    PrintAttributes.MediaSize.ISO_A4.asLandscape()
                } else {
                    PrintAttributes.MediaSize.ISO_A4.asPortrait()
                }
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(mediaSize)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                val printJob = printManager.print(jobName, adapter, attrs)
                // The print adapter keeps reading from this WebView until the job ends; destroy it afterwards (bounded 120s max)
                var polls = 0
                mainHandlerPrint.postDelayed(object : Runnable {
                    override fun run() {
                        polls++
                        if (printJob.isCompleted || printJob.isFailed || printJob.isCancelled || polls >= 120) {
                            runCatching { view.destroy() }
                        } else {
                            mainHandlerPrint.postDelayed(this, 1_000L)
                        }
                    }
                }, 1_000L)
            }
        }
        webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null)
    }

    internal fun buildRegisterHtml(
        title: String,
        partyName: String?,
        dateLabel: String,
        currencyCode: String,
        entries: List<RegisterEntry>,
        fontSizePx: Int = DEFAULT_REGISTER_FONT_PX,
        forPreview: Boolean = false
    ): String {
        val bodyFont = fontSizePx.coerceIn(8, 22)
        val headerFont = bodyFont + 0.5
        val totalFont = bodyFont + 1.0
        val wordsFont = (bodyFont - 0.5).coerceAtLeast(7.5)
        val baqayaRefFont = (bodyFont - 3.2).coerceIn(5.8, 10.5)
        val currLabel = UrduUtils.currencyLabel(currencyCode)
        var totalBal = BigDecimal.ZERO
        var totalAed = BigDecimal.ZERO
        var totalPkr = BigDecimal.ZERO

        val rowsHtml = buildString {
            entries.forEachIndexed { idx, r ->
                totalBal = totalBal.add(UrduUtils.parseAmountBigDecimal(r.balance))
                totalAed = totalAed.add(UrduUtils.parseAmountBigDecimal(r.aed))
                totalPkr = totalPkr.add(UrduUtils.parseAmountBigDecimal(r.pkr))
                val words = UrduUtils.amountToUrduHighestUnit(r.pkr)
                val balFormatted = UrduUtils.formatAmountString(r.balance)
                val balRef = r.balanceType.trim()
                append("<tr>")
                append("<td class='num'>${idx + 1}</td>")
                append("<td>${esc(r.sender)}</td>")
                append("<td class='num'>${esc(r.mobile)}</td>")
                append("<td>${esc(r.receiver)}</td>")
                append("<td>${esc(r.place)}</td>")
                if (balRef.isNotEmpty()) {
                    append("<td class='baqaya-cell'>")
                    append("<div class='baqaya-ref' dir='auto'>${esc(balRef)}</div>")
                    if (balFormatted.isNotEmpty()) {
                        append("<div class='num'>${esc(balFormatted)}</div>")
                    }
                    append("</td>")
                } else {
                    append("<td class='num'>${esc(balFormatted)}</td>")
                }
                append("<td class='num'>${esc(UrduUtils.formatAmountString(r.aed))}</td>")
                append("<td class='num bold'>${esc(UrduUtils.formatAmountString(r.pkr))}</td>")
                append("<td class='col-words'>${esc(words)}</td>")
                append("</tr>")
            }
        }

        val partyHeading = partyName ?: "تمام پارٹیاں"
        val netAed = totalAed - totalBal
        val totalWordsLabel = if (currencyCode.equals("afn", ignoreCase = true)) "کل افغانی" else "کل پاکستانی"

        return """
            <!doctype html>
            <html lang="ur" dir="rtl">
            <head>
            <meta charset="UTF-8">
            <style>
              @page { margin: 8mm 4mm; }
$CALIBRI_FONT_CSS
              html, body { margin: 0; padding: 0; color: #111827; background: #ffffff; font-size: ${bodyFont}px; }
              .register-sheet { width: 100%; box-sizing: border-box; padding: ${if (forPreview) "10px 12px" else "4px 2px"}; }
              ${if (!forPreview) """@media (orientation: portrait) {
                .register-sheet {
                  position: absolute;
                  top: 0;
                  left: 0;
                  width: 100vh;
                  transform-origin: top left;
                  transform: translateX(100vw) rotate(90deg);
                }
              }""" else ""}
              .head { display: grid; grid-template-columns: 1fr auto 1fr; align-items: end; gap: 12px; border-bottom: 2.5px solid #D9A11E; padding-bottom: 7px; margin-bottom: 10px; }
              .head-party { text-align: right; font-size: 12.5px; font-weight: 700; color: #1E293B; }
              .title { font-size: 20px; font-weight: 800; color: #0B7A62; text-align: center; line-height: 1.2; }
              .head-date { text-align: left; font-size: 11.5px; font-weight: 700; color: #334155; white-space: nowrap; }
              .num { direction: ltr; unicode-bidi: embed; font-variant-numeric: tabular-nums; white-space: nowrap; }
              .bold { font-weight: 700; }
              table { width: 100%; border-collapse: collapse; margin-top: 4px; table-layout: fixed; }
              th, td { border: none; padding: 4px 5px; text-align: center; vertical-align: middle; overflow-wrap: break-word; font-weight: 700; box-sizing: border-box; font-size: ${bodyFont}px; }
              thead th { background: #E8F4F0; color: #1F2937; font-weight: 800; font-size: ${headerFont}px; height: 1.15cm; border-bottom: 1.5px solid #64748B; }
              tbody td { background: #FFFFFF; color: #111827; height: 1.10cm; border-bottom: 1px solid #CBD5E1; }
              tfoot th, tfoot td { background: #E8F4F0; color: #111827; font-weight: 800; font-size: ${totalFont}px; border-top: 2px solid #0B7A62; border-bottom: none; height: 1.15cm; }
              tfoot td:first-of-type { color: #0B7A62; }
              .tfoot-meta { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 0 6px; flex-wrap: wrap; }
              .tfoot-title { color: #111827; font-weight: 800; }
              .tfoot-count { color: #334155; font-weight: 600; font-size: ${bodyFont}px; }
              .tfoot-net { color: #0B7A62; font-weight: 800; }
              .col-words { font-size: ${wordsFont}px; padding: 5px 3px; color: #334155; }
              .baqaya-cell { line-height: 1.12; padding: 2px 3px; }
              .baqaya-ref { font-size: ${baqayaRefFont}px; line-height: 1.10; font-weight: 600; color: #475569; margin-bottom: 1px; overflow-wrap: anywhere; word-break: break-word; }
              .foot { margin-top: 10px; display: flex; justify-content: space-between; font-size: 10.5px; color: #64748B; }
            </style>
            </head>
            <body>
              <div class="register-sheet">
              <div class="head">
                <div class="head-party">پارٹی: ${esc(partyHeading)}</div>
                <div class="title">${esc(title)}</div>
                <div class="head-date">تاریخ: <span class="num">${esc(dateLabel)}</span></div>
              </div>
              <table>
                <colgroup>
                  <col style="width:5.49%">
                  <col style="width:12.82%">
                  <col style="width:10.99%">
                  <col style="width:25.64%">
                  <col style="width:9.16%">
                  <col style="width:7.33%">
                  <col style="width:7.33%">
                  <col style="width:10.99%">
                  <col style="width:10.25%">
                </colgroup>
                <thead>
                  <tr>
                    <th>نمبر شمار</th>
                    <th>ارسال کنندہ</th>
                    <th>موبائیل نمبر</th>
                    <th>وصول کنندہ</th>
                    <th>مقام</th>
                    <th>بقایا</th>
                    <th>درہم</th>
                    <th>${esc(currLabel)}</th>
                    <th class="col-words">لفظوں</th>
                  </tr>
                </thead>
                <tbody>
                  ${if (entries.isEmpty()) "<tr><td colspan='9'>کوئی اندراج موجود نہیں</td></tr>" else rowsHtml}
                </tbody>
                <tfoot>
                  <tr>
                    <th colspan="5">
                      <div class="tfoot-meta">
                        <span class="tfoot-title">کل میزان</span>
                        <span class="tfoot-count">کل اندراجات: <span class="num">${entries.size}</span></span>
                        <span class="tfoot-net">موجودہ درہم: <span class="num">${UrduUtils.formatAmount(netAed)}</span></span>
                      </div>
                    </th>
                    <td class="num">${UrduUtils.formatAmount(totalBal)}</td>
                    <td class="num">${UrduUtils.formatAmount(totalAed)}</td>
                    <td class="num">${UrduUtils.formatAmount(totalPkr)}</td>
                    <td class="col-words">$totalWordsLabel</td>
                  </tr>
                </tfoot>
              </table>
              <div class="foot">
                <span>کل اندراجات: ${entries.size}</span>
                <span>حساب ایپ (Hisaab Mobile)</span>
              </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    internal fun buildJournalHtml(
        dateIso: String,
        openingCash: Double,
        cashCount: String,
        entries: List<JournalEntry>,
        fontSizePx: Int = DEFAULT_JOURNAL_FONT_PX
    ): String {
        val tableFont = fontSizePx.coerceIn(9, 24)
        val tagFont = (tableFont - 2).coerceAtLeast(8)
        val sumHeadFont = (tableFont - 2.5).coerceAtLeast(8.5)
        val sumValFont = (tableFont - 1.5).coerceAtLeast(9.5)
        val sumTitleFont = (tableFont - 2.0).coerceAtLeast(9.5)
        val threshold = BigDecimal("0.005")
        val negThreshold = BigDecimal("-0.005")
        val openingBd = BigDecimal.valueOf(openingCash)
        var running = openingBd
        var totalDebit = BigDecimal.ZERO
        var totalCredit = BigDecimal.ZERO
        val rowsHtml = buildString {
            entries.forEachIndexed { idx, j ->
                val d = UrduUtils.parseAmountBigDecimal(j.debit)
                val c = UrduUtils.parseAmountBigDecimal(j.credit)
                totalDebit = totalDebit.add(d)
                totalCredit = totalCredit.add(c)
                running = running.add(c).subtract(d)
                val (balClass, balTag) = when {
                    running > threshold -> "bal-jama" to "جمع"
                    running < negThreshold -> "bal-banam" to "بنام"
                    else -> "bal-zero" to ""
                }
                append("<tr>")
                append("<td class='num'>${idx + 1}</td>")
                append("<td class='col-detail' dir='auto'>${esc(j.detail)}</td>")
                append("<td class='num'>${esc(UrduUtils.formatAmountString(j.debit))}</td>")
                append("<td class='num'>${esc(UrduUtils.formatAmountString(j.credit))}</td>")
                append("<td class='bal-cell $balClass'><div class='bal-flex'><span class='bal-amt num'>${UrduUtils.formatAmount(running.abs())}</span><span class='bal-tag'>$balTag</span></div></td>")
                append("</tr>")
            }
        }
        val expected = openingBd.add(totalCredit).subtract(totalDebit)
        val (expBalClass, expBalTag) = when {
            expected > threshold -> "bal-jama" to "جمع"
            expected < negThreshold -> "bal-banam" to "بنام"
            else -> "bal-zero" to "برابر"
        }
        val hasCashCount = cashCount.isNotBlank()
        val maujodaCashText = if (hasCashCount) UrduUtils.formatAmountString(cashCount) else "—"
        val (farqHtml, farqColor) = if (hasCashCount) {
            val diff = UrduUtils.parseAmountBigDecimal(cashCount).subtract(expected)
            when {
                diff < negThreshold -> "<span class='num'>${UrduUtils.formatAmount(diff.abs())}</span> کم" to "#b91c1c"
                diff > threshold -> "<span class='num'>${UrduUtils.formatAmount(diff.abs())}</span> زیادہ" to "#15803d"
                else -> "<span class='num'>0</span> برابر" to "#17634C"
            }
        } else {
            "—" to "#555"
        }

        return """
            <!doctype html>
            <html lang="ur" dir="rtl">
            <head>
            <meta charset="UTF-8">
            <style>
              @page { size: A4 portrait; margin: 10mm; }
$CALIBRI_FONT_CSS
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 400;
                font-style: normal;
              }
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 700;
                font-style: normal;
              }
              body { font-family: 'Calibri', sans-serif; color: #000000; margin: 0; padding: 8px 1cm; box-sizing: border-box; font-size: 11px; }
              @media print { body { padding: 0; } }
              .head { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; border-bottom: 2px solid #17634C; padding-bottom: 6px; margin-bottom: 8px; }
              .head-title { text-align: center; font-family: 'Bombay Black Unicode', 'Calibri', sans-serif !important; font-size: 22px; font-weight: 700; color: #17634C; line-height: 1.45; }
              .head-date { text-align: left; font-size: 11px; color: #000000; white-space: nowrap; }
              .num { direction: ltr; unicode-bidi: embed; font-variant-numeric: tabular-nums; white-space: nowrap; }
              .bold { font-weight: bold; }
              .banner { background: #e6f0ea; padding: 6px 10px; border-radius: 6px; margin-bottom: 8px; font-weight: bold; font-size: 11px; display: flex; justify-content: space-between; color: #000000; border: 1px solid #b8cfc1; }
              table { width: 100%; border-collapse: collapse; table-layout: fixed; color: #000000; }
              th, td { border: 1px solid #8fa495; padding: 6px 5px; text-align: center; vertical-align: middle; color: #000000; font-weight: bold; font-size: ${tableFont}px; box-sizing: border-box; }
              thead th { background: #e6f0ea; color: #000000; font-weight: 900; font-size: ${tableFont}px; white-space: nowrap; -webkit-text-stroke: 0.4px currentColor; }
              tbody tr:nth-child(even) { background: #f8fbf9; }
              .col-fit { white-space: nowrap; padding: 6px 4px; }
              .col-amt { white-space: nowrap; padding: 6px 5px; }
              .col-detail { text-align: start; unicode-bidi: plaintext; overflow-wrap: break-word; line-height: 1.45; padding: 6px 7px; }
              tfoot th, tfoot td { background: #dcebe1; color: #000000; font-weight: bold; border-top: 2px solid #17634C; font-size: ${tableFont}px; white-space: nowrap; }
              .bal-cell { white-space: nowrap; padding: 6px 6px; }
              .bal-flex { display: flex; justify-content: space-between; align-items: center; gap: 8px; width: 100%; }
              .bal-amt { text-align: right; white-space: nowrap; }
              .bal-tag { text-align: left; font-size: ${tagFont}px; font-weight: bold; white-space: nowrap; }
              .bal-banam, .bal-banam .bal-amt, .bal-banam .bal-tag { color: #b91c1c !important; }
              .bal-jama, .bal-jama .bal-amt, .bal-jama .bal-tag { color: #15803d !important; }
              .bal-zero, .bal-zero .bal-amt, .bal-zero .bal-tag { color: #000000 !important; }
              .summary-box { margin-top: 12px; border: 1.5px solid #8fa495; border-radius: 8px; overflow: hidden; background: #f8fbf9; width: 100%; box-sizing: border-box; }
              .summary-title { background: #e6f0ea; color: #174c3b; font-weight: 900; font-size: ${sumTitleFont}px; padding: 6px 10px; border-bottom: 1px solid #b8cfc1; text-align: center; }
              .summary-table { width: 100%; border-collapse: collapse; table-layout: fixed; }
              .summary-table th { background: #eef5f0; color: #334b41; font-weight: 900; font-size: ${sumHeadFont}px; padding: 6px 4px; border: 1px solid #c5d7cc; border-top: none; text-align: center; white-space: nowrap; }
              .summary-table td { background: #ffffff; color: #000000; font-weight: bold; font-size: ${sumValFont}px; padding: 7px 4px; border: 1px solid #c5d7cc; border-bottom: none; text-align: center; white-space: nowrap; }
              .summary-table th:first-child, .summary-table td:first-child { border-right: none; }
              .summary-table th:last-child, .summary-table td:last-child { border-left: none; }
            </style>
            </head>
            <body>
              <div class="head">
                <div></div>
                <div class="head-title">روزنامچہ</div>
                <div class="head-date">تاریخ: <b class="num">${esc(UrduUtils.formatDisplayDate(dateIso))}</b></div>
              </div>
              <div class="banner"><span>سابقہ کیش</span><span class="num">${UrduUtils.formatAmount(openingCash)}</span></div>
              <table>
                <colgroup>
                  <col style="width:5.5%">
                  <col style="width:41.8%">
                  <col style="width:15.8%">
                  <col style="width:15.8%">
                  <col style="width:21.1%">
                </colgroup>
                <thead>
                  <tr><th class="col-fit">سریل</th><th class="col-detail">تفصیل</th><th class="col-amt">بنام</th><th class="col-amt">جمع</th><th class="bal-cell">بقایا</th></tr>
                </thead>
                <tbody>
                  ${if (entries.isEmpty()) "<tr><td colspan='5'>کوئی اندراج موجود نہیں</td></tr>" else rowsHtml}
                </tbody>
                <tfoot>
                  <tr>
                    <th colspan="2">کل حساب / آخری بقایا</th>
                    <td class="num">${UrduUtils.formatAmount(totalDebit)}</td>
                    <td class="num">${UrduUtils.formatAmount(totalCredit)}</td>
                    <td class="bal-cell $expBalClass"><div class="bal-flex"><span class="bal-amt num">${UrduUtils.formatAmount(expected.abs())}</span><span class="bal-tag">$expBalTag</span></div></td>
                  </tr>
                </tfoot>
              </table>
              <div class="summary-box">
                <div class="summary-title">خلاصہ روزنامچہ</div>
                <table class="summary-table">
                  <thead>
                    <tr>
                      <th>سابقہ کیش</th>
                      <th>کل بنام</th>
                      <th>کل جمع</th>
                      <th>حسابی بیلنس</th>
                      <th>موجودہ کیش</th>
                      <th>فرق</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td class="num">${UrduUtils.formatAmount(openingCash)}</td>
                      <td class="num" style="color:#b91c1c;">${UrduUtils.formatAmount(totalDebit)}</td>
                      <td class="num" style="color:#15803d;">${UrduUtils.formatAmount(totalCredit)}</td>
                      <td class="num">${UrduUtils.formatAmount(expected)}</td>
                      <td class="num">${esc(maujodaCashText)}</td>
                      <td style="color:$farqColor;">$farqHtml</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    internal fun buildKhataHtml(
        account: KhataAccount,
        entries: List<KhataEntry>,
        openingBalance: Double = 0.0,
        showOpeningRow: Boolean = false,
        fontSizePx: Int = DEFAULT_KHATA_FONT_PX
    ): String {
        val tableFont = fontSizePx.coerceIn(9, 24)
        val tagFont = (tableFont - 1.5).coerceAtLeast(8.0)
        val currLabel = UrduUtils.currencyLabel(account.currency)
        val currFull = if (account.currency == "aed") "درہم (AED)" else "پاکستانی روپیہ (PKR)"
        val threshold = BigDecimal("0.005")
        val negThreshold = BigDecimal("-0.005")
        val openingBd = BigDecimal.valueOf(openingBalance)
        var running = openingBd
        var totalDebit = BigDecimal.ZERO
        var totalCredit = BigDecimal.ZERO
        val rowsHtml = buildString {
            if (showOpeningRow) {
                val (openClass, openTag) = when {
                    openingBd > threshold -> "bal-banam" to "بنام"
                    openingBd < negThreshold -> "bal-jama" to "جمع"
                    else -> "bal-zero" to "برابر"
                }
                append("<tr style='background:#eef6f1;'>")
                append("<td class='num'></td>")
                append("<td class='num'></td>")
                append("<td style='text-align:right'>سابقہ بیلنس (Opening Balance)</td>")
                append("<td class='num col-banam'></td>")
                append("<td class='num col-jama'></td>")
                append("<td class='bal-cell bold $openClass'><div class='bal-flex'><span class='bal-amt num'>${UrduUtils.formatAmount(openingBd.abs())}</span><span class='bal-tag'>$openTag</span></div></td>")
                append("</tr>")
            }
            entries.forEachIndexed { idx, e ->
                val d = UrduUtils.parseAmountBigDecimal(e.debit)
                val c = UrduUtils.parseAmountBigDecimal(e.credit)
                totalDebit = totalDebit.add(d)
                totalCredit = totalCredit.add(c)
                running = running.add(d).subtract(c)
                val (balClass, balTag) = when {
                    running > threshold -> "bal-banam" to "بنام"
                    running < negThreshold -> "bal-jama" to "جمع"
                    else -> "bal-zero" to ""
                }
                append("<tr>")
                append("<td class='num'>${idx + 1}</td>")
                append("<td class='num'>${esc(formatDashDate(e.date))}</td>")
                append("<td class='col-detail' dir='auto'>${esc(e.detail.trim())}</td>")
                append("<td class='num col-banam'>${esc(UrduUtils.formatAmountString(e.debit))}</td>")
                append("<td class='num col-jama'>${esc(UrduUtils.formatAmountString(e.credit))}</td>")
                append("<td class='bal-cell bold $balClass'><div class='bal-flex'><span class='bal-amt num'>${UrduUtils.formatAmount(running.abs())}</span><span class='bal-tag'>$balTag</span></div></td>")
                append("</tr>")
            }
        }
        val net = openingBd.add(totalDebit).subtract(totalCredit)
        val (status, statusColor, statusBg) = when {
            net > threshold -> Triple("قابلِ وصول (لینا ہے)", "#b91c1c", "#fef2f2")
            net < negThreshold -> Triple("واجب الادا (دینا ہے)", "#15803d", "#ecfdf5")
            else -> Triple("حساب برابر", "#17634C", "#e6f0ea")
        }
        val (netBalClass, netBalTag) = when {
            net > threshold -> "bal-banam" to "بنام"
            net < negThreshold -> "bal-jama" to "جمع"
            else -> "bal-zero" to "برابر"
        }
        val sortedDates = entries.map { it.date }.sorted()
        val periodText = when {
            sortedDates.isEmpty() -> "کوئی اندراج نہیں"
            sortedDates.first() == sortedDates.last() -> formatDashDate(sortedDates.first())
            else -> "${formatDashDate(sortedDates.first())} تا ${formatDashDate(sortedDates.last())}"
        }
        val now = LocalDateTime.now()
        val printDate = now.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val printTime = now.format(DateTimeFormatter.ofPattern("hh:mm a"))
        val openedIso = account.openedDate.ifBlank { sortedDates.firstOrNull().orEmpty() }
        val openedDetailHtml = if (openedIso.isNotBlank()) {
            val t = UrduUtils.formatDisplayTime(account.openedTime)
            val openDisp = if (account.openedDate.isNotBlank() && t.isNotBlank()) {
                "${formatDashDate(openedIso)} · $t"
            } else {
                formatDashDate(openedIso)
            }
            """<div class="detail-item"><span class="detail-label">تاریخِ آغاز:</span><span class="detail-val num">${esc(openDisp)}</span></div>"""
        } else {
            ""
        }

        return """
            <!doctype html>
            <html lang="ur" dir="rtl">
            <head>
            <meta charset="UTF-8">
            <style>
              @page { size: A4 portrait; margin: 6mm 5mm; }
$CALIBRI_FONT_CSS
              html, body { height: auto !important; min-height: 0 !important; }
              body { font-family: 'Calibri', sans-serif; color: #000000; margin: 0; padding: 6px 0.5cm; box-sizing: border-box; font-size: 11px; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
              @media print { body { padding: 0; } }
              .letterhead { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; gap: 8px; border-bottom: 2px solid #17634C; padding-bottom: 8px; margin-bottom: 8px; }
              .lh-brand { text-align: right; font-size: 11px; color: #466156; white-space: nowrap; }
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 400;
                font-style: normal;
              }
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 700;
                font-style: normal;
              }
              .lh-title { text-align: center; }
              .lh-title h1 { margin: 0; font-family: 'Bombay Black Unicode', 'Calibri', sans-serif !important; font-size: 22px; font-weight: 700; color: #17634C; line-height: 1.4; white-space: nowrap; }
              .lh-title p { margin: 2px 0 0; font-size: 10.5px; color: #5a7066; }
              .lh-meta { text-align: left; font-size: 10.5px; line-height: 1.6; color: #334b41; white-space: nowrap; }
              .customer-card { border: 1.5px solid #b8cfc1; border-right: 4px solid #17634C; border-radius: 8px; background: #f6faf7; padding: 9px 12px; margin-bottom: 8px; }
              .customer-card-title { font-size: 15px; font-weight: bold; color: #17634C; border-bottom: 1px solid #d5e4db; padding-bottom: 5px; margin-bottom: 7px; display: flex; justify-content: space-between; align-items: center; }
              .status-pill { font-size: 13px; padding: 2px 10px; border-radius: 12px; font-weight: bold; color: $statusColor; background: $statusBg; border: 1px solid ${statusColor}44; white-space: nowrap; }
              .details-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 5px 14px; }
              .detail-item { display: flex; gap: 6px; font-size: 15px; line-height: 1.35; }
              .detail-label { color: #466156; min-width: 94px; font-weight: bold; white-space: nowrap; }
              .detail-val { color: #000000; font-weight: bold; }
              .summary-strip { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; margin-bottom: 8px; }
              .sum-box { border: 1.5px solid #c9dcd1; border-radius: 7px; padding: 6px 5px; text-align: center; background: #fff; line-height: 1.3; }
              .sum-box .lbl { font-size: 16px; color: #5c7267; margin-bottom: 2px; white-space: nowrap; }
              .sum-box .val { font-size: 16px; font-weight: bold; white-space: nowrap; }
              .sum-debit { background: #fef2f2; border-color: #fecaca; color: #b91c1c; }
              .sum-credit { background: #ecfdf5; border-color: #bbf7d0; color: #15803d; }
              .sum-net { background: $statusBg; border-color: ${statusColor}55; color: $statusColor; }
              .num { direction: ltr; unicode-bidi: embed; font-variant-numeric: tabular-nums; white-space: nowrap; }
              .bold { font-weight: bold; }
              table { width: 100%; border-collapse: collapse; table-layout: fixed; margin-top: 4px; color: #000000; }
              thead { display: table-header-group; }
              tfoot { display: table-row-group; }
              tr { break-inside: avoid; page-break-inside: avoid; }
              th, td { border: 1px solid #9bb0a3; padding: 5px 4px; text-align: center; vertical-align: middle; color: #000000; font-weight: bold; font-size: ${tableFont}px; box-sizing: border-box; overflow: hidden; }
              .col-fit { white-space: nowrap; padding: 5px 3px; }
              .col-amt { white-space: nowrap; padding: 5px 4px; }
              .col-detail { text-align: start; unicode-bidi: plaintext; overflow-wrap: break-word; line-height: 1.4; padding: 5px 7px; }
              thead th { background: #e6f0ea; color: #000000; font-weight: 900; font-size: ${tableFont}px; white-space: nowrap; -webkit-text-stroke: 0.4px currentColor; }
              thead th.col-banam { background: #fee2e2; color: #991b1b; }
              thead th.col-jama { background: #dcfce7; color: #166534; }
              tbody tr:nth-child(even) { background: #f9fcfa; }
              tbody td.col-banam { background: #fef2f2; color: #991b1b; }
              tbody td.col-jama { background: #f0fdf4; color: #166534; }
              tfoot th, tfoot td { background: #dcebe1; color: #000000; font-weight: bold; font-size: ${tableFont}px; border-top: 2px solid #17634C; white-space: nowrap; }
              tfoot td.col-banam { background: #fee2e2; color: #991b1b; }
              tfoot td.col-jama { background: #dcfce7; color: #166534; }
              tfoot tr.tfoot-gap td { height: 0.2cm; padding: 0; border-left: none; border-right: none; border-top: 1px solid #9bb0a3; border-bottom: 2px solid #17634C; background: transparent; }
              .bal-cell { white-space: nowrap; padding: 5px 6px; }
              .bal-flex { display: flex; justify-content: space-between; align-items: center; gap: 8px; width: 100%; }
              .bal-amt { text-align: right; white-space: nowrap; }
              .bal-tag { text-align: left; font-size: ${tagFont}px; font-weight: bold; white-space: nowrap; }
              .bal-banam, .bal-banam .bal-amt, .bal-banam .bal-tag { color: #b91c1c !important; }
              .bal-jama, .bal-jama .bal-amt, .bal-jama .bal-tag { color: #15803d !important; }
              .bal-zero, .bal-zero .bal-amt, .bal-zero .bal-tag { color: #000000 !important; }
              .words-line { margin-top: 8px; padding: 6px 10px; background: #f4f8f5; border: 1px solid #d5e4db; border-radius: 6px; font-size: 12px; color: #000000; font-weight: bold; }
              .foot { margin-top: 14px; display: flex; justify-content: space-between; font-size: 10.5px; color: #5c7267; border-top: 1px dashed #b8cfc1; padding-top: 8px; }
            </style>
            </head>
            <body>
              <div class="letterhead">
                <div class="lh-brand"><b>حساب ایپ</b><br>آف لائن کھاتہ سسٹم</div>
                <div class="lh-title">
                  <h1>کسٹمر کھاتہ اسٹیٹمنٹ</h1>
                  <p>مکمل لین دین اور بقایا بیلنس رپورٹ</p>
                </div>
                <div class="lh-meta">
                  تاریخ پرنٹ: <b class="num">$printDate</b><br>
                  وقت: <b class="num">$printTime</b>
                </div>
              </div>

              <div class="customer-card">
                <div class="customer-card-title">
                  <span>کھاتے دار کی تفصیلات</span>
                  <span class="status-pill">$status</span>
                </div>
                <div class="details-grid">
                  <div class="detail-item"><span class="detail-label">نام کسٹمر:</span><span class="detail-val">${esc(account.name)}</span></div>
                  <div class="detail-item"><span class="detail-label">کھاتہ کوڈ:</span><span class="detail-val num">${esc(account.code)}</span></div>
                  <div class="detail-item"><span class="detail-label">موبائیل نمبر:</span><span class="detail-val num">${esc(account.mobile.ifBlank { "—" })}</span></div>
                  <div class="detail-item"><span class="detail-label">پتہ / مقام:</span><span class="detail-val">${esc(account.address.ifBlank { "—" })}</span></div>
                  <div class="detail-item"><span class="detail-label">دورانیہ:</span><span class="detail-val num">${esc(periodText)}</span></div>
                  $openedDetailHtml
                </div>
              </div>

              <div class="summary-strip">
                <div class="sum-box">
                  <div class="lbl">کل اندراجات</div>
                  <div class="val num">${entries.size}</div>
                </div>
                <div class="sum-box sum-debit">
                  <div class="lbl">کل بنام</div>
                  <div class="val num">${UrduUtils.formatAmount(totalDebit)}</div>
                </div>
                <div class="sum-box sum-credit">
                  <div class="lbl">کل جمع</div>
                  <div class="val num">${UrduUtils.formatAmount(totalCredit)}</div>
                </div>
                <div class="sum-box sum-net">
                  <div class="lbl">خالص بقایا</div>
                  <div class="val num">${UrduUtils.formatAmount(net.abs())}</div>
                </div>
              </div>

              <table>
                <colgroup>
                  <col style="width:6.0%">
                  <col style="width:13.0%">
                  <col style="width:32.0%">
                  <col style="width:14.5%">
                  <col style="width:14.5%">
                  <col style="width:20.0%">
                </colgroup>
                <thead>
                  <tr>
                    <th class="col-fit">نمبر</th>
                    <th class="col-fit">تاریخ</th>
                    <th class="col-detail">تفصیل</th>
                    <th class="col-amt col-banam">بنام</th>
                    <th class="col-amt col-jama">جمع</th>
                    <th class="bal-cell">بقایا</th>
                  </tr>
                </thead>
                <tbody>
                  ${if (entries.isEmpty()) "$rowsHtml<tr><td colspan='6'>کوئی اندراج موجود نہیں</td></tr>" else rowsHtml}
                </tbody>
                <tfoot>
                  <tr class="tfoot-gap"><td colspan="6"></td></tr>
                  <tr>
                    <th colspan="3">کل میزان — ${esc(status)}</th>
                    <td class="num col-banam">${UrduUtils.formatAmount(totalDebit)}</td>
                    <td class="num col-jama">${UrduUtils.formatAmount(totalCredit)}</td>
                    <td class="bal-cell $netBalClass"><div class="bal-flex"><span class="bal-amt num">${UrduUtils.formatAmount(net.abs())}</span><span class="bal-tag">$netBalTag</span></div></td>
                  </tr>
                </tfoot>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    internal fun buildAllKhataListHtml(
        title: String,
        accounts: List<KhataAccount>,
        entries: List<KhataEntry>,
        filterLabel: String = "تمام کھاتے",
        fontSizePx: Int = DEFAULT_ALL_KHATA_FONT_PX
    ): String {
        val sz = fontSizePx.coerceIn(9, 24)
        val thSz = sz + 1.5
        val footSz = sz + 1.0
        val tagSz = (sz - 0.5).coerceAtLeast(8.5)
        val sumThSz = sz + 0.5
        val sumTdSz = sz + 1.5
        val entriesByAccount = entries.groupBy { it.khataId }

        val threshold = BigDecimal("0.005")
        val negThreshold = BigDecimal("-0.005")
        data class RowCalc(
            val account: KhataAccount,
            val debit: BigDecimal,
            val credit: BigDecimal,
            val net: BigDecimal
        )

        val calcs = accounts.map { acc ->
            val rows = entriesByAccount[acc.id].orEmpty()
            val d = UrduUtils.sumAmounts(rows.map { it.debit })
            val c = UrduUtils.sumAmounts(rows.map { it.credit })
            RowCalc(acc, d, c, d.subtract(c))
        }

        val rowsHtml = buildString {
            calcs.forEachIndexed { idx, r ->
                val (balClass, balTag) = when {
                    r.net > threshold -> "bal-banam" to "بنام"
                    r.net < negThreshold -> "bal-jama" to "جمع"
                    else -> "bal-zero" to "برابر"
                }
                append("<tr>")
                append("<td class='num'>${idx + 1}</td>")
                append("<td class='num'>${esc(r.account.code)}</td>")
                append("<td class='col-detail' dir='auto'>${esc(r.account.name)}</td>")
                append("<td class='bal-cell bold $balClass'><div class='bal-flex'><span class='bal-amt num'>${UrduUtils.formatAmount(r.net.abs())}</span><span class='bal-tag'>$balTag</span></div></td>")
                append("</tr>")
            }
        }

        // Exact BigDecimal Banam / Jama / Baqaya totals (clean numbers only, no currency label)
        val totalBanam = calcs.filter { it.net > threshold }.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.net) }
        val totalJama = calcs.filter { it.net < negThreshold }.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.net.abs()) }
        val totalNet = totalBanam.subtract(totalJama)
        val (netClass, netTag) = when {
            totalNet > threshold -> "bal-banam" to "بنام"
            totalNet < negThreshold -> "bal-jama" to "جمع"
            else -> "bal-zero" to "برابر"
        }
        val summaryRowsHtml = """
            <tr>
              <td class='sum-banam-cell num'>${UrduUtils.formatAmount(totalBanam)}</td>
              <td class='sum-jama-cell num'>${UrduUtils.formatAmount(totalJama)}</td>
              <td class='sum-net-cell $netClass'><span class='sum-net-inline'><span class='bal-amt num'>${UrduUtils.formatAmount(totalNet.abs())}</span><span class='bal-tag'>$netTag</span></span></td>
            </tr>
        """.trimIndent()

        val now = LocalDateTime.now()
        val printDate = now.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val printTime = now.format(DateTimeFormatter.ofPattern("hh:mm a"))

        return """
            <!doctype html>
            <html lang="ur" dir="rtl">
            <head>
            <meta charset="UTF-8">
            <style>
              @page { size: A4 portrait; margin: 6mm 5mm; }
$CALIBRI_FONT_CSS
              body { font-family: 'Calibri', sans-serif; color: #000000; margin: 0; padding: 6px 0.5cm; box-sizing: border-box; font-size: 12.5px; }
              @media print { body { padding: 0; } }
              .letterhead { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; gap: 8px; border-bottom: 2px solid #17634C; padding-bottom: 8px; margin-bottom: 8px; }
              .lh-brand { text-align: right; font-size: 12.5px; color: #466156; white-space: nowrap; }
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 400;
                font-style: normal;
              }
              @font-face {
                font-family: 'Bombay Black Unicode';
                src: url('file:///android_asset/fonts/BombayBlackUnicode.ttf') format('truetype');
                font-weight: 700;
                font-style: normal;
              }
              .lh-title { text-align: center; }
              .lh-title h1 { margin: 0; font-family: 'Bombay Black Unicode', 'Calibri', sans-serif !important; font-size: 24px; font-weight: 700; color: #17634C; line-height: 1.4; white-space: nowrap; }
              .lh-title p { margin: 2px 0 0; font-size: 12px; color: #5a7066; font-weight: bold; }
              .lh-meta { text-align: left; font-size: 12px; line-height: 1.6; color: #334b41; white-space: nowrap; }
              .summary-strip { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; margin-bottom: 8px; }
              .sum-box { border: 1.5px solid #c9dcd1; border-radius: 7px; padding: 5px 6px; text-align: center; background: #fff; line-height: 1.3; }
              .sum-box .lbl { font-size: 11.5px; color: #5c7267; margin-bottom: 2px; white-space: nowrap; }
              .sum-box .val { font-size: 14px; font-weight: bold; white-space: nowrap; }
              .sum-debit { background: #fef2f2; border-color: #fecaca; color: #b91c1c; }
              .sum-credit { background: #ecfdf5; border-color: #bbf7d0; color: #15803d; }
              .num { direction: ltr; unicode-bidi: embed; font-variant-numeric: tabular-nums; white-space: nowrap; }
              .bold { font-weight: bold; }
              .curr-tag { font-size: 11px; background: #e6f0ea; color: #17634C; padding: 1px 5px; border-radius: 4px; margin-right: 4px; }
              table { width: 100%; border-collapse: collapse; table-layout: fixed; margin-top: 4px; color: #000000; }
              th, td { border: 1px solid #9bb0a3; padding: 6px 5px; text-align: center; vertical-align: middle; color: #000000; font-weight: bold; font-size: ${sz}px; box-sizing: border-box; }
              .col-fit { white-space: nowrap; padding: 6px 4px; }
              .col-amt { white-space: nowrap; padding: 6px 5px; }
              .col-detail { text-align: start; unicode-bidi: plaintext; overflow-wrap: break-word; line-height: 1.45; padding: 6px 8px; font-weight: 900; -webkit-text-stroke: 0.38px currentColor; }
              thead th { background: #e6f0ea; color: #000000; font-weight: 900; font-size: ${thSz}px; white-space: nowrap; -webkit-text-stroke: 0.42px currentColor; }
              tbody tr:nth-child(even) { background: #f9fcfa; }
              tfoot th, tfoot td { background: #dcebe1; color: #000000; font-weight: 900; font-size: ${footSz}px; border-top: 2px solid #17634C; white-space: nowrap; -webkit-text-stroke: 0.38px currentColor; }
              tfoot tr.tfoot-gap td { height: 0.2cm; padding: 0; border-left: none; border-right: none; border-top: 1px solid #9bb0a3; border-bottom: 2px solid #17634C; background: transparent; }
              .bal-cell { white-space: nowrap; padding: 6px 8px; font-weight: 900; -webkit-text-stroke: 0.38px currentColor; }
              .bal-flex { display: flex; justify-content: space-between; align-items: center; gap: 8px; width: 100%; }
              .bal-amt { text-align: right; white-space: nowrap; font-weight: 900; }
              .bal-tag { text-align: left; font-size: ${tagSz}px; font-weight: 900; white-space: nowrap; }
              .bal-banam, .bal-banam .bal-amt, .bal-banam .bal-tag { color: #b91c1c !important; }
              .bal-jama, .bal-jama .bal-amt, .bal-jama .bal-tag { color: #15803d !important; }
              .bal-zero, .bal-zero .bal-amt, .bal-zero .bal-tag { color: #000000 !important; }
              .khata-summary-table { width: 100%; border-collapse: collapse; table-layout: fixed; margin-top: 10px; page-break-inside: avoid; break-inside: avoid; }
              .khata-summary-table th { background: #dcebe1; color: #000000; border: 1.5px solid #17634C; padding: 6px 8px; font-size: ${sumThSz}px; font-weight: 900; text-align: center; -webkit-text-stroke: 0.38px currentColor; }
              .khata-summary-table td { border: 1.5px solid #17634C; padding: 8px 8px; font-size: ${sumTdSz}px; font-weight: 900; text-align: center; white-space: nowrap; -webkit-text-stroke: 0.38px currentColor; }
              .khata-summary-table td.sum-banam-cell { background: #fef2f2; color: #b91c1c !important; }
              .khata-summary-table td.sum-jama-cell { background: #ecfdf5; color: #15803d !important; }
              .khata-summary-table td.sum-net-cell { background: #f3f9f5; }
              .sum-net-inline { display: inline-flex; align-items: center; justify-content: center; gap: 8px; }
            </style>
            </head>
            <body>
              <div class="letterhead">
                <div class="lh-brand"><b>${esc(title)}</b><br>حساب کھاتہ سسٹم</div>
                <div class="lh-title">
                  <h1>تمام کھاتوں کی فہرست</h1>
                  <p>${esc(filterLabel)} · کل کھاتے دار: <span class="num">${accounts.size}</span></p>
                </div>
                <div class="lh-meta">
                  تاریخ پرنٹ: <b class="num">$printDate</b><br>
                  وقت: <b class="num">$printTime</b>
                </div>
              </div>

              <table>
                <colgroup>
                  <col style="width:9.0%">
                  <col style="width:16.0%">
                  <col style="width:47.0%">
                  <col style="width:28.0%">
                </colgroup>
                <thead>
                  <tr>
                    <th class="col-fit">نمبر</th>
                    <th class="col-fit">کوڈ</th>
                    <th class="col-detail">کھاتے دار کا نام</th>
                    <th class="bal-cell">کل رقم</th>
                  </tr>
                </thead>
                <tbody>
                  ${if (accounts.isEmpty()) "<tr><td colspan='4'>کوئی کھاتہ موجود نہیں</td></tr>" else rowsHtml}
                </tbody>
              </table>

              <table class="khata-summary-table">
                <thead>
                  <tr>
                    <th>کل بنام</th>
                    <th>کل جمع</th>
                    <th>بقایا</th>
                  </tr>
                </thead>
                <tbody>
                  $summaryRowsHtml
                </tbody>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    private fun formatDashDate(iso: String): String =
        UrduUtils.formatDisplayDate(iso).replace("/", "-")

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
