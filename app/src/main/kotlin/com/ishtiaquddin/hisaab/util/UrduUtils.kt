package com.ishtiaquddin.hisaab.util

import java.math.BigInteger
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

object UrduUtils {

    private val URDU_NUMBERS_1_TO_99 = mapOf(
        1 to "ایک", 2 to "دو", 3 to "تین", 4 to "چار", 5 to "پانچ",
        6 to "چھ", 7 to "سات", 8 to "آٹھ", 9 to "نو", 10 to "دس",
        11 to "گیارہ", 12 to "بارہ", 13 to "تیرہ", 14 to "چودہ", 15 to "پندرہ",
        16 to "سولہ", 17 to "سترہ", 18 to "اٹھارہ", 19 to "انیس", 20 to "بیس",
        21 to "اکیس", 22 to "بائیس", 23 to "تئیس", 24 to "چوبیس", 25 to "پچیس",
        26 to "چھبیس", 27 to "ستائیس", 28 to "اٹھائیس", 29 to "انتیس", 30 to "تیس",
        31 to "اکتیس", 32 to "بتیس", 33 to "تینتیس", 34 to "چونتیس", 35 to "پینتیس",
        36 to "چھتیس", 37 to "سینتیس", 38 to "اڑتیس", 39 to "انتالیس", 40 to "چالیس",
        41 to "اکتالیس", 42 to "بیالیس", 43 to "تینتالیس", 44 to "چوالیس", 45 to "پینتالیس",
        46 to "چھیالیس", 47 to "سینتالیس", 48 to "اڑتالیس", 49 to "انچاس", 50 to "پچاس",
        51 to "اکیاون", 52 to "باون", 53 to "ترپن", 54 to "چون", 55 to "پچپن",
        56 to "چھپن", 57 to "ستاون", 58 to "اٹھاون", 59 to "انسٹھ", 60 to "ساٹھ",
        61 to "اکسٹھ", 62 to "باسٹھ", 63 to "تریسٹھ", 64 to "چونسٹھ", 65 to "پینسٹھ",
        66 to "چھیاسٹھ", 67 to "سڑسٹھ", 68 to "اڑسٹھ", 69 to "انہتر", 70 to "ستر",
        71 to "اکہتر", 72 to "بہتر", 73 to "تہتر", 74 to "چوہتر", 75 to "پچہتر",
        76 to "چھہتر", 77 to "ستتر", 78 to "اٹھہتر", 79 to "اناسی", 80 to "اسی",
        81 to "اکیاسی", 82 to "بیاسی", 83 to "تراسی", 84 to "چوراسی", 85 to "پچاسی",
        86 to "چھیاسی", 87 to "ستاسی", 88 to "اٹھاسی", 89 to "نواسی", 90 to "نوے",
        91 to "اکانوے", 92 to "بانوے", 93 to "ترانوے", 94 to "چورانوے", 95 to "پچانوے",
        96 to "چھیانوے", 97 to "ستانوے", 98 to "اٹھانوے", 99 to "ننانوے"
    )

    private val CRORE = BigInteger.valueOf(10_000_000L)
    private val LAKH = BigInteger.valueOf(100_000L)
    private val HAZAR = BigInteger.valueOf(1_000L)
    private val SAU = BigInteger.valueOf(100L)

