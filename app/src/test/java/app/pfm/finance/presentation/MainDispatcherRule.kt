package app.pfm.finance.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.testng.annotations.AfterMethod
import org.testng.annotations.BeforeMethod

@OptIn(ExperimentalCoroutinesApi::class)
open class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) {
    @BeforeMethod
    fun setUpMainDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterMethod
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }
}
