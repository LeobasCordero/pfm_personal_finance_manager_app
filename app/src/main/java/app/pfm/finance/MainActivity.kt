package app.pfm.finance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.presentation.PfmApp
import app.pfm.finance.presentation.options.OptionsViewModel
import app.pfm.finance.presentation.theme.PfmTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val optionsViewModel: OptionsViewModel = hiltViewModel()
            val options by optionsViewModel.state.collectAsStateWithLifecycle()
            PfmTheme(themeMode = options.theme) {
                PfmApp(
                    optionsState = options,
                    onThemeChange = optionsViewModel::onThemeChange,
                    onMonthlyIncomeChange = optionsViewModel::onMonthlyIncomeChange,
                    onUsdExchangeRateChange = optionsViewModel::onUsdExchangeRateChange,
                    onSavePreferences = optionsViewModel::onSavePreferences,
                    onLeadDaysChange = optionsViewModel::onLeadDaysChange,
                    onCheckLeadDays = optionsViewModel::onCheckLeadDays,
                )
            }
        }
    }
}
