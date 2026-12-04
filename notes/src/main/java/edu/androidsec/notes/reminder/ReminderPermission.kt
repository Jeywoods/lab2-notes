package edu.androidsec.notes.reminder

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import edu.androidsec.notes.R

/**
 * TODO(ipc-2): разрешение на уведомления.
 *
 * Лекция 5, блок «Runtime-разрешения: rationale, отказ, повторный отказ»;
 * проверяется шагом 3 чек-листа.
 *
 * Возвращает лямбду «запросить разрешение и, если оно есть, выполнить [onGranted]».
 * Разрешение запрашивается только по нажатию кнопки «Напомнить», а не при старте.
 */
@Composable
fun rememberNotificationPermission(onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = context.findActivity()

    var showRationale by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var hasRequested by rememberSaveable { mutableStateOf(false) }

    val permission = Manifest.permission.POST_NOTIFICATIONS

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onGranted()
        } else if (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            // Первый отказ: система ещё разрешит спросить — просто сообщаем, что приложение работает.
            Toast.makeText(context, R.string.permission_denied_toast, Toast.LENGTH_LONG).show()
        } else {
            // Повторный отказ («больше не спрашивать»): системный диалог больше не покажется.
            showSettings = true
        }
    }

    val launchRequest = {
        hasRequested = true
        launcher.launch(permission)
    }

    val request: () -> Unit = {
        when {
            // До Android 13 разрешения POST_NOTIFICATIONS не существует.
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> onGranted()

            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED ->
                onGranted()

            // Уже спрашивали и система больше не показывает диалог — только настройки.
            hasRequested && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) ->
                showSettings = true

            // Отказ был раньше: сначала объясняем, зачем разрешение.
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) ->
                showRationale = true

            else -> launchRequest()
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(stringResource(R.string.permission_rationale_title)) },
            text = { Text(stringResource(R.string.permission_rationale_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    launchRequest()
                }) { Text(stringResource(R.string.permission_rationale_continue)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRationale = false
                    Toast.makeText(context, R.string.permission_denied_toast, Toast.LENGTH_LONG).show()
                }) { Text(stringResource(R.string.permission_rationale_cancel)) }
            },
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text(stringResource(R.string.permission_settings_title)) },
            text = { Text(stringResource(R.string.permission_settings_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showSettings = false
                    context.openNotificationSettings()
                }) { Text(stringResource(R.string.permission_settings_open)) }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text(stringResource(R.string.permission_settings_cancel))
                }
            },
        )
    }

    return request
}

/** Есть ли у приложения право показывать уведомления (до API 33 — всегда). */
fun Context.hasNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    startActivity(intent)
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
