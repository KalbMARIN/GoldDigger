package com.practicum.golddigger.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.presentation.format.NumberFormats
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

@HiltAndroidTest
class PortfolioScreenTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var purchases: PurchaseRepository

    private val formats = NumberFormats(Locale.getDefault())

    @Before
    fun setUp() {
        hiltRule.inject()
        // The test database starts empty, so the dashboard offers the first purchase, which opens Gold.
        val addFirst = hasText(string(R.string.dashboard_add_first_purchase))
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(addFirst).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNode(addFirst).performClick()
    }

    @Test
    fun addedPurchaseAppearsInListAndSummary() {
        composeRule.onNodeWithText(string(R.string.add_purchase)).performClick()
        composeRule.onNodeWithText(string(R.string.weight_placeholder)).performTextInput("2")
        composeRule.onNodeWithText(string(R.string.price_per_gram_placeholder)).performTextInput("300")
        composeRule.onNodeWithText(string(R.string.save)).performClick()

        composeRule.onNodeWithText(weight("2")).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(formats.money(BigDecimal("600"))).assertIsDisplayed()
    }

    @Test
    fun keyboardEnterMovesToPriceAndSaves() {
        composeRule.onNodeWithText(string(R.string.add_purchase)).performClick()
        composeRule.onNodeWithText(string(R.string.weight_placeholder)).performTextInput("7")
        composeRule.onNodeWithText(string(R.string.weight_placeholder)).performImeAction()
        composeRule.onNodeWithText(string(R.string.price_per_gram_placeholder)).assertIsFocused()
        composeRule.onNodeWithText(string(R.string.price_per_gram_placeholder)).performTextInput("100")

        composeRule.onNodeWithText(string(R.string.price_per_gram_placeholder)).performImeAction()

        composeRule.onNodeWithText(weight("7")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun keyboardEnterSavesBuybackRate() {
        composeRule.onNodeWithText(string(R.string.bank_buyback_rate)).performClick()
        composeRule.onNodeWithText(string(R.string.buyback_rate_placeholder)).performTextInput("123")

        composeRule.onNodeWithText(string(R.string.buyback_rate_placeholder)).performImeAction()

        composeRule.onNodeWithText(string(R.string.buyback_rate_today)).assertDoesNotExist()
    }

    @Test
    fun backupMenuOffersExportAndImport() {
        composeRule.onNodeWithContentDescription(string(R.string.backup_menu)).performClick()

        composeRule.onNodeWithText(string(R.string.backup_export)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.backup_import)).assertIsDisplayed()
    }

    @Test
    fun swipedPurchaseComesBackOnUndo() {
        store(weight = "3")
        composeRule.onNodeWithText(weight("3")).performScrollTo().performTouchInput { swipeLeft() }

        composeRule.waitUntilDoesNotExist(hasText(weight("3")))
        composeRule.onNodeWithText(string(R.string.undo)).performClick()

        composeRule.waitUntilExactlyOneExists(hasText(weight("3")))
        composeRule.mainClock.advanceTimeBy(UNDO_SETTLE_MILLIS)
        composeRule.onNodeWithText(weight("3")).assertIsDisplayed()
        assertEquals(1, runBlocking { purchases.observePurchases().first() }.size)
    }

    @Test
    fun undoStillWorksAfterSwitchingMetal() {
        store(weight = "5")
        composeRule.onNodeWithText(weight("5")).performScrollTo().performTouchInput { swipeLeft() }
        composeRule.waitUntilDoesNotExist(hasText(weight("5")))

        composeRule.onNodeWithText(string(R.string.metal_silver)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.undo)).performClick()
        composeRule.onNodeWithText(string(R.string.metal_gold)).performClick()

        composeRule.waitUntilExactlyOneExists(hasText(weight("5")))
    }

    @Test
    fun bankRateRowOpensBuybackSheet() {
        composeRule.onNodeWithText(string(R.string.bank_buyback_rate)).performClick()

        composeRule.onNodeWithText(string(R.string.buyback_rate_today)).assertIsDisplayed()
    }

    @Test
    fun metalSwitchShowsPurchasesOfThatMetal() {
        store(weight = "4")
        composeRule.waitUntilExactlyOneExists(hasText(weight("4")))

        composeRule.onNodeWithText(string(R.string.metal_silver)).performClick()
        composeRule.onNodeWithText(string(R.string.metal_silver)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.empty_vault_title)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(weight("4")).assertDoesNotExist()

        composeRule.onNodeWithText(string(R.string.metal_gold)).performClick()
        composeRule.waitUntilExactlyOneExists(hasText(weight("4")))
    }

    private fun store(weight: String) = runBlocking {
        purchases.addPurchase(
            Purchase(
                metal = MetalType.GOLD,
                weightGrams = BigDecimal(weight),
                pricePerGram = BigDecimal("250"),
                date = LocalDate.now().minusDays(3),
            ),
        )
    }

    private companion object {
        const val UNDO_SETTLE_MILLIS = 3000L
    }

    private fun weight(value: String) = composeRule.activity.getString(R.string.weight_grams, value)

    private fun string(@StringRes id: Int) = composeRule.activity.getString(id)
}
