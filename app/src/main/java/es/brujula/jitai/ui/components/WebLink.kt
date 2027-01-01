package es.brujula.jitai.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Abre la dirección en el navegador del teléfono: la app no tiene permiso de Internet. */
internal fun openInBrowser(context: Context, url: String) {
    // Sin navegador no hay dónde abrirla; la referencia sigue escrita en pantalla.
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
