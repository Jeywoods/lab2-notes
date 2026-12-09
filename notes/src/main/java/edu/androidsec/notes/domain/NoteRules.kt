package edu.androidsec.notes.domain

/**
 * Правила ввода заметки — один источник правды для экрана (InputTransformation)
 * и для репозитория (проверка перед записью в базу).
 */
object NoteRules {
    const val TITLE_MAX_LENGTH = 100
    const val BODY_MAX_LENGTH = 5000
    const val TAGS_MAX_COUNT = 5
    const val TAG_MAX_LENGTH = 20

    /** Тег: только a-z, 0-9 и дефис, 1–20 символов. */
    private val TAG = Regex("[a-z0-9-]{1,$TAG_MAX_LENGTH}")
    private val GAP = Regex("\\s+")

    fun isValidTitle(title: CharSequence): Boolean =
        title.length <= TITLE_MAX_LENGTH && !title.contains('\n')

    fun isValidBody(body: CharSequence): Boolean = body.length <= BODY_MAX_LENGTH

    /** Теги вводятся через пробел; пустая строка допустима — тегов нет. */
    fun isValidTags(raw: CharSequence): Boolean = isValidTags(parseTags(raw))

    fun isValidTags(tags: List<String>): Boolean =
        tags.size <= TAGS_MAX_COUNT && tags.all { TAG.matches(it) }

    fun parseTags(raw: CharSequence): List<String> = raw.split(GAP).filter { it.isNotEmpty() }

    fun violations(
        title: CharSequence,
        body: CharSequence,
        tags: List<String> = emptyList(),
    ): List<NoteRuleViolation> = buildList {
        if (title.length > TITLE_MAX_LENGTH) add(NoteRuleViolation.TITLE_TOO_LONG)
        if (title.contains('\n')) add(NoteRuleViolation.TITLE_MULTILINE)
        if (body.length > BODY_MAX_LENGTH) add(NoteRuleViolation.BODY_TOO_LONG)
        if (tags.size > TAGS_MAX_COUNT) add(NoteRuleViolation.TOO_MANY_TAGS)
        if (tags.any { !TAG.matches(it) }) add(NoteRuleViolation.INVALID_TAG)
    }
}

enum class NoteRuleViolation { TITLE_TOO_LONG, TITLE_MULTILINE, BODY_TOO_LONG, TOO_MANY_TAGS, INVALID_TAG }

/** Заметка не прошла правила ввода: репозиторий отказывается её сохранять. */
class InvalidNoteException(val violations: List<NoteRuleViolation>) :
    IllegalArgumentException("Note violates input rules: $violations")
