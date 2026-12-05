package app.pfm.finance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.presentation.PfmApp
import app.pfm.finance.presentation.accounts.AccountIdentityViewModel
import app.pfm.finance.presentation.options.OptionsViewModel
import app.pfm.finance.presentation.theme.PfmTheme
import app.pfm.finance.presentation.transactions.TransactionEntryViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val entryViewModel: TransactionEntryViewModel = hiltViewModel()
            val accountViewModel: AccountIdentityViewModel = hiltViewModel()
            val optionsViewModel: OptionsViewModel = hiltViewModel()
            val entry by entryViewModel.state.collectAsStateWithLifecycle()
            val account by accountViewModel.state.collectAsStateWithLifecycle()
            val options by optionsViewModel.state.collectAsStateWithLifecycle()
            PfmTheme(themeMode = options.theme) {
                PfmApp(
                    entryState = entry,
                    accountState = account,
                    optionsState = options,
                    onAmountChange = entryViewModel::onAmountChange,
                    onConceptChange = entryViewModel::onConceptChange,
                    onCurrencyChange = entryViewModel::onCurrencyChange,
                    onCheckEntry = entryViewModel::onCheckFormat,
                    onAliasChange = accountViewModel::onAliasChange,
                    onLastFourChange = accountViewModel::onLastFourChange,
                    onCheckAccount = accountViewModel::onCheckFormat,
                    onThemeChange = optionsViewModel::onThemeChange,
                    onLeadDaysChange = optionsViewModel::onLeadDaysChange,
                    onCheckLeadDays = optionsViewModel::onCheckLeadDays,
                )
            }
        }
    }
}
