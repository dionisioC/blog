package dev.dionisioc.minimaljre

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MinimalJreApplication

fun main(args: Array<String>) {
    runApplication<MinimalJreApplication>(*args)
}
