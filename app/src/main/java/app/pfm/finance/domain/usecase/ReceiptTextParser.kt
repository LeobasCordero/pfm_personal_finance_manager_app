package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ReceiptExtractionSource
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

object ReceiptTextParser {
    private val TOTAL_KEYWORD_REGEX = Regex(
        pattern = """\b(GRAND\s+TOTAL|TOTAL|IMPORTE|PAGAR|AMOUNT)\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val AMOUNT_REGEX = Regex(
        pattern = """(?:\$\s*)?(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+\.\d{1,2})|\$\s*(\d+)(?!\d)""",
    )
    private val ISO_DATE_REGEX = Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""")
    private val DMY_DATE_REGEX = Regex("""\b(\d{2})[/-](\d{2})[/-](\d{4})\b""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val NON_LETTER_REGEX = Regex("""[^\p{L}]+""")
    private val GENERIC_LABELS = setOf(
        "TOTAL",
        "TICKET",
        "RECIBO",
        "FECHA",
        "RFC",
        "SUBTOTAL",
        "IVA",
    )

    fun parse(
        rawText: String,
        source: ReceiptExtractionSource = ReceiptExtractionSource.LOCAL_OCR,
    ): ReceiptDraft {
        val lines = rawText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return ReceiptDraft(
            amount = extractAmount(lines),
            date = extractDate(rawText),
            concept = extractConcept(lines),
            rawText = rawText.trim().ifEmpty { null },
            source = source,
        )
    }

    private fun extractAmount(lines: List<String>): BigDecimal? {
        val labeledAmounts = lines
            .filter { TOTAL_KEYWORD_REGEX.containsMatchIn(it) }
            .flatMap { extractPositiveAmountsFromLine(it) }
        val fallbackAmounts = if (labeledAmounts.isEmpty()) {
            lines.flatMap { extractPositiveAmountsFromLine(it) }
        } else {
            emptyList()
        }
        return (labeledAmounts.ifEmpty { fallbackAmounts }).maxOrNull()
    }

    private fun extractPositiveAmountsFromLine(line: String): List<BigDecimal> =
        AMOUNT_REGEX.findAll(line).mapNotNull { match ->
            if (isPrecededByMinus(line, match.range.first)) {
                null
            } else {
                val rawNumber = match.groupValues[1].ifEmpty { match.groupValues[2] }
                parsePositiveAmount(rawNumber)
            }
        }.toList()

    private fun isPrecededByMinus(line: String, startIndex: Int): Boolean {
        var idx = startIndex - 1
        while (idx >= 0 && line[idx].isWhitespace()) {
            idx--
        }
        return idx >= 0 && line[idx] == '-'
    }

    private fun parsePositiveAmount(rawNumber: String): BigDecimal? {
        val normalized = rawNumber.replace(",", "").replace("$", "").trim()
        val parsed = runCatching { BigDecimal(normalized) }.getOrNull()
        return parsed?.takeIf { it > BigDecimal.ZERO }
    }

    private fun extractDate(rawText: String): LocalDate? {
        val isoDate = ISO_DATE_REGEX.findAll(rawText).firstNotNullOfOrNull { match ->
            buildValidDate(
                year = match.groupValues[1].toIntOrNull(),
                month = match.groupValues[2].toIntOrNull(),
                day = match.groupValues[3].toIntOrNull(),
            )
        }
        return isoDate ?: DMY_DATE_REGEX.findAll(rawText).firstNotNullOfOrNull { match ->
            buildValidDate(
                year = match.groupValues[3].toIntOrNull(),
                month = match.groupValues[2].toIntOrNull(),
                day = match.groupValues[1].toIntOrNull(),
            )
        }
    }

    private fun buildValidDate(year: Int?, month: Int?, day: Int?): LocalDate? =
        if (year == null || month == null || day == null) {
            null
        } else {
            runCatching { LocalDate(year, month, day) }.getOrNull()
        }

    private fun extractConcept(lines: List<String>): String? {
        val candidate = lines.firstOrNull { line -> isConceptCandidate(line) }
        return candidate
            ?.replace(WHITESPACE_REGEX, " ")
            ?.trim()
            ?.take(CaptureLimits.CONCEPT_MAX)
            ?.ifEmpty { null }
    }

    private fun isConceptCandidate(line: String): Boolean {
        if (!line.any { it.isLetter() }) {
            return false
        }
        val alphaTokens = line
            .uppercase()
            .split(NON_LETTER_REGEX)
            .filter { it.isNotEmpty() }
        return alphaTokens.isNotEmpty() &&
            !alphaTokens.all { it in GENERIC_LABELS } &&
            alphaTokens.first() != "RFC"
    }
}
