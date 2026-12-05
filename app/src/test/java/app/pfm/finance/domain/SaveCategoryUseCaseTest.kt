package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.usecase.SaveCategoryUseCase
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

class SaveCategoryUseCaseTest {
    @Test
    fun rejectsNameOverSixtyCharacters() = runTest {
        val repository = FakeCategoryRepository()
        val useCase = SaveCategoryUseCase(repository)
        val category = Category(
            name = "x".repeat(CaptureLimits.CATEGORY_MAX + 1),
            iconName = "shopping",
            type = CategoryType.EXPENSE,
        )

        val result = useCase(category)

        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.NAME, CaptureIssue.TextTooLong),
            ),
            result,
        )
    }

    @Test
    fun savesValidCategory() = runTest {
        val repository = FakeCategoryRepository()
        val useCase = SaveCategoryUseCase(repository)
        val category = Category(
            name = "Transporte",
            iconName = "bus",
            type = CategoryType.EXPENSE,
        )

        val result = useCase(category)

        val success = assertIs<DomainResult.Success<Long>>(result)
        val active = repository.observeActiveCategories(CategoryType.EXPENSE).first()
        assertEquals(1, active.size)
        assertEquals(success.value, active.first().id)
        assertEquals("Transporte", active.first().name)
    }
}
