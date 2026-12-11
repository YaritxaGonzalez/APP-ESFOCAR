package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.local.UsuarioAsignaturaDao
import com.example.caso_semestral.data.local.UsuarioAsignaturaEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.LoginRequest
import com.example.caso_semestral.data.remote.RegistroRequest
import com.example.caso_semestral.data.remote.UsuarioResponse
import com.example.caso_semestral.model.Rol
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class AuthRepositoryTest {

    private val usuarioDao = mockk<UsuarioDao>()
    private val asignaturaDao = mockk<UsuarioAsignaturaDao>()
    private val api = mockk<EsfocarApi>()
    private val repo = AuthRepository(usuarioDao, asignaturaDao, api)

    private fun entidad(id: Int = 3, rol: String = "ESTUDIANTE") =
        UsuarioEntity(id = id, alias = "cadete01", passwordHash = "", salt = "", rol = rol)

    // ---------- registrar ----------
    @Test fun `registrar crea el usuario local y guarda sus asignaturas sin repetir`() = runTest {
        coEvery { api.registro(RegistroRequest("cadete01", "clave1234", "SEC-A-2026", "ESTUDIANTE")) } returns
                Response.success(UsuarioResponse(5L, "cadete01", "ESTUDIANTE", 10L))
        coEvery { usuarioDao.buscarPorAlias("cadete01") } returns null
        coEvery { usuarioDao.insertar(any()) } returns 7L
        coEvery { asignaturaDao.insertar(any()) } just Runs

        val r = repo.registrar(" cadete01 ", "clave1234", " SEC-A-2026 ", listOf(1, 2, 2))

        assertEquals(ResultadoRegistro.Exito(7), r)
        coVerify { asignaturaDao.insertar(listOf(UsuarioAsignaturaEntity(7, 1), UsuarioAsignaturaEntity(7, 2))) }
    }

    @Test fun `registrar devuelve DatosInvalidos con el mensaje del servidor ante un 400`() = runTest {
        coEvery { api.registro(any()) } returns
                Response.error(400, cuerpoError("""{"error":"Código de sección no válido"}"""))

        val r = repo.registrar("cadete01", "clave1234", "XXX", listOf(1))

        assertEquals(ResultadoRegistro.DatosInvalidos("Código de sección no válido"), r)
    }

    // ---------- iniciarSesion ----------
    @Test fun `iniciarSesion con credenciales validas devuelve el id local`() = runTest {
        coEvery { api.login(LoginRequest("cadete01", "clave1234")) } returns
                Response.success(UsuarioResponse(5L, "cadete01", "ESTUDIANTE", 10L))
        coEvery { usuarioDao.buscarPorAlias("cadete01") } returns entidad(id = 3)

        assertEquals(ResultadoLogin.Exito(3), repo.iniciarSesion(" cadete01 ", "clave1234"))
    }

    @Test fun `iniciarSesion con un 401 devuelve CredencialesInvalidas`() = runTest {
        coEvery { api.login(any()) } returns Response.error(401, cuerpoError())

        assertEquals(ResultadoLogin.CredencialesInvalidas, repo.iniciarSesion("cadete01", "mala"))
    }

    // ---------- obtenerAlias ----------
    @Test fun `obtenerAlias devuelve el alias del usuario`() = runTest {
        coEvery { usuarioDao.buscarPorId(3) } returns entidad()
        assertEquals("cadete01", repo.obtenerAlias(3))
    }

    @Test fun `obtenerAlias devuelve null si el usuario no existe`() = runTest {
        coEvery { usuarioDao.buscarPorId(99) } returns null
        assertNull(repo.obtenerAlias(99))
    }

    // ---------- obtenerRol ----------
    @Test fun `obtenerRol devuelve el rol guardado`() = runTest {
        coEvery { usuarioDao.buscarPorId(3) } returns entidad(rol = "DOCENTE")
        assertEquals(Rol.DOCENTE, repo.obtenerRol(3))
    }

    @Test fun `obtenerRol asume ESTUDIANTE si el usuario no existe`() = runTest {
        coEvery { usuarioDao.buscarPorId(99) } returns null
        assertEquals(Rol.ESTUDIANTE, repo.obtenerRol(99))
    }

    // ---------- guardarAsignaturas ----------
    @Test fun `guardarAsignaturas reemplaza las anteriores sin repetir ids`() = runTest {
        coEvery { asignaturaDao.reemplazar(any(), any()) } just Runs

        repo.guardarAsignaturas(5, listOf(1, 1, 3))

        coVerify { asignaturaDao.reemplazar(5, listOf(UsuarioAsignaturaEntity(5, 1), UsuarioAsignaturaEntity(5, 3))) }
    }

    @Test fun `guardarAsignaturas con lista vacia deja al usuario sin asignaturas`() = runTest {
        coEvery { asignaturaDao.reemplazar(any(), any()) } just Runs

        repo.guardarAsignaturas(5, emptyList())

        coVerify { asignaturaDao.reemplazar(5, emptyList()) }
    }

    // ---------- obtenerAsignaturas ----------
    @Test fun `obtenerAsignaturas devuelve las del catalogo que el usuario tiene`() = runTest {
        val primera = CatalogoAsignaturas.todas().first()
        coEvery { asignaturaDao.idsDe(5) } returns listOf(primera.id)

        assertEquals(listOf(primera), repo.obtenerAsignaturas(5))
    }

    @Test fun `obtenerAsignaturas ignora ids que no estan en el catalogo`() = runTest {
        coEvery { asignaturaDao.idsDe(5) } returns listOf(9999)

        assertTrue(repo.obtenerAsignaturas(5).isEmpty())
    }
}