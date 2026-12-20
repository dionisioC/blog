package dev.dionisioc.minimaljre

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import kotlin.test.assertEquals

@SpringBootTest
class MinimalJreApplicationTests(@Autowired private val controller: HelloController) {

    @Test
    fun `the context starts and serves the controller`() {
        assertEquals(HelloController.GREETING, controller.hello())
    }
}
