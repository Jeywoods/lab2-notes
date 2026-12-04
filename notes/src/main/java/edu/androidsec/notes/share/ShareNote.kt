package edu.androidsec.notes.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import edu.androidsec.notes.R
import edu.androidsec.notes.domain.Note
import java.io.File

/**
 * TODO(ipc-5): экспорт заметки файлом через FileProvider.
 *
 * Лекция 6, блок «ContentProvider: FileProvider и grantUriPermissions»; проверяется шагами 2 и 6
 * чек-листа.
 *
 * `file://`-ссылки другим приложениям не отдаются (FileUriExposedException с API 24), поэтому
 * файл отдаётся как `content://` через FileProvider, а получателю выдаётся временное право
 * чтения только этого URI.
 */
object ShareNote {
    const val AUTHORITY = "edu.androidsec.notes.files"

    fun shareNoteAsFile(context: Context, note: Note): File {
        val file = NoteExporter.export(context, note)
        val uri = FileProvider.getUriForFile(context, AUTHORITY, file)

        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(send, context.getString(R.string.share_chooser_title)).apply {
            // Право на чтение должно быть и у chooser: получатель — приложение из списка.
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        return file
    }
}
