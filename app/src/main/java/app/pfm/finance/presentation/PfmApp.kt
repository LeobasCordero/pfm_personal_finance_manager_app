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
import app.pfm.finance.presentation.accounts.AccountsDestination
import app.pfm.finance.presentation.dashboard.DashboardDestination
import app.pfm.finance.presentation.goals.GoalsDestination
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
import app.pfm.finance.presentation.recommendations.StrategiesDestination
import app.pfm.finance.presentation.reports.ReportsDestination
import app.pfm.finance.presentation.shell.LedgerScaffold
import app.pfm.finance.presentation.shell.LedgerSection
import app.pfm.finance.presentation.shell.PendingSection
import app.pfm.finance.presentation.theme.ThemeMode
import app.pfm.finance.presentation.transactions.TransactionEntryDestination

@Composable
fun PfmApp(
    optionsState: OptionsUiState,
    onThemeChange: (ThemeMode) -> Unit,
    onMonthlyIncomeChange: (String) -> Unit,
    onUsdExchangeRateChange: (String) -> Unit,
    onSavePreferences: () -> Unit,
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
            optionsState = optionsState,
            onThemeChange = onThemeChange,
            onMonthlyIncomeChange = onMonthlyIncomeChange,
            onUsdExchangeRateChange = onUsdExchangeRateChange,
            onSavePreferences = onSavePreferences,
            onLeadDaysChange = onLeadDaysChange,
            onCheckLeadDays = onCheckLeadDays,
        )
    }
}

@Composable
private fun PfmNavHost(
    navController: NavHostController,
    optionsState: OptionsUiState,
    onThemeChange: (ThemeMode) -> Unit,
    onMonthlyIncomeChange: (String) -> Unit,
    onUsdExchangeRateChange: (String) -> Unit,
    onSavePreferences: () -> Unit,
    onLeadDaysChange: (String) -> Unit,
    onCheckLeadDays: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = TransactionEntryRoute,
    ) {
        composable<TransactionEntryRoute> {
            TransactionEntryDestination()
        }
            composable<DashboardRoute> {
                DashboardDestination()
            }
            composable<AccountsRoute> {
                AccountsDestination()
            }
            composable<ChartsRoute> {
                PendingSection(title = stringResource(R.string.section_charts))
            }
            composable<ReportsRoute> {
                ReportsDestination()
            }
            composable<StrategiesRoute> {
                StrategiesDestination()
            }
            composable<GoalsRoute> {
                GoalsDestination()
            }
            composable<OptionsRoute> {
                OptionsScreen(
                    state = optionsState,
                    onThemeChange = onThemeChange,
                    onMonthlyIncomeChange = onMonthlyIncomeChange,
                    onUsdExchangeRateChange = onUsdExchangeRateChange,
                    onSavePreferences = onSavePreferences,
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
