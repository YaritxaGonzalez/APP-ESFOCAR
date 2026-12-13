package esfocar_api.auth

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.boot.ApplicationArguments
import org.springframework.security.crypto.password.PasswordEncoder

class DatosInicialesTest {

    private val repo = mock(UsuarioRepository::class.java)
    private val encoder = mock(PasswordEncoder::class.java)
    private val args = mock(ApplicationArguments::class.java)

    private fun existente(alias: String, rol: String) =
        cuando(repo.buscarPorAlias(alias)).thenReturn(Usuario(1L, alias, "h", rol, null))

    // ---------- run ----------
    @Test
    fun `run crea la cuenta admin y la docente cuando no existen`() {
        cuando(encoder.encode("clave-admin-1")).thenReturn("h-admin")
        cuando(encoder.encode("clave-doc-123")).thenReturn("h-doc")
        cuando(repo.crear("admin01", "h-admin", "ADMIN", null)).thenReturn(1L)
        cuando(repo.crear("docente01", "h-doc", "DOCENTE", null)).thenReturn(2L)

        DatosIniciales(repo, encoder, "clave-admin-1", "clave-doc-123").run(args)

        verify(repo).crear("admin01", "h-admin", "ADMIN", null)
        verify(repo).crear("docente01", "h-doc", "DOCENTE", null)
        verify(repo).asignarDocenteASeccionA(2L)
    }

    @Test
    fun `run no vuelve a crear cuentas existentes`() {
        existente("admin01", "ADMIN")
        existente("docente01", "DOCENTE")

        DatosIniciales(repo, encoder, "clave-admin-1", "clave-doc-123").run(args)

        verify(repo).buscarPorAlias("admin01")
        verify(repo).buscarPorAlias("docente01")
        verifyNoMoreInteractions(repo)
        verifyNoInteractions(encoder)
    }

    @Test
    fun `run no propaga el error si la base no responde`() {
        cuando(repo.buscarPorAlias("admin01")).thenThrow(RuntimeException("sin conexion"))

        DatosIniciales(repo, encoder, "clave-admin-1", "clave-doc-123").run(args)

        verify(repo).buscarPorAlias("admin01")
        verifyNoMoreInteractions(repo)
    }

    // ---------- sembrar (privado, a traves de run) ----------
    @Test
    fun `sembrar omite las cuentas con claves menores a 8 caracteres`() {
        DatosIniciales(repo, encoder, "corta", "1234567").run(args)

        verify(repo).buscarPorAlias("admin01")
        verify(repo).buscarPorAlias("docente01")
        verifyNoMoreInteractions(repo)
        verifyNoInteractions(encoder)
    }

    @Test
    fun `sembrar acepta una clave de exactamente 8 caracteres`() {
        cuando(encoder.encode("12345678")).thenReturn("h8")
        existente("docente01", "DOCENTE")

        DatosIniciales(repo, encoder, "12345678", "12345678").run(args)

        verify(repo).crear("admin01", "h8", "ADMIN", null)
    }

    @Test
    fun `sembrar crea solo el docente si el admin ya existe`() {
        existente("admin01", "ADMIN")
        cuando(encoder.encode("clave-doc-123")).thenReturn("h-doc")
        cuando(repo.crear("docente01", "h-doc", "DOCENTE", null)).thenReturn(2L)

        DatosIniciales(repo, encoder, "clave-admin-1", "clave-doc-123").run(args)

        verify(repo).buscarPorAlias("admin01")
        verify(repo).buscarPorAlias("docente01")
        verify(repo).crear("docente01", "h-doc", "DOCENTE", null)
        verify(repo).asignarDocenteASeccionA(2L)
        verifyNoMoreInteractions(repo)
    }
}