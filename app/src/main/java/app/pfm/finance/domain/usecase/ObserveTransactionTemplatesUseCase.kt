package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveTransactionTemplatesUseCase @Inject constructor(
    private val templateRepository: TransactionTemplateRepository,
) {
    operator fun invoke(): Flow<List<TransactionTemplate>> =
        templateRepository.observeActiveTemplates().map { templates ->
            templates.sortedWith(
                compareBy<TransactionTemplate> { it.frequency.sortRank() }
                    .thenBy { it.name.lowercase() },
            )
        }

    private fun TemplateFrequency.sortRank(): Int = when (this) {
        TemplateFrequency.RECURRING -> 0
        TemplateFrequency.FREQUENT -> 1
        TemplateFrequency.ONE_TIME -> 2
    }
}
