package app.pfm.finance.presentation.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import app.pfm.finance.core.util.MoneyFormatter

class CurrencyAmountVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val formatted = MoneyFormatter.formatInputGrouped(original)
        return TransformedText(
            text = AnnotatedString(formatted),
            offsetMapping = GroupingOffsetMapping(original, formatted),
        )
    }

    private class GroupingOffsetMapping(
        private val original: String,
        private val transformed: String,
    ) : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
            val safeOffset = offset.coerceIn(0, original.length)
            val nonCommaCount = countNonCommaChars(original, safeOffset)
            return findOffsetAfterNonCommaChars(transformed, nonCommaCount)
        }

        override fun transformedToOriginal(offset: Int): Int {
            val safeOffset = offset.coerceIn(0, transformed.length)
            val nonCommaCount = countNonCommaChars(transformed, safeOffset)
            return findOffsetAfterNonCommaChars(original, nonCommaCount)
        }

        private fun countNonCommaChars(source: String, endExclusive: Int): Int {
            var count = 0
            for (index in 0 until endExclusive) {
                if (source[index] != ',') {
                    count++
                }
            }
            return count
        }

        private fun findOffsetAfterNonCommaChars(target: String, nonCommaCount: Int): Int {
            var result = if (nonCommaCount <= 0) 0 else target.length
            var seen = 0
            var index = 0
            while (nonCommaCount > 0 && index < target.length && seen < nonCommaCount) {
                if (target[index] != ',') {
                    seen++
                    if (seen == nonCommaCount) {
                        result = (index + 1).coerceIn(0, target.length)
                    }
                }
                index++
            }
            return result
        }
    }
}
