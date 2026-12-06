package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ClosedEducationalCatalog
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.repository.EducationalReaderRepository
import javax.inject.Inject

class ReadEducationalSourceUseCase @Inject constructor(
    private val educationalReaderRepository: EducationalReaderRepository,
) {
    suspend operator fun invoke(source: EducationalSource): EducationalReadResult =
        if (!ClosedEducationalCatalog.isAllowedSource(source)) {
            EducationalReadResult.Failure(OnlineErrorReason.NOT_ALLOWED)
        } else {
            educationalReaderRepository.readSource(source)
        }
}
