package esfocar_api.auth

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthControllerTest {

    private val repo = mock(UsuarioRepository::class.java)
    private val encoder = mock(PasswordEncoder::class.java).also {
        cuando(it.encode("relleno-no-se-usa")).thenReturn("hash-relleno")
    }
    private val controller = AuthController(repo, encoder)

    // ---------- registro ----------
    @Test
    fun `registro de estudiante valido devuelve 201 y el usuario creado`() {
        cuando(encoder.encode("clave1234")).thenReturn("hash-1234")
        cuando(repo.seccionIdPorCodigo("SEC-A-2026")).thenReturn(10L)
        cuando(repo.crear("cadete01", "hash-1234", "ESTUDIANTE", 10L)).thenReturn(5L)

        val r = controller.registro(RegistroRequest("cadete01", "clave1234", "sec-a-2026"))

        assertEquals(HttpStatus.CREATED, r.statusCode)
        assertEquals(UsuarioResponse(5L, "cadete01", "ESTUDIANTE", 10L), r.body)
    }

    @Test
    fun `registro con alias demasiado corto devuelve 400`() {
        val r = controller.registro(RegistroRequest("ab", "clave1234", "SEC-A-2026"))

        assertEquals(HttpStatus.BAD_REQUEST, r.statusCode)
        assertTrue((r.body as Map<*, *>).containsKey("error"))
    }

    // ---------- login ----------
    @Test
    fun `login con credenciales correctas devuelve 200 y el usuario`() {
        cuando(repo.buscarPorAlias("cadete01"))
            .thenReturn(Usuario(5L, "cadete01", "hash-1234", "ESTUDIANTE", 10L))
        cuando(encoder.matches("clave1234", "hash-1234")).thenReturn(true)

        val r = controller.login(LoginRequest(" cadete01 ", "clave1234"))

        assertEquals(HttpStatus.OK, r.statusCode)
        assertEquals(UsuarioResponse(5L, "cadete01", "ESTUDIANTE", 10L), r.body)
    }

    @Test
    fun `login con usuario inexistente devuelve 401 y compara contra el hash de relleno`() {
        val r = controller.login(LoginRequest("fantasma", "cualquiera1"))

        assertEquals(HttpStatus.UNAUTHORIZED, r.statusCode)
        verify(encoder).matches("cualquiera1", "hash-relleno")
    }
}