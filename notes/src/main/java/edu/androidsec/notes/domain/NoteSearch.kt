package edu.androidsec.notes.domain

/** Фиксированный набор сортировок поиска: каждому варианту соответствует свой запрос в DAO. */
enum class SearchSort { TITLE, UPDATED_DESC, UPDATED_ASC }

/** Шаблон LIKE: %, _ и \ из запроса ищутся буквально (ESCAPE '\'). */
fun likePattern(query: String): String =
    "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
