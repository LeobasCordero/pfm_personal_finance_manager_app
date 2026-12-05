package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DebtRecommendationItem
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetDebtPaymentRecommendationsUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(strategy: DebtStrategy): Flow<List<DebtRecommendationItem>> =
        combine(
            accountRepository.observeActiveAccounts(),
            preferencesRepository.observePreferences(),
        ) { activeAccounts, preferences ->
            val usdRate = preferences.usdToMxnRate
            val candidates = activeAccounts
                .filter { it.type.isLiability && it.currentDebt > BigDecimal.ZERO }
                .map { account ->
                    DebtCandidate(
                        account = account,
                        debtMxn = toMxn(account.currentDebt, account.currency, usdRate),
                        minimumPaymentMxn = account.minimumMonthlyPayment?.let { payment ->
                            toMxn(payment, account.currency, usdRate)
                        },
                        annualInterestRate = account.annualInterestRate,
                    )
                }

            val comparator = when (strategy) {
                DebtStrategy.AVALANCHE -> AVALANCHE_COMPARATOR
                DebtStrategy.SNOWBALL -> SNOWBALL_COMPARATOR
            }

            candidates
                .sortedWith(comparator)
                .mapIndexed { index, candidate ->
                    DebtRecommendationItem(
                        rank = index + 1,
                        account = candidate.account,
                        debtMxn = candidate.debtMxn,
                        minimumPaymentMxn = candidate.minimumPaymentMxn,
                        annualInterestRate = candidate.annualInterestRate,
                    )
                }
        }

    private fun toMxn(
        amount: BigDecimal,
        currency: CurrencyCode,
        usdExchangeRate: BigDecimal,
    ): BigDecimal = when (currency) {
        CurrencyCode.USD -> amount.multiply(usdExchangeRate).setScale(MXN_SCALE, RoundingMode.HALF_UP)
        else -> amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }

    private data class DebtCandidate(
        val account: Account,
        val debtMxn: BigDecimal,
        val minimumPaymentMxn: BigDecimal?,
        val annualInterestRate: BigDecimal?,
    )

    private companion object {
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)

        val AVALANCHE_COMPARATOR: Comparator<DebtCandidate> =
            compareBy<DebtCandidate> { it.annualInterestRate == null }
                .thenByDescending { it.annualInterestRate ?: BigDecimal.ZERO }
                .thenByDescending { it.minimumPaymentMxn ?: ZERO_MXN }
                .thenByDescending { it.debtMxn }

        val SNOWBALL_COMPARATOR: Comparator<DebtCandidate> =
            compareBy<DebtCandidate> { it.debtMxn }
                .thenBy { it.annualInterestRate == null }
                .thenByDescending { it.annualInterestRate ?: BigDecimal.ZERO }
    }
}
