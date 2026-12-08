package app.pfm.finance.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.presentation.theme.LedgerType

@Composable
fun AmountField(
    amount: String,
    currency: CurrencyCode,
    issue: CaptureIssue?,
    onAmountChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.entry_amount),
) {
    val currencyLabel = stringResource(currency.currencyLabelRes())
    val visualTransformation = remember { CurrencyAmountVisualTransformation() }
    OutlinedTextField(
        value = amount,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, currency)
            if (sanitized != null) {
                onAmountChange(sanitized)
            }
        },
        modifier = modifier.fillMaxWidth(),
        textStyle = LedgerType.amount.copy(color = MaterialTheme.colorScheme.onSurface),
        label = { Text(label) },
        prefix = {
            Text(
                text = currencyLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
        },
        supportingText = {
            if (issue != null) {
                Text(CaptureIssueText(issue))
            }
        },
        isError = issue != null,
        visualTransformation = visualTransformation,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (currency.minorUnitScale == 0) {
                KeyboardType.Number
            } else {
                KeyboardType.Decimal
            },
        ),
    )
}

@Composable
fun BoundedTextField(
    value: String,
    label: String,
    maxLength: Int,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            onValueChange(CaptureValidator.sanitizeBoundedText(proposed, maxLength))
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun IntegerRangeField(
    value: String,
    label: String,
    maxDigits: Int,
    issue: CaptureIssue?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeIntegerInput(proposed, maxDigits)
            if (sanitized != null) {
                onValueChange(sanitized)
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = {
            if (issue != null) {
                Text(CaptureIssueText(issue))
            }
        },
        isError = issue != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
}

@Composable
fun LastFourDigitsField(
    value: String,
    issue: CaptureIssue?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeLastFour(proposed)
            if (sanitized != null) {
                onValueChange(sanitized)
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.accounts_last_four)) },
        supportingText = {
            if (issue != null) {
                Text(CaptureIssueText(issue))
            }
        },
        isError = issue != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
}
