package app.pfm.finance.core.util

enum class CaptureIssue {
    Negative,
    NotPositive,
    NotANumber,
    TooManyDecimals,
    TooManyDigits,
    OutOfRange,
    NotAnInteger,
    LastDigits,
    TextTooLong,
}
