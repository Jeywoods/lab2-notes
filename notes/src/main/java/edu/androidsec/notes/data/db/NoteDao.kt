package edu.androidsec.notes.data.db

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    /** Отдаёт все заметки потоком, сначала недавно изменённые. */
    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    /** Находит одну заметку по id или возвращает null, если её нет. */
    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): NoteEntity?

    /** Вставляет новую заметку или заменяет существующую с тем же id; возвращает rowid строки. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    /** Удаляет заметку по id; если её нет — ничего не происходит. */
    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    // Поиск: pattern уже экранирован (likePattern), поэтому ESCAPE '\' ищет %, _ и \ буквально.
    // Каждой сортировке — свой запрос: имя колонки в SQL не подставляется из строки.

    /** Ищет по заголовку и тексту, сортирует по заголовку. */
    @Query(
        "SELECT * FROM notes " +
            "WHERE (title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\') " +
            "AND is_secret = 0 " +
            "ORDER BY title",
    )
    fun searchByTitle(pattern: String): Flow<List<NoteEntity>>

    /** Ищет по заголовку и тексту, сортирует по времени изменения: новые сверху. */
    @Query(
        "SELECT * FROM notes " +
            "WHERE (title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\') " +
            "AND is_secret = 0 " +
            "ORDER BY updated_at DESC",
    )
    fun searchByUpdatedDesc(pattern: String): Flow<List<NoteEntity>>

    /** Ищет по заголовку и тексту, сортирует по времени изменения: старые сверху. */
    @Query(
        "SELECT * FROM notes " +
            "WHERE (title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\') " +
            "AND is_secret = 0 " +
            "ORDER BY updated_at ASC",
    )
    fun searchByUpdatedAsc(pattern: String): Flow<List<NoteEntity>>

    /**
     * Синхронный запрос заголовков: вызывается из `ContentProvider.query()`,
     * который работает в binder-потоке, а не в главном.
     */
    @Query("SELECT id, title, is_secret, title_enc, title_iv FROM notes ORDER BY id")
    fun titlesBlocking(): List<ProviderTitle>
}

/** Строка для провайдера: секретный заголовок лежит в [titleEnc], его расшифровывает провайдер. */
data class ProviderTitle(
    val id: Long,
    val title: String,
    @ColumnInfo(name = "is_secret") val isSecret: Boolean,
    @ColumnInfo(name = "title_enc") val titleEnc: String?,
    @ColumnInfo(name = "title_iv") val titleIv: String?,
)
