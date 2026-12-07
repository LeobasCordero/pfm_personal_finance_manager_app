package app.pfm.finance.presentation.glossary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun GlossaryDestination(
    modifier: Modifier = Modifier,
) {
    GlossaryScreen(modifier = modifier)
}

@Composable
fun GlossaryScreen(
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val resolvedEntries = GlossaryCatalog.entries.map { entry ->
        stringResource(entry.termRes) to stringResource(entry.definitionRes)
    }
    val filtered = if (query.isBlank()) {
        resolvedEntries
    } else {
        val needle = query.trim()
        resolvedEntries.filter { (term, definition) ->
            term.contains(needle, ignoreCase = true) ||
                definition.contains(needle, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LedgerSpacing.s16)
            .padding(bottom = LedgerSpacing.s24),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.glossary_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        Text(
            text = stringResource(R.string.glossary_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.glossary_search_label)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
        )
        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.glossary_empty_search),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            filtered.forEach { (term, definition) ->
                GlossaryCard(term = term, definition = definition)
            }
        }
    }
}

@Composable
private fun GlossaryCard(
    term: String,
    definition: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = term,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = definition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
