package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.AlternativaLocalEntity
import com.example.caso_semestral.data.local.CasoConAlternativas
import com.example.caso_semestral.data.local.CasoLocalDao
import com.example.caso_semestral.data.local.CasoLocalEntity
import com.example.caso_semestral.data.local.RespuestaCasoEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.AlternativaDto
import com.example.caso_semestral.data.remote.CasoApi
import com.example.caso_semestral.data.remote.CasoDto
import com.example.caso_semestral.data.remote.RespuestaCasoDto
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CasoRepositoryTest {

    private val dao = mockk<CasoLocalDao>(relaxed = true)
    private val usuarioDao = mockk<UsuarioDao>()
    private val api = mockk<CasoApi>()
    private val repo = CasoRepository(dao, usuarioDao, api)

    private val caso = CasoConAlternativas(
        CasoLocalEntity(4L, 1L, "Caso", "Situación"),
        listOf(AlternativaLocalEntity(8L, 4L, "Buena", true, "Bien"))
    )

    @Before fun setUp() {
        coEvery { usuarioDao.buscarPorAlias("ana") } returns
                UsuarioEntity(id = 3, alias = "ana", passwordHash = "", salt = "")
        coEvery { dao.caso(4L) } returns caso
    }

    @Test fun `listaLocal une casos y respuestas`() = runTest {
        coEvery { dao.casosDe(listOf(1L)) } returns listOf(caso)
        coEvery { dao.respuestasDe(3) } returns listOf(RespuestaCasoEntity(3, 4L, 8L, true))

        val datos = repo.listaLocal("ana", listOf(1))

        assertEquals(1, datos.casos.size)
        assertEquals(8L, datos.respuestas[4L]?.alternativaId)
    }

    @Test fun `responder guarda la respuesta corregida`() = runTest {
        coEvery { dao.guardarRespuesta(any()) } just Runs

        assertTrue(repo.responder("ana", 4L, 8L))
        coVerify { dao.guardarRespuesta(RespuestaCasoEntity(3, 4L, 8L, true)) }
    }

    @Test fun `responder con una alternativa ajena no guarda`() = runTest {
        assertFalse(repo.responder("ana", 4L, 99L))
    }

    @Test fun `sincronizar descarga, envia pendientes y trae respuestas`() = runTest {
        val dto = CasoDto(4L, 1L, "Caso", "Situación", listOf(AlternativaDto(8L, "Buena", true, "Bien")))
        coEvery { api.deAsignatura(1L, "ana") } returns retrofit2.Response.success(listOf(dto))
        coEvery { dao.pendientes(3) } returns listOf(RespuestaCasoEntity(3, 4L, 8L, true))
        coEvery { api.responder(4L, any()) } returns
                retrofit2.Response.success(RespuestaCasoDto(4L, 8L, true))
        coEvery { api.respuestas("ana") } returns
                retrofit2.Response.success(listOf(RespuestaCasoDto(4L, 8L, true)))

        assertNull(repo.sincronizar("ana", listOf(1)))
        coVerify { dao.marcarSincronizada(3, 4L, 8L) }
    }

    @Test fun `sincronizar sin red devuelve el mensaje`() = runTest {
        coEvery { api.deAsignatura(1L, "ana") } throws IOException()

        assertEquals(MSG_SIN_CONEXION, repo.sincronizar("ana", listOf(1)))
    }

    @Test fun `sincronizarRespuestas sin usuario no llama al servidor`() = runTest {
        coEvery { usuarioDao.buscarPorAlias("otro") } returns null

        repo.sincronizarRespuestas("otro")

        coVerify(exactly = 0) { api.respuestas(any()) }
    }
}