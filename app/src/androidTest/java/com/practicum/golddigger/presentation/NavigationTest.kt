package com.practicum.golddigger.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import com.practicum.golddigger.R
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class NavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun metalRowOpensMetalsScreenOnThatMetal() {
        composeRule.onNodeWithText(string(R.string.metal_silver)).performClick()

        composeRule.onNodeWithText(string(R.string.metal_silver)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.metal_gold)).assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.add_purchase)).assertIsDisplayed()
    }

    @Test
    fun backFromMetalsReturnsToStartScreen() {
        composeRule.onNodeWithText(string(R.string.metal_platinum)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.navigate_back)).performClick()

        assertStartScreen()
    }

    @Test
    fun currencyRowOpensCurrencyScreenOnThatCurrency() {
        composeRule.onNodeWithText(string(R.string.currency_eur)).performClick()

        composeRule.onNodeWithText(string(R.string.currency_eur)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.currency_usd)).assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.currency_balance_label)).assertIsDisplayed()
    }

    @Test
    fun systemBackFromCurrencyReturnsToStartScreen() {
        composeRule.onNodeWithText(string(R.string.currency_usd)).performClick()
        composeRule.onNodeWithText(string(R.string.currencies_title)).assertIsDisplayed()

        Espresso.pressBack()

        assertStartScreen()
    }

    private fun assertStartScreen() {
        composeRule.onNodeWithText(string(R.string.metals_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.currency_usd)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.navigate_back)).assertDoesNotExist()
    }

    private fun string(@StringRes id: Int) = composeRule.activity.getString(id)
}
