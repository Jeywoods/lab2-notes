package edu.androidsec.notes.data.db

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    // Поиск: pattern уже экранирован (likePattern), поэтому ESCAPE '\' ищет %, _ и \ буквально.
    // Каждой сортировке — свой запрос: имя колонки в SQL не подставляется из строки.

    @Query(
        "SELECT * FROM notes " +
            "WHERE (title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\') " +
            "AND is_secret = 0 " +
            "ORDER BY title",
    )
    fun searchByTitle(pattern: String): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes " +
            "WHERE (title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\') " +
            "AND is_secret = 0 " +
            "ORDER BY updated_at DESC",
    )
    fun searchByUpdatedDesc(pattern: String): Flow<List<NoteEntity>>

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
