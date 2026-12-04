package edu.androidsec.notes.deeplink

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/** Что пришло во входящем интенте Activity. */
sealed interface IncomingNote {
    /** Открыть заметку с корректным id (существует ли она, проверит экран заметки). */
    data class Open(val id: Long) : IncomingNote

    /** Ссылка на заметку есть, но параметр некорректен: показать сообщение, ничего не открывать. */
    data object Invalid : IncomingNote

    /** Обычный запуск без ссылки. */
    data object None : IncomingNote
}

/**
 * TODO(ipc-3): deep link `notes://note/<id>`.
 *
 * Лекция 6, блок «Deep links и App Links»; проверяется шагом 4 чек-листа.
 *
 * 1. В манифесте добавьте `MainActivity` intent-filter с действием VIEW, категориями DEFAULT и
 *    BROWSABLE и данными `scheme="notes"`, `host="note"`.
 * 2. Реализуйте [parse]: данные интента — недоверенный ввод. Принимайте только схему `notes`,
 *    хост `note` и ровно один сегмент пути, который разбирается в положительное Long.
 *    Всё остальное — [IncomingNote.Invalid]: приложение показывает сообщение и не падает
 *    (обработка [IncomingNote] в `NotesNavHost` уже есть).
 * 3. Несуществующий id (`notes://note/999999`) не должен ронять экран заметки и не должен
 *    открывать пустой редактор: см. TODO(ipc-3) в `NoteViewModel`.
 *
 * Проверка: `adb shell am start -a android.intent.action.VIEW -d notes://note/1`,
 * затем то же с `999999`, `abc` и пустым id; в logcat не должно быть `FATAL EXCEPTION`.
 *
 * Дополнительно поддерживается App Link `https://jeywoods.github.io/note/<id>`; домен
 * проверяется системой по `assetlinks.json`, а параметр — тем же кодом ниже.
 */
object NoteDeepLink {
    const val SCHEME = "notes"
    const val HOST = "note"

    /** Домен App Link: должен совпадать с `android:host` и с `assetlinks.json`. */
    const val WEB_HOST = "jeywoods.github.io"
    private const val WEB_PATH = "note"

    /** Ссылка на заметку в фиксированном формате `notes://note/<id>`. */
    fun uriFor(noteId: Long): Uri = "$SCHEME://$HOST/$noteId".toUri()

    fun parse(intent: Intent?): IncomingNote {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return IncomingNote.None
        val data = intent.data ?: return IncomingNote.None

        val scheme = data.scheme?.lowercase() ?: return IncomingNote.None
        val host = data.host?.lowercase() ?: return IncomingNote.None

        val idPart = when {
            // Кастомная схема: notes://note/<id> — ровно один сегмент пути.
            scheme == SCHEME && host == HOST -> {
                val segments = data.pathSegments
                if (segments.size != 1) return IncomingNote.Invalid
                segments[0]
            }
            // App Link: https://jeywoods.github.io/note/<id> — сегменты note и id.
            scheme == "https" && host == WEB_HOST -> {
                val segments = data.pathSegments
                // Это обычная страница сайта, а не ссылка на заметку.
                if (segments.firstOrNull() != WEB_PATH) return IncomingNote.None
                if (segments.size != 2) return IncomingNote.Invalid
                segments[1]
            }
            // Чужая ссылка (другая схема/хост) — обычный запуск.
            else -> return IncomingNote.None
        }

        // Положительный Long. Всё остальное — недоверенный ввод.
        val id = idPart.toLongOrNull()
        return if (id != null && id > 0L) IncomingNote.Open(id) else IncomingNote.Invalid
    }
}
