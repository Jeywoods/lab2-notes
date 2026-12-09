package edu.androidsec.notes.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import edu.androidsec.notes.security.FieldCipher
import edu.androidsec.notes.security.KeystoreFieldCipher
@Database(entities = [NoteEntity::class], version = 4, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        private const val NAME = "notes.db"

        /** Теги появились в ЛР3: старые заметки получают пустой список тегов. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Признак «секретная» добавлен в ЛР3; у старых заметок он false. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN is_secret INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * ЛР4: поля секретных заметок переезжают в шифрованные колонки. Миграция идёт
         * в транзакции Room: либо все секретные строки зашифрованы и очищены, либо ничего.
         */
        fun migration3To4(cipher: FieldCipher): Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN title_enc TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN title_iv TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN body_enc TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN body_iv TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN tags_enc TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN tags_iv TEXT")

                // Читаем всё до обновлений: менять таблицу под открытым курсором нельзя.
                val rows = mutableListOf<Array<String>>()
                db.query("SELECT id, title, body, tags FROM notes WHERE is_secret = 1").use { cursor ->
                    while (cursor.moveToNext()) {
                        rows += arrayOf(
                            cursor.getLong(0).toString(),
                            cursor.getString(1),
                            cursor.getString(2),
                            cursor.getString(3),
                        )
                    }
                }

                rows.forEach { (id, title, body, tags) ->
                    val titleField = cipher.encrypt(title)
                    val bodyField = cipher.encrypt(body)
                    val tagsField = cipher.encrypt(tags)
                    db.execSQL(
                        "UPDATE notes SET title = '', body = '', tags = '', " +
                            "title_enc = ?, title_iv = ?, body_enc = ?, body_iv = ?, " +
                            "tags_enc = ?, tags_iv = ? WHERE id = ?",
                        arrayOf(
                            titleField.cipherText,
                            titleField.iv,
                            bodyField.cipherText,
                            bodyField.iv,
                            tagsField.cipherText,
                            tagsField.iv,
                            id,
                        ),
                    )
                }
            }
        }

        fun create(context: Context, cipher: FieldCipher = KeystoreFieldCipher()): NotesDatabase =
            Room.databaseBuilder(context.applicationContext, NotesDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, migration3To4(cipher))
                .addCallback(SeedCallback)
                .build()
    }

    /**
     * Стартовые данные: три заметки с id 1, 2, 3, чтобы ссылке `notes://note/1`
     * было что открывать сразу после установки.
     */
    private object SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            db.execSQL(
                "INSERT INTO notes (id, title, body, photo_path, updated_at) VALUES " +
                    "(1, 'Подготовиться к защите ЛР2', " +
                    "'Проверить каждую точку входа через adb: am start, am broadcast, content query.', NULL, ${now - 2000}), " +
                    "(2, 'Прочитать лекцию 6', " +
                    "'Явные и неявные интенты, android:exported, PendingIntent и FLAG_IMMUTABLE.', NULL, ${now - 1000}), " +
                    "(3, 'Список покупок', " +
                    "'Молоко, хлеб, кофе.', NULL, $now)"
            )
        }
    }
}
