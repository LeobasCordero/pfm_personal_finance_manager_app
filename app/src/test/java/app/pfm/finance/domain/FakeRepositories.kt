package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DriveDeleteResult
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.BackupSnapshotRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.DriveBackupRepository
import app.pfm.finance.domain.repository.DriveSessionRepository
import app.pfm.finance.domain.repository.EducationalReaderRepository
import app.pfm.finance.domain.repository.ExchangeRateRepository
import app.pfm.finance.domain.repository.GeminiKeyRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.ReceiptAnalysisRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.repository.TransactionRepository
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant

internal class FakeAccountRepository : AccountRepository {
    private val accounts = MutableStateFlow<Map<Long, Account>>(emptyMap())
    private var nextId = 1L

    override fun observeActiveAccounts(): Flow<List<Account>> =
        accounts.map { map -> map.values.filter { it.isActive } }

    override fun observeAllAccounts(): Flow<List<Account>> =
        accounts.map { map -> map.values.toList() }

    override suspend fun getById(id: Long): Account? = accounts.value[id]

    override suspend fun save(account: Account): Long {
        val assignedId = if (account.id == 0L) nextId++ else account.id
        val saved = account.copy(id = assignedId)
        accounts.value = accounts.value + (assignedId to saved)
        return assignedId
    }

    override suspend fun deactivate(id: Long) {
        val existing = accounts.value[id] ?: return
        accounts.value = accounts.value + (id to existing.copy(isActive = false))
    }
}

internal class FakeCategoryRepository : CategoryRepository {
    private val categories = MutableStateFlow<Map<Long, Category>>(emptyMap())
    private var nextId = 1L

    override fun observeActiveCategories(type: CategoryType?): Flow<List<Category>> =
        categories.map { map ->
            map.values.filter { it.isActive && (type == null || it.type == type) }
        }

    override suspend fun getById(id: Long): Category? = categories.value[id]

    override suspend fun save(category: Category): Long {
        val assignedId = if (category.id == 0L) nextId++ else category.id
        val saved = category.copy(id = assignedId)
        categories.value = categories.value + (assignedId to saved)
        return assignedId
    }

    override suspend fun deactivate(id: Long) {
        val existing = categories.value[id] ?: return
        categories.value = categories.value + (id to existing.copy(isActive = false))
    }
}

internal class FakeTransactionRepository(
    private val accountRepository: FakeAccountRepository,
    private val savingsGoalRepository: FakeSavingsGoalRepository? = null,
) : TransactionRepository {
    private val transactions = MutableStateFlow<Map<Long, Transaction>>(emptyMap())
    private var nextId = 1L
    var lastGoalContribution: GoalContribution? = null
        private set

    override suspend fun recordTransaction(
        transaction: Transaction,
        updatedSource: Account,
        updatedTarget: Account?,
        pairedTransaction: Transaction?,
        goalContribution: GoalContribution?,
        goalCurrency: CurrencyCode?,
    ): Long {
        val assignedId = if (transaction.id == 0L) nextId++ else transaction.id
        val saved = transaction.copy(id = assignedId)
        accountRepository.save(updatedSource)
        if (updatedTarget != null) {
            accountRepository.save(updatedTarget)
        }
        var updated = transactions.value + (assignedId to saved)
        if (pairedTransaction != null) {
            val pairedId = nextId++
            updated = updated + (pairedId to pairedTransaction.copy(id = pairedId))
        }
        transactions.value = updated
        if (goalContribution != null) {
            val linked = goalContribution.copy(transactionId = assignedId)
            lastGoalContribution = linked
            savingsGoalRepository?.recordContribution(linked)
        }
        return assignedId
    }

    override fun observeFiltered(filter: TransactionFilter): Flow<List<Transaction>> =
        transactions.map { map ->
            map.values
                .filter { tx -> matchesFilter(tx, filter) }
                .sortedByDescending { it.date }
        }

    override suspend fun getById(id: Long): Transaction? = transactions.value[id]

    private fun matchesFilter(tx: Transaction, filter: TransactionFilter): Boolean =
        matchesDateRange(tx, filter) &&
            matchesRelations(tx, filter) &&
            matchesAmountAndConcept(tx, filter)

    private fun matchesDateRange(tx: Transaction, filter: TransactionFilter): Boolean {
        val afterStart = filter.startDate == null || tx.date >= filter.startDate
        val beforeEnd = filter.endDate == null || tx.date <= filter.endDate
        return afterStart && beforeEnd
    }

    private fun matchesRelations(tx: Transaction, filter: TransactionFilter): Boolean {
        val accountOk = filter.accountId == null ||
            tx.accountId == filter.accountId ||
            tx.targetAccountId == filter.accountId
        val categoryOk = filter.categoryId == null || tx.categoryId == filter.categoryId
        val typeOk = filter.type == null || tx.type == filter.type
        return accountOk && categoryOk && typeOk
    }

    private fun matchesAmountAndConcept(tx: Transaction, filter: TransactionFilter): Boolean {
        val minOk = filter.minAmount == null || tx.amount >= filter.minAmount
        val maxOk = filter.maxAmount == null || tx.amount <= filter.maxAmount
        val conceptOk = filter.conceptQuery.isNullOrBlank() ||
            tx.concept.contains(filter.conceptQuery, ignoreCase = true)
        return minOk && maxOk && conceptOk
    }
}

