package app.pfm.finance.presentation.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.BuildConfig
import app.pfm.finance.R
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun OptionsAboutTutorialSection(
    state: OptionsUiState,
    actions: OptionsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        TutorialCard(onOpenTutorial = actions.onOpenTutorial)
        AboutCard()
    }
    if (state.showTutorial) {
        TutorialDialog(
            step = state.tutorialStep,
            onPrevious = actions.onPreviousTutorialStep,
            onNext = actions.onNextTutorialStep,
            onClose = actions.onCloseTutorial,
        )
    }
}

@Composable
private fun TutorialCard(onOpenTutorial: () -> Unit) {
    OptionsCard(title = stringResource(R.string.options_tutorial_heading)) {
        Text(
            text = stringResource(R.string.options_tutorial_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = onOpenTutorial,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.options_tutorial_open))
        }
    }
}

@Composable
private fun AboutCard() {
    OptionsCard(title = stringResource(R.string.options_about_heading)) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.options_about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.options_about_local_focus),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.options_about_licenses),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TutorialDialog(
    step: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val safeStep = step.coerceIn(0, TUTORIAL_STEP_COUNT - 1)
    val isFirstStep = safeStep == 0
    val isLastStep = safeStep == TUTORIAL_STEP_COUNT - 1

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
                Text(
                    text = stringResource(
                        R.string.options_tutorial_step_counter,
                        safeStep + 1,
                        TUTORIAL_STEP_COUNT,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(tutorialStepTitleRes(safeStep)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Text(
                text = stringResource(tutorialStepBodyRes(safeStep)),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
                TextButton(onClick = onClose) {
                    Text(stringResource(R.string.options_tutorial_close))
                }
                if (!isFirstStep) {
                    TextButton(onClick = onPrevious) {
                        Text(stringResource(R.string.options_tutorial_prev))
                    }
                }
            }
        },
        confirmButton = {
            if (isLastStep) {
                Button(onClick = onClose) {
                    Text(stringResource(R.string.options_tutorial_close))
                }
            } else {
                Button(onClick = onNext) {
                    Text(stringResource(R.string.options_tutorial_next))
                }
            }
        },
    )
}

private fun tutorialStepTitleRes(step: Int): Int = when (step) {
    0 -> R.string.options_tutorial_step1_title
    1 -> R.string.options_tutorial_step2_title
    2 -> R.string.options_tutorial_step3_title
    else -> R.string.options_tutorial_step4_title
}

private fun tutorialStepBodyRes(step: Int): Int = when (step) {
    0 -> R.string.options_tutorial_step1_body
    1 -> R.string.options_tutorial_step2_body
    2 -> R.string.options_tutorial_step3_body
    else -> R.string.options_tutorial_step4_body
}
