package app.pfm.finance.presentation.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.domain.usecase.convertCurrency
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.LedgerSelectField
import app.pfm.finance.presentation.theme.LedgerSpacing

private data class GoalHistoryItem(
    val goalName: String,
    val contribution: GoalContribution,
)

@Composable
internal fun GoalHistorySection(
    goals: List<GoalProgress>,
    accounts: List<Account>,
    preferences: AppPreferences,
    modifier: Modifier = Modifier,
) {
    var selectedGoalId by rememberSaveable { mutableStateOf<Long?>(null) }
    val activeSelectedGoalId = selectedGoalId?.takeIf { id -> goals.any { it.goal.id == id } }
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val historyItems = remember(goals, activeSelectedGoalId) {
        buildGoalHistoryItems(goals = goals, selectedGoalId = activeSelectedGoalId)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.goals_history_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        if (goals.isNotEmpty()) {
            GoalHistoryFilterField(
                goals = goals,
                selectedGoalId = activeSelectedGoalId,
                onSelectGoalId = { selectedGoalId = it },
            )
        }
        if (historyItems.isEmpty()) {
            Text(
                text = stringResource(R.string.goals_history_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            historyItems.forEach { item ->
                GoalHistoryCard(
                    item = item,
                    sourceAccount = item.contribution.accountId?.let(accountsById::get),
                    preferences = preferences,
                )
            }
        }
    }
}

private fun buildGoalHistoryItems(
    goals: List<GoalProgress>,
    selectedGoalId: Long?,
): List<GoalHistoryItem> = goals
    .filter { selectedGoalId == null || it.goal.id == selectedGoalId }
    .flatMap { progress ->
        progress.contributions.map { contribution ->
            GoalHistoryItem(goalName = progress.goal.name, contribution = contribution)
        }
    }
    .sortedWith(
        compareByDescending<GoalHistoryItem> { it.contribution.date }
            .thenByDescending { it.contribution.id },
    )

@Composable
private fun GoalHistoryFilterField(
    goals: List<GoalProgress>,
    selectedGoalId: Long?,
    onSelectGoalId: (Long?) -> Unit,
) {
    val filterOptions = remember(goals) { listOf<Long?>(null) + goals.map { it.goal.id } }
    val selectedFilterLabel = if (selectedGoalId == null) {
        stringResource(R.string.goals_history_filter_all)
    } else {
        goals.firstOrNull { it.goal.id == selectedGoalId }?.goal?.name
            ?: stringResource(R.string.goals_history_filter_all)
    }
    LedgerSelectField(
        label = stringResource(R.string.goals_history_filter_label),
        options = filterOptions,
        selectedLabel = selectedFilterLabel,
        optionLabel = { id ->
            if (id == null) {
                stringResource(R.string.goals_history_filter_all)
            } else {
                goals.firstOrNull { it.goal.id == id }?.goal?.name.orEmpty()
            }
        },
        onSelect = onSelectGoalId,
    )
}

@Composable
private fun GoalHistoryCard(
    item: GoalHistoryItem,
    sourceAccount: Account?,
    preferences: AppPreferences,
) {
    val contribution = item.contribution
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s16),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.goalName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = contribution.date.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sourceAccount != null) {
                Text(
                    text = sourceAccount.alias.ifBlank { sourceAccount.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GoalHistoryCardAmounts(contribution = contribution, preferences = preferences)
            if (contribution.note.isNotBlank()) {
                Text(
                    text = contribution.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalHistoryCardAmounts(
    contribution: GoalContribution,
    preferences: AppPreferences,
) {
    val preferredCurrency = preferences.preferredCurrency
    FormattedAmountText(
        currency = contribution.currency,
        amount = contribution.amount,
    )
    if (contribution.currency != preferredCurrency) {
        val preferredEquivalent = convertCurrency(
            amount = contribution.amount,
            from = contribution.currency,
            to = preferredCurrency,
            preferences = preferences,
        )
        FormattedAmountText(
            currency = preferredCurrency,
            amount = preferredEquivalent,
            prefixLabel = stringResource(R.string.goals_preferred_equivalent),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