internal class FakePreferencesRepository : PreferencesRepository {
    private val state = MutableStateFlow(AppPreferences())

    override fun observePreferences(): Flow<AppPreferences> = state

    override suspend fun updateThemeMode(mode: AppThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun updateMonthlyIncome(income: BigDecimal) {
        state.value = state.value.copy(monthlyIncome = income)
    }

    override suspend fun updateUsdExchangeRate(rate: BigDecimal, updatedAt: Instant) {
        state.value = state.value.copy(
            usdToMxnRate = rate,
            lastExchangeRateUpdate = updatedAt,
        )
    }

    override suspend fun updateExchangeRateSnapshot(
        snapshot: ExchangeRateSnapshot,
        usdToMxnRate: BigDecimal,
        updatedAt: Instant,
        secondaryAttemptDate: kotlinx.datetime.LocalDate?,
    ) {
        state.value = state.value.copy(
            usdToMxnRate = usdToMxnRate,
            usdPerMxn = snapshot.usdPerMxn,
            jpyPerMxn = snapshot.jpyPerMxn ?: state.value.jpyPerMxn,
            cadPerMxn = snapshot.cadPerMxn ?: state.value.cadPerMxn,
            hkdPerMxn = snapshot.hkdPerMxn ?: state.value.hkdPerMxn,
            sgdPerMxn = snapshot.sgdPerMxn ?: state.value.sgdPerMxn,
            exchangeRateDate = snapshot.date,
            secondaryRatesLastAttemptDate = secondaryAttemptDate ?: state.value.secondaryRatesLastAttemptDate,
            lastExchangeRateUpdate = updatedAt,
        )
    }

    override suspend fun updateLastReconciledMonth(yearMonth: YearMonthKey) {
        state.value = state.value.copy(lastReconciledMonth = yearMonth)
    }

    override suspend fun updateReminderSettings(
        enabled: Boolean,
        leadDays: Int,
        hour: Int,
        minute: Int,
    ) {
        state.value = state.value.copy(
            remindersEnabled = enabled,
            paymentReminderLeadDays = leadDays,
            reminderHour = hour,
            reminderMinute = minute,
        )
    }

    override suspend fun updateBackupSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        state.value = state.value.copy(
            backupScheduleEnabled = enabled,
            backupHour = hour,
            backupMinute = minute,
        )
    }

    override suspend fun updateLockOnResume(enabled: Boolean) {
        state.value = state.value.copy(lockOnResumeEnabled = enabled)
    }

    override suspend fun updatePreferredCurrency(currency: CurrencyCode) {
        state.value = state.value.copy(preferredCurrency = currency)
    }
}

internal class FakeSavingsGoalRepository : SavingsGoalRepository {
    private val goals = MutableStateFlow<Map<Long, SavingsGoal>>(emptyMap())
    private val contributions = MutableStateFlow<Map<Long, GoalContribution>>(emptyMap())
    private var nextGoalId = 1L
    private var nextContributionId = 1L

    override fun observeActiveGoals(): Flow<List<SavingsGoal>> =
        goals.map { map -> map.values.filter { it.isActive } }

    override fun observeAllGoals(): Flow<List<SavingsGoal>> =
        goals.map { map -> map.values.toList() }

    override fun observeAllContributions(): Flow<List<GoalContribution>> =
        contributions.map { map -> map.values.toList() }

    override suspend fun getGoalById(id: Long): SavingsGoal? = goals.value[id]

    override suspend fun upsertGoal(goal: SavingsGoal): Long {
        val assignedId = if (goal.id == 0L) nextGoalId++ else goal.id
        val saved = goal.copy(id = assignedId)
        goals.value = goals.value + (assignedId to saved)
        return assignedId
    }

    override suspend fun deactivateGoal(id: Long) {
        val existing = goals.value[id] ?: return
        goals.value = goals.value + (id to existing.copy(isActive = false))
    }

    override suspend fun recordContribution(contribution: GoalContribution): Long {
        val assignedId = if (contribution.id == 0L) nextContributionId++ else contribution.id
        val saved = contribution.copy(id = assignedId)
        contributions.value = contributions.value + (assignedId to saved)
        return assignedId
    }
}

internal class FakeTransactionTemplateRepository : TransactionTemplateRepository {
    private val templates = MutableStateFlow<Map<Long, TransactionTemplate>>(emptyMap())
    private var nextId = 1L

    override fun observeActiveTemplates(): Flow<List<TransactionTemplate>> =
        templates.map { map -> map.values.filter { it.isActive } }

    override suspend fun getTemplateById(id: Long): TransactionTemplate? = templates.value[id]

    override suspend fun upsertTemplate(template: TransactionTemplate): Long {
        val assignedId = if (template.id == 0L) nextId++ else template.id
        val saved = template.copy(id = assignedId)
        templates.value = templates.value + (assignedId to saved)
        return assignedId
    }

