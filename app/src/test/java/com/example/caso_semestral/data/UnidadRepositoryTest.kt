package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.local.CasoConAlternativas
import com.example.caso_semestral.data.local.CasoLocalDao
import com.example.caso_semestral.data.local.CasoLocalEntity
import com.example.caso_semestral.data.local.ContenidoUnidadEntity
import com.example.caso_semestral.data.local.MaterialLocalEntity
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.local.QuizLocalEntity
import com.example.caso_semestral.data.local.TipoContenido
import com.example.caso_semestral.data.local.UnidadLocalDao
import com.example.caso_semestral.data.local.UnidadLocalEntity
import com.example.caso_semestral.data.remote.ArchivoDto
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.UnidadApi
import com.example.caso_semestral.data.remote.UnidadDto
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class UnidadRepositoryTest {

    private val dao = mockk<UnidadLocalDao>()
    private val quizDao = mockk<QuizLocalDao>()
    private val casoDao = mockk<CasoLocalDao>()
    private val api = mockk<UnidadApi>()
    private val materialApi = mockk<EsfocarApi>()
    private val repo = UnidadRepository(dao, quizDao, casoDao, api, materialApi)

    private val unidad1 = UnidadLocalEntity(10L, 1L, 1, "Comunicación efectiva", "Escucha y trato")
    private val unidad2 = UnidadLocalEntity(11L, 1L, 2, "Mediación de conflictos", null)
    private val quiz7 = QuizLocalEntity(7L, 1L, "Quiz 7", null, "FACIL")
    private val quiz8 = QuizLocalEntity(8L, 1L, "Quiz 8", null, "MEDIA")
    private val caso4 = CasoLocalEntity(4L, 1L, "Caso 4", "Situación")
    private val material9 = MaterialLocalEntity(9L, 1L, "guia.pdf", "application/pdf", 120L)

    private val dtoUnidad = UnidadDto(
        10L, 1L, 1, "Comunicación efectiva", "Escucha y trato",
        quizIds = listOf(7L), casoIds = listOf(4L), materialIds = listOf(9L)
    )
    private val archivo = ArchivoDto(9L, 1L, "guia.pdf", "application/pdf", 120L, "2026-12-01T10:00")

    @Before fun setUp() {
        coEvery { dao.unidadesDe(1L) } returns listOf(unidad1, unidad2)
        coEvery { dao.contenidoDe(1L) } returns listOf(
            ContenidoUnidadEntity(10L, TipoContenido.QUIZ, 7L),
            ContenidoUnidadEntity(10L, TipoContenido.CASO, 4L),
            ContenidoUnidadEntity(10L, TipoContenido.MATERIAL, 9L)
        )
        coEvery { quizDao.quizzesDe(listOf(1L)) } returns listOf(quiz7, quiz8)
        coEvery { casoDao.casosDe(listOf(1L)) } returns listOf(CasoConAlternativas(caso4, emptyList()))
        coEvery { dao.materialDe(1L) } returns listOf(material9)
        coEvery { dao.reemplazarAsignatura(any(), any(), any(), any()) } just Runs
    }

    // ---------- unidadesDe ----------
    @Test fun `unidadesDe une cada unidad con su contenido`() = runTest {
        val r = repo.unidadesDe(1)

        assertEquals(2, r.size)
        assertEquals(unidad1, r[0].unidad)
        assertEquals(listOf(quiz7), r[0].quizzes)          // el quiz 8 no es de esta unidad
        assertEquals(listOf(caso4), r[0].casos)
        assertEquals(listOf(material9), r[0].material)
    }

    @Test fun `unidadesDe deja vacia una unidad sin contenido`() = runTest {
        val segunda = repo.unidadesDe(1)[1]

        assertEquals(unidad2, segunda.unidad)
        assertTrue(segunda.quizzes.isEmpty() && segunda.casos.isEmpty() && segunda.material.isEmpty())
    }

    @Test fun `unidadesDe omite el contenido que todavia no se descargo`() = runTest {
        coEvery { dao.contenidoDe(1L) } returns listOf(
            ContenidoUnidadEntity(10L, TipoContenido.QUIZ, 99L),       // no está en quizzes_locales
            ContenidoUnidadEntity(10L, TipoContenido.MATERIAL, 77L)    // sin datos del archivo
        )

        val primera = repo.unidadesDe(1)[0]

        assertTrue(primera.quizzes.isEmpty())
        assertTrue(primera.material.isEmpty())
    }

    @Test fun `unidadesDe sin unidades guardadas devuelve vacio y no consulta lo demas`() = runTest {
        coEvery { dao.unidadesDe(2L) } returns emptyList()

        assertTrue(repo.unidadesDe(2).isEmpty())
        coVerify(exactly = 0) { quizDao.quizzesDe(any()) }
        coVerify(exactly = 0) { casoDao.casosDe(any()) }
    }

    // ---------- sincronizar ----------
    @Test fun `sincronizar guarda las unidades, su contenido y los datos del material`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } returns Response.success(listOf(dtoUnidad))
        coEvery { materialApi.materialDeAsignatura(1L, "ana") } returns Response.success(listOf(archivo))

        assertNull(repo.sincronizar("ana", listOf(1)))

        coVerify {
            dao.reemplazarAsignatura(
                1L,
                listOf(unidad1),
                listOf(
                    ContenidoUnidadEntity(10L, TipoContenido.QUIZ, 7L),
                    ContenidoUnidadEntity(10L, TipoContenido.CASO, 4L),
                    ContenidoUnidadEntity(10L, TipoContenido.MATERIAL, 9L)
                ),
                listOf(material9)
            )
        }
    }

    @Test fun `sincronizar consulta una sola vez cada asignatura`() = runTest {
        coEvery { api.deAsignatura(any(), "ana") } returns Response.success(emptyList())
        coEvery { materialApi.materialDeAsignatura(any(), "ana") } returns Response.success(emptyList())

        assertNull(repo.sincronizar("ana", listOf(1, 2, 1)))

        coVerify(exactly = 1) { api.deAsignatura(1L, "ana") }
        coVerify(exactly = 1) { api.deAsignatura(2L, "ana") }
        coVerify(exactly = 2) { dao.reemplazarAsignatura(any(), any(), any(), any()) }
    }

    @Test fun `sincronizar sin red devuelve el mensaje y no toca lo guardado`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } throws IOException()

        assertEquals(MSG_SIN_CONEXION, repo.sincronizar("ana", listOf(1)))
        coVerify(exactly = 0) { dao.reemplazarAsignatura(any(), any(), any(), any()) }
    }

    @Test fun `sincronizar no guarda nada de una asignatura si falla su material`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } returns Response.success(listOf(dtoUnidad))
        coEvery { materialApi.materialDeAsignatura(1L, "ana") } throws IOException()

        assertEquals(MSG_SIN_CONEXION, repo.sincronizar("ana", listOf(1)))
        coVerify(exactly = 0) { dao.reemplazarAsignatura(any(), any(), any(), any()) }
    }

    @Test fun `sincronizar conserva lo ya guardado de las asignaturas anteriores si una falla`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } returns Response.success(listOf(dtoUnidad))
        coEvery { materialApi.materialDeAsignatura(1L, "ana") } returns Response.success(listOf(archivo))
        coEvery { api.deAsignatura(2L, "ana") } throws IOException()

        assertEquals(MSG_SIN_CONEXION, repo.sincronizar("ana", listOf(1, 2)))
        coVerify(exactly = 1) { dao.reemplazarAsignatura(1L, any(), any(), any()) }
        coVerify(exactly = 0) { dao.reemplazarAsignatura(2L, any(), any(), any()) }
    }

    @Test fun `sincronizar devuelve el mensaje que manda el servidor`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } returns
                Response.error(401, cuerpoError("""{"error":"Usuario no encontrado"}"""))

        assertEquals("Usuario no encontrado", repo.sincronizar("ana", listOf(1)))
    }

    @Test fun `sincronizar sin asignaturas no llama al servidor`() = runTest {
        assertNull(repo.sincronizar("ana", emptyList()))
        coVerify(exactly = 0) { api.deAsignatura(any(), any()) }
    }
}