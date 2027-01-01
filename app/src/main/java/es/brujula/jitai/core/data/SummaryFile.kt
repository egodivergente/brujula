package es.brujula.jitai.core.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate

/**
 * El resumen en FHIR sale como archivo, que es lo que admite el panel de la consulta; pegado
 * en un mensaje no habría nada que añadir. En el teléfono solo queda el último, en la caché
 * privada de la app, y se borra con el resto de los datos.
 */
object SummaryFile {

    private const val FOLDER = "resumen"

    /** Guarda el archivo y prepara lo que se le pasa al menú de compartir. */
    fun shareIntent(context: Context, json: String, day: LocalDate): Intent {
        val file = write(folder(context), json, day)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.$FOLDER", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            // El permiso de lectura viaja con el ClipData: solo lo recibe la app elegida.
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun delete(context: Context) {
        folder(context).deleteRecursively()
    }

    internal fun write(folder: File, json: String, day: LocalDate): File {
        folder.deleteRecursively()
        folder.mkdirs()
        return File(folder, "resumen-brujula-$day.json").apply { writeText(json) }
    }

    private fun folder(context: Context) = File(context.cacheDir, FOLDER)
}
