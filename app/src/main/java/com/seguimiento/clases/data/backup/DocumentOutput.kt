package com.seguimiento.clases.data.backup

import android.content.ContentResolver
import android.net.Uri
import java.io.OutputStream

/**
 * Abre un documento para sustituir todo su contenido. El modo por defecto («w») no lo vacía desde
 * Android 10: al guardar encima de un archivo más largo quedaban restos del anterior al final.
 */
fun ContentResolver.openForOverwrite(uri: Uri): OutputStream? =
    try {
        openOutputStream(uri, "wt")
    } catch (_: Exception) {
        // Algún proveedor de documentos no admite «wt»
        openOutputStream(uri)
    }
