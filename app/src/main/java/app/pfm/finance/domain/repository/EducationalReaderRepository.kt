package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource

interface EducationalReaderRepository {
    suspend fun readSource(source: EducationalSource): EducationalReadResult
}
