package dev.dionisioc.minimaljre

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * A hello world endpoint, plus one that only works if the runtime carries the locale data module.
 * `jdeps` can't see that dependency: the locale arrives by name at run time, and its data is
 * found through a service lookup, not through a class the bytecode references.
 */
@RestController
class HelloController {

    @GetMapping("/hello")
    fun hello(): String = GREETING

    @GetMapping("/day")
    fun day(@RequestParam(defaultValue = "es") lang: String): String =
        CHRISTMAS_2026.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag(lang))

    companion object {
        const val GREETING = "hello world"
        private val CHRISTMAS_2026: LocalDate = LocalDate.of(2026, 12, 25)
    }
}
