package edu.androidsec.notes.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import android.util.Log
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.domain.NoteRules
import edu.androidsec.notes.security.EncryptedField
import edu.androidsec.notes.security.FieldCipher

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** У секретной заметки пустая строка: текст лежит в [titleEnc]. */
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
    @ColumnInfo(name = "title_enc") val titleEnc: String? = null,
    @ColumnInfo(name = "title_iv") val titleIv: String? = null,
    @ColumnInfo(name = "body_enc") val bodyEnc: String? = null,
    @ColumnInfo(name = "body_iv") val bodyIv: String? = null,
    @ColumnInfo(name = "tags_enc") val tagsEnc: String? = null,
    @ColumnInfo(name = "tags_iv") val tagsIv: String? = null,
)

fun NoteEntity.toDomain(cipher: FieldCipher): Note = Note(
    id = id,
    title = if (isSecret) decrypt(cipher, titleEnc, titleIv, id, "title") else title,
    body = if (isSecret) decrypt(cipher, bodyEnc, bodyIv, id, "body") else body,
    photoPath = photoPath,
    updatedAt = updatedAt,
    tags = NoteRules.parseTags(
        if (isSecret) decrypt(cipher, tagsEnc, tagsIv, id, "tags") else tags,
    ),
    isSecret = isSecret,
)

fun Note.toEntity(cipher: FieldCipher): NoteEntity {
    if (!isSecret) {
        return NoteEntity(
            id = id,
            title = title,
            body = body,
            photoPath = photoPath,
            updatedAt = updatedAt,
            tags = tags.joinToString(" "),
            isSecret = false,
        )
    }

    val titleField = cipher.encrypt(title)
    val bodyField = cipher.encrypt(body)
    val tagsField = cipher.encrypt(tags.joinToString(" "))
    return NoteEntity(
        id = id,
        title = "",
        body = "",
        photoPath = photoPath,
        updatedAt = updatedAt,
        tags = "",
        isSecret = true,
        titleEnc = titleField.cipherText,
        titleIv = titleField.iv,
        bodyEnc = bodyField.cipherText,
        bodyIv = bodyField.iv,
        tagsEnc = tagsField.cipherText,
        tagsIv = tagsField.iv,
    )
}

/** Ключ пропал (переустановка, сброс ключей): показываем пустое поле, ошибку — в лог. */
private fun decrypt(
    cipher: FieldCipher,
    cipherText: String?,
    iv: String?,
    noteId: Long,
    field: String,
): String {
    if (cipherText == null || iv == null) return ""
    return runCatching { cipher.decrypt(EncryptedField(cipherText, iv)) }
        .getOrElse {
            Log.e("NoteEntity", "Cannot decrypt $field of note $noteId", it)
            ""
        }
}
