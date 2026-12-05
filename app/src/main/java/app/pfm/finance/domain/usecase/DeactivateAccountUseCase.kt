package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.AccountRepository
import javax.inject.Inject

class DeactivateAccountUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    suspend operator fun invoke(accountId: Long): DomainResult<Unit> {
        val existing = accountRepository.getById(accountId)
        return if (existing == null) {
            DomainResult.Failure(DomainError.AccountNotFound)
        } else {
            accountRepository.deactivate(accountId)
            DomainResult.Success(Unit)
        }
    }
}
