package edu.androidsec.notes.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import edu.androidsec.notes.security.EncryptedField
import edu.androidsec.notes.security.KeystoreFieldCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Миграция 3→4: обычная заметка не меняется, секретная шифруется, открытые поля очищаются,
 * id/даты/признак сохраняются. Запуск: `./gradlew :notes:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class NotesMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        NotesDatabase::class.java,
    )

    private val cipher = KeystoreFieldCipher()

    @Test
    fun migrationEncryptsSecretNotesAndKeepsPlainOnes() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL(
                "INSERT INTO notes (id, title, body, photo_path, updated_at, tags, is_secret) " +
                    "VALUES (1, 'plain title', 'plain body', NULL, 111, 'work', 0)",
            )
            execSQL(
                "INSERT INTO notes (id, title, body, photo_path, updated_at, tags, is_secret) " +
                    "VALUES (2, 'secret title', 'secret body', NULL, 222, 'home', 1)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            4,
            true,
            NotesDatabase.migration3To4(cipher),
        )

        db.query(
            "SELECT id, title, body, tags, is_secret, title_enc, title_iv, body_enc, body_iv, " +
                "tags_enc, tags_iv, updated_at FROM notes ORDER BY id",
        ).use { cursor ->
            // Обычная заметка: всё как было, шифрованных полей нет.
            assertTrue(cursor.moveToNext())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("plain title", cursor.getString(1))
            assertEquals("plain body", cursor.getString(2))
            assertEquals("work", cursor.getString(3))
            assertEquals(0, cursor.getInt(4))
            assertNull(cursor.getString(5))
            assertNull(cursor.getString(7))
            assertNull(cursor.getString(9))
            assertEquals(111L, cursor.getLong(11))

            // Секретная: открытые поля пусты, из шифрованных читается исходный текст.
            assertTrue(cursor.moveToNext())
            assertEquals(2L, cursor.getLong(0))
            assertEquals("", cursor.getString(1))
            assertEquals("", cursor.getString(2))
            assertEquals("", cursor.getString(3))
            assertEquals(1, cursor.getInt(4))
            assertEquals("secret title", decrypt(cursor.getString(5), cursor.getString(6)))
            assertEquals("secret body", decrypt(cursor.getString(7), cursor.getString(8)))
            assertEquals("home", decrypt(cursor.getString(9), cursor.getString(10)))
            assertEquals(222L, cursor.getLong(11))
        }
        db.close()
    }

    private fun decrypt(cipherText: String?, iv: String?): String =
        cipher.decrypt(EncryptedField(requireNotNull(cipherText), requireNotNull(iv)))

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
