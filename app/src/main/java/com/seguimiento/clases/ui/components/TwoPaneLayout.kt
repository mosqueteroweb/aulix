package com.seguimiento.clases.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp

/** Contenido principal a la izquierda y [detail] a la derecha; sin [detail], solo el principal. */
@Composable
fun TwoPaneLayout(
    detail: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    main: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val detailWidth = (maxWidth / 2).coerceAtMost(480.dp)
        Row(modifier = Modifier.fillMaxSize()) {
            // Siempre en el mismo sitio del árbol: al plegar o desplegar se conserva lo que se escribe
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                main(Modifier.fillMaxSize())
            }
            if (detail != null) {
                VerticalDivider()
                detail(Modifier.width(detailWidth).fillMaxHeight())
            }
        }
    }
}