    private val ISO_FMT = DateTimeFormatter.ISO_LOCAL_DATE
    private val DISPLAY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)

    /**
     * Global number comma system:
     * false (default) = American / International (1,000,000 / 173,498,640)
     * true            = Pakistani / South Asian (10,00,000 / 17,34,98,640)
     */
    @Volatile
    var usePakistaniCommas: Boolean = false

    fun normalizeDigits(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (c in input) {
            when (c) {
                in '۰'..'۹' -> sb.append(('0'.code + (c.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (c.code - '٠'.code)).toChar())
                '٫' -> sb.append('.')
                '٬' -> sb.append(',')
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    fun normalizeNumericInput(input: String): String {
        val norm = normalizeDigits(input).replace(",", "").trim()
        return norm
    }

    fun parseAmount(input: String): Double {
        val cleaned = normalizeDigits(input).replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return 0.0
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    fun formatAmount(amount: Double): String {
        if (!amount.isFinite() || abs(amount) < 0.005) return "0"
        val raw = if (abs(amount - amount.toLong()) < 0.005) {
            amount.toLong().toString()
        } else {
            String.format(Locale.ENGLISH, "%.2f", amount)
                .trimEnd('0')
                .trimEnd('.')
        }
        return formatNumberBySystem(raw)
    }

    fun formatAmountString(raw: String): String {
        val cleaned = normalizeDigits(raw).replace(",", "").trim()
        if (cleaned.isEmpty()) return ""
        val v = cleaned.toDoubleOrNull() ?: return raw
        return formatAmount(v)
    }

    /** Formats a raw numeric string using the active accounting system (American or Pakistani). */
    fun formatNumberBySystem(raw: String, pakistani: Boolean = usePakistaniCommas): String =
        if (pakistani) formatPakistaniNumber(raw) else formatInternationalNumber(raw)

    /**
     * Formats a raw numeric string using the American / International comma system:
     * every 3 digits grouped (e.g., 100,000 / 1,000,000 / 10,000,000).
     */
    fun formatInternationalNumber(raw: String): String {
        val clean = normalizeDigits(raw).replace(",", "").trim()
        if (clean.isEmpty()) return ""
        val negative = clean.startsWith("-")
        val body = if (negative) clean.substring(1) else clean
        val dotIdx = body.indexOf('.')
        val intPart = if (dotIdx >= 0) body.substring(0, dotIdx) else body
        val decPart = if (dotIdx >= 0) body.substring(dotIdx) else ""
        if (intPart.length <= 3 || !intPart.all { it.isDigit() }) {
            return (if (negative) "-" else "") + intPart + decPart
        }
        val grouped = buildString {
            var idx = intPart.length % 3
            if (idx > 0) append(intPart.substring(0, idx))
            while (idx < intPart.length) {
                if (isNotEmpty()) append(',')
                append(intPart.substring(idx, idx + 3))
                idx += 3
            }
        }
        return (if (negative) "-" else "") + grouped + decPart
    }

    /**
     * Formats a raw numeric string using the Pakistani / South Asian accounting comma system:
     * last 3 digits grouped, then every 2 digits (e.g., 1,00,000 / 10,00,000 / 1,00,00,000).
     * Preserves trailing decimal point and fractional digits while typing.
     */
    fun formatPakistaniNumber(raw: String): String {
        val clean = normalizeDigits(raw).replace(",", "").trim()
        if (clean.isEmpty()) return ""
        val negative = clean.startsWith("-")
        val body = if (negative) clean.substring(1) else clean
        val dotIdx = body.indexOf('.')
        val intPart = if (dotIdx >= 0) body.substring(0, dotIdx) else body
        val decPart = if (dotIdx >= 0) body.substring(dotIdx) else ""
        if (intPart.length <= 3 || !intPart.all { it.isDigit() }) {
            return (if (negative) "-" else "") + intPart + decPart
        }
        val lastThree = intPart.takeLast(3)
        val rest = intPart.dropLast(3)
        val groupedRest = buildString {
            var idx = rest.length % 2
            if (idx > 0) {
                append(rest.substring(0, idx))
            }
            while (idx < rest.length) {
                if (isNotEmpty()) append(',')
                append(rest.substring(idx, idx + 2))
                idx += 2
            }
        }
        return (if (negative) "-" else "") + groupedRest + "," + lastThree + decPart
    }

    /** Formats every numeric segment inside a calculator expression with active system commas. */
    fun formatPakistaniExpression(expr: String): String {
        if (expr.isEmpty()) return ""
        val ops = setOf('+', '-', '×', '*', '÷', '/')
        val out = StringBuilder(expr.length + 8)
        val token = StringBuilder()
        for (i in expr.indices) {
            val ch = expr[i]
            if (ch in ops && !(ch == '-' && token.isEmpty() && (i == 0 || expr[i - 1] in ops))) {
                if (token.isNotEmpty()) {
                    out.append(formatNumberBySystem(token.toString()))
                    token.clear()
                }
                out.append(ch)
            } else {
                token.append(ch)
            }
        }
        if (token.isNotEmpty()) {
            out.append(formatNumberBySystem(token.toString()))
        }
        return out.toString()
    }

    fun amountToUrduShort(amount: String): String {
        val norm = normalizeDigits(amount).replace(",", "").replace(" ", "").trim()
        if (norm.isEmpty()) return ""
        val noSign = norm.removePrefix("-").removePrefix("+")
        val intPart = noSign.substringBefore('.')
        if (intPart.isEmpty() || !intPart.all { it.isDigit() }) return ""
        val value = intPart.toBigIntegerOrNull() ?: return ""
        return bigIntToUrduShort(value)
    }

    fun amountToUrduShort(amount: Double): String {
        if (!amount.isFinite()) return ""
        return bigIntToUrduShort(BigInteger.valueOf(abs(amount).toLong()))
    }

    private fun bigIntToUrduShort(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "صفر"
        if (value >= CRORE) {
            val crores = value / CRORE
            val prefix = if (crores < BigInteger.valueOf(100)) {
                URDU_NUMBERS_1_TO_99[crores.toInt()].orEmpty()
            } else {
                bigIntToUrduShort(crores)
            }
            return "$prefix کروڑ"
        }
        if (value >= LAKH) {
            val lakhs = (value / LAKH).toInt()
            return "${URDU_NUMBERS_1_TO_99[lakhs].orEmpty()} لاکھ"
        }
        if (value >= HAZAR) {
            val hazar = (value / HAZAR).toInt()
            return "${URDU_NUMBERS_1_TO_99[hazar].orEmpty()} ہزار"
        }
        if (value >= SAU) {
            val sau = (value / SAU).toInt()
            return "${URDU_NUMBERS_1_TO_99[sau].orEmpty()} سو"
        }
        return URDU_NUMBERS_1_TO_99[value.toInt()].orEmpty()
    }

    /**
     * Next auto khata code in "YYYY-NNN" format (2026-001, 2026-002, ...).
     * Sequence restarts at 001 every new year and never reuses a number already taken.
     */
    fun nextKhataCode(existingCodes: List<String>, year: Int = LocalDate.now().year): String {
        val prefix = "$year-"
        val used = existingCodes
            .map { normalizeDigits(it).trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val highest = used
            .filter { it.startsWith(prefix) }
            .mapNotNull { it.removePrefix(prefix).toIntOrNull() }
            .maxOrNull() ?: 0
        var next = highest + 1
        var candidate = prefix + next.toString().padStart(3, '0')
        while (candidate in used) {
            next++
            candidate = prefix + next.toString().padStart(3, '0')
        }
        return candidate
    }

    private val TIME_24_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val TIME_12_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

    fun todayIso(): String = LocalDate.now().format(ISO_FMT)

    fun nowTime24(): String = java.time.LocalTime.now().format(TIME_24_FMT)

    fun formatDisplayTime(time24: String): String {
        val t = time24.trim()
        if (t.isEmpty()) return ""
        return runCatching {
            java.time.LocalTime.parse(t, TIME_24_FMT).format(TIME_12_FMT)
        }.getOrDefault(t)
    }

    fun formatDisplayDateTime(isoDate: String, time24: String): String {
        val d = formatDisplayDate(isoDate)
        val t = formatDisplayTime(time24)
        return if (t.isNotBlank()) "$d · $t" else d
    }

    fun isValidIsoDate(iso: String): Boolean = runCatching {
        LocalDate.parse(iso, ISO_FMT)
        true
    }.getOrDefault(false)

    fun shiftDate(iso: String, deltaDays: Long): String = runCatching {
        LocalDate.parse(iso, ISO_FMT).plusDays(deltaDays).format(ISO_FMT)
    }.getOrDefault(todayIso())

    fun formatDisplayDate(iso: String): String = runCatching {
        LocalDate.parse(iso, ISO_FMT).format(DISPLAY_FMT)
    }.getOrDefault(iso)

    fun daysBetween(fromIso: String, toIso: String): Long = runCatching {
        ChronoUnit.DAYS.between(LocalDate.parse(fromIso, ISO_FMT), LocalDate.parse(toIso, ISO_FMT))
    }.getOrDefault(0L)

    fun currencyLabel(code: String): String = when (code.lowercase(Locale.ENGLISH)) {
        "afn" -> "افغانی"
        "aed" -> "درہم"
        else -> "روپیہ"
    }
}
