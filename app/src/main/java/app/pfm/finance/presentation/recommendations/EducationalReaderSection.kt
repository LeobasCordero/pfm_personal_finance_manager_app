package app.pfm.finance.presentation.recommendations

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.EducationalSourceId
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.presentation.theme.LedgerSpacing

private val ReaderBorderWidth = 1.dp
private val ReaderLoadingIndicatorSize = 24.dp
private val ReaderBodyMaxHeight = 280.dp

@Composable
internal fun EducationalReaderSection(
    sources: List<EducationalSource>,
    onOpenSource: (EducationalSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        Text(
            text = stringResource(R.string.strategies_reader_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.strategies_reader_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        sources.forEach { source ->
            EducationalSourceCard(
                source = source,
                onOpen = { onOpenSource(source) },
            )
        }
    }
}

@Composable
private fun EducationalSourceCard(
    source: EducationalSource,
    onOpen: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ReaderBorderWidth, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerSpacing.s12),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
            ) {
                Text(
                    text = stringResource(educationalSourceTitleRes(source.id)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(
                        R.string.strategies_reader_source_meta,
                        source.publisher,
                        source.host,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onOpen) {
                Text(stringResource(R.string.strategies_reader_open))
            }
        }
    }
}

@Composable
internal fun EducationalReaderDialog(
    readerState: EducationalReaderUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    if (readerState is EducationalReaderUiState.Closed) {
        return
    }
    val source = readerState.activeSource()
    val fallbackTitle = stringResource(educationalSourceTitleRes(source.id))
    val dialogTitle = when (readerState) {
        is EducationalReaderUiState.Content -> readerState.article.title.ifBlank { fallbackTitle }
        else -> fallbackTitle
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(
                        R.string.strategies_reader_source_meta,
                        source.publisher,
                        source.host,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            EducationalReaderDialogBody(readerState = readerState)
        },
        dismissButton = {
            if (readerState is EducationalReaderUiState.Error) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.strategies_reader_retry))
                }
            }
        },
        confirmButton = {
            Button(onClick = onClose) {
                Text(stringResource(R.string.strategies_reader_close))
            }
        },
    )
}

@Composable
private fun EducationalReaderDialogBody(readerState: EducationalReaderUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        ReaderDisclaimerBanner()
        when (readerState) {
            is EducationalReaderUiState.Loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(ReaderLoadingIndicatorSize))
                    Text(
                        text = stringResource(R.string.strategies_reader_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is EducationalReaderUiState.Content -> {
                val excerpt = readerState.article.excerpt.ifBlank {
                    stringResource(R.string.strategies_reader_empty_excerpt)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = ReaderBodyMaxHeight)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = excerpt,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            is EducationalReaderUiState.Error -> {
                val errorRes = if (readerState.reason == OnlineErrorReason.NOT_ALLOWED) {
                    R.string.strategies_reader_error_not_allowed
                } else {
                    R.string.strategies_reader_error
                }
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            is EducationalReaderUiState.Closed -> Unit
        }
    }
}

@Composable
private fun ReaderDisclaimerBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(ReaderBorderWidth, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s8),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = stringResource(R.string.strategies_disclaimer_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.strategies_disclaimer_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun EducationalReaderUiState.activeSource(): EducationalSource = when (this) {
    is EducationalReaderUiState.Loading -> source
    is EducationalReaderUiState.Content -> source
    is EducationalReaderUiState.Error -> source
    is EducationalReaderUiState.Closed -> error("EducationalReaderDialog requires an open reader state.")
}

@StringRes
private fun educationalSourceTitleRes(id: EducationalSourceId): Int = when (id) {
    EducationalSourceId.CONDUSEF_BUDGET -> R.string.strategies_reader_source_condusef_budget
    EducationalSourceId.BANXICO_INFLATION -> R.string.strategies_reader_source_banxico_inflation
    EducationalSourceId.INVESTOR_COMPOUND_INTEREST -> R.string.strategies_reader_source_investor_compound
    EducationalSourceId.CFPB_DEBT_MANAGEMENT -> R.string.strategies_reader_source_cfpb_debt
}
