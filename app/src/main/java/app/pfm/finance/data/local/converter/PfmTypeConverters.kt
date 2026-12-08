package app.pfm.finance.data.local.converter

import androidx.room.TypeConverter
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

class PfmTypeConverters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): Long? = value?.toEpochDays()?.toLong()

    @TypeConverter
    fun toLocalDate(value: Long?): LocalDate? = value?.let { LocalDate.fromEpochDays(it.toInt()) }

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilliseconds()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let { Instant.fromEpochMilliseconds(it) }

    @TypeConverter
    fun fromTransactionKind(value: TransactionKind?): String? = value?.name

    @TypeConverter
    fun toTransactionKind(value: String?): TransactionKind? = value?.let { raw ->
        TransactionKind.fromPersisted(raw)
    }

    @TypeConverter
    fun fromTemplateFrequency(value: TemplateFrequency?): String? = value?.name

    @TypeConverter
    fun toTemplateFrequency(value: String?): TemplateFrequency? = value?.let { raw ->
        runCatching { TemplateFrequency.valueOf(raw) }.getOrDefault(TemplateFrequency.ONE_TIME)
    }

    @TypeConverter
    fun fromTransactionType(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun toTransactionType(value: String?): TransactionType? = value?.let { raw ->
        runCatching { TransactionType.valueOf(raw) }.getOrDefault(TransactionType.EXPENSE)
    }
}
