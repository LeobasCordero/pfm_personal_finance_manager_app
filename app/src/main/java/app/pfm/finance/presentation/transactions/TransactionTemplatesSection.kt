package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
internal fun TransactionTemplatesSection(
    state: TransactionEntryUiState,
    actions: TemplateActions,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val accountsById = state.accounts.associateBy { it.id }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.templates_heading),
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    stringResource(
                        if (expanded) R.string.templates_toggle_hide else R.string.templates_toggle_show,
                    ),
                )
            }
        }
        if (expanded) {
            TemplateSaveForm(state = state, actions = actions)
            TemplateFeedbackMessage(feedback = state.templateFeedback)
            if (state.templates.isEmpty()) {
                Text(
                    text = stringResource(R.string.templates_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.templates.forEach { template ->
                    TemplateRow(
                        template = template,
                        account = accountsById[template.accountId],
                        onPrefill = { actions.onPrefill(template) },
                        onApply = { actions.onApply(template) },
                        onDeactivate = { actions.onDeactivate(template.id) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun TemplateSaveForm(
    state: TransactionEntryUiState,
    actions: TemplateActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.templates_save_heading),
            style = MaterialTheme.typography.titleMedium,
        )
        BoundedTextField(
            value = state.templateName,
            label = stringResource(R.string.templates_name),
            maxLength = CaptureLimits.NAME_MAX,
            onValueChange = actions.onNameChange,
        )
        TemplateFrequencySelector(
            selected = state.templateFrequency,
            onSelect = actions.onFrequencyChange,
        )
        if (state.templateFrequency == TemplateFrequency.RECURRING) {
            OutlinedTextField(
                value = state.templateDayOfMonth,
                onValueChange = actions.onDayOfMonthChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.templates_day_of_month)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        }
        OutlinedButton(
            onClick = actions.onSaveAsTemplate,
            enabled = state.hasActiveAccounts,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.templates_save))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateFrequencySelector(
    selected: TemplateFrequency,
    onSelect: (TemplateFrequency) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.templates_frequency),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            TemplateFrequency.entries.forEach { frequency ->
                FilterChip(
                    selected = frequency == selected,
                    onClick = { onSelect(frequency) },
                    label = { Text(stringResource(frequency.labelRes())) },
                )
            }
        }
    }
}

@Composable
private fun TemplateFeedbackMessage(feedback: TemplateFeedback?) {
    when (feedback) {
        null -> Unit
        TemplateFeedback.Saved -> Text(
            text = stringResource(R.string.templates_saved),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        TemplateFeedback.Applied -> Text(
            text = stringResource(R.string.templates_applied),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        TemplateFeedback.Deactivated -> Text(
            text = stringResource(R.string.templates_deactivated),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is TemplateFeedback.Error -> Text(
            text = domainErrorText(feedback.error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateRow(
    template: TransactionTemplate,
    account: Account?,
    onPrefill: () -> Unit,
    onApply: () -> Unit,
    onDeactivate: () -> Unit,
) {
    val currency = account?.currency ?: CurrencyCode.MXN
    val currencyLabel = stringResource(currency.labelRes())
    val frequencyLabel = stringResource(template.frequency.labelRes())
    val typeLabel = stringResource(template.type.labelRes())
    val kindLabel = if (template.kind != TransactionKind.STANDARD) {
        stringResource(template.kind.labelRes())
    } else {
        ""
    }
    val dayLabel = template.dayOfMonth?.let {
        stringResource(R.string.templates_day_of_month_badge, it)
    }.orEmpty()
    val metadata = listOf(frequencyLabel, typeLabel, kindLabel, dayLabel, account?.alias.orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
    ) {
        Text(text = template.name, style = MaterialTheme.typography.titleMedium)
        Text(
            text = metadata,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$currencyLabel ${template.amount.toPlainString()}",
            style = LedgerType.amount.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            TextButton(onClick = onPrefill) {
                Text(stringResource(R.string.templates_prefill))
            }
            TextButton(onClick = onApply) {
                Text(stringResource(R.string.templates_apply))
            }
            TextButton(onClick = onDeactivate) {
                Text(stringResource(R.string.templates_remove))
            }
        }
    }
}

internal fun TransactionKind.labelRes(): Int = when (this) {
    TransactionKind.STANDARD -> R.string.transaction_kind_standard
    TransactionKind.SALE -> R.string.transaction_kind_sale
    TransactionKind.BONUS -> R.string.transaction_kind_bonus
    TransactionKind.LOAN -> R.string.transaction_kind_loan
}

internal fun TemplateFrequency.labelRes(): Int = when (this) {
    TemplateFrequency.ONE_TIME -> R.string.template_frequency_one_time
    TemplateFrequency.FREQUENT -> R.string.template_frequency_frequent
    TemplateFrequency.RECURRING -> R.string.template_frequency_recurring
}
