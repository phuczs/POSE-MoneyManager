package com.example.moneymanager

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.moneymanager.domain.model.DnaAxis
import com.example.moneymanager.domain.model.FinancialHealthRating
import com.example.moneymanager.domain.model.PeriodComparisonSummary
import com.example.moneymanager.domain.model.RecurringFrequency
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.ui.components.AdaptiveWidthContainer
import com.example.moneymanager.ui.components.BottomNavTab
import com.example.moneymanager.ui.components.FloatingNavBar
import com.example.moneymanager.ui.components.RecurringFrequencySelector
import com.example.moneymanager.ui.components.keyboard.MoneyKeypad
import com.example.moneymanager.ui.screens.dashboard.components.SpendingCalendarCard
import com.example.moneymanager.ui.screens.dna.components.FinancialDnaRadarChart
import com.example.moneymanager.ui.screens.onboarding.OnboardingWelcomePage
import com.example.moneymanager.ui.screens.statistics.components.CashflowSummaryCard
import com.example.moneymanager.ui.theme.MoneyManagerTheme
import com.example.moneymanager.ui.theme.MoneyTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Adaptation & Compatibility Tests (Kiểm thử thích ứng giao diện & cấu hình thiết bị)
 *
 * Verifies that real MoneyTracker UI components properly adapt to:
 * 1. Dark Mode vs Light Mode
 * 2. Compact 320dp Phones (with long VND currency amounts)
 * 3. Expanded 840dp Tablets / Foldables (width-capped adaptive containers)
 * 4. Short Viewports + Accessibility Font Scaling (1.5x)
 * 5. Multi-language Locale configurations (vi vs en)
 */
@RunWith(AndroidJUnit4::class)
class AdaptationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLightAndDarkModeAdaptation() {
        var darkBg: Color? = null
        var lightBg: Color? = null
        var darkSurface: Color? = null
        var lightSurface: Color? = null
        var darkExtendedFlag = false
        var lightExtendedFlag = true

