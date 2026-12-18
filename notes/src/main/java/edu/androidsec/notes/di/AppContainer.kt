package edu.androidsec.notes.di

import android.content.Context
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.data.RoomNotesRepository
import edu.androidsec.notes.data.db.NotesDatabase
import edu.androidsec.notes.deletion.DeleteNoteScheduler
import edu.androidsec.notes.photo.PhotoStore
import edu.androidsec.notes.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: NotesDatabase by lazy { NotesDatabase.create(appContext) }

    val notesRepository: NotesRepository by lazy { RoomNotesRepository(database.noteDao()) }

    val photoStore: PhotoStore by lazy { PhotoStore(appContext) }

    val deleteNoteScheduler: DeleteNoteScheduler by lazy { DeleteNoteScheduler(appContext, appScope) }

    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext, appScope) }
}
