package com.example.caso_semestral.data

import com.example.caso_semestral.quizDocenteDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizFormTest {

    private fun formValido() = QuizForm(
        asignaturaId = 1, titulo = "Quiz uno",
        preguntas = listOf(PreguntaForm("¿Qué es?", opciones = listOf(OpcionForm("a"), OpcionForm("b"))))
    )

    // ---------- validarQuizForm ----------
    @Test fun `validarQuizForm devuelve null si el formulario es correcto`() =
        assertNull(validarQuizForm(formValido()))

    @Test fun `validarQuizForm pide elegir la asignatura`() =
        assertEquals("Elige la asignatura del quiz", validarQuizForm(formValido().copy(asignaturaId = null)))

    // ---------- aEntrada ----------
    @Test fun `aEntrada recorta textos y marca la alternativa correcta`() {
        val form = QuizForm(
            asignaturaId = 2, titulo = "  Quiz  ", descripcion = "   ",
            preguntas = listOf(PreguntaForm(" ¿Hola? ", "", listOf(OpcionForm(" a "), OpcionForm("b")), correcta = 1))
        )

        val e = form.aEntrada("prof")

        assertEquals("Quiz", e.titulo)
        assertNull(e.descripcion)
        assertEquals("¿Hola?", e.preguntas[0].enunciado)
        assertEquals("a", e.preguntas[0].opciones[0].texto)
        assertFalse(e.preguntas[0].opciones[0].correcta)
        assertTrue(e.preguntas[0].opciones[1].correcta)
    }

    @Test fun `aEntrada usa 0 si no hay asignatura elegida`() =
        assertEquals(0L, formValido().copy(asignaturaId = null).aEntrada("prof").asignaturaId)

    // ---------- aForm ----------
    @Test fun `aForm convierte el quiz del servidor y ubica la alternativa correcta`() {
        val form = quizDocenteDto().aForm()

        assertEquals(7L, form.id)
        assertEquals(2, form.asignaturaId)
        assertEquals(1, form.preguntas[0].correcta)
        assertEquals("Correcto", form.preguntas[0].opciones[1].explicacion)
    }

    @Test fun `aForm usa descripcion vacia y correcta 0 si el servidor no los trae`() {
        val dto = quizDocenteDto().let {
            it.copy(preguntas = listOf(it.preguntas[0].copy(
                opciones = it.preguntas[0].opciones.map { o -> o.copy(correcta = false) }
            )))
        }

        val form = dto.aForm()

        assertEquals("", form.descripcion)
        assertEquals(0, form.preguntas[0].correcta)
    }
}