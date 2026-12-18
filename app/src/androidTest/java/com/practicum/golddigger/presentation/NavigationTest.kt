package com.practicum.golddigger.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

@HiltAndroidTest
class NavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var purchases: PurchaseRepository

    @Inject
    lateinit var balances: CurrencyBalanceRepository

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun metalRowOpensMetalsScreenOnThatMetal() {
        store(MetalType.SILVER)

        card(R.string.metal_silver).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.metal_silver)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.metal_gold)).assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.add_purchase)).assertIsDisplayed()
    }

    @Test
    fun rowsComeOnlyForMetalsWithPurchasesAndOpenTheirOwnMetal() {
        store(MetalType.GOLD)
        store(MetalType.PLATINUM)
        card(R.string.metal_gold)
        composeRule.onNode(cardMatcher(R.string.metal_silver)).assertDoesNotExist()

        card(R.string.metal_platinum).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.metal_platinum)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.metal_gold)).assertIsNotSelected()
    }

    @Test
    fun backFromMetalsReturnsToDashboard() {
        store(MetalType.PLATINUM)
        card(R.string.metal_platinum).performScrollTo().performClick()

        composeRule.onNodeWithContentDescription(string(R.string.navigate_back)).performClick()

        assertDashboard()
        card(R.string.metal_platinum).assertExists()
    }

    @Test
    fun addFirstPurchaseOpensGold() {
        awaitNode(hasText(string(R.string.dashboard_add_first_purchase)))
        composeRule.onNodeWithText(string(R.string.dashboard_add_first_purchase)).performClick()

        composeRule.onNodeWithText(string(R.string.metal_gold)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.empty_vault_title)).assertIsDisplayed()
    }

    @Test
    fun addCurrencyAmountOpensDollar() {
        awaitNode(hasText(string(R.string.dashboard_add_currency)))
        composeRule.onNodeWithText(string(R.string.dashboard_add_currency)).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.currency_usd)).assertIsSelected()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.currency_empty_hint, "USD"))
            .assertIsDisplayed()
    }

    @Test
    fun currencyWithoutAmountOffersToAddIt() {
        awaitNode(hasText(string(R.string.dashboard_add_currency)))
        composeRule.onNodeWithText(string(R.string.dashboard_add_currency)).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.currency_balance_add)).performClick()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.currency_add_sheet_title, "USD"))
            .assertIsDisplayed()
    }

    @Test
    fun currencyRowOpensItsCurrency() {
        storeBalance(CurrencyCode.USD)
        storeBalance(CurrencyCode.EUR)
        card(R.string.currency_usd)

        card(R.string.currency_eur).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.currency_eur)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.currency_usd)).assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.currency_balance_label)).assertIsDisplayed()
    }

    @Test
    fun systemBackFromCurrencyReturnsToDashboard() {
        storeBalance(CurrencyCode.USD)
        card(R.string.currency_usd).performScrollTo().performClick()
        composeRule.onNodeWithText(string(R.string.currencies_title)).assertIsDisplayed()

        Espresso.pressBack()

        assertDashboard()
        card(R.string.currency_usd).assertExists()
    }

    private fun assertDashboard() {
        // The savings card is read out as one description that starts with its title.
        composeRule.onNode(hasContentDescription(string(R.string.dashboard_total_title), substring = true)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.navigate_back)).assertDoesNotExist()
    }

    /** A dashboard row is read out as one description that starts with the asset's name. */
    private fun card(@StringRes name: Int): SemanticsNodeInteraction {
        val matcher = cardMatcher(name)
        awaitNode(matcher)
        return composeRule.onNode(matcher)
    }

    // Starts with the name, so the row's Retry button ("Retry Gold") is not taken for the row.
    private fun cardMatcher(@StringRes name: Int): SemanticsMatcher {
        val prefix = string(name) + ","
        return SemanticsMatcher("row of ${string(name)}") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(prefix) }
        } and hasClickAction()
    }

    // Purchases reach the screen from Room through background dispatchers that waitForIdle does not track.
    private fun awaitNode(matcher: SemanticsMatcher) {
        composeRule.waitUntil(TIMEOUT_MILLIS) { composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun store(metal: MetalType) = runBlocking {
        purchases.addPurchase(
            Purchase(metal = metal, weightGrams = BigDecimal("10"), pricePerGram = BigDecimal("5"), date = LocalDate.now()),
        )
    }

    private fun storeBalance(currency: CurrencyCode) = runBlocking {
        balances.saveBalance(currency, BigDecimal("100"))
    }

    private fun string(@StringRes id: Int) = composeRule.activity.getString(id)

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
