package edu.androidsec.notes.ui.note

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.androidsec.notes.R
import edu.androidsec.notes.appContainer
import edu.androidsec.notes.domain.NoteRules
import edu.androidsec.notes.photo.PhotoStore
import edu.androidsec.notes.photo.rememberPhotoPicker
import edu.androidsec.notes.reminder.rememberNotificationPermission
import edu.androidsec.notes.share.CopyNote
import edu.androidsec.notes.share.ShareNote
import edu.androidsec.notes.ui.components.DeleteSnackbar

@Composable
fun NoteScreen(noteId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: NoteViewModel = viewModel(key = "note-$noteId") {
        NoteViewModel(
            noteId,
            container.notesRepository,
            container.photoStore,
            container.reminderScheduler,
            container.secretTemplateStore,
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingDelete by viewModel.pendingDelete.collectAsStateWithLifecycle()
    val bodyLabel = stringResource(R.string.note_field_body)

    // Секретную заметку нельзя ни заскриншотить, ни увидеть в списке недавних;
    // у обычных заметок флаг снимается.
    val activity = context.findActivity()
    DisposableEffect(state.isSecret) {
        val window = activity?.window
        if (state.isSecret) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    // Поля ввода держим в TextFieldState: он переживает пересоздание Activity.
    val titleState = rememberTextFieldState()
    val bodyState = rememberTextFieldState()
    val tagsState = rememberTextFieldState()
    var seeded by rememberSaveable { mutableStateOf(false) }

    // Загруженные значения кладём в поля один раз, иначе рекомпозиция затрёт набранный текст.
    LaunchedEffect(state.isLoading) {
        if (!state.isLoading && !state.notFound && !seeded) {
            titleState.setTextAndPlaceCursorAtEnd(state.title)
            bodyState.setTextAndPlaceCursorAtEnd(state.body)
            tagsState.setTextAndPlaceCursorAtEnd(state.tags)
            seeded = true
        }
    }

    // Новая заметка стала секретной, а текст пустой — подставляем личный шаблон из настроек.
    val secretTemplate by viewModel.secretTemplate.collectAsStateWithLifecycle()
    LaunchedEffect(state.isNew, state.isSecret, secretTemplate) {
        if (state.isNew && state.isSecret && bodyState.text.isEmpty() && secretTemplate.isNotBlank()) {
            bodyState.setTextAndPlaceCursorAtEnd(secretTemplate)
        }
    }

    // Системные диалоги (разрешение, выбор фото) живут в UI; результат уходит во ViewModel.
    val requestNotificationPermission = rememberNotificationPermission(
        onGranted = { viewModel.scheduleReminder(titleState.text.toString()) },
    )
    val pickPhoto = rememberPhotoPicker(onPicked = viewModel::onPhotoPicked)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NoteEvent.Message -> Toast.makeText(context, event.resId, Toast.LENGTH_SHORT).show()
                NoteEvent.Close -> onBack()
            }
        }
    }

    NoteContent(
        state = state,
        titleState = titleState,
        bodyState = bodyState,
        tagsState = tagsState,
        pendingDelete = pendingDelete,
        onUndoDelete = viewModel::undoDelete,
        onSecretChange = viewModel::onSecretChange,
        onCopyText = {
            CopyNote.copySensitive(
                context,
                bodyState.text.toString(),
                bodyLabel,
            )
            Toast.makeText(context, R.string.note_copied, Toast.LENGTH_SHORT).show()
        },
        photoStore = container.photoStore,
        onBack = onBack,
        onDelete = viewModel::delete,
        onAttachPhoto = pickPhoto,
        onRemovePhoto = viewModel::removePhoto,
        onSave = { viewModel.save(titleState.text.toString(), bodyState.text.toString(), tagsState.text.toString()) },
        onRemind = requestNotificationPermission,
        onShare = {
            ShareNote.shareNoteAsFile(
                context,
                state.toNote(
                    titleState.text.toString(),
                    bodyState.text.toString(),
                    tagsState.text.toString(),
                ),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteContent(
    state: NoteUiState,
    titleState: TextFieldState,
    bodyState: TextFieldState,
    tagsState: TextFieldState,
    pendingDelete: Long?,
    onUndoDelete: () -> Unit,
    onSecretChange: (Boolean) -> Unit,
    onCopyText: () -> Unit,
    photoStore: PhotoStore,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onAttachPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onRemind: () -> Unit,
    onShare: () -> Unit,
) {
    // Изменение, нарушившее правило, отклоняется целиком — и об этом надо сказать под полем.
    var titleRejected by remember { mutableStateOf(false) }
    var bodyRejected by remember { mutableStateOf(false) }
    var tagsRejected by remember { mutableStateOf(false) }

    val titleInput = remember {
        InputTransformation {
            if (NoteRules.isValidTitle(asCharSequence())) {
                titleRejected = false
            } else {
                titleRejected = true
                revertAllChanges()
            }
        }
    }
    val bodyInput = remember {
        InputTransformation {
            if (NoteRules.isValidBody(asCharSequence())) {
                bodyRejected = false
            } else {
                bodyRejected = true
                revertAllChanges()
            }
        }
    }
    val tagsInput = remember {
        InputTransformation {
            if (NoteRules.isValidTags(asCharSequence())) {
                tagsRejected = false
            } else {
                tagsRejected = true
                revertAllChanges()
            }
        }
    }

    Scaffold(
        snackbarHost = { DeleteSnackbar(pendingId = pendingDelete, onUndo = onUndoDelete) },
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isNew) R.string.note_title_new else R.string.note_title_edit))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.note_back),
                        )
                    }
                },
                actions = {
                    if (!state.notFound) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.note_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.notFound -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(R.string.note_not_found),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.note_not_found_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        state = titleState,
                        label = { Text(stringResource(R.string.note_field_title)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        isError = titleRejected,
                        supportingText = if (titleRejected) {
                            { Text(stringResource(R.string.note_title_rejected)) }
                        } else {
                            null
                        },
                        inputTransformation = titleInput,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        state = bodyState,
                        label = { Text(stringResource(R.string.note_field_body)) },
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
                        isError = bodyRejected,
                        supportingText = if (bodyRejected) {
                            { Text(stringResource(R.string.note_body_rejected)) }
                        } else {
                            null
                        },
                        inputTransformation = bodyInput,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        state = tagsState,
                        label = { Text(stringResource(R.string.note_field_tags)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        isError = tagsRejected,
                        supportingText = if (tagsRejected) {
                            { Text(stringResource(R.string.note_tags_rejected)) }
                        } else {
                            null
                        },
                        inputTransformation = tagsInput,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    state.photoPath?.let { NotePhoto(path = it, photoStore = photoStore) }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.note_secret),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = state.isSecret, onCheckedChange = onSecretChange)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onAttachPhoto) { Text(stringResource(R.string.note_attach_photo)) }
                        if (state.photoPath != null) {
                            OutlinedButton(onClick = onRemovePhoto) { Text(stringResource(R.string.note_remove_photo)) }
                        }
                    }

                    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_save))
                    }
                    OutlinedButton(onClick = onRemind, enabled = !state.isNew, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_remind))
                    }
                    OutlinedButton(onClick = onShare, enabled = !state.isNew, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_share))
                    }
                    OutlinedButton(onClick = onCopyText, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_copy))
                    }
                    if (state.isNew) {
                        Text(stringResource(R.string.note_save_first), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotePhoto(path: String, photoStore: PhotoStore) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = path) {
        value = photoStore.loadPreview(path)
    }
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = stringResource(R.string.note_photo_description),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
