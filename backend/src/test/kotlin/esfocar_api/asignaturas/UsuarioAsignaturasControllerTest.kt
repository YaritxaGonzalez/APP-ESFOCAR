package esfocar_api.asignaturas

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UsuarioAsignaturasControllerTest {
    private val asignaturas = mock(AsignaturaRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = UsuarioAsignaturasController(asignaturas, usuarios)
    private val redes = Asignatura(1L, "Redes", null)

    private fun registrado() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(Usuario(5L, "alum", "h", "ESTUDIANTE", 1L))
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun reemplazar(ids: List<Long>) = controller.reemplazar("alum", AsignaturasUsuarioRequest(ids))

    // listar
    @Test // N
    fun `listar devuelve las asignaturas del usuario`() {
        registrado()
        cuando(asignaturas.deUsuario(5L)).thenReturn(listOf(redes))
        assertEquals(listOf(redes), controller.listar("alum"))
    }
    @Test // N
    fun `listar devuelve vacio sin inscripciones`() {
        registrado()
        assertEquals(emptyList(), controller.listar("alum"))
    }
    @Test // N
    fun `listar con alias desconocido no consulta asignaturas`() {
        errorDe { controller.listar("nadie") }
        verifyNoInteractions(asignaturas)
    }

    // reemplazar
    @Test // N
    fun `reemplazar quita ids repetidos`() {
        registrado()
        cuando(asignaturas.todas()).thenReturn(listOf(redes))
        cuando(asignaturas.deUsuario(5L)).thenReturn(listOf(redes))
        assertEquals(listOf(redes), reemplazar(listOf(1L, 1L)))
        verify(asignaturas).reemplazarDeUsuario(5L, listOf(1L))
    }
    @Test // N
    fun `reemplazar rechaza una asignatura inexistente`() {
        registrado()
        cuando(asignaturas.todas()).thenReturn(listOf(redes))
        assertEquals("Alguna asignatura no existe", errorDe { reemplazar(listOf(99L)) }.message)
    }
    @Test // N
    fun `reemplazar rechaza mas de 50`() {
        registrado()
        assertEquals("Demasiadas asignaturas", errorDe { reemplazar(List(51) { it.toLong() }) }.message)
        verifyNoInteractions(asignaturas)
    }

    // usuario
    @Test // N
    fun `usuario responde 401 si no existe`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.listar("nadie") }.estado)
    }
    @Test // N
    fun `usuario recorta el alias`() {
        registrado()
        controller.listar(" alum ")
        verify(usuarios).buscarPorAlias("alum")
    }
    @Test // N
    fun `usuario informa el mensaje de no encontrado`() {
        assertEquals("Usuario no encontrado", errorDe { reemplazar(emptyList()) }.message)
    }
}