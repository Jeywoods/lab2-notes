package edu.androidsec.notes.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.domain.NoteRules

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String,
    @ColumnInfo(name = "photo_path") val photoPath: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Теги через пробел: так они и вводятся в поле «Теги». */
    @ColumnInfo(name = "tags", defaultValue = "")
    val tags: String,
    /** Секретная заметка; старые заметки получают false. */
    @ColumnInfo(name = "is_secret", defaultValue = "0")
    val isSecret: Boolean,
)

fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    body = body,
    photoPath = photoPath,
    updatedAt = updatedAt,
    tags = NoteRules.parseTags(tags),
    isSecret = isSecret,
)

fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    body = body,
    photoPath = photoPath,
    updatedAt = updatedAt,
    tags = tags.joinToString(" "),
    isSecret = isSecret,
)
