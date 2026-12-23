package dev.slate

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class FirstLaunchTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun consentWithoutAddress(){
        rule.onNodeWithText("年龄确认与隐私政策").assertExists()
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
        rule.onNodeWithText("已满 18 岁并确认符合条件").assertIsEnabled()
    }
}
