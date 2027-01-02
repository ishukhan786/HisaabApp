package com.ishtiaquddin.hisaab.util

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/**
 * Currency-tagged exact monetary value using [BigDecimal].
 * Prevents accidentally mixing AED and PKR in the same calculation without an explicit conversion.
 */
data class MonetaryAmount(
    val amount: BigDecimal,
    val currency: String
) {
    val normalizedCurrency: String = currency.trim().lowercase(Locale.ENGLISH).ifBlank { "pkr" }

    fun plus(other: MonetaryAmount): MonetaryAmount {
        require(normalizedCurrency == other.normalizedCurrency) {
            "مختلف کرنسیوں ($normalizedCurrency اور ${other.normalizedCurrency}) کو بغیر ریٹ تبدیلی کے جمع نہیں کیا جا سکتا"
        }
        return MonetaryAmount(amount.add(other.amount), normalizedCurrency)
    }

    fun minus(other: MonetaryAmount): MonetaryAmount {
        require(normalizedCurrency == other.normalizedCurrency) {
            "مختلف کرنسیوں ($normalizedCurrency اور ${other.normalizedCurrency}) کو بغیر ریٹ تبدیلی کے منفی نہیں کیا جا سکتا"
        }
        return MonetaryAmount(amount.subtract(other.amount), normalizedCurrency)
    }

    fun convertTo(targetCurrency: String, exchangeRate: BigDecimal): MonetaryAmount {
        require(exchangeRate > BigDecimal.ZERO) { "ایکسچینج ریٹ صفر سے زیادہ ہونا چاہیے" }
        val target = targetCurrency.trim().lowercase(Locale.ENGLISH)
        return MonetaryAmount(UrduUtils.roundMoney(amount.multiply(exchangeRate)), target)
    }
}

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
     * true  (default) = Pakistani / South Asian (10,00,000 / 17,34,98,640)
     * false           = American / International (1,000,000 / 173,498,640)
     */
    @Volatile
    var usePakistaniCommas: Boolean = true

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

    private val STRICT_DECIMAL_REGEX = Regex("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)$")
    private val VALID_INTL_GROUPING = Regex("^\\d{1,3}(,\\d{3})+$")
    private val VALID_PK_GROUPING = Regex("^\\d{1,2}(,\\d{2})*,\\d{3}$")
    private val ZERO_THRESHOLD = BigDecimal("0.005")

    /** Returns true if a non-blank persisted/imported amount string is malformed and would otherwise be treated as 0. */
    fun isInvalidStoredAmount(raw: String): Boolean {
        if (raw.isBlank()) return false
        return parseAmountStrict(raw, allowNegative = true, maxDecimalPlaces = 6).isFailure
    }

    /** Sums [MonetaryAmount] values strictly per currency using [MonetaryAmount.plus] (never mixes currencies). */
    fun sumByCurrency(items: Iterable<MonetaryAmount>): Map<String, MonetaryAmount> {
        val acc = LinkedHashMap<String, MonetaryAmount>()
        for (item in items) {
            val cur = item.normalizedCurrency
            val prev = acc[cur]
            acc[cur] = if (prev == null) item else prev.plus(item)
        }
        return acc
    }

    /** Formats a per-currency totals map cleanly without ever mixing currencies (e.g. "PKR 50,000 · AED 1,200"). */
    fun formatCurrencyTotals(totals: Map<String, MonetaryAmount>, useAbs: Boolean = false): String {
        val nonZero = totals.entries
            .sortedBy { if (it.key == "pkr") 0 else if (it.key == "aed") 1 else 2 }
            .filter { it.value.amount.abs() >= ZERO_THRESHOLD }
        if (nonZero.isEmpty()) return "0"
        return nonZero.joinToString(" · ") { (cur, money) ->
            val v = if (useAbs) money.amount.abs() else money.amount
            "${cur.uppercase(Locale.ENGLISH)} ${formatAmount(v)}"
        }
    }

    fun normalizeNumericInput(input: String): String {
        val norm = normalizeDigits(input).replace(",", "").replace(" ", "").trim()
        return norm
    }

    /**
     * Strict financial amount parser using [BigDecimal]:
     * - Returns `Result.success(null)` for empty/blank input (keeps optional empty fields distinguishable from zero).
     * - Supports English (`0-9`), Urdu (`۰-۹`), and Arabic (`٠-٩`) digits, plus Arabic decimal (`٫`) and thousands (`٬`, `,`).
     * - Rejects malformed inputs (`ABC`, `12XYZ`, `--100`, `1..50`, negative values when [allowNegative] is false, etc.)
     *   with clear Urdu error messages instead of silently converting them to zero.
     */
    fun parseAmountStrict(
        input: String,
        allowNegative: Boolean = false,
        maxDecimalPlaces: Int = 0,
        fieldLabelUr: String = "رقم"
    ): Result<BigDecimal?> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return Result.success(null)

        val normalized = normalizeDigits(trimmed)
            .replace("\u00A0", "") // non-breaking space
            .replace(" ", "")

        // Reject repeated or misplaced separators like ",," or "1..50" or ",."
        if (normalized.contains(",,") || normalized.contains("..") || normalized.startsWith(",") || normalized.endsWith(",")) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr درست نہیں: «$trimmed» — براہِ کرم صرف درست اعداد درج کریں")
            )
        }
        // Reject commas inside fractional part (e.g., "100.5,0")
        val dotCount = normalized.count { it == '.' }
        if (dotCount > 1) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr میں ایک سے زیادہ اعشاریہ (.) نہیں ہو سکتے: «$trimmed»")
            )
        }
        if (dotCount == 1 && normalized.substringAfter('.').contains(',')) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr درست نہیں: «$trimmed» — اعشاریہ کے بعد کوما نہیں آ سکتا")
            )
        }

        // Validate comma grouping when commas are present (reject malformed groupings like "12,34")
        val unsignedForGrouping = normalized.removePrefix("-").removePrefix("+")
        val intPartForGrouping = unsignedForGrouping.substringBefore('.')
        if (intPartForGrouping.contains(',')) {
            if (!VALID_INTL_GROUPING.matches(intPartForGrouping) && !VALID_PK_GROUPING.matches(intPartForGrouping)) {
                return Result.failure(
                    IllegalArgumentException("$fieldLabelUr میں کوما کی ترتیب درست نہیں: «$trimmed»")
                )
            }
        }

        val noCommas = normalized.replace(",", "")
        if (!STRICT_DECIMAL_REGEX.matches(noCommas)) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr درست نہیں: «$trimmed» — صرف ہندسے (0-9) اور اعشاریہ درج کریں")
            )
        }

        val bd = runCatching { BigDecimal(noCommas) }.getOrElse {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr درست نہیں: «$trimmed»")
            )
        }
        if (!allowNegative && bd < BigDecimal.ZERO) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr منفی (-) نہیں ہو سکتی: «$trimmed»")
            )
        }
        val fractional = noCommas.substringAfter('.', "")
        if (maxDecimalPlaces == 0 && (noCommas.contains('.') || fractional.isNotEmpty())) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr میں اعشاریہ (.) کی اجازت نہیں — صرف مکمل عدد درج کریں: «$trimmed»")
            )
        }
        if (fractional.length > maxDecimalPlaces) {
            return Result.failure(
                IllegalArgumentException("$fieldLabelUr میں اعشاریہ کے بعد زیادہ سے زیادہ $maxDecimalPlaces ہندسے ہو سکتے ہیں: «$trimmed»")
            )
        }
        return Result.success(bd)
    }

    /**
     * Validates an optional or required financial field and returns its canonical plain-decimal string
     * (or `""` if empty and optional). Never silently converts invalid input to zero.
     */
    fun validateAndNormalizeAmount(
        input: String,
        fieldLabelUr: String = "رقم",
        allowNegative: Boolean = false,
        maxDecimalPlaces: Int = 0
    ): Result<String> {
        return parseAmountStrict(
            input = input,
            allowNegative = allowNegative,
            maxDecimalPlaces = maxDecimalPlaces,
            fieldLabelUr = fieldLabelUr
        ).map { bd ->
            if (bd == null) "" else bd.stripTrailingZeros().let {
                if (it.compareTo(BigDecimal.ZERO) == 0) "0" else it.toPlainString()
            }
        }
    }

    /**
     * Zero-allocation fast check for canonical persisted ASCII numbers: optional leading '-',
     * digits, optional '.' with up to 6 fractional digits (no commas, spaces, or non-ASCII digits).
     * Returns true iff [s] can be parsed directly without regex or StringBuilder normalization.
     */
    private fun isCanonicalAsciiNumber(s: String): Boolean {
        val len = s.length
        if (len == 0) return false
        var i = 0
        if (s[0] == '-') {
            if (len == 1) return false
            i = 1
        }
        var seenDot = false
        var fracDigits = 0
        var intDigits = 0
        while (i < len) {
            val c = s[i]
            if (c in '0'..'9') {
                if (seenDot) {
                    fracDigits++
                    if (fracDigits > 6) return false
                } else {
                    intDigits++
                }
            } else if (c == '.' && !seenDot) {
                seenDot = true
            } else {
                return false
            }
            i++
        }
        return intDigits > 0 || fracDigits > 0
    }

    /** Exact [BigDecimal] parser for already-persisted records (returns [BigDecimal.ZERO] for blank/legacy non-numeric). */
    fun parseAmountBigDecimal(input: String): BigDecimal {
        if (input.isEmpty()) return BigDecimal.ZERO
        if (isCanonicalAsciiNumber(input)) {
            return BigDecimal(input)
        }
        if (input.isBlank()) return BigDecimal.ZERO
        return parseAmountStrict(input, allowNegative = true, maxDecimalPlaces = 6)
            .getOrNull() ?: BigDecimal.ZERO
    }

    /** Sums string amounts using exact [BigDecimal] arithmetic. */
    fun sumAmounts(values: Iterable<String>): BigDecimal {
        var total = BigDecimal.ZERO
        for (v in values) {
            if (v.isNotEmpty()) {
                total = total.add(parseAmountBigDecimal(v))
            }
        }
        return total
    }

    /** Standard integer accounting rounding (HALF_UP, 0 decimal places by default). */
    fun roundMoney(amount: BigDecimal, scale: Int = 0): BigDecimal =
        amount.setScale(scale, RoundingMode.HALF_UP)

    fun parseAmount(input: String): Double {
        if (input.isEmpty()) return 0.0
        if (isCanonicalAsciiNumber(input)) {
            return input.toDoubleOrNull() ?: 0.0
        }
        return parseAmountBigDecimal(input).toDouble()
    }

    fun formatAmount(amount: BigDecimal): String {
        val rounded = roundMoney(amount, 0)
        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "0"
        val raw = rounded.toBigInteger().toString()
        return formatNumberBySystem(raw)
    }

    fun formatAmount(amount: Double): String {
        if (!amount.isFinite() || abs(amount) < 0.5) return "0"
        return formatAmount(BigDecimal.valueOf(amount))
    }

    fun formatAmountString(raw: String): String {
        if (raw.isBlank()) return ""
        val parsed = parseAmountStrict(raw, allowNegative = true, maxDecimalPlaces = 6).getOrNull() ?: return raw
        return formatAmount(parsed)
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
        val parsed = parseAmountStrict(amount, allowNegative = true, maxDecimalPlaces = 6).getOrNull() ?: return ""
        return amountToUrduShort(parsed)
    }

    fun amountToUrduShort(amount: BigDecimal): String {
        val rounded = roundMoney(amount, 0)
        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "صفر"
        val isNegative = rounded < BigDecimal.ZERO
        val intPart = rounded.abs().toBigInteger()
        return if (isNegative) "منفی ${bigIntToUrduFull(intPart)}" else bigIntToUrduFull(intPart)
    }

    fun amountToUrduShort(amount: Double): String {
        if (!amount.isFinite()) return ""
        return amountToUrduShort(BigDecimal.valueOf(amount))
    }

    /**
     * Compact highest-unit Urdu amount for tight Register Print/PDF columns ("لفظوں"):
     * returns ONLY the single highest Pakistani/Indian unit (کروڑ / لاکھ / ہزار / سو / 1–99),
     * ignoring fractional decimals and signs (absolute value).
     *
     * Examples:
     * - 150,000 -> "ایک لاکھ"
     * - 10,560 -> "دس ہزار"
     * - 1,050,000 -> "دس لاکھ"
     * - 10,505,000 -> "ایک کروڑ"
     * - 500 -> "پانچ سو"
     * - 75 -> "پچہتر"
     * - 0 -> "صفر"
     */
    fun amountToUrduHighestUnit(amount: String): String {
        val intPart = parseAmountToAbsBigInt(amount) ?: return ""
        return bigIntToUrduHighestUnit(intPart)
    }

    fun amountToUrduHighestUnit(amount: BigDecimal): String {
        val intPart = amount.abs().toBigInteger()
        return bigIntToUrduHighestUnit(intPart)
    }

    fun amountToUrduHighestUnit(amount: Double): String {
        if (!amount.isFinite()) return ""
        return amountToUrduHighestUnit(BigDecimal.valueOf(amount))
    }

    private fun parseAmountToAbsBigInt(raw: String): BigInteger? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = normalizeDigits(trimmed)
            .replace("\u00A0", "")
            .replace(",", "")
            .replace(" ", "")
        if (normalized.isEmpty()) return null
        val unsigned = when {
            normalized.startsWith("+") || normalized.startsWith("-") -> normalized.substring(1)
            else -> normalized
        }
        if (unsigned.isEmpty()) return null
        val dotIdx = unsigned.indexOf('.')
        val intStr = if (dotIdx >= 0) unsigned.substring(0, dotIdx) else unsigned
        val decStr = if (dotIdx >= 0) unsigned.substring(dotIdx + 1) else ""
        if (decStr.contains('.')) return null
        if (decStr.isNotEmpty() && !decStr.all { it.isDigit() }) return null
        if (intStr.isEmpty()) {
            return if (decStr.isNotEmpty()) BigInteger.ZERO else null
        }
        if (!intStr.all { it.isDigit() }) return null
        return runCatching { BigInteger(intStr) }.getOrNull()
    }

    private fun bigIntToUrduHighestUnit(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "صفر"
        return when {
            value >= CRORE -> {
                val crores = value / CRORE
                val prefix = if (crores < BigInteger.valueOf(100)) {
                    URDU_NUMBERS_1_TO_99[crores.toInt()].orEmpty()
                } else {
                    bigIntToUrduFull(crores)
                }
                if (prefix.isNotEmpty()) "$prefix کروڑ" else ""
            }
            value >= LAKH -> {
                val lakhs = (value / LAKH).toInt()
                val w = URDU_NUMBERS_1_TO_99[lakhs].orEmpty()
                if (w.isNotEmpty()) "$w لاکھ" else ""
            }
            value >= HAZAR -> {
                val hazar = (value / HAZAR).toInt()
                val w = URDU_NUMBERS_1_TO_99[hazar].orEmpty()
                if (w.isNotEmpty()) "$w ہزار" else ""
            }
            value >= SAU -> {
                val sau = (value / SAU).toInt()
                val w = URDU_NUMBERS_1_TO_99[sau].orEmpty()
                if (w.isNotEmpty()) "$w سو" else ""
            }
            else -> URDU_NUMBERS_1_TO_99[value.toInt()].orEmpty()
        }
    }

    private fun bigIntToUrduFull(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "صفر"
        val parts = mutableListOf<String>()
        var rem = value

        if (rem >= CRORE) {
            val crores = rem / CRORE
            rem %= CRORE
            val prefix = if (crores < BigInteger.valueOf(100)) {
                URDU_NUMBERS_1_TO_99[crores.toInt()].orEmpty()
            } else {
                bigIntToUrduFull(crores)
            }
            if (prefix.isNotEmpty()) parts.add("$prefix کروڑ")
        }
        if (rem >= LAKH) {
            val lakhs = (rem / LAKH).toInt()
            rem %= LAKH
            val w = URDU_NUMBERS_1_TO_99[lakhs].orEmpty()
            if (w.isNotEmpty()) parts.add("$w لاکھ")
        }
        if (rem >= HAZAR) {
            val hazar = (rem / HAZAR).toInt()
            rem %= HAZAR
            val w = URDU_NUMBERS_1_TO_99[hazar].orEmpty()
            if (w.isNotEmpty()) parts.add("$w ہزار")
        }
        if (rem >= SAU) {
            val sau = (rem / SAU).toInt()
            rem %= SAU
            val w = URDU_NUMBERS_1_TO_99[sau].orEmpty()
            if (w.isNotEmpty()) parts.add("$w سو")
        }
        if (rem > BigInteger.ZERO) {
            val w = URDU_NUMBERS_1_TO_99[rem.toInt()].orEmpty()
            if (w.isNotEmpty()) parts.add(w)
        }
        return parts.joinToString(" ")
    }

    /**
     * Next auto khata code in "KH-NNNN" format (KH-0001, KH-0002, ...).
     * Fixed-length 4-digit zero-padded for clean sorting, scales past 9,999,
     * and never reuses a code already taken.
     */
    @Suppress("UNUSED_PARAMETER")
    fun nextKhataCode(existingCodes: List<String>, year: Int = LocalDate.now().year): String {
        val prefix = "KH-"
        val used = existingCodes
            .map { normalizeDigits(it).trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val highest = used
            .filter { it.startsWith(prefix) }
            .mapNotNull { it.removePrefix(prefix).toIntOrNull() }
            .maxOrNull() ?: 0
        var next = highest + 1
        var candidate = prefix + next.toString().padStart(4, '0')
        while (candidate in used) {
            next++
            candidate = prefix + next.toString().padStart(4, '0')
        }
        return candidate
    }

    private val TIME_24_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val TIME_12_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

    fun todayIso(): String = LocalDate.now().format(ISO_FMT)

    fun nowTime24(): String = java.time.LocalTime.now().format(TIME_24_FMT)

    /** Normalizes 24-hour time strings (e.g. "9:00" -> "09:00", "9:5" -> "09:05") for lexical sorting. */
    fun normalizeTime24(raw: String): String {
        val t = normalizeDigits(raw).trim()
        if (t.isEmpty()) return ""
        val parts = t.split(":")
        if (parts.size == 2) {
            val h = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) {
                return "%02d:%02d".format(Locale.ENGLISH, h, m)
            }
        }
        return t
    }

    fun formatDisplayTime(time24: String): String {
        val t = normalizeTime24(time24)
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
