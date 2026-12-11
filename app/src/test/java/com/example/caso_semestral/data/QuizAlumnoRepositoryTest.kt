package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.IntentoEntradaDto
import com.example.caso_semestral.data.remote.RespuestaDto
import com.example.caso_semestral.intentoResumen
import com.example.caso_semestral.quizAlumno
import com.example.caso_semestral.quizResumen
import com.example.caso_semestral.resultadoIntento
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class QuizAlumnoRepositoryTest {

    private val api = mockk<EsfocarApi>()
    private val repo = QuizAlumnoRepository(api)

    // ---------- quizzesDe ----------
    @Test fun `quizzesDe junta los quizzes y consulta una vez cada asignatura`() = runTest {
        coEvery { api.quizzesDeAsignatura(1L) } returns Response.success(listOf(quizResumen(1, 1)))
        coEvery { api.quizzesDeAsignatura(2L) } returns Response.success(listOf(quizResumen(2, 2)))

        val r = repo.quizzesDe(listOf(1, 2, 1))

        assertEquals(ResultadoQuiz.Exito(listOf(quizResumen(1, 1), quizResumen(2, 2))), r)
        coVerify(exactly = 1) { api.quizzesDeAsignatura(1L) }
    }

    @Test fun `quizzesDe devuelve Fallo si una asignatura falla`() = runTest {
        coEvery { api.quizzesDeAsignatura(1L) } returns Response.success(listOf(quizResumen(1, 1)))
        coEvery { api.quizzesDeAsignatura(2L) } returns Response.error(500, cuerpoError("""{"error":"Servidor caído"}"""))

        assertEquals(ResultadoQuiz.Fallo("Servidor caído"), repo.quizzesDe(listOf(1, 2)))
    }

    // ---------- cargar ----------
    @Test fun `cargar devuelve el quiz para responder`() = runTest {
        coEvery { api.quizParaResponder(7L) } returns Response.success(quizAlumno())

        assertEquals(ResultadoQuiz.Exito(quizAlumno()), repo.cargar(7L))
    }

    @Test fun `cargar devuelve Fallo con el mensaje del servidor`() = runTest {
        coEvery { api.quizParaResponder(7L) } returns Response.error(404, cuerpoError("""{"error":"Quiz no encontrado"}"""))

        assertEquals(ResultadoQuiz.Fallo("Quiz no encontrado"), repo.cargar(7L))
    }

    // ---------- enviar ----------
    @Test fun `enviar manda las respuestas elegidas y devuelve el resultado`() = runTest {
        val esperado = IntentoEntradaDto("ana", listOf(RespuestaDto(1L, 10L), RespuestaDto(2L, null)))
        coEvery { api.enviarIntento(7L, esperado) } returns Response.success(resultadoIntento())

        val r = repo.enviar("ana", 7L, mapOf(1L to 10L, 2L to null))

        assertEquals(ResultadoQuiz.Exito(resultadoIntento()), r)
    }

    @Test fun `enviar sin conexion devuelve Fallo`() = runTest {
        coEvery { api.enviarIntento(any(), any()) } throws IOException()

        assertEquals(ResultadoQuiz.Fallo(MSG_SIN_CONEXION), repo.enviar("ana", 7L, emptyMap()))
    }

    // ---------- intentos ----------
    @Test fun `intentos devuelve el historial del alumno`() = runTest {
        val lista = listOf(intentoResumen(1, 7, 3))
        coEvery { api.misIntentos("ana") } returns Response.success(lista)

        assertEquals(ResultadoQuiz.Exito(lista), repo.intentos("ana"))
    }

    @Test fun `intentos devuelve Fallo si el servidor responde 401`() = runTest {
        coEvery { api.misIntentos("ana") } returns Response.error(401, cuerpoError("""{"error":"Usuario no encontrado"}"""))

        assertEquals(ResultadoQuiz.Fallo("Usuario no encontrado"), repo.intentos("ana"))
    }
}