package com.example.caso_semestral

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionesCasoTest {

    @Test fun `el titulo exige entre 3 y 150 caracteres`() {
        assertNotNull(errorTituloCaso("ab"))
        assertNull(errorTituloCaso("Ruidos en la plaza"))
    }

    @Test fun `la situacion exige al menos 10 caracteres`() {
        assertNotNull(errorSituacionCaso("corta"))
        assertNull(errorSituacionCaso("Dos vecinos discuten en la plaza"))
    }

    @Test fun `la alternativa no puede estar vacia ni ser muy larga`() {
        assertNotNull(errorAlternativaCaso(" "))
        assertNotNull(errorAlternativaCaso("a".repeat(501)))
        assertNull(errorAlternativaCaso("Escuchar a ambas partes"))
    }

    @Test fun `la retroalimentacion no puede estar vacia ni ser muy larga`() {
        assertNotNull(errorRetroalimentacion(""))
        assertNotNull(errorRetroalimentacion("a".repeat(1001)))
        assertNull(errorRetroalimentacion("Correcto"))
    }
}