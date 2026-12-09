package edu.androidsec.notes.data.settings

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import edu.androidsec.notes.security.EncryptedField
import edu.androidsec.notes.security.FieldCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.templateDataStore by preferencesDataStore(name = "secret_template")

/**
 * Шаблон новой секретной заметки. В Preferences DataStore лежат только шифротекст и IV,
 * открытый текст существует только в памяти.
 */
class SecretTemplateStore(context: Context, private val cipher: FieldCipher) {

    private val dataStore = context.applicationContext.templateDataStore

    val template: Flow<String> = dataStore.data.map { prefs ->
        val cipherText = prefs[KEY_CIPHER_TEXT]
        val iv = prefs[KEY_IV]
        if (cipherText == null || iv == null) {
            ""
        } else {
            runCatching { cipher.decrypt(EncryptedField(cipherText, iv)) }
                .getOrElse {
                    Log.e(TAG, "Cannot decrypt template", it)
                    ""
                }
        }
    }

    suspend fun save(template: String) {
        if (template.isBlank()) {
            dataStore.edit {
                it.remove(KEY_CIPHER_TEXT)
                it.remove(KEY_IV)
            }
            return
        }

        val field = cipher.encrypt(template)
        dataStore.edit {
            it[KEY_CIPHER_TEXT] = field.cipherText
            it[KEY_IV] = field.iv
        }
    }

    private companion object {
        const val TAG = "SecretTemplateStore"
        val KEY_CIPHER_TEXT = stringPreferencesKey("template_enc")
        val KEY_IV = stringPreferencesKey("template_iv")
    }
}
