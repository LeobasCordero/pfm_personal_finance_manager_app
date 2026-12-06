package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.ExchangeRateFetchResult

interface ExchangeRateRepository {
    suspend fun fetchLatestRates(): ExchangeRateFetchResult
}
