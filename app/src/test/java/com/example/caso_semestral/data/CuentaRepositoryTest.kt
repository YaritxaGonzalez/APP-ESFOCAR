package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class CuentaRepositoryTest {

    private val api = mockk<CuentaApi>()
    private val repo = CuentaRepository(api)
    private val datos = EditarPerfilDto("prof", "actual123", "nuevo01", null, null)

    // ---------- editar ----------
    @Test fun `editar devuelve el alias del servidor`() = runTest {
        coEvery { api.editar(datos) } returns Response.success(mapOf("alias" to "nuevo01"))
        assertEquals("nuevo01", repo.editar(datos).getOrNull())
    }
    @Test fun `editar usa el alias actual si no llega otro`() = runTest {
        coEvery { api.editar(datos) } returns Response.success(emptyMap())
        assertEquals("prof", repo.editar(datos).getOrNull())
    }
    @Test fun `editar falla con el mensaje del servidor`() = runTest {
        coEvery { api.editar(datos) } returns
                Response.error(409, cuerpoError("""{"error":"Ese alias ya está en uso"}"""))
        assertEquals("Ese alias ya está en uso", repo.editar(datos).exceptionOrNull()?.message)
    }

    // ---------- pedir ----------
    @Test fun `pedir usa el codigo si el error no es JSON`() = runTest {
        coEvery { api.editar(datos) } returns Response.error(500, cuerpoError("fallo"))
        assertEquals("Error 500 del servidor", repo.editar(datos).exceptionOrNull()?.message)
    }
    @Test fun `pedir falla si el exito no trae cuerpo`() = runTest {
        coEvery { api.editar(datos) } returns Response.success<Map<String, String>>(null)
        assertEquals("Error 200 del servidor", repo.editar(datos).exceptionOrNull()?.message)
    }
    @Test fun `pedir convierte IOException en fallo`() = runTest {
        coEvery { api.editar(datos) } throws IOException()
        assertTrue(repo.editar(datos).isFailure)
    }

    // ---------- recuperar ----------
    @Test fun `recuperar tiene exito`() = runTest {
        coEvery { api.recuperar(any()) } returns Response.success(mapOf("ok" to true))
        assertTrue(repo.recuperar("prof", "perro", "nueva1234").isSuccess)
    }
    @Test fun `recuperar recorta el alias`() = runTest {
        coEvery { api.recuperar(any()) } returns Response.success(mapOf("ok" to true))
        repo.recuperar("  prof ", "perro", "nueva1234")
        coVerify { api.recuperar(RecuperarDto("prof", "perro", "nueva1234")) }
    }
    @Test fun `recuperar informa falta de conexion`() = runTest {
        coEvery { api.recuperar(any()) } throws IOException()
        assertEquals("Sin conexión con el servidor",
            repo.recuperar("prof", "perro", "nueva1234").exceptionOrNull()?.message)
    }
}
