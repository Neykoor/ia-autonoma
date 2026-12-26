package com.ia.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryTest {
    @Test
    fun buildsQuery() {
        assertEquals("cómo OR programar OR kotlin", SearchQuery.build("¿Cómo programar en Kotlin, kotlin?"))
    }
}
