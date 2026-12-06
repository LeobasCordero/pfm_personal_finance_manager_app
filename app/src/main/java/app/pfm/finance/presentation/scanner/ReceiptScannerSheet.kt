package app.pfm.finance.presentation.scanner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.presentation.theme.LedgerSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val IMAGE_MIME_FILTER = "image/*"
private const val OCR_INPUT_MIN_LINES = 3
private const val OCR_INPUT_MAX_LINES = 6

@Composable
fun ReceiptScannerDialog(
    onDismiss: () -> Unit,
    onApplyDraft: (ReceiptDraft) -> Unit,
    viewModel: ReceiptScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.refreshGeminiAvailability()
    }
    val openCamera = rememberCameraCaptureAction(viewModel::onImageCapturedInMemory)
    val openGallery = rememberGalleryPickerAction(viewModel::onImageCapturedInMemory)
    val closeScanner = {
        viewModel.clearInMemorySession()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = closeScanner,
        title = { Text(text = stringResource(R.string.scanner_title)) },
        text = {
            ReceiptScannerDialogBody(
                state = state,
                onOpenCamera = openCamera,
                onOpenGallery = openGallery,
                onOcrTextChange = viewModel::onOcrTextChange,
                onExtractLocal = viewModel::onExtractLocalText,
                onAnalyzeAi = viewModel::onAnalyzeWithGemini,
                onApplyDraft = { draft ->
                    onApplyDraft(draft)
                    viewModel.clearInMemorySession()
                },
            )
        },
        confirmButton = {
            TextButton(onClick = closeScanner) {
                Text(text = stringResource(R.string.scanner_close_button))
            }
        },
    )
}

@Composable
private fun rememberCameraCaptureAction(
    onImageCaptured: (ByteArray?) -> Unit,
): () -> Unit {
    val coroutineScope = rememberCoroutineScope()
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            coroutineScope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    try {
                        InMemoryImageLoader.bitmapToJpegBytes(bitmap)
                    } finally {
                        bitmap.recycle()
                    }
                }
                onImageCaptured(bytes)
            }
        }
    }
    return { cameraLauncher.launch(null) }
}

@Composable
private fun rememberGalleryPickerAction(
    onImageCaptured: (ByteArray?) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    InMemoryImageLoader.uriToJpegBytes(context, uri)
                }
                onImageCaptured(bytes)
            }
        }
    }
    return { galleryLauncher.launch(IMAGE_MIME_FILTER) }
}

@Suppress("LongParameterList")
@Composable
private fun ReceiptScannerDialogBody(
    state: ReceiptScannerUiState,
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    onOcrTextChange: (String) -> Unit,
    onExtractLocal: () -> Unit,
    onAnalyzeAi: () -> Unit,
    onApplyDraft: (ReceiptDraft) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        Text(
            text = stringResource(R.string.scanner_memory_only_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ScannerCaptureButtons(
            hasInMemoryImage = state.hasInMemoryImage,
            onOpenCamera = onOpenCamera,
            onOpenGallery = onOpenGallery,
        )
        ScannerLocalTextSection(
            ocrTextInput = state.ocrTextInput,
            onOcrTextChange = onOcrTextChange,
            onExtractLocal = onExtractLocal,
        )
        ScannerAiSection(
            hasGeminiKey = state.hasGeminiKey,
            hasInMemoryImage = state.hasInMemoryImage,
            isAnalyzing = state.isAnalyzing,
            onAnalyzeAi = onAnalyzeAi,
        )
        state.errorReason?.let { reason ->
            Text(
                text = stringResource(reason.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        state.extractedDraft?.let { draft ->
            ScannerDraftCard(draft = draft, onApplyDraft = { onApplyDraft(draft) })
        }
    }
}

@Composable
private fun ScannerCaptureButtons(
    hasInMemoryImage: Boolean,
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        OutlinedButton(
            onClick = onOpenCamera,
            modifier = Modifier.weight(1f),
        ) {
            Text(text = stringResource(R.string.scanner_camera_button))
        }
        OutlinedButton(
            onClick = onOpenGallery,
            modifier = Modifier.weight(1f),
        ) {
            Text(text = stringResource(R.string.scanner_gallery_button))
        }
    }
    if (hasInMemoryImage) {
        Text(
            text = stringResource(R.string.scanner_image_in_memory),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ScannerLocalTextSection(
    ocrTextInput: String,
    onOcrTextChange: (String) -> Unit,
    onExtractLocal: () -> Unit,
) {
    OutlinedTextField(
        value = ocrTextInput,
        onValueChange = onOcrTextChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = stringResource(R.string.scanner_ocr_text_label)) },
        minLines = OCR_INPUT_MIN_LINES,
        maxLines = OCR_INPUT_MAX_LINES,
    )
    OutlinedButton(
        onClick = onExtractLocal,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = stringResource(R.string.scanner_extract_local_button))
    }
}

@Composable
private fun ScannerAiSection(
    hasGeminiKey: Boolean,
    hasInMemoryImage: Boolean,
    isAnalyzing: Boolean,
    onAnalyzeAi: () -> Unit,
) {
    if (hasGeminiKey) {
        Button(
            onClick = onAnalyzeAi,
            enabled = hasInMemoryImage && !isAnalyzing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val labelRes = if (isAnalyzing) {
                R.string.scanner_analyzing
            } else {
                R.string.scanner_analyze_ai_button
            }
            Text(text = stringResource(labelRes))
        }
        if (isAnalyzing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    } else {
        Text(
            text = stringResource(R.string.scanner_gemini_optional_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScannerDraftCard(
    draft: ReceiptDraft,
    onApplyDraft: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Text(
                text = stringResource(R.string.scanner_draft_heading),
                style = MaterialTheme.typography.titleSmall,
            )
            draft.amount?.let { amount ->
                Text(
                    text = stringResource(R.string.scanner_draft_amount, amount.toPlainString()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            draft.date?.let { date ->
                Text(
                    text = stringResource(R.string.scanner_draft_date, date.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            draft.concept?.let { concept ->
                Text(
                    text = stringResource(R.string.scanner_draft_concept, concept),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(
                onClick = onApplyDraft,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.scanner_apply_button))
            }
        }
    }
}

private fun ScannerErrorReason.messageRes(): Int = when (this) {
    ScannerErrorReason.NO_API_KEY -> R.string.scanner_error_no_api_key
    ScannerErrorReason.INVALID_IMAGE -> R.string.scanner_error_invalid_image
    ScannerErrorReason.NETWORK -> R.string.scanner_error_network
    ScannerErrorReason.SERVICE_UNAVAILABLE -> R.string.scanner_error_service_unavailable
    ScannerErrorReason.INVALID_RESPONSE -> R.string.scanner_error_invalid_response
    ScannerErrorReason.NO_DATA_EXTRACTED -> R.string.scanner_error_no_data
}
