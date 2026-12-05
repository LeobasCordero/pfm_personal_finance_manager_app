package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.repository.TransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class QueryTransactionsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
) {
    operator fun invoke(filter: TransactionFilter): DomainResult<Flow<List<Transaction>>> {
        val error = validateFilter(filter)
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            DomainResult.Success(transactionRepository.observeFiltered(filter))
        }
    }

    private fun validateFilter(filter: TransactionFilter): DomainError? {
        val minAmountError = filter.minAmount?.let { min ->
            validateNonNegativeMoney(min, filter.currencyForAmountRange, DomainField.MIN_AMOUNT)
        }
        val maxAmountError = filter.maxAmount?.let { max ->
            validateNonNegativeMoney(max, filter.currencyForAmountRange, DomainField.MAX_AMOUNT)
        }
        return when {
            filter.startDate != null && filter.endDate != null && filter.startDate > filter.endDate ->
                DomainError.InvalidDateRange
            minAmountError != null -> minAmountError
            maxAmountError != null -> maxAmountError
            filter.minAmount != null && filter.maxAmount != null && filter.minAmount > filter.maxAmount ->
                DomainError.InvalidAmountRange
            else -> null
        }
    }
}
