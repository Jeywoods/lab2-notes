package edu.androidsec.notes.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import edu.androidsec.notes.data.db.NoteDao
import edu.androidsec.notes.data.db.NoteEntity
import edu.androidsec.notes.data.db.NotesDatabase
import edu.androidsec.notes.domain.likePattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Тесты Room-запросов поиска: % _ и \ ищутся буквально, сортировки дают фиксированный порядок.
 * Запуск: `./gradlew :notes:connectedDebugAndroidTest` (нужен эмулятор или устройство).
 */
class NoteSearchTest {

    private lateinit var db: NotesDatabase
    private lateinit var dao: NoteDao

    @BeforeEach
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java).build()
        dao = db.noteDao()
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    @DisplayName("% в запросе ищется буквально, а не как шаблон LIKE")
    @Test
    fun percentIsMatchedLiterally() = runBlocking {
        insert("50% off", updatedAt = 1)
        insert("50 off", updatedAt = 2)

        assertEquals(listOf("50% off"), titles(dao.searchByUpdatedDesc(likePattern("50%"))))
    }

    @DisplayName("_ в запросе ищется буквально, а не как любой один символ")
    @Test
    fun underscoreIsMatchedLiterally() = runBlocking {
        insert("a_b", updatedAt = 1)
        insert("acb", updatedAt = 2)

        assertEquals(listOf("a_b"), titles(dao.searchByUpdatedDesc(likePattern("a_b"))))
    }

    @DisplayName("\\ в запросе ищется буквально и не ломает ESCAPE")
    @Test
    fun backslashIsMatchedLiterally() = runBlocking {
        insert("back\\slash", updatedAt = 1)
        insert("backslash", updatedAt = 2)

        assertEquals(listOf("back\\slash"), titles(dao.searchByUpdatedDesc(likePattern("\\"))))
    }

    @DisplayName("Поиск проверяет и заголовок, и текст заметки")
    @Test
    fun bodyIsSearchedAsWellAsTitle() = runBlocking {
        insert("title one", body = "needle", updatedAt = 1)
        insert("needle title", body = "hay", updatedAt = 2)
        insert("other", body = "hay", updatedAt = 3)

        assertEquals(
            setOf("title one", "needle title"),
            titles(dao.searchByUpdatedDesc(likePattern("needle"))).toSet(),
        )
    }

    @DisplayName("Сортировка по заголовку идёт по алфавиту")
    @Test
    fun sortByTitleOrdersAlphabetically() = runBlocking {
        insert("beta", updatedAt = 2)
        insert("alpha", updatedAt = 1)
        insert("gamma", updatedAt = 3)

        assertEquals(listOf("alpha", "beta", "gamma"), titles(dao.searchByTitle(likePattern("a"))))
    }

    @DisplayName("Сортировка по дате изменения: новые сверху")
    @Test
    fun sortByUpdatedAtDescendingPutsNewestFirst() = runBlocking {
        insert("old", updatedAt = 1)
        insert("new", updatedAt = 3)
        insert("mid", updatedAt = 2)

        assertEquals(listOf("new", "mid", "old"), titles(dao.searchByUpdatedDesc(likePattern(""))))
    }

    @DisplayName("Сортировка по дате изменения: старые сверху")
    @Test
    fun sortByUpdatedAtAscendingPutsOldestFirst() = runBlocking {
        insert("old", updatedAt = 1)
        insert("new", updatedAt = 3)
        insert("mid", updatedAt = 2)

        assertEquals(listOf("old", "mid", "new"), titles(dao.searchByUpdatedAsc(likePattern(""))))
    }

    private suspend fun insert(title: String, body: String = "", updatedAt: Long) {
        dao.upsert(
            NoteEntity(
                title = title,
                body = body,
                photoPath = null,
                updatedAt = updatedAt,
                tags = "",
                isSecret = false,
            ),
        )
    }

    private suspend fun titles(flow: Flow<List<NoteEntity>>): List<String> =
        flow.first().map { it.title }
}
