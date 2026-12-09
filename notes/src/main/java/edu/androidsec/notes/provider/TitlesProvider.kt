package edu.androidsec.notes.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.provider.BaseColumns
import android.util.Log
import edu.androidsec.notes.appContainer
import edu.androidsec.notes.data.db.ProviderTitle
import edu.androidsec.notes.security.EncryptedField
import edu.androidsec.notes.security.FieldCipher

/**
 * TODO(ipc-6): провайдер заголовков «для своих».
 *
 * Лекция 6, блоки «ContentProvider: exported, read/write permissions» и «Кто вызывает:
 * Binder.getCallingUid»; лекция 5, блок «Custom permissions и signature»; проверяется шагом 7
 * чек-листа.
 *
 * - `<permission>` с именем [PERMISSION] и `protectionLevel="signature"`: разрешение получают
 *   только приложения с той же подписью, что и «Заметки».
 * - Провайдер экспортирован (иначе клиент его не увидит) и защищён этим разрешением целиком
 *   (`android:permission`), а не только `readPermission` — иначе запись осталась бы открытой.
 * - Только путь `/notes`, только колонки `_id` и `title`, данные из Room.
 * - Провайдер только для чтения: insert/update/delete отвергаются.
 */
class TitlesProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        if (matcher.match(uri) != NOTES) throw IllegalArgumentException("Unknown URI: $uri")

        // Кто спрашивает — полезно видеть на защите и в logcat.
        Log.i(TAG, "query from uid=${Binder.getCallingUid()} package=${callingPackage ?: "unknown"}")

        val context = context ?: return null
        val columns = projection ?: arrayOf(BaseColumns._ID, COLUMN_TITLE)
        val cursor = MatrixCursor(columns)
        val cipher = context.appContainer.fieldCipher
        context.appContainer.database.noteDao().titlesBlocking().forEach { note ->
            val title = if (note.isSecret) decryptTitle(cipher, note) else note.title
            val values: List<Any?> = columns.map { column ->
                when (column) {
                    BaseColumns._ID, "id" -> note.id
                    COLUMN_TITLE -> title
                    else -> null
                }
            }
            cursor.addRow(values.toTypedArray())
        }
        return cursor
    }

    /** Провайдер закрыт signature-разрешением, поэтому расшифровывает заголовок сам. */
    private fun decryptTitle(cipher: FieldCipher, note: ProviderTitle): String {
        val enc = note.titleEnc ?: return ""
        val iv = note.titleIv ?: return ""
        return runCatching { cipher.decrypt(EncryptedField(enc, iv)) }
            .getOrElse {
                Log.e(TAG, "Cannot decrypt title of note ${note.id}", it)
                ""
            }
    }

    override fun getType(uri: Uri): String? =
        if (matcher.match(uri) == NOTES) "vnd.android.cursor.dir/vnd.$AUTHORITY.$PATH_NOTES" else null

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("TitlesProvider is read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("TitlesProvider is read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("TitlesProvider is read-only")

    companion object {
        const val TAG = "TitlesProvider"
        const val AUTHORITY = "edu.androidsec.notes.provider"
        const val PERMISSION = "edu.androidsec.notes.permission.READ_NOTES"
        const val PATH_NOTES = "notes"
        const val COLUMN_TITLE = "title"

        private const val NOTES = 1
        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, PATH_NOTES, NOTES)
        }
    }
}
