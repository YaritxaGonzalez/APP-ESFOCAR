package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.CasoApi
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class CasoDocenteRepositoryTest {

    private val api = mockk<CasoApi>()
    private val repo = CasoDocenteRepository(api)

    @Test fun `listar entrega los casos del docente`() = runTest {
        coEvery { api.mios("docente") } returns Response.success(emptyList())

        assertTrue(repo.listar("docente") is ResultadoQuiz.Exito)
    }

    @Test fun `eliminar correcto devuelve null`() = runTest {
        coEvery { api.eliminar(1L, "docente") } returns Response.success(Unit)

        assertNull(repo.eliminar(1L, "docente"))
    }

    @Test fun `eliminar muestra el error del servidor`() = runTest {
        coEvery { api.eliminar(1L, "docente") } returns
                Response.error(403, """{"error":"No permitido"}""".toResponseBody())

        assertEquals("No permitido", repo.eliminar(1L, "docente"))
    }

    @Test fun `eliminar sin red avisa`() = runTest {
        coEvery { api.eliminar(1L, "docente") } throws IOException()

        assertEquals(MSG_SIN_CONEXION, repo.eliminar(1L, "docente"))
    }
}