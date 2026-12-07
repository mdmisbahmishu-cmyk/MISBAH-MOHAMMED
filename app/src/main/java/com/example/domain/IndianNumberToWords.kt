package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Compulsory Indian Numbering System converter and currency formatter for official TGMREIS documents.
 * Supports Rupees, Paise, Hundreds, Thousands, Lakhs, Crores, Zero, and Decimal amounts.
 */
object IndianNumberToWords {

    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    /**
     * Converts a non-negative integer into Indian words with hyphenated compound tens (e.g. "Twenty-One").
     */
    fun numberToIndianWords(value: Long, useHyphen: Boolean = true, useAndBeforeLastTwoDigits: Boolean = true): String {
        if (value == 0L) return "Zero"
        val n = kotlin.math.abs(value)
        val parts = mutableListOf<String>()

        val crores = n / 10_000_000L
        var rem = n % 10_000_000L
        val lakhs = rem / 100_000L
        rem %= 100_000L
        val thousands = rem / 1_000L
        rem %= 1_000L
        val hundreds = rem / 100L
        val lastTwo = (rem % 100L).toInt()

        if (crores > 0) {
            val croreWords = if (crores >= 100) {
                numberToIndianWords(crores, useHyphen, false)
            } else {
                twoDigitWords(crores.toInt(), useHyphen)
            }
            parts.add("$croreWords Crore")
        }
        if (lakhs > 0) {
            parts.add("${twoDigitWords(lakhs.toInt(), useHyphen)} Lakh")
        }
        if (thousands > 0) {
            parts.add("${twoDigitWords(thousands.toInt(), useHyphen)} Thousand")
        }
        if (hundreds > 0) {
            parts.add("${ones[hundreds.toInt()]} Hundred")
        }
        if (lastTwo > 0) {
            val lastWords = twoDigitWords(lastTwo, useHyphen)
            if (useAndBeforeLastTwoDigits && parts.isNotEmpty()) {
                parts.add("and $lastWords")
            } else {
                parts.add(lastWords)
            }
        }
        return parts.joinToString(" ")
    }

    private fun twoDigitWords(n: Int, useHyphen: Boolean): String {
        if (n == 0) return ""
        if (n < 20) return ones[n]
        val t = n / 10
        val o = n % 10
        return if (o == 0) {
            tens[t]
        } else if (useHyphen) {
            "${tens[t]}-${ones[o]}"
        } else {
            "${tens[t]} ${ones[o]}"
        }
    }

    /**
     * Standard format matching TGMREIS Proceedings & Prompt examples:
     * 1800 -> "Rupees One Thousand Eight Hundred Only."
     * 21380 -> "Rupees Twenty-One Thousand Three Hundred and Eighty Only."
     * 73655 -> "Rupees Seventy-Three Thousand Six Hundred and Fifty-Five Only."
     * 184798.21 -> "Rupees One Lakh Eighty-Four Thousand Seven Hundred and Ninety-Eight and Twenty-One Paise Only."
     */
    fun toRupeesWords(
        amount: BigDecimal,
        includePeriod: Boolean = true,
        includeOnly: Boolean = true,
        useHyphen: Boolean = true,
        useAnd: Boolean = true
    ): String {
        val scaled = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val rupees = scaled.toLong()
        val paise = scaled.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        val signPrefix = if (amount < BigDecimal.ZERO) "Minus " else ""

        val rupeeWords = numberToIndianWords(rupees, useHyphen = useHyphen, useAndBeforeLastTwoDigits = useAnd)
        val core = if (paise > 0) {
            val paiseWords = twoDigitWords(paise, useHyphen)
            if (rupees == 0L) {
                "${signPrefix}Rupees Zero and $paiseWords Paise"
            } else {
                "${signPrefix}Rupees $rupeeWords and $paiseWords Paise"
            }
        } else {
            "${signPrefix}Rupees $rupeeWords"
        }

        val withOnly = if (includeOnly) "$core Only" else core
        return if (includePeriod) "$withOnly." else withOnly
    }

    /**
     * Format matching the official Non-Drawl Certificate reference:
     * (Rupees One Lakh Sixty Seven Thousand Seven Hundred and Ninety)
     */
    fun toNonDrawlWords(amount: BigDecimal): String {
        return toRupeesWords(
            amount = amount,
            includePeriod = false,
            includeOnly = false,
            useHyphen = false,
            useAnd = true
        )
    }

    /**
     * Format matching the official Advance Stamped Receipt reference:
     * (Rupees Thirty Nine Thousand Six Hundred Twenty Rupees Only) or standard Only format
     */
    fun toAdvanceReceiptWords(amount: BigDecimal): String {
        val scaled = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val rupees = scaled.toLong()
        val paise = scaled.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        val words = numberToIndianWords(rupees, useHyphen = false, useAndBeforeLastTwoDigits = false)
        return if (paise > 0) {
            val paiseWords = twoDigitWords(paise, false)
            "Rupees $words and $paiseWords Paise Only"
        } else {
            "Rupees $words Rupees Only"
        }
    }

    /**
     * Formats amount using Indian comma grouping (e.g., 1,67,790 or 1,67,790.21).
     */
    fun formatIndianNumber(amount: BigDecimal, decimals: Int = 2): String {
        val scaled = amount.setScale(decimals, RoundingMode.HALF_UP)
        val negative = scaled < BigDecimal.ZERO
        val plain = scaled.abs().toPlainString()
        val parts = plain.split(".")
        val intPart = parts[0]
        val decPart = if (parts.size > 1) ".${parts[1]}" else ""

        val grouped = groupIndianDigits(intPart)
        return (if (negative) "-" else "") + grouped + decPart
    }

    /**
     * Formats integer rupees for official documents (e.g., 1,67,790 or 1,67,790.50 if paise exist).
     */
    fun formatIndianRupeesCompact(amount: BigDecimal): String {
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        return if (scaled.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
            formatIndianNumber(scaled, 0)
        } else {
            formatIndianNumber(scaled, 2)
        }
    }

    /**
     * Formats amount with `=00` suffix as used in Consolidated Statement of Accounts & Statement of Bills Claimed.
     * Example: 35125 -> "35,125=00", 167790 -> "1,67,790=00"
     */
    fun formatIndianEqualsPaise(amount: BigDecimal): String {
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        val plain = scaled.abs().toPlainString()
        val parts = plain.split(".")
        val grouped = groupIndianDigits(parts[0])
        val paise = if (parts.size > 1) parts[1] else "00"
        return (if (scaled < BigDecimal.ZERO) "-" else "") + "$grouped=$paise"
    }

    /**
     * Standard International comma grouping (184,798.21) as seen on the NACOF PMU statement total.
     */
    fun formatStandardDecimal(amount: BigDecimal, decimals: Int = 2): String {
        val scaled = amount.setScale(decimals, RoundingMode.HALF_UP)
        val negative = scaled < BigDecimal.ZERO
        val plain = scaled.abs().toPlainString()
        val parts = plain.split(".")
        val intPart = parts[0]
        val decPart = if (parts.size > 1) ".${parts[1]}" else ""
        val sb = StringBuilder()
        var count = 0
        for (i in intPart.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(',')
            sb.append(intPart[i])
            count++
        }
        return (if (negative) "-" else "") + sb.reverse().toString() + decPart
    }

    private fun groupIndianDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val prefix = digits.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in prefix.length - 1 downTo 0) {
            if (count > 0 && count % 2 == 0) sb.append(',')
            sb.append(prefix[i])
            count++
        }
        return "${sb.reverse()},$lastThree"
    }
}
