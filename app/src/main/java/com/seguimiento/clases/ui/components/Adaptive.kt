package com.seguimiento.clases.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Desde aquí las filas pensadas para la letra normal dejan de caber y se reorganizan. */
private const val LARGE_FONT_SCALE = 1.3f

/** Ancho desde el que caben dos paneles: el Fold abierto, en vertical o en horizontal, y las tablets. */
private const val TWO_PANES_MIN_WIDTH_DP = 680
private const val TWO_PANES_MIN_WIDTH_LARGE_FONT_DP = 1000

@Composable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE

@Composable
fun canShowTwoPanes(): Boolean {
    val minWidth = if (isLargeFont()) TWO_PANES_MIN_WIDTH_LARGE_FONT_DP else TWO_PANES_MIN_WIDTH_DP
    return LocalConfiguration.current.screenWidthDp >= minWidth
}

/**
 * Limita el tamaño de letra dentro de [content]. Solo para textos cortos en huecos de tamaño fijo
 * (barra de navegación, rueda de la hora), que con la letra al máximo salían cortados.
 */
@Composable
fun LimitedFontScale(max: Float = LARGE_FONT_SCALE, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
    } else {
        CompositionLocalProvider(LocalDensity provides Density(density.density, max), content = content)
    }
}
