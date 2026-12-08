package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import javax.inject.Inject

class SaveTransactionTemplateUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val templateRepository: TransactionTemplateRepository,
) {
    suspend operator fun invoke(template: TransactionTemplate): DomainResult<Long> {
        val trimmedName = template.name.trim()
        val trimmedConcept = template.concept.trim()
        val normalizedDay = if (template.frequency == TemplateFrequency.RECURRING) {
            template.dayOfMonth
        } else {
            null
        }
        val textAndDayError = validateTextAndDay(
            trimmedName = trimmedName,
            trimmedConcept = trimmedConcept,
            dayOfMonth = normalizedDay,
        )
        return if (textAndDayError != null) {
            DomainResult.Failure(textAndDayError)
        } else {
            validateRelationsAndSave(
                template = template.copy(
                    name = trimmedName,
                    concept = trimmedConcept,
                    dayOfMonth = normalizedDay,
                    targetAccountId = if (
                        template.type == TransactionType.TRANSFER ||
                        template.type == TransactionType.SAVINGS
                    ) {
                        template.targetAccountId
                    } else {
                        null
                    },
                ),
            )
        }
    }

    private fun validateTextAndDay(
        trimmedName: String,
        trimmedConcept: String,
        dayOfMonth: Int?,
    ): DomainError? {
        val nameIssue = CaptureValidator.validateBoundedText(trimmedName, CaptureLimits.NAME_MAX)
        val conceptIssue = CaptureValidator.validateBoundedText(
            trimmedConcept,
            CaptureLimits.CONCEPT_MAX,
        )
        return when {
            trimmedName.isEmpty() -> DomainError.EmptyName
            nameIssue != null -> DomainError.CaptureValidation(DomainField.TEMPLATE_NAME, nameIssue)
            conceptIssue != null -> DomainError.CaptureValidation(DomainField.CONCEPT, conceptIssue)
            else -> validateDayOfMonth(dayOfMonth, DomainField.TEMPLATE_DAY_OF_MONTH)
        }
    }

    private suspend fun validateRelationsAndSave(
        template: TransactionTemplate,
    ): DomainResult<Long> {
        val sourceAccount = when (val sourceResult = resolveActiveAccount(template.accountId)) {
            is DomainResult.Failure -> return sourceResult
            is DomainResult.Success -> sourceResult.value
        }
        val relationError = validatePositiveMoney(
            amount = template.amount,
            currency = sourceAccount.currency,
            field = DomainField.AMOUNT,
        ) ?: validateCategory(template.categoryId)
            ?: validateTargetAccount(template)
        return if (relationError != null) {
            DomainResult.Failure(relationError)
        } else {
            DomainResult.Success(templateRepository.upsertTemplate(template))
        }
    }

    private suspend fun resolveActiveAccount(accountId: Long): DomainResult<Account> {
        val account = accountRepository.getById(accountId)
        return when {
            account == null -> DomainResult.Failure(DomainError.AccountNotFound)
            !account.isActive -> DomainResult.Failure(DomainError.AccountInactive)
            else -> DomainResult.Success(account)
        }
    }

    private suspend fun validateCategory(categoryId: Long): DomainError? {
        val category = categoryRepository.getById(categoryId)
        return when {
            category == null -> DomainError.CategoryNotFound
            !category.isActive -> DomainError.CategoryInactive
            else -> null
        }
    }

    private suspend fun validateTargetAccount(template: TransactionTemplate): DomainError? {
        if (template.type != TransactionType.TRANSFER && template.type != TransactionType.SAVINGS) {
            return null
        }
        val targetId = template.targetAccountId
        return when {
            targetId == null -> DomainError.MissingTargetAccount
            targetId == template.accountId -> DomainError.SameTransferAccount
            else -> when (val result = resolveActiveAccount(targetId)) {
                is DomainResult.Failure -> result.error
                is DomainResult.Success -> null
            }
        }
    }
}
