package ir.kuchik.core.model

object Numbers {

    private const val PERSIAN_ZERO = '\u06F0'
    private const val ARABIC_SEPARATOR = '\u066B'
    private const val PERSIAN_SEPARATOR = '\u066C'

    fun toPersian(text: String): String = buildString(text.length) {
        text.forEach { char ->
            when (char) {
                in '0'..'9' -> append(PERSIAN_ZERO + (char - '0'))
                '.' -> append(ARABIC_SEPARATOR)
                ',' -> append(PERSIAN_SEPARATOR)
                else -> append(char)
            }
        }
    }

    fun toLatin(text: String): String = buildString(text.length) {
        text.forEach { char ->
            when (char) {
                in '\u06F0'..'\u06F9' -> append('0' + (char - PERSIAN_ZERO))
                in '\u0660'..'\u0669' -> append('0' + (char - '\u0660'))
                '\u066B' -> append('.')
                '\u066C' -> append(',')
                else -> append(char)
            }
        }
    }
}
