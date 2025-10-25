package com.example.timeoutserver

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class TimeoutServerApplication

fun main(args: Array<String>) {
    runApplication<TimeoutServerApplication>(*args)
}

