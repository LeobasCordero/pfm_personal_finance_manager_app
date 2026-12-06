package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.repository.TransactionTemplateRepository
import javax.inject.Inject

class DeactivateTransactionTemplateUseCase @Inject constructor(
    private val templateRepository: TransactionTemplateRepository,
) {
    suspend operator fun invoke(id: Long) {
        templateRepository.deactivateTemplate(id)
    }
}
