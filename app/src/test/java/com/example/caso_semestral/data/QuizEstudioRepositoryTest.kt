package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.IntentoLocalEntity
import com.example.caso_semestral.data.local.OpcionLocalEntity
import com.example.caso_semestral.data.local.PreguntaConOpciones
import com.example.caso_semestral.data.local.PreguntaLocalEntity
import com.example.caso_semestral.data.local.QuizCompleto
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.local.QuizLocalEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class QuizEstudioRepositoryTest {

    private val dao = mockk<QuizLocalDao>()
    private val usuarioDao = mockk<UsuarioDao>()
    private val offline = mockk<QuizOfflineRepository>()
    private val repo = QuizEstudioRepository(dao, usuarioDao, offline)

    private val quiz = QuizLocalEntity(7L, 1L, "Quiz", null, "FACIL")

    private fun pregunta(id: Long) = PreguntaConOpciones(
        PreguntaLocalEntity(id, 7L, "Pregunta $id", null),
        listOf(
            OpcionLocalEntity(id * 10 + 1, id, "Mala", false, null),
            OpcionLocalEntity(id * 10, id, "Buena", true, null)
        )
    )

    private val completo = QuizCompleto(quiz, listOf(pregunta(2L), pregunta(1L)))

    @Before fun setUp() {
        coEvery { usuarioDao.buscarPorAlias("ana") } returns
                UsuarioEntity(id = 3, alias = "ana", passwordHash = "", salt = "")
        coEvery { dao.quizCompleto(7L) } returns completo
    }

    @Test fun `listaLocal entrega el mejor intento de cada quiz`() = runTest {
        coEvery { dao.quizzesDe(listOf(1L)) } returns listOf(quiz)
        coEvery { dao.intentosDe(3) } returns listOf(
            IntentoLocalEntity(1, 3, 7L, 2, 1, ""),
            IntentoLocalEntity(2, 3, 7L, 2, 2, "")
        )

        val datos = repo.listaLocal("ana", listOf(1))

        assertEquals(2, datos.quizzes.first().totalPreguntas)
        assertEquals(2, datos.mejor[7L]?.aciertos)
    }

    @Test fun `quiz ordena preguntas y alternativas`() = runTest {
        val resultado = repo.quiz(7L)!!

        assertEquals(listOf(1L, 2L), resultado.preguntas.map { it.id })
        assertEquals(listOf(10L, 11L), resultado.preguntas.first().opciones.map { it.id })
    }

    @Test fun `quiz que no esta guardado devuelve null`() = runTest {
        coEvery { dao.quizCompleto(9L) } returns null

        assertNull(repo.quiz(9L))
    }

    @Test fun `responder corrige y deja el intento pendiente`() = runTest {
        val guardado = slot<IntentoLocalEntity>()
        coEvery { dao.insertarIntento(capture(guardado)) } returns 5L

        val resultado = repo.responder("ana", 7L, mapOf(1L to 10L, 2L to 21L))!!

        assertEquals(1, resultado.aciertos)
        assertEquals(50, resultado.porcentaje)
        assertEquals(false, guardado.captured.sincronizado)
    }

    @Test fun `responder sin usuario local devuelve null`() = runTest {
        coEvery { usuarioDao.buscarPorAlias("otro") } returns null

        assertNull(repo.responder("otro", 7L, emptyMap()))
    }

    @Test fun `sincronizar devuelve el error de la descarga`() = runTest {
        coEvery { offline.sincronizarIntentos(3, "ana") } returns ResultadoQuiz.Exito(Unit)
        coEvery { offline.descargarQuizzes("ana", listOf(1)) } returns ResultadoQuiz.Fallo("sin red")

        assertEquals("sin red", repo.sincronizar("ana", listOf(1)))
    }

    @Test fun `sincronizarIntentos usa el usuario local`() = runTest {
        coEvery { offline.sincronizarIntentos(3, "ana") } returns ResultadoQuiz.Exito(Unit)

        repo.sincronizarIntentos("ana")

        coVerify { offline.sincronizarIntentos(3, "ana") }
    }
}