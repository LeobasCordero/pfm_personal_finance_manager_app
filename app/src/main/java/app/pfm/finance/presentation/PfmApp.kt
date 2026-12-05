package app.pfm.finance.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.presentation.accounts.AccountIdentityScreen
import app.pfm.finance.presentation.accounts.AccountIdentityUiState
import app.pfm.finance.presentation.navigation.AccountsRoute
import app.pfm.finance.presentation.navigation.ChartsRoute
import app.pfm.finance.presentation.navigation.DashboardRoute
import app.pfm.finance.presentation.navigation.GoalsRoute
import app.pfm.finance.presentation.navigation.OptionsRoute
import app.pfm.finance.presentation.navigation.ReportsRoute
import app.pfm.finance.presentation.navigation.StrategiesRoute
import app.pfm.finance.presentation.navigation.TransactionEntryRoute
import app.pfm.finance.presentation.options.OptionsScreen
import app.pfm.finance.presentation.options.OptionsUiState
import app.pfm.finance.presentation.shell.LedgerScaffold
import app.pfm.finance.presentation.shell.LedgerSection
import app.pfm.finance.presentation.shell.PendingSection
import app.pfm.finance.presentation.theme.ThemeMode
import app.pfm.finance.presentation.transactions.TransactionEntryScreen
import app.pfm.finance.presentation.transactions.TransactionEntryUiState

@Composable
fun PfmApp(
    entryState: TransactionEntryUiState,
    accountState: AccountIdentityUiState,
    optionsState: OptionsUiState,
    onAmountChange: (String) -> Unit,
    onConceptChange: (String) -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onCheckEntry: () -> Unit,
    onAliasChange: (String) -> Unit,
    onLastFourChange: (String) -> Unit,
    onCheckAccount: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLeadDaysChange: (String) -> Unit,
    onCheckLeadDays: () -> Unit,
) {
    val navController = rememberNavController()
    val sections = ledgerSections()
    LaunchedEffect(navController) {
        val startId = navController.graph.startDestinationId
        val currentId = navController.currentDestination?.id
        if (currentId != null && currentId != startId) {
            navController.popBackStack(startId, inclusive = false)
        }
    }
    val current = navController.currentBackStackEntryAsState().value?.destination
    val title = stringResource(titleFor(current))
    LedgerScaffold(
        title = title,
        sections = sections,
        onSection = { section -> navController.openSection(section.route) },
    ) {
        PfmNavHost(
            navController = navController,
            entryState = entryState,
            accountState = accountState,
            optionsState = optionsState,
            onAmountChange = onAmountChange,
            onConceptChange = onConceptChange,
            onCurrencyChange = onCurrencyChange,
            onCheckEntry = onCheckEntry,
            onAliasChange = onAliasChange,
            onLastFourChange = onLastFourChange,
            onCheckAccount = onCheckAccount,
            onThemeChange = onThemeChange,
            onLeadDaysChange = onLeadDaysChange,
            onCheckLeadDays = onCheckLeadDays,
        )
    }
}

@Composable
private fun PfmNavHost(
    navController: NavHostController,
    entryState: TransactionEntryUiState,
    accountState: AccountIdentityUiState,
    optionsState: OptionsUiState,
    onAmountChange: (String) -> Unit,
    onConceptChange: (String) -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onCheckEntry: () -> Unit,
    onAliasChange: (String) -> Unit,
    onLastFourChange: (String) -> Unit,
    onCheckAccount: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLeadDaysChange: (String) -> Unit,
    onCheckLeadDays: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = TransactionEntryRoute,
    ) {
            composable<TransactionEntryRoute> {
                TransactionEntryScreen(
                    state = entryState,
                    onAmountChange = onAmountChange,
                    onConceptChange = onConceptChange,
                    onCurrencyChange = onCurrencyChange,
                    onCheckFormat = onCheckEntry,
                )
            }
            composable<DashboardRoute> {
                PendingSection(title = stringResource(R.string.section_dashboard))
            }
            composable<AccountsRoute> {
                AccountIdentityScreen(
                    state = accountState,
                    onAliasChange = onAliasChange,
                    onLastFourChange = onLastFourChange,
                    onCheckFormat = onCheckAccount,
                )
            }
            composable<ChartsRoute> {
                PendingSection(title = stringResource(R.string.section_charts))
            }
            composable<ReportsRoute> {
                PendingSection(title = stringResource(R.string.section_reports))
            }
            composable<StrategiesRoute> {
                PendingSection(title = stringResource(R.string.section_strategies))
            }
            composable<GoalsRoute> {
                PendingSection(title = stringResource(R.string.section_goals))
            }
            composable<OptionsRoute> {
                OptionsScreen(
                    state = optionsState,
                    onThemeChange = onThemeChange,
                    onLeadDaysChange = onLeadDaysChange,
                    onCheckLeadDays = onCheckLeadDays,
                )
            }
        }
}

@Composable
private fun ledgerSections(): List<LedgerSection> = listOf(
    LedgerSection(TransactionEntryRoute, R.string.section_entry),
    LedgerSection(DashboardRoute, R.string.section_dashboard),
    LedgerSection(AccountsRoute, R.string.section_accounts),
    LedgerSection(ChartsRoute, R.string.section_charts),
    LedgerSection(ReportsRoute, R.string.section_reports),
    LedgerSection(StrategiesRoute, R.string.section_strategies),
    LedgerSection(GoalsRoute, R.string.section_goals),
    LedgerSection(OptionsRoute, R.string.section_options),
)

private fun NavHostController.openSection(route: Any) {
    val startId = graph.startDestinationId
    if (route == TransactionEntryRoute) {
        popBackStack(startId, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(startId) { inclusive = false }
        launchSingleTop = true
        restoreState = false
    }
}

private fun titleFor(destination: androidx.navigation.NavDestination?): Int {
    return when {
        destination == null -> R.string.section_entry
        destination.hasRoute<TransactionEntryRoute>() -> R.string.section_entry
        destination.hasRoute<DashboardRoute>() -> R.string.section_dashboard
        destination.hasRoute<AccountsRoute>() -> R.string.section_accounts
        destination.hasRoute<ChartsRoute>() -> R.string.section_charts
        destination.hasRoute<ReportsRoute>() -> R.string.section_reports
        destination.hasRoute<StrategiesRoute>() -> R.string.section_strategies
        destination.hasRoute<GoalsRoute>() -> R.string.section_goals
        destination.hasRoute<OptionsRoute>() -> R.string.section_options
        else -> R.string.section_entry
    }
}
