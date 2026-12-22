package com.hydropal.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "w411dp-h891dp")
class MainActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = rule.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)
    private fun tap(text: String) {
        waitFor(text)
        rule.onNodeWithText(text).performScrollToIfPossible().performClick()
    }
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToIfPossible() =
        apply { runCatching { performScrollTo() } }

    private fun hasClickLabel(label: String) = SemanticsMatcher("click label is $label") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == label
    }

    private fun answerUntilGoal() {
        tap("Get started")
        waitFor("What should I call you?")
        rule.onNodeWithText("Nickname").performTextInput("Sam")
        tap("Next")
        waitFor("Which units"); tap("Next")
        waitFor("How much do you weigh?")
        // The number itself must fit, not just exist.
        val field = rule.onNodeWithContentDescription("Weight in kg")
        field.assertWidthIsAtLeast(120.dp)
        field.performTextReplacement("54")
        tap("Next")
        waitFor("How old are you?"); tap("Next")
        waitFor("What is your sex?"); tap("Female"); tap("Next")
        waitFor("How active"); tap("Moderate"); tap("Next")
        waitFor("weather"); tap("Hot"); tap("Next")
        waitFor("When are you awake?"); tap("Next")
        waitFor("Your daily goal")
    }

    @Test
    fun `new user gets a goal, logs a drink and can undo it`() {
        answerUntilGoal()
        waitFor("2,200 ml")
        tap("Use this goal")
        tap("Not now")

        waitFor("2,200 ml to go")
        rule.onNodeWithText("9 cups left").assertDoesNotExist() // Read out as one label with its icons.
        rule.onNodeWithContentDescription("9 cups left").assertIsDisplayed()

        tap("Add 250 ml water")
        waitFor("1,950 ml to go")
        tap("Undo")
        waitFor("2,200 ml to go")

        tap("Add 250 ml water")
        waitFor("1,950 ml to go")
        tap("History")
        waitFor("250 ml, 1,950 ml to go")
        waitFor("What you drank")
        tap("Badges")
        waitFor("Reach your daily goal to start a streak.")
        rule.onNodeWithContentDescription("First drink. Earned").assertIsDisplayed()
    }

    @Test
    fun `leaving halfway keeps the answers`() {
        tap("Get started")
        waitFor("What should I call you?")
        rule.onNodeWithText("Nickname").performTextInput("Sam")
        tap("Next")
        waitFor("Which units")

        rule.activityRule.scenario.recreate()

        waitFor("Which units")
        rule.onNodeWithContentDescription("Back").performClick()
        waitFor("Sam")
    }

    private fun turnSideways() {
        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land")
        rule.activityRule.scenario.recreate()
    }

    @Test
    fun `turning the phone keeps the tab and what was being typed`() {
        answerUntilGoal()
        tap("Use this goal")
        tap("Not now")
        waitFor("2,200 ml to go")
        tap("Other")
        waitFor("What did you drink?")
        tap("Tea")
        waitFor("Add 250 ml tea")

        turnSideways()

        waitFor("Add 250 ml tea")
    }

    @Test
    fun `turning the phone keeps a drink that is being changed`() {
        answerUntilGoal()
        tap("Use this goal")
        tap("Not now")
        tap("Add 250 ml water")
        waitFor("1,950 ml to go")
        tap("History")
        rule.onNode(hasClickLabel("Change or delete")).performScrollToIfPossible().performClick()
        waitFor("Change this drink")

        turnSideways()

        waitFor("Change this drink")
    }

    @Test
    fun `under 14 cannot continue`() {
        tap("Get started")
        waitFor("What should I call you?"); tap("Next")
        waitFor("Which units"); tap("Next")
        waitFor("How much do you weigh?"); tap("Next")
        waitFor("How old are you?")
        rule.onNodeWithContentDescription("Age in years").performTextReplacement("13")

        waitFor("made for ages 14")
        rule.onNodeWithText("Next").assertIsNotEnabled()
    }
}
