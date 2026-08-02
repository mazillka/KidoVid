package com.kidovid.offlinevideoplayer.presentation.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ValueStepperTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stepperDisplaysLabelAndChangesWithinRange() {
        var changedTo: Int? = null
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                ValueStepper(
                    value = 2,
                    onValueChange = { changedTo = it },
                    range = 1..3,
                    unit = "x"
                )
            }
        }

        composeRule.onNodeWithText("2x").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase").performClick()
        assertEquals(3, changedTo)

        composeRule.onNodeWithContentDescription("Decrease").performClick()
        assertEquals(1, changedTo)
    }

    @Test
    fun stepperDoesNotMovePastRangeBoundaries() {
        var changes = 0
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                ValueStepper(
                    value = 1,
                    onValueChange = { changes++ },
                    range = 1..3
                )
            }
        }

        composeRule.onNodeWithContentDescription("Decrease").performClick()

        assertEquals(0, changes)
    }
}
