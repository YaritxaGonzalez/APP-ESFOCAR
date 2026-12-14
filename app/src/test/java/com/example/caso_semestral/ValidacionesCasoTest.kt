package com.example.caso_semestral

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionesCasoTest {

    // ---------- errorAlternativaCaso ----------
    // REEMPLAZAR `la alternativa no puede estar vacia ni ser muy larga`
    @Test fun `errorAlternativaCaso pide el texto`() =
        assertEquals("Escribe la alternativa", errorAlternativaCaso(" "))

    // NUEVA
    @Test fun `errorAlternativaCaso acepta 500`() = assertNull(errorAlternativaCaso("a".repeat(500)))

    // NUEVA
    @Test fun `errorAlternativaCaso rechaza 501`() =
        assertEquals("Máximo 500 caracteres", errorAlternativaCaso("a".repeat(501)))

    // ---------- errorRetroalimentacion ----------
    // REEMPLAZAR `la retroalimentacion no puede estar vacia ni ser muy larga`
    @Test fun `errorRetroalimentacion pide el texto`() =
        assertEquals("Escribe la retroalimentación", errorRetroalimentacion(""))

    // NUEVA
    @Test fun `errorRetroalimentacion acepta 1000`() =
        assertNull(errorRetroalimentacion("a".repeat(1000)))

    // NUEVA
    @Test fun `errorRetroalimentacion rechaza 1001`() =
        assertEquals("Máximo 1000 caracteres", errorRetroalimentacion("a".repeat(1001)))

    // ---------- errorSituacionCaso ----------
    // REEMPLAZAR `la situacion exige al menos 10 caracteres`
    @Test fun `errorSituacionCaso rechaza 9`() =
        assertEquals("Entre 10 y 1000 caracteres", errorSituacionCaso("a".repeat(9)))

    // NUEVA
    @Test fun `errorSituacionCaso acepta los limites`() {
        assertNull(errorSituacionCaso("a".repeat(10)))
        assertNull(errorSituacionCaso("a".repeat(1000)))
    }

    // NUEVA
    @Test fun `errorSituacionCaso rechaza 1001`() =
        assertEquals("Entre 10 y 1000 caracteres", errorSituacionCaso("a".repeat(1001)))

    // ---------- errorTituloCaso ----------
    // REEMPLAZAR `el titulo exige entre 3 y 150 caracteres`
    @Test fun `errorTituloCaso rechaza menos de 3`() =
        assertEquals("Entre 3 y 150 caracteres", errorTituloCaso("ab"))

    // NUEVA
    @Test fun `errorTituloCaso acepta los limites`() {
        assertNull(errorTituloCaso("abc"))
        assertNull(errorTituloCaso("a".repeat(150)))
    }

    // NUEVA
    @Test fun `errorTituloCaso rechaza 151`() =
        assertEquals("Entre 3 y 150 caracteres", errorTituloCaso("a".repeat(151)))
}
