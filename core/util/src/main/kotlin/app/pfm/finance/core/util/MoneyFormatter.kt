package app.pfm.finance.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {
    private const val AMOUNT_SCALE = 2
    private const val GROUP_SIZE = 3
    private const val AMOUNT_PATTERN = "#,##0.00"

    fun formatAmount(amount: BigDecimal): String {
        val scaled = amount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
        val normalized = if (scaled.signum() == 0) {
            BigDecimal.ZERO.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
        } else {
            scaled
        }
        val formatter = DecimalFormat(AMOUNT_PATTERN, DecimalFormatSymbols(Locale.US))
        return formatter.format(normalized)
    }

    fun formatInputGrouped(raw: String): String {
        if (raw.isEmpty()) return ""
        val cleaned = raw.replace(",", "")
        val isNegative = cleaned.startsWith('-')
        val unsigned = if (isNegative) cleaned.substring(1) else cleaned
        val dotIndex = unsigned.indexOf('.')
        val intPart = if (dotIndex >= 0) unsigned.substring(0, dotIndex) else unsigned
        val decimalPart = if (dotIndex >= 0) unsigned.substring(dotIndex) else ""
        val groupedInt = groupIntegerDigits(intPart)
        return buildString {
            if (isNegative) append('-')
            append(groupedInt)
            append(decimalPart)
        }
    }

    private fun groupIntegerDigits(digits: String): String {
        if (digits.length <= GROUP_SIZE) return digits
        val builder = StringBuilder(digits.length + digits.length / GROUP_SIZE)
        val remainder = digits.length % GROUP_SIZE
        for (index in digits.indices) {
            if (index > 0 && (index - remainder) % GROUP_SIZE == 0) {
                builder.append(',')
            }
            builder.append(digits[index])
        }
        return builder.toString()
    }
}
