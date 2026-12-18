package edu.androidsec.notes.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import edu.androidsec.notes.domain.NoteTitle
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
            "WHERE title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\' " +
            "ORDER BY title",
    )
    fun searchByTitle(pattern: String): Flow<List<NoteEntity>>

    /** Ищет по заголовку и тексту, сортирует по времени изменения: новые сверху. */
    @Query(
        "SELECT * FROM notes " +
            "WHERE title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\' " +
            "ORDER BY updated_at DESC",
    )
    fun searchByUpdatedDesc(pattern: String): Flow<List<NoteEntity>>

    /** Ищет по заголовку и тексту, сортирует по времени изменения: старые сверху. */
    @Query(
        "SELECT * FROM notes " +
            "WHERE title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\' " +
            "ORDER BY updated_at ASC",
    )
    fun searchByUpdatedAsc(pattern: String): Flow<List<NoteEntity>>

    /** Синхронно отдаёт id и заголовки всех заметок для ContentProvider (вызывается в binder-потоке, не в главном). */
    @Query("SELECT id, title FROM notes ORDER BY id")
    fun titlesBlocking(): List<NoteTitle>
}
