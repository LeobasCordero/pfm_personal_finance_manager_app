package app.pfm.finance.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureIssue

@Composable
fun CaptureIssueText(issue: CaptureIssue): String {
    val resId = when (issue) {
        CaptureIssue.Negative -> R.string.error_negative
        CaptureIssue.NotPositive -> R.string.error_not_positive
        CaptureIssue.NotANumber -> R.string.error_not_a_number
        CaptureIssue.TooManyDecimals -> R.string.error_too_many_decimals
        CaptureIssue.TooManyDigits -> R.string.error_too_many_digits
        CaptureIssue.OutOfRange -> R.string.error_out_of_range
        CaptureIssue.NotAnInteger -> R.string.error_not_integer
        CaptureIssue.LastDigits -> R.string.error_last_digits
        CaptureIssue.TextTooLong -> R.string.error_text_too_long
    }
    return stringResource(resId)
}
