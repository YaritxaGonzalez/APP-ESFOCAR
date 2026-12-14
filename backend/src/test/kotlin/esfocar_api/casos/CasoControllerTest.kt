package esfocar_api.casos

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

class CasoControllerTest {
    private val repo = mock(CasoRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = CasoController(repo, usuarios)
    private val caso = Caso(8L, 3L, "Caso", "Situacion de prueba",
        listOf(Alternativa(1L, "a", true, "bien"), Alternativa(2L, "b", false, "mal")))
    private val alternativas = listOf(AlternativaEntrada("a", true, "bien"), AlternativaEntrada("b", false, "mal"))
    private val entrada = CasoEntrada("prof", 3L, "Caso", "Situacion de prueba", alternativas)

    private fun docente() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(Usuario(1L, "prof", "h", "DOCENTE", null))
    }
    private fun alumno() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(Usuario(2L, "alum", "h", "ESTUDIANTE", 1L))
    }
    private fun autor(id: Long?) {
        docente()
        cuando(repo.autorDe(8L)).thenReturn(id)
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun errorAlCrear(c: CasoEntrada): ErrorApi {
        docente()
        return errorDe { controller.crear(c) }
    }

    // deAsignatura
    @Test // N
    fun `deAsignatura devuelve los casos`() {
        alumno()
        cuando(repo.deAsignatura(3L)).thenReturn(listOf(caso))
        assertEquals(listOf(caso), controller.deAsignatura(3L, "alum"))
    }
    @Test // N
    fun `deAsignatura devuelve vacio sin casos`() {
        alumno()
        assertEquals(emptyList(), controller.deAsignatura(3L, "alum"))
    }
    @Test // N
    fun `deAsignatura rechaza un alias desconocido`() {
        errorDe { controller.deAsignatura(3L, "nadie") }
        verifyNoInteractions(repo)
    }

    // mios
    @Test // N
    fun `mios devuelve los casos del docente`() {
        docente()
        cuando(repo.deAutor(1L)).thenReturn(listOf(caso))
        assertEquals(listOf(caso), controller.mios("prof"))
    }
    @Test // N
    fun `mios devuelve vacio sin casos`() {
        docente()
        assertEquals(emptyList(), controller.mios("prof"))
    }
    @Test // N
    fun `mios rechaza estudiantes`() {
        alumno()
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.mios("alum") }.estado)
    }

    // crear
    @Test // N
    fun `crear guarda y devuelve el caso`() {
        docente()
        cuando(repo.crear(1L, entrada)).thenReturn(8L)
        cuando(repo.buscar(8L)).thenReturn(caso)
        assertEquals(caso, controller.crear(entrada))
    }
    @Test // N
    fun `crear rechaza un titulo corto`() {
        assertEquals(HttpStatus.BAD_REQUEST, errorAlCrear(entrada.copy(titulo = "ab")).estado)
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `crear rechaza estudiantes`() {
        alumno()
        errorDe { controller.crear(entrada.copy(alias = "alum")) }
        verifyNoInteractions(repo)
    }

    // editar
    @Test // N
    fun `editar actualiza el caso propio`() {
        autor(1L)
        cuando(repo.buscar(8L)).thenReturn(caso)
        assertEquals(caso, controller.editar(8L, entrada))
        verify(repo).actualizar(8L, entrada)
    }
    @Test // N
    fun `editar rechaza un caso ajeno`() {
        autor(9L)
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.editar(8L, entrada) }.estado)
    }
    @Test // N
    fun `editar valida los datos`() {
        autor(1L)
        val e = errorDe { controller.editar(8L, entrada.copy(situacion = "corta")) }
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
    }

    // eliminar
    @Test // N
    fun `eliminar borra el caso propio`() {
        autor(1L)
        controller.eliminar(8L, "prof")
        verify(repo).eliminar(8L)
    }
    @Test // N
    fun `eliminar rechaza un caso ajeno`() {
        autor(9L)
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.eliminar(8L, "prof") }.estado)
    }
    @Test // N
    fun `eliminar responde 404 si no existe`() {
        autor(null)
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.eliminar(8L, "prof") }.estado)
    }

    // responder
    @Test // N
    fun `responder registra la alternativa correcta`() {
        alumno()
        cuando(repo.buscar(8L)).thenReturn(caso)
        assertEquals(RespuestaCaso(8L, 1L, true), controller.responder(8L, RespuestaCasoEntrada("alum", 1L)))
        verify(repo).responder(2L, 8L, 1L, true)
    }
    @Test // N
    fun `responder rechaza una alternativa de otro caso`() {
        alumno()
        cuando(repo.buscar(8L)).thenReturn(caso)
        val e = errorDe { controller.responder(8L, RespuestaCasoEntrada("alum", 99L)) }
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
    }
    @Test // N
    fun `responder responde 404 si el caso no existe`() {
        alumno()
        val e = errorDe { controller.responder(8L, RespuestaCasoEntrada("alum", 1L)) }
        assertEquals(HttpStatus.NOT_FOUND, e.estado)
    }

    // respuestas
    @Test // N
    fun `respuestas devuelve las del usuario`() {
        alumno()
        val lista = listOf(RespuestaCaso(8L, 1L, true))
        cuando(repo.respuestasDe(2L)).thenReturn(lista)
        assertEquals(lista, controller.respuestas("alum"))
    }
    @Test // N
    fun `respuestas devuelve vacio sin respuestas`() {
        alumno()
        assertEquals(emptyList(), controller.respuestas("alum"))
    }
    @Test // N
    fun `respuestas rechaza un alias desconocido`() {
        errorDe { controller.respuestas("nadie") }
        verifyNoInteractions(repo)
    }

    // usuario
    @Test // N
    fun `usuario responde 401 si no existe`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.respuestas("nadie") }.estado)
    }
    @Test // N
    fun `usuario recorta el alias`() {
        alumno()
        controller.respuestas(" alum ")
        verify(usuarios).buscarPorAlias("alum")
    }
    @Test // N
    fun `usuario informa que no fue encontrado`() {
        assertEquals("Usuario no encontrado", errorDe { controller.mios("nadie") }.message)
    }

    // docente
    @Test // N
    fun `docente informa que la accion es solo para docentes`() {
        alumno()
        assertEquals("Esta acción es solo para docentes", errorDe { controller.mios("alum") }.message)
    }
    @Test // N
    fun `docente usa su id como autor`() {
        docente()
        controller.mios("prof")
        verify(repo).deAutor(1L)
    }
    @Test // N
    fun `docente se exige para eliminar`() {
        alumno()
        errorDe { controller.eliminar(8L, "alum") }
        verifyNoInteractions(repo)
    }

    // comprobarAutor
    @Test // N
    fun `comprobarAutor informa caso no encontrado`() {
        autor(null)
        assertEquals("Caso no encontrado", errorDe { controller.editar(8L, entrada) }.message)
    }
    @Test // N
    fun `comprobarAutor informa que solo el autor modifica`() {
        autor(9L)
        assertEquals("Solo el autor puede modificar este caso", errorDe { controller.editar(8L, entrada) }.message)
    }
    @Test // N
    fun `comprobarAutor consulta el caso indicado`() {
        autor(1L)
        controller.eliminar(8L, "prof")
        verify(repo).autorDe(8L)
    }

    // validar
    @Test // N
    fun `validar exige entre 2 y 4 alternativas`() {
        val e = errorAlCrear(entrada.copy(alternativas = alternativas.take(1)))
        assertEquals("Debe haber entre 2 y 4 alternativas", e.message)
    }
    @Test // N
    fun `validar exige una sola correcta`() {
        val e = errorAlCrear(entrada.copy(alternativas = alternativas.map { it.copy(correcta = true) }))
        assertEquals("Debe haber exactamente una alternativa correcta", e.message)
    }
    @Test // N
    fun `validar exige retroalimentacion`() {
        val e = errorAlCrear(entrada.copy(alternativas = alternativas.map { it.copy(retroalimentacion = " ") }))
        assertEquals("Cada alternativa necesita retroalimentación de hasta 1000 caracteres", e.message)
    }
}