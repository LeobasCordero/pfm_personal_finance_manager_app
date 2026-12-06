package app.pfm.finance.domain.model

import kotlinx.datetime.Instant

enum class EducationalSourceId {
    CONDUSEF_BUDGET,
    BANXICO_INFLATION,
    INVESTOR_COMPOUND_INTEREST,
    CFPB_DEBT_MANAGEMENT,
}

data class EducationalSource(
    val id: EducationalSourceId,
    val publisher: String,
    val url: String,
    val host: String,
)

data class EducationalArticle(
    val sourceId: EducationalSourceId,
    val url: String,
    val publisher: String,
    val title: String,
    val excerpt: String,
    val fetchedAt: Instant,
)

sealed interface EducationalReadResult {
    data class Success(val article: EducationalArticle) : EducationalReadResult
    data class Failure(val reason: OnlineErrorReason) : EducationalReadResult
}

object ClosedEducationalCatalog {
    private const val CONDUSEF_HOST = "www.condusef.gob.mx"
    private const val CONDUSEF_URL = "https://www.condusef.gob.mx/"
    private const val BANXICO_HOST = "educa.banxico.org.mx"
    private const val BANXICO_URL = "https://educa.banxico.org.mx/"
    private const val INVESTOR_HOST = "www.investor.gov"
    private const val INVESTOR_URL =
        "https://www.investor.gov/additional-resources/" +
            "information/youth/teachers-classroom-resources/what-compound-interest"
    private const val CFPB_HOST = "www.consumerfinance.gov"
    private const val CFPB_URL = "https://www.consumerfinance.gov/consumer-tools/debt-collection/"

    val sources: List<EducationalSource> = listOf(
        EducationalSource(
            id = EducationalSourceId.CONDUSEF_BUDGET,
            publisher = "CONDUSEF",
            url = CONDUSEF_URL,
            host = CONDUSEF_HOST,
        ),
        EducationalSource(
            id = EducationalSourceId.BANXICO_INFLATION,
            publisher = "Banco de México",
            url = BANXICO_URL,
            host = BANXICO_HOST,
        ),
        EducationalSource(
            id = EducationalSourceId.INVESTOR_COMPOUND_INTEREST,
            publisher = "Investor.gov",
            url = INVESTOR_URL,
            host = INVESTOR_HOST,
        ),
        EducationalSource(
            id = EducationalSourceId.CFPB_DEBT_MANAGEMENT,
            publisher = "CFPB",
            url = CFPB_URL,
            host = CFPB_HOST,
        ),
    )

    val allowedHosts: Set<String> = sources.map { it.host }.toSet()

    fun findById(id: EducationalSourceId): EducationalSource? =
        sources.firstOrNull { it.id == id }

    fun isAllowedSource(source: EducationalSource): Boolean {
        val registered = findById(source.id) ?: return false
        return registered.url == source.url &&
            registered.host == source.host &&
            source.host in allowedHosts
    }
}
