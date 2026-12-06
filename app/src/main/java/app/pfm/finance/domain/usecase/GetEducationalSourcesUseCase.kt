package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ClosedEducationalCatalog
import app.pfm.finance.domain.model.EducationalSource
import javax.inject.Inject

class GetEducationalSourcesUseCase @Inject constructor() {
    operator fun invoke(): List<EducationalSource> = ClosedEducationalCatalog.sources
}
