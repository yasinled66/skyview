package com.arabaos.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arabaos.launcher.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sürüm notları ne kadar uzun olursa olsun "İndir ve güncelle" düğmesi ekranda kalmalı. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], qualifiers = "w1600dp-h1000dp-land-mdpi", application = android.app.Application::class)
class UpdateCardTest {
    @get:Rule val rule = createComposeRule()

    private fun notes(v: String) = javaClass.getResource("/notlar-$v.txt")!!.readText()

    /** 1280x720 tablette harita alanı yaklaşık 860x650 dp kalır; küçük ekranda daha da az. */
    private fun check(version: String, height: Int) {
        var clicked = 0
        rule.setContent {
            MaterialTheme {
                Box(Modifier.size(860.dp, height.dp).testTag("harita")) {
                    UpdateCard(Updater.State.Available(Updater.Info(67, version, "https://example.invalid/a.apk", notes(version))),
                        Modifier.align(Alignment.TopEnd).padding(16.dp), { clicked++ }, {})
                }
            }
        }
        val area = rule.onNodeWithTag("harita").getBoundsInRoot()
        val button = rule.onNodeWithText("İndir ve güncelle").assertIsDisplayed()
        val b = button.getBoundsInRoot()
        println("UpdateCard $version alan ${area.bottom} düğme ${b.top}-${b.bottom}")
        assertTrue("düğme ${b.top}-${b.bottom}, alan ${area.bottom}", b.bottom <= area.bottom && b.bottom - b.top >= 20.dp)
        button.performClick()
        assertEquals(1, clicked)
    }

    @Test fun notes56On1280x720() = check("0.9.56", 650)
    @Test fun notes57On1280x720() = check("0.9.57", 650)
    /** Araç → Teşhis sayfası kendisi kayar; kartın içindeki kaydırma orada çökmemeli */
    @Test fun worksInsideAScrollingPage() {
        rule.setContent {
            MaterialTheme {
                androidx.compose.foundation.layout.Column(Modifier.size(860.dp, 650.dp).verticalScroll(rememberScrollState())) {
                    UpdateCard(Updater.State.Available(Updater.Info(67, "0.9.57", "https://example.invalid/a.apk", notes("0.9.57"))), Modifier, {}, {})
                }
            }
        }
        rule.onNodeWithText("İndir ve güncelle").assertIsDisplayed()
    }

    @Test fun notes57OnShortScreen() = check("0.9.57", 420)
}
