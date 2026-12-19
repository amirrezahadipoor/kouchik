package ir.kuchik.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import ir.kuchik.core.model.Format
import ir.kuchik.core.model.Numbers
import ir.kuchik.core.model.PersianCalendar

val LocalPersianDigits = staticCompositionLocalOf { false }

@Immutable
class Formatters(private val persianDigits: Boolean) {

    fun digits(text: String): String = if (persianDigits) Numbers.toPersian(text) else text

    fun bytes(value: Long): String = digits(Format.bytes(value))

    fun duration(millis: Long): String = digits(Format.duration(millis))

    fun count(value: Int): String = digits(value.toString())

    fun count(value: Long): String = digits(value.toString())

    fun percent(value: Int): String = digits(value.toString()) + if (persianDigits) "\u066A" else "%"

    fun date(millis: Long): String = digits(PersianCalendar.format(millis, persianDigits))

    fun shortDate(millis: Long): String = digits(PersianCalendar.short(millis))
}

@Composable
fun rememberFormatters(): Formatters {
    val persian = LocalPersianDigits.current
    return remember(persian) { Formatters(persian) }
}
