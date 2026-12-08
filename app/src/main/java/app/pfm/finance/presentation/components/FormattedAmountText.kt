package app.pfm.finance.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyFormatter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.TransferLeg
import app.pfm.finance.presentation.theme.LedgerType
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors
import java.math.BigDecimal

private const val CURRENCY_SCALE_FACTOR = 0.68f

@Composable
fun FormattedAmountText(
    currency: CurrencyCode,
    amount: BigDecimal,
    modifier: Modifier = Modifier,
    prefixLabel: String? = null,
    suffixText: String? = null,
    style: TextStyle = LedgerType.amount.copy(
        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
    ),
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val currencyLabel = stringResource(currency.currencyLabelRes())
    val currencyFontSize = style.fontSize * CURRENCY_SCALE_FACTOR
    val annotated = buildAnnotatedString {
        if (!prefixLabel.isNullOrBlank()) {
            withStyle(
                SpanStyle(
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                append(prefixLabel)
                append(": ")
            }
        }
        withStyle(
            SpanStyle(
                fontSize = currencyFontSize,
                color = color.copy(alpha = 0.85f),
            ),
        ) {
            append(currencyLabel)
            append("  ")
        }
        withStyle(
            SpanStyle(
                fontSize = style.fontSize,
                color = color,
            ),
        ) {
            append(MoneyFormatter.formatAmount(amount))
        }
        if (!suffixText.isNullOrBlank()) {
            withStyle(
                SpanStyle(
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                append(" ")
                append(suffixText)
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        modifier = modifier,
    )
}

@Composable
fun movementAmountColor(
    type: TransactionType,
    transferLeg: TransferLeg? = null,
): Color {
    val semantic = LocalLedgerSemanticColors.current
    return when (type) {
        TransactionType.EXPENSE -> semantic.chargeRed
        TransactionType.INCOME -> semantic.incomeGreen
        TransactionType.TRANSFER -> when (transferLeg) {
            TransferLeg.OUTFLOW -> semantic.chargeRed
            TransferLeg.INFLOW -> semantic.incomeGreen
            null -> MaterialTheme.colorScheme.onSurface
        }
        TransactionType.SAVINGS -> when (transferLeg) {
            TransferLeg.OUTFLOW -> semantic.chargeRed
            TransferLeg.INFLOW -> semantic.incomeGreen
            null -> MaterialTheme.colorScheme.primary
        }
    }
}
