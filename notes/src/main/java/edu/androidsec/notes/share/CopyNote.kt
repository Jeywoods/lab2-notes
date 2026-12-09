package edu.androidsec.notes.share

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle

/** Копирование текста заметки с пометкой «чувствительное» для системного буфера. */
object CopyNote {

    fun copySensitive(context: Context, text: String, label: String) {
        val clip = ClipData.newPlainText(label, text)
        // Android 13+ не показывает превью такого содержимого в панели буфера.
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }
}
