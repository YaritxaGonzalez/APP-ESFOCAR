package esfocar_api.unidades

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

class UnidadControllerTest {
    private val repo = mock(UnidadRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = UnidadController(repo, usuarios)
    private val unidad = Unidad(4L, 3L, 1, "General", null)

    private fun registrado(rol: String = "DOCENTE") {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(Usuario(1L, "prof", "h", rol, null))
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun mover(tipo: String = "quiz") = controller.mover(4L, MoverContenido("prof", tipo, 7L))
    private fun preparar(resultado: Boolean) {
        registrado()
        cuando(repo.asignaturaDe(4L)).thenReturn(3L)
        cuando(repo.mover("QUIZ", 7L, 4L, 3L, 1L)).thenReturn(resultado)
    }

    // listar
    @Test // N
    fun `listar devuelve las unidades`() {
        registrado()
        cuando(repo.deAsignatura(3L)).thenReturn(listOf(unidad))
        assertEquals(listOf(unidad), controller.listar(3L, "prof"))
    }
    @Test // N
    fun `listar permite estudiantes`() {
        registrado("ESTUDIANTE")
        assertEquals(emptyList(), controller.listar(3L, "prof"))
        verify(repo).deAsignatura(3L)
    }
    @Test // N
    fun `listar rechaza un alias desconocido`() {
        errorDe { controller.listar(3L, "nadie") }
        verifyNoInteractions(repo)
    }

    // mover
    @Test // N
    fun `mover convierte el tipo a mayusculas`() {
        preparar(true)
        mover()
        verify(repo).mover("QUIZ", 7L, 4L, 3L, 1L)
    }
    @Test // N
    fun `mover responde 404 si la unidad no existe`() {
        registrado()
        cuando(repo.asignaturaDe(4L)).thenReturn(null)
        assertEquals(HttpStatus.NOT_FOUND, errorDe { mover() }.estado)
    }
    @Test // N
    fun `mover responde 400 si el repositorio no mueve`() {
        preparar(false)
        assertEquals(HttpStatus.BAD_REQUEST, errorDe { mover() }.estado)
    }

    // usuario
    @Test // N
    fun `usuario responde 401 si no existe`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { mover() }.estado)
    }
    @Test // N
    fun `usuario recorta el alias`() {
        registrado()
        controller.listar(3L, " prof ")
        verify(usuarios).buscarPorAlias("prof")
    }
    @Test // N
    fun `usuario estudiante no puede mover`() {
        registrado("ESTUDIANTE")
        assertEquals(HttpStatus.FORBIDDEN, errorDe { mover() }.estado)
        verifyNoInteractions(repo)
    }
}