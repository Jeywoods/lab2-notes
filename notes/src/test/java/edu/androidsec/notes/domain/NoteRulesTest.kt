package edu.androidsec.notes.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class NoteRulesTest {

    // --- допустимые значения ---

    @DisplayName("Пустые поля допустимы")
    @Test
    fun emptyFieldsAreAccepted() {
        assertTrue(NoteRules.isValidTitle(""))
        assertTrue(NoteRules.isValidBody(""))
        assertTrue(NoteRules.isValidTags(""))
    }

    @DisplayName("Заголовок ровно 100 символов допустим")
    @Test
    fun titleOfExactlyMaxLengthIsAccepted() {
        assertTrue(NoteRules.isValidTitle("a".repeat(100)))
    }

    @DisplayName("Текст ровно 5000 символов допустим")
    @Test
    fun bodyOfExactlyMaxLengthIsAccepted() {
        assertTrue(NoteRules.isValidBody("a".repeat(5000)))
    }

    @DisplayName("Пять корректных тегов допустимы")
    @Test
    fun fiveValidTagsAreAccepted() {
        assertTrue(NoteRules.isValidTags("work home-1 a2b 2026 -"))
        assertEquals(
            listOf("work", "home-1", "a2b", "2026", "-"),
            NoteRules.parseTags("work home-1 a2b 2026 -"),
        )
    }

    @DisplayName("Тег ровно 20 символов допустим")
    @Test
    fun tagOfExactlyMaxLengthIsAccepted() {
        assertTrue(NoteRules.isValidTags("a".repeat(20)))
    }

    // --- превышение длины ---

    @DisplayName("Заголовок 101 символ отклонён")
    @Test
    fun titleOverMaxLengthIsRejected() {
        assertFalse(NoteRules.isValidTitle("a".repeat(101)))
    }

    @DisplayName("Перенос строки в заголовке отклонён")
    @Test
    fun newlineInTitleIsRejected() {
        assertFalse(NoteRules.isValidTitle("two\nlines"))
    }

    @DisplayName("Текст 5001 символ отклонён")
    @Test
    fun bodyOverMaxLengthIsRejected() {
        assertFalse(NoteRules.isValidBody("a".repeat(5001)))
    }

    // --- неверные символы ---

    @DisplayName("Заглавная буква в теге отклонена")
    @Test
    fun uppercaseTagIsRejected() {
        assertFalse(NoteRules.isValidTags("Work"))
    }

    @DisplayName("Недопустимые символы в теге отклонены")
    @Test
    fun nonAsciiTagIsRejected() {
        assertFalse(NoteRules.isValidTags("кофе"))
        assertFalse(NoteRules.isValidTags("a_b"))
        assertFalse(NoteRules.isValidTags("a.b"))
    }

    // --- неверный тег и количество ---

    @DisplayName("Тег длиннее 20 символов отклонён")
    @Test
    fun tagOverMaxLengthIsRejected() {
        assertFalse(NoteRules.isValidTags("a".repeat(21)))
    }

    @DisplayName("Шесть тегов отклонены")
    @Test
    fun sixthTagIsRejected() {
        assertFalse(NoteRules.isValidTags("one two three four five six"))
    }

    // --- проверка перед записью в базу ---

    @DisplayName("Нарушения перечислены для репозитория")
    @Test
    fun violationsListedForRepository() {
        assertEquals(
            listOf(NoteRuleViolation.TITLE_TOO_LONG),
            NoteRules.violations("a".repeat(101), "ok"),
        )
        assertEquals(
            listOf(NoteRuleViolation.TITLE_MULTILINE, NoteRuleViolation.BODY_TOO_LONG),
            NoteRules.violations("a\nb", "a".repeat(5001)),
        )
        assertTrue(NoteRules.violations("ok", "ok").isEmpty())
    }

    @DisplayName("Теги проверяются и как список")
    @Test
    fun tagsListIsValidated() {
        assertTrue(NoteRules.isValidTags(listOf("work", "home-1")))
        assertTrue(NoteRules.violations("ok", "ok", listOf("work", "home-1")).isEmpty())
        assertEquals(
            listOf(NoteRuleViolation.TOO_MANY_TAGS, NoteRuleViolation.INVALID_TAG),
            NoteRules.violations("ok", "ok", listOf("a", "b", "c", "d", "e", "Bad")),
        )
    }
}
