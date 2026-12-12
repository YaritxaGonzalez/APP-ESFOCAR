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

    @Test fun `validarQuizForm pide un titulo de al menos 3 caracteres`() =
        assertEquals(
            "El título debe tener al menos 3 caracteres",
            validarQuizForm(formValido().copy(titulo = " ab "))
        )

    @Test fun `validarQuizForm indica el numero de la pregunta con problemas`() {
        val form = formValido().copy(
            preguntas = formValido().preguntas + PreguntaForm(enunciado = "  ")
        )

        assertEquals("Pregunta 2: escribe el enunciado", validarQuizForm(form))
    }

    @Test fun `validarQuizForm avisa si una alternativa esta vacia`() {
        val form = formValido().copy(
            preguntas = listOf(PreguntaForm("¿Qué es?", opciones = listOf(OpcionForm("a"), OpcionForm(" "))))
        )

        assertEquals("Pregunta 1: todas las alternativas deben tener texto", validarQuizForm(form))
    }

    // ---------- erroresQuizForm ----------
    @Test fun `erroresQuizForm no marca errores en un formulario correcto`() =
        assertFalse(erroresQuizForm(formValido()).hayErrores)

    @Test fun `erroresQuizForm marca el titulo y la asignatura`() {
        val e = erroresQuizForm(formValido().copy(titulo = "ab", asignaturaId = null))

        assertEquals("Mínimo 3 caracteres", e.titulo)
        assertEquals("Elige la asignatura del quiz", e.asignatura)
        assertTrue(e.hayErrores)
    }

    @Test fun `erroresQuizForm marca el enunciado y solo la alternativa vacia`() {
        val form = formValido().copy(
            preguntas = listOf(PreguntaForm("", opciones = listOf(OpcionForm("a"), OpcionForm(""))))
        )

        val p = erroresQuizForm(form).preguntas[0]

        assertEquals("Escribe el enunciado", p.enunciado)
        assertNull(p.opciones[0])
        assertEquals("Escribe el texto de la alternativa", p.opciones[1])
    }

    @Test fun `erroresQuizForm marca una alternativa correcta fuera de rango`() {
        val form = formValido().copy(
            preguntas = listOf(PreguntaForm("¿Qué es?", opciones = listOf(OpcionForm("a"), OpcionForm("b")), correcta = 5))
        )

        assertEquals("Marca la alternativa correcta", erroresQuizForm(form).preguntas[0].correcta)
    }

    @Test fun `erroresQuizForm marca una pregunta con menos de 2 alternativas`() {
        val form = formValido().copy(
            preguntas = listOf(PreguntaForm("¿Qué es?", opciones = listOf(OpcionForm("a"))))
        )

        assertEquals("Necesita al menos 2 alternativas", erroresQuizForm(form).preguntas[0].alternativas)
    }

    @Test fun `erroresQuizForm marca un quiz sin preguntas`() =
        assertEquals("Agrega al menos una pregunta", erroresQuizForm(formValido().copy(preguntas = emptyList())).sinPreguntas)

    @Test fun `validarQuizForm y erroresQuizForm siempre coinciden`() {
        val formularios = listOf(
            formValido(),
            formValido().copy(titulo = ""),
            formValido().copy(asignaturaId = null),
            formValido().copy(preguntas = emptyList()),
            formValido().copy(preguntas = listOf(PreguntaForm(""))),
            formValido().copy(preguntas = listOf(PreguntaForm("x", opciones = listOf(OpcionForm("a"))))),
            formValido().copy(preguntas = listOf(PreguntaForm("x", opciones = listOf(OpcionForm("a"), OpcionForm("b")), correcta = 9)))
        )

        formularios.forEach { f ->
            assertEquals(validarQuizForm(f) == null, !erroresQuizForm(f).hayErrores)
        }
    }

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