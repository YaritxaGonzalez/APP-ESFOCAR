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
    fun `run no crea cuentas si las claves son menores a 8 caracteres`() {
        DatosIniciales(repo, encoder, "corta", "tambien").run(args)

        verify(repo).buscarPorAlias("admin01")
        verify(repo).buscarPorAlias("docente01")
        verifyNoMoreInteractions(repo)
        verifyNoInteractions(encoder)
    }
}