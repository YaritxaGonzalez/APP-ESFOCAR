package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.IntentoLocalEntity
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.IntentoResumenDto
import com.example.caso_semestral.data.remote.OpcionDocenteDto
import com.example.caso_semestral.data.remote.PreguntaDocenteDto
import com.example.caso_semestral.data.remote.QuizDescargaApi
import com.example.caso_semestral.data.remote.QuizDocenteDto
import com.example.caso_semestral.data.remote.ResultadoIntentoDto
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class QuizOfflineRepositoryTest {

    private val dao = mockk<QuizLocalDao>()
    private val api = mockk<EsfocarApi>()
    private val descarga = mockk<QuizDescargaApi>()
    private val repo = QuizOfflineRepository(dao, api, descarga)

    private val quiz = QuizDocenteDto(
        7L, 1L, "Quiz", null, "FACIL", true,
        listOf(PreguntaDocenteDto(1L, "P", null, listOf(OpcionDocenteDto(2L, "O", true, null))))
    )

    @Test fun `descargarQuizzes guarda lo recibido`() = runTest {
        coEvery { descarga.descargar(1L, "ana") } returns Response.success(listOf(quiz))
        coEvery { dao.reemplazarAsignatura(any(), any(), any(), any()) } just Runs

        val r = repo.descargarQuizzes("ana", listOf(1, 1))

        assertTrue(r is ResultadoQuiz.Exito)
        coVerify(exactly = 1) { dao.reemplazarAsignatura(1L, any(), any(), any()) }
    }

    @Test fun `descargarQuizzes sin red no toca lo guardado`() = runTest {
        coEvery { descarga.descargar(1L, "ana") } throws IOException()

        val r = repo.descargarQuizzes("ana", listOf(1))

        assertTrue(r is ResultadoQuiz.Fallo)
        coVerify(exactly = 0) { dao.reemplazarAsignatura(any(), any(), any(), any()) }
    }

    @Test fun `sincronizarIntentos envia los pendientes y trae el historial`() = runTest {
        coEvery { dao.pendientes(3) } returns listOf(
            IntentoLocalEntity(5, 3, 7L, 1, 1, """[{"preguntaId":1,"opcionId":2}]""")
        )
        coEvery { api.enviarIntento(7L, any()) } returns
                Response.success(ResultadoIntentoDto(9L, 1, 1, 100, emptyList()))
        coEvery { dao.marcarSincronizado(5) } just Runs
        coEvery { api.misIntentos("ana") } returns
                Response.success(listOf(IntentoResumenDto(9L, 7L, "Quiz", "2026-12-13T10:00:00", 1, 1)))
        coEvery { dao.reemplazarHistorial(3, any()) } just Runs

        val r = repo.sincronizarIntentos(3, "ana")

        assertTrue(r is ResultadoQuiz.Exito)
        coVerify { dao.marcarSincronizado(5) }
    }

    @Test fun `sincronizarIntentos sin red devuelve el fallo`() = runTest {
        coEvery { dao.pendientes(3) } returns emptyList()
        coEvery { api.misIntentos("ana") } throws IOException()

        assertTrue(repo.sincronizarIntentos(3, "ana") is ResultadoQuiz.Fallo)
    }
}