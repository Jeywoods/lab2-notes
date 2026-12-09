package edu.androidsec.notes.di

import android.content.Context
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.data.RoomNotesRepository
import edu.androidsec.notes.data.db.NotesDatabase
import edu.androidsec.notes.data.settings.SecretTemplateStore
import edu.androidsec.notes.photo.PhotoStore
import edu.androidsec.notes.reminder.ReminderScheduler
import edu.androidsec.notes.security.FieldCipher
import edu.androidsec.notes.security.KeystoreFieldCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Ручной DI-контейнер: один экземпляр на процесс, живёт в [edu.androidsec.notes.NotesApp].
 * Сторонние DI-библиотеки в лабораторной не используются, чтобы все зависимости были читаемы.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val fieldCipher: FieldCipher by lazy { KeystoreFieldCipher() }

    val database: NotesDatabase by lazy { NotesDatabase.create(appContext, fieldCipher) }

    val notesRepository: NotesRepository by lazy { RoomNotesRepository(database.noteDao(), fieldCipher) }

    val secretTemplateStore: SecretTemplateStore by lazy { SecretTemplateStore(appContext, fieldCipher) }

    val photoStore: PhotoStore by lazy { PhotoStore(appContext) }

    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext, appScope) }
}
