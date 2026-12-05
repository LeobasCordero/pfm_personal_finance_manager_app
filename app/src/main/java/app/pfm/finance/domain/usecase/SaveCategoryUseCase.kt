package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.CategoryRepository
import javax.inject.Inject

class SaveCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(category: Category): DomainResult<Long> {
        val nameIssue = CaptureValidator.validateBoundedText(category.name, CaptureLimits.CATEGORY_MAX)
        val error = when {
            category.name.isBlank() -> DomainError.EmptyName
            nameIssue != null -> DomainError.CaptureValidation(DomainField.NAME, nameIssue)
            category.iconName.isBlank() -> DomainError.EmptyIcon
            else -> null
        }
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            DomainResult.Success(categoryRepository.save(category))
        }
    }
}
