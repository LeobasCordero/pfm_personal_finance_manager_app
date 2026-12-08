package app.pfm.finance

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.presentation.PfmApp
import app.pfm.finance.presentation.options.AppLockOverlay
import app.pfm.finance.presentation.options.OptionsActions
import app.pfm.finance.presentation.options.OptionsViewModel
import app.pfm.finance.presentation.theme.PfmTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var lockOnResumeEnabled: Boolean = false
    private var isLocked by mutableStateOf(false)

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            isLocked = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val optionsViewModel: OptionsViewModel = hiltViewModel()
            val options by optionsViewModel.state.collectAsStateWithLifecycle()
            SideEffect {
                lockOnResumeEnabled = options.lockOnResumeEnabled
            }
            val optionsActions = remember(optionsViewModel) {
                buildOptionsActions(optionsViewModel)
            }
            PfmTheme(themeMode = options.theme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PfmApp(
                        optionsState = options,
                        optionsActions = optionsActions,
                    )
                    if (isLocked) {
                        AppLockOverlay(onUnlockClick = ::requestUnlock)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (lockOnResumeEnabled && !isChangingConfigurations) {
            isLocked = true
        }
    }

    @Suppress("DEPRECATION")
    private fun requestUnlock() {
        val keyguardManager = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val intent = if (keyguardManager != null && keyguardManager.isDeviceSecure) {
            keyguardManager.createConfirmDeviceCredentialIntent(
                getString(R.string.app_name),
                getString(R.string.lock_screen_prompt_description),
            )
        } else {
            null
        }
        if (intent != null) {
            unlockLauncher.launch(intent)
        } else {
            isLocked = false
        }
    }
}

private fun buildOptionsActions(viewModel: OptionsViewModel): OptionsActions = OptionsActions(
    onThemeChange = viewModel::onThemeChange,
    onPreferredCurrencyChange = viewModel::onPreferredCurrencyChange,
    onMonthlyIncomeChange = viewModel::onMonthlyIncomeChange,
    onUsdExchangeRateChange = viewModel::onUsdExchangeRateChange,
    onSavePreferences = viewModel::onSavePreferences,
    onRefreshExchangeRates = viewModel::onRefreshExchangeRates,
    onToggleReminders = viewModel::onToggleReminders,
    onLeadDaysChange = viewModel::onLeadDaysChange,
    onReminderHourChange = viewModel::onReminderHourChange,
    onReminderMinuteChange = viewModel::onReminderMinuteChange,
    onSaveReminderSettings = viewModel::onSaveReminderSettings,
    onToggleBackupSchedule = viewModel::onToggleBackupSchedule,
    onBackupHourChange = viewModel::onBackupHourChange,
    onBackupMinuteChange = viewModel::onBackupMinuteChange,
    onSaveBackupSchedule = viewModel::onSaveBackupSchedule,
    onToggleLockOnResume = viewModel::onToggleLockOnResume,
    onOpenTutorial = viewModel::onOpenTutorial,
    onCloseTutorial = viewModel::onCloseTutorial,
    onNextTutorialStep = viewModel::onNextTutorialStep,
    onPreviousTutorialStep = viewModel::onPreviousTutorialStep,
    onResetLocalDatabase = viewModel::onResetLocalDatabase,
    onConsumeFeedback = viewModel::onConsumeFeedback,
    onDismissError = viewModel::onDismissError,
)