    override suspend fun deactivateTemplate(id: Long) {
        val existing = templates.value[id] ?: return
        templates.value = templates.value + (id to existing.copy(isActive = false))
    }
}

internal class FakeExchangeRateRepository(
    var nextResult: ExchangeRateFetchResult =
        ExchangeRateFetchResult.Failure(OnlineErrorReason.NETWORK),
) : ExchangeRateRepository {
    var fetchCount: Int = 0
        private set

    override suspend fun fetchLatestRates(): ExchangeRateFetchResult {
        fetchCount++
        return nextResult
    }
}

internal class FakeEducationalReaderRepository(
    var nextResult: EducationalReadResult =
        EducationalReadResult.Failure(OnlineErrorReason.NETWORK),
) : EducationalReaderRepository {
    var readCount: Int = 0
        private set
    var lastRequestedSource: EducationalSource? = null
        private set

    override suspend fun readSource(source: EducationalSource): EducationalReadResult {
        readCount++
        lastRequestedSource = source
        return nextResult
    }
}

internal class FakeDriveSessionRepository(
    initialToken: String? = null,
) : DriveSessionRepository {
    private var token: String? = initialToken

    override suspend fun getAccessToken(): String? = token

    override suspend fun saveAccessToken(token: String) {
        this.token = token
    }

    override suspend fun clearAccessToken() {
        token = null
    }

    override suspend fun hasActiveSession(): Boolean = !token.isNullOrBlank()
}

internal class FakeBackupSnapshotRepository(
    var exportedJson: String = "{\"schemaVersion\":1}",
    var parsedSnapshot: BackupSnapshot? = null,
) : BackupSnapshotRepository {
    var exportCount: Int = 0
        private set
    val restoredSnapshots: MutableList<BackupSnapshot> = mutableListOf()

    override suspend fun exportSnapshotJson(now: Instant): String {
        exportCount++
        return exportedJson
    }

    override suspend fun validateAndParseSnapshot(payload: String): BackupSnapshot? = parsedSnapshot

    var resetCount: Int = 0
        private set

    override suspend fun restoreSnapshot(snapshot: BackupSnapshot) {
        restoredSnapshots += snapshot
    }

    override suspend fun resetLocalDatabase() {
        resetCount++
    }
}

internal class FakeDriveBackupRepository(
    var listResult: DriveFilesResult = DriveFilesResult.Success(emptyList()),
    var uploadResultProvider: (fileName: String, payload: String) -> DriveUploadResult = { fileName, _ ->
        DriveUploadResult.Success(DriveFileMetadata(id = "uploaded-1", name = fileName))
    },
    var deleteResultProvider: (fileId: String) -> DriveDeleteResult = { DriveDeleteResult.Success },
    var downloadResultProvider: (file: DriveFileMetadata) -> DriveDownloadResult = { file ->
        DriveDownloadResult.Success(file = file, payload = "{}")
    },
) : DriveBackupRepository {
    var listCount: Int = 0
        private set
    val uploadedFiles: MutableList<Pair<String, String>> = mutableListOf()
    val deletedFileIds: MutableList<String> = mutableListOf()
    val downloadedFiles: MutableList<DriveFileMetadata> = mutableListOf()

    override suspend fun listBackupFiles(accessToken: String): DriveFilesResult {
        listCount++
        return listResult
    }

    override suspend fun uploadBackupFile(
        accessToken: String,
        fileName: String,
        payload: String,
    ): DriveUploadResult {
        uploadedFiles += fileName to payload
        return uploadResultProvider(fileName, payload)
    }

    override suspend fun deleteBackupFile(accessToken: String, fileId: String): DriveDeleteResult {
        deletedFileIds += fileId
        return deleteResultProvider(fileId)
    }

    override suspend fun downloadBackupFile(
        accessToken: String,
        file: DriveFileMetadata,
    ): DriveDownloadResult {
        downloadedFiles += file
        return downloadResultProvider(file)
    }
}

internal class FakeGeminiKeyRepository(
    initialKey: String? = null,
) : GeminiKeyRepository {
    private var apiKey: String? = initialKey

    override suspend fun getApiKey(): String? = apiKey

    override suspend fun saveApiKey(apiKey: String) {
        this.apiKey = apiKey
    }

    override suspend fun clearApiKey() {
        apiKey = null
    }

    override suspend fun hasApiKey(): Boolean = !apiKey.isNullOrBlank()
}

internal class FakeReceiptAnalysisRepository(
    var nextResult: ReceiptScanResult = ReceiptScanResult.Failure(ScannerErrorReason.NETWORK),
) : ReceiptAnalysisRepository {
    var callCount: Int = 0
        private set
    var lastApiKey: String? = null
        private set
    var lastMimeType: String? = null
        private set
    var lastByteCount: Int = 0
        private set

    override suspend fun analyzeReceiptImage(
        apiKey: String,
        jpegBytes: ByteArray,
        mimeType: String,
    ): ReceiptScanResult {
        callCount++
        lastApiKey = apiKey
        lastMimeType = mimeType
        lastByteCount = jpegBytes.size
        return nextResult
    }
}
