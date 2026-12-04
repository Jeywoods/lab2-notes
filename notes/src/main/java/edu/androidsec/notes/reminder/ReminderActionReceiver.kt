package edu.androidsec.notes.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import edu.androidsec.notes.R
import edu.androidsec.notes.appContainer

/**
 * TODO(ipc-4): ресивер кнопки «Готово» в уведомлении.
 *
 * Лекция 6, блоки «PendingIntent и mutability» и «BroadcastReceiver: exported и явные интенты»;
 * проверяется шагами 2 и 5 чек-листа.
 *
 * Ресивер объявлен с `android:exported="false"`: снаружи его не вызвать, но PendingIntent
 * из уведомления работает — система отправляет интент от имени нашего приложения.
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Даже закрытый ресивер получает недоверенный интент: проверяем действие и extras.
        if (intent.action != ACTION_DONE) return
        val noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return

        Log.i(TAG, "DONE received for note $noteId")
        NotificationManagerCompat.from(context).cancel(noteId.toInt())
        context.appContainer.reminderScheduler.cancel(noteId)
        Toast.makeText(context, R.string.reminder_done_toast, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val TAG = "ReminderActionReceiver"
        const val ACTION_DONE = "edu.androidsec.notes.action.DONE"
        const val EXTRA_NOTE_ID = "edu.androidsec.notes.extra.NOTE_ID"
    }
}
