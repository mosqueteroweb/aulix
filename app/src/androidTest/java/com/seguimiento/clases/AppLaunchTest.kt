package com.seguimiento.clases

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Abre la app y recorre las cuatro pestañas: detecta cierres al arrancar que los demás tests no ven. */
@RunWith(AndroidJUnit4::class)
class AppLaunchTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensAndShowsEveryTab() {
        listOf("Módulos", "Alarma", "Ajustes", "Hoy").forEach { tab ->
            val item = rule.onNode(hasText(tab) and hasClickAction())
            item.performClick()
            rule.waitForIdle()
            item.assertIsSelected()
        }
    }
}
