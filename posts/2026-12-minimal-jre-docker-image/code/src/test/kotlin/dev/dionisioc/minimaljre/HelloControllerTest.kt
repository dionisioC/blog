package dev.dionisioc.minimaljre

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** What a full runtime answers. The trimmed image has to answer the same, and only a run proves it. */
class HelloControllerTest {

    private val controller = HelloController()

    @Test
    fun `a full runtime names the day in Spanish`() {
        assertEquals("viernes", controller.day("es"))
    }

    @Test
    fun `English needs no extra module`() {
        assertEquals("Friday", controller.day("en"))
    }
}