        composeTestRule.setContent {
            Column {
                MoneyManagerTheme(darkTheme = true) {
                    darkBg = MaterialTheme.colorScheme.background
                    darkSurface = MaterialTheme.colorScheme.surface
                    darkExtendedFlag = MoneyTheme.colors.isDark
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Text(text = "Dark Mode Adapted", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
                MoneyManagerTheme(darkTheme = false) {
                    lightBg = MaterialTheme.colorScheme.background
                    lightSurface = MaterialTheme.colorScheme.surface
                    lightExtendedFlag = MoneyTheme.colors.isDark
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Text(text = "Light Mode Adapted", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
        composeTestRule.onNodeWithText("Dark Mode Adapted").assertIsDisplayed()
        composeTestRule.onNodeWithText("Light Mode Adapted").assertIsDisplayed()
        assertTrue("Expected MoneyTheme.colors.isDark = true in dark mode", darkExtendedFlag)
        assertFalse("Expected MoneyTheme.colors.isDark = false in light mode", lightExtendedFlag)
        assertNotEquals("Dark background should differ from light background", darkBg, lightBg)
        assertNotEquals("Dark surface should differ from light surface", darkSurface, lightSurface)
    }

    @Test
    fun testRealComponents_compact320dpPhone() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sampleSummary = PeriodComparisonSummary(
            currentIncome = 125_000_000.0,
            currentExpense = 45_000_000.0,
            previousIncome = 100_000_000.0,
            previousExpense = 50_000_000.0,
            incomeDeltaPercent = 25.0,
            expenseDeltaPercent = -10.0,
            netSavings = 80_000_000.0,
            savingsRate = 64.0f,
            healthRating = FinancialHealthRating.EXCELLENT,
            topSurgeCategory = null,
            topDecreasedCategory = null
        )
        val sampleTx = listOf(
            Transaction(
                id = "tx-1",
                amount = 450_000.0,
                type = "expense",
                category = "Ăn uống",
                description = "Lunch",
                date = System.currentTimeMillis()
            )
        )

        composeTestRule.setContent {
            MoneyManagerTheme {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    RecurringFrequencySelector(
                        selectedFrequency = RecurringFrequency.MONTHLY,
                        onFrequencySelected = {}
                    )
                    CashflowSummaryCard(
                        summary = sampleSummary,
                        currencyCode = "VND"
                    )
                    SpendingCalendarCard(
                        transactions = sampleTx,
                        currencyCode = "VND",
                        languageCode = "vi",
                        onTransactionClick = {},
                        onAddTransactionClick = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(context.getString(R.string.frequency_daily))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.frequency_yearly))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.savings_rate))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.calendar_spending_title))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun testRealComponents_expanded840dpTabletContainer() {
        val tabletConfig = Configuration(InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration).apply {
            screenWidthDp = 840
            screenHeightDp = 1200
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides tabletConfig) {
                MoneyManagerTheme {
                    Box(modifier = Modifier.width(840.dp)) {
                        AdaptiveWidthContainer(maxWidth = 760.dp) {
                            Box(modifier = Modifier.fillMaxWidth().testTag("adaptive_inner")) {
                                MoneyKeypad(
                                    currentAmount = "150000",
                                    onAmountChanged = {},
                                    onDonePressed = {},
                                    currencyCode = "VND"
                                )
                            }
                        }
                    }
                }
            }
        }

        val bounds = composeTestRule.onNodeWithTag("adaptive_inner").getBoundsInRoot()
        assertTrue("Expected adaptive width <= 761.dp on tablet, got ${bounds.width}", bounds.width <= 761.dp)
        composeTestRule.onNodeWithText("000").assertIsDisplayed()
        composeTestRule.onNodeWithText("5").assertIsDisplayed()
    }

    @Test
    fun testRealComponents_accessibilityFontScale1_5x_andShortScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            val scaledDensity = Density(
                density = currentDensity.density,
                fontScale = 1.5f
            )

            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                MoneyManagerTheme {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .height(480.dp)
                    ) {
                        OnboardingWelcomePage()
                    }
                }
            }
        }

        composeTestRule.onNodeWithText(context.getString(R.string.onboarding_welcome_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.onboarding_welcome_point3_title))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun testFinancialDnaRadarChart_compactAndLargeFont() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            val scaledDensity = Density(
                density = currentDensity.density,
                fontScale = 1.35f
            )
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                MoneyManagerTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        FinancialDnaRadarChart(
                            savingsScore = 82,
                            plannerScore = 70,
                            stabilityScore = 65,
                            focusScore = 75,
                            accentColor = Color(0xFF00796B),
                            selectedAxis = DnaAxis.SAVINGS_VS_INDULGENCE,
                            onAxisSelected = {}
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText(context.getString(R.string.dna_axis_saver)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.dna_axis_planner)).assertIsDisplayed()
    }

    @Test
    fun testLocaleAdaptation_vietnameseAndEnglishResources() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val res = context.resources

        val viConfig = Configuration(res.configuration).apply {
            setLocale(Locale.forLanguageTag("vi"))
        }
        val viContext = context.createConfigurationContext(viConfig)
        val viAppName = viContext.getString(R.string.app_name)
        assertNotNull(viAppName)
        assertTrue(viAppName.isNotEmpty())

        val enConfig = Configuration(res.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val enContext = context.createConfigurationContext(enConfig)
        val enAppName = enContext.getString(R.string.app_name)
        assertNotNull(enAppName)
        assertTrue(enAppName.isNotEmpty())
    }

    @Test
    fun testFloatingNavBar_compact320dpAndLargeFont() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeTestRule.setContent {
            val scaledDensity = Density(
                density = LocalDensity.current.density,
                fontScale = 1.35f
            )
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                MoneyManagerTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        FloatingNavBar(
                            selectedTab = BottomNavTab.HOME,
                            onSelectTab = {},
                            onAddClick = {}
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.nav_home)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.nav_profile)).assertIsDisplayed()
    }

    @Test
    fun testRealComponents_darkModeTheme() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sampleSummary = PeriodComparisonSummary(
            currentIncome = 42_000_000.0,
            currentExpense = 18_500_000.0,
            previousIncome = 38_000_000.0,
            previousExpense = 21_000_000.0,
            incomeDeltaPercent = 10.5,
            expenseDeltaPercent = -11.9,
            netSavings = 23_500_000.0,
            savingsRate = 55.9f,
            healthRating = FinancialHealthRating.EXCELLENT,
            topSurgeCategory = null,
            topDecreasedCategory = null
        )
        val sampleTx = listOf(
            Transaction(
                id = "tx-dark-1",
                amount = 180_000.0,
                type = "expense",
                category = "Ăn uống",
                description = "Dinner",
                date = System.currentTimeMillis()
            )
        )

        composeTestRule.setContent {
            MoneyManagerTheme(darkTheme = true) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier
                            .width(360.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        CashflowSummaryCard(
                            summary = sampleSummary,
                            currencyCode = "VND"
                        )
                        SpendingCalendarCard(
                            transactions = sampleTx,
                            currencyCode = "VND",
                            languageCode = "vi",
                            onTransactionClick = {},
                            onAddTransactionClick = {}
                        )
                        FloatingNavBar(
                            selectedTab = BottomNavTab.TRANSACTIONS,
                            onSelectTab = {},
                            onAddClick = {}
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText(context.getString(R.string.savings_rate))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.calendar_spending_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.nav_transactions))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
