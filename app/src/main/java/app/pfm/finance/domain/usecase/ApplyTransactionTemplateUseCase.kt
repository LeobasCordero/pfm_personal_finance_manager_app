package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import javax.inject.Inject
import kotlinx.datetime.LocalDate

class ApplyTransactionTemplateUseCase @Inject constructor(
    private val addTransactionUseCase: AddTransactionUseCase,
    private val templateRepository: TransactionTemplateRepository,
) {
    suspend operator fun invoke(
        template: TransactionTemplate,
        date: LocalDate,
    ): DomainResult<Long> {
        val transaction = Transaction(
            date = date,
            accountId = template.accountId,
            targetAccountId = template.targetAccountId,
            categoryId = template.categoryId,
            concept = template.concept,
            amount = template.amount,
            type = template.type,
            kind = template.kind,
        )
        val result = addTransactionUseCase(transaction)
        if (result is DomainResult.Success && template.frequency == TemplateFrequency.ONE_TIME) {
            templateRepository.deactivateTemplate(template.id)
        }
        return result
    }
}
