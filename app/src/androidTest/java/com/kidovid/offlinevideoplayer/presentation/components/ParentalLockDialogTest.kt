package com.kidovid.offlinevideoplayer.presentation.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ParentalLockDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun verifiedAdultUnlocksWithoutShowingChallenge() {
        var unlocked = 0
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                ParentalLockDialog(
                    onDismiss = {},
                    onUnlocked = { unlocked++ },
                    isVerifiedAdult = true
                )
            }
        }

        composeRule.waitForIdle()

        assertEquals(1, unlocked)
    }

    @Test
    fun correctMathAnswerUnlocksTheDialog() {
        var unlocked = 0
        setDialog { unlocked++ }
        val equationNode = composeRule.onNode(hasText("×", substring = true)).fetchSemanticsNode()
        val equation = equationNode.config[SemanticsProperties.Text].joinToString("") { it.text }
        val numbers = Regex("\\d+").findAll(equation).map { it.value.toInt() }.toList()
        val answer = (numbers[0] * numbers[1]).toString()

        // Only the number pad buttons: the typed answer box shows the same digits as plain text.
        answer.forEach { composeRule.onNode(hasText(it.toString()) and hasClickAction()).performClick() }
        composeRule.onNodeWithText("OK").performClick()

        assertEquals(1, unlocked)
    }

    @Test
    fun threeWrongAnswersEnableLockoutAndDisableNumberPad() {
        setDialog {}

        repeat(3) {
            repeat(3) {
                composeRule.onNode(hasText("9") and hasClickAction()).performClick()
            }
            composeRule.onNodeWithText("OK").performClick()
        }

        composeRule.onNode(hasText("Too many wrong answers", substring = true)).assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsNotEnabled()
    }

    private fun setDialog(onUnlocked: () -> Unit) {
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                // A fresh lockout per test, so one test's wrong answers can't lock the next one out.
                ParentalLockDialog(onDismiss = {}, onUnlocked = onUnlocked, lockout = ParentalLockout())
            }
        }
    }
}
