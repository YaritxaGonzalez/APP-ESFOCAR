package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.PublicarDto
import com.example.caso_semestral.quizDocenteDto
import com.example.caso_semestral.quizResumen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class QuizDocenteRepositoryTest {

    private val api = mockk<EsfocarApi>()
    private val repo = QuizDocenteRepository(api)

    private fun form(id: Long? = null) = QuizForm(
        id = id, asignaturaId = 2, titulo = "Quiz",
        preguntas = listOf(PreguntaForm("¿Hola?", opciones = listOf(OpcionForm("a"), OpcionForm("b"))))
    )

    // ---------- misQuizzes ----------
    @Test fun `misQuizzes devuelve los quizzes del docente`() = runTest {
        coEvery { api.misQuizzes("prof") } returns Response.success(listOf(quizResumen(1)))

        assertEquals(ResultadoQuiz.Exito(listOf(quizResumen(1))), repo.misQuizzes("prof"))
    }

    @Test fun `misQuizzes sin conexion devuelve Fallo`() = runTest {
        coEvery { api.misQuizzes("prof") } throws IOException()

        assertEquals(ResultadoQuiz.Fallo("No se pudo conectar con el servidor. Revisa tu conexión."), repo.misQuizzes("prof"))
    }

    // ---------- cargarParaEditar ----------
    @Test fun `cargarParaEditar devuelve el quiz completo`() = runTest {
        coEvery { api.quizParaEditar(7L, "prof") } returns Response.success(quizDocenteDto())

        assertEquals(ResultadoQuiz.Exito(quizDocenteDto()), repo.cargarParaEditar(7L, "prof"))
    }

    @Test fun `cargarParaEditar devuelve Fallo si no es el autor`() = runTest {
        coEvery { api.quizParaEditar(7L, "otro") } returns
                Response.error(403, cuerpoError("""{"error":"Solo el autor puede modificar este quiz"}"""))

        assertEquals(ResultadoQuiz.Fallo("Solo el autor puede modificar este quiz"), repo.cargarParaEditar(7L, "otro"))
    }

    // ---------- guardar ----------
    @Test fun `guardar sin id crea el quiz`() = runTest {
        val f = form()
        coEvery { api.crearQuiz(f.aEntrada("prof")) } returns Response.success(quizDocenteDto())

        assertEquals(ResultadoQuiz.Exito(quizDocenteDto()), repo.guardar("prof", f))
        coVerify(exactly = 0) { api.editarQuiz(any(), any()) }
    }

    @Test fun `guardar con id edita el quiz existente`() = runTest {
        val f = form(id = 7L)
        coEvery { api.editarQuiz(7L, f.aEntrada("prof")) } returns Response.success(quizDocenteDto())

        assertEquals(ResultadoQuiz.Exito(quizDocenteDto()), repo.guardar("prof", f))
        coVerify(exactly = 0) { api.crearQuiz(any()) }
    }

    // ---------- cambiarPublicado ----------
    @Test fun `cambiarPublicado devuelve el nuevo estado`() = runTest {
        coEvery { api.cambiarPublicado(7L, PublicarDto("prof", false)) } returns
                Response.success(mapOf("publicado" to false))

        assertEquals(ResultadoQuiz.Exito(mapOf("publicado" to false)), repo.cambiarPublicado(7L, "prof", false))
    }

    @Test fun `cambiarPublicado devuelve Fallo ante un error del servidor`() = runTest {
        coEvery { api.cambiarPublicado(any(), any()) } returns Response.error(500, cuerpoError())

        assertEquals(ResultadoQuiz.Fallo("El servidor respondió con un error (500)"), repo.cambiarPublicado(7L, "prof", true))
    }

    // ---------- eliminar ----------
    @Test fun `eliminar devuelve Exito cuando el servidor acepta`() = runTest {
        coEvery { api.eliminarQuiz(7L, "prof") } returns Response.success(Unit)

        assertEquals(ResultadoQuiz.Exito(Unit), repo.eliminar(7L, "prof"))
    }

    @Test fun `eliminar devuelve Fallo con el mensaje del servidor`() = runTest {
        coEvery { api.eliminarQuiz(7L, "otro") } returns
                Response.error(403, cuerpoError("""{"error":"Solo el autor puede modificar este quiz"}"""))

        assertEquals(ResultadoQuiz.Fallo("Solo el autor puede modificar este quiz"), repo.eliminar(7L, "otro"))
    }
}