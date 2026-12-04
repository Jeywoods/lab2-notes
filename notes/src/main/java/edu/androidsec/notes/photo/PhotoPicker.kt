package edu.androidsec.notes.photo

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

/**
 * TODO(ipc-2): выбор фото без разрешений на медиафайлы.
 *
 * Лекция 5, блок «Scoped storage и Photo Picker (2020–2024)»; проверяется шагом 1 чек-листа
 * (в манифесте нет `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, `CAMERA`).
 *
 * Системный Photo Picker отдаёт `content://`-URI с временным правом на чтение только выбранного
 * файла, поэтому разрешения на всю галерею не нужны. Выбранный URI передаётся в [onPicked],
 * дальше его копирует [PhotoStore].
 */
@Composable
fun rememberPhotoPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPicked(uri)
    }
    return {
        launcher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
}
