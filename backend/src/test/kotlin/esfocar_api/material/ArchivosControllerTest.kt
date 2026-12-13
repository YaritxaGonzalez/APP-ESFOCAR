package esfocar_api.material

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import esfocar_api.quizzes.QuizRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ArchivosControllerTest {
    private val repo = mock(ArchivosRepository::class.java)
    private val quizzes = mock(QuizRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = ArchivosController(repo, quizzes, usuarios)
    private val bytes = "contenido".toByteArray()
    private val resumen = ArchivoResumen(55L, 3L, "Apunte 1.pdf", "application/pdf", 9L, "2026-01-01T10:00")

    private fun docente() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(Usuario(1L, "prof", "h", "DOCENTE", null))
    }
    private fun alumno() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(Usuario(2L, "alum", "h", "ESTUDIANTE", 1L))
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun archivo(mime: String = "application/pdf", datos: ByteArray = bytes) =
        MockMultipartFile("archivo", "apunte.pdf", mime, datos)
    private fun listoParaSubir(nombre: String = "Apunte 1.pdf", mime: String = "application/pdf") {
        docente()
        cuando(quizzes.asignaturaExiste(3L)).thenReturn(true)
        cuando(repo.guardar(1L, 3L, nombre, mime, bytes)).thenReturn(55L)
        cuando(repo.resumen(55L)).thenReturn(resumen)
    }

    // subir
    @Test // R
    fun `subir un PDF valido responde 201 con el resumen`() {
        listoParaSubir()
        val r = controller.subir("prof", 3L, "Apunte 1.pdf", archivo())
        assertEquals(HttpStatus.CREATED, r.statusCode)
        assertEquals(resumen, r.body)
    }
    @Test // R
    fun `subir un tipo de archivo no permitido responde 400`() {
        listoParaSubir()
        val e = errorDe { controller.subir("prof", 3L, null, archivo("application/x-msdownload")) }
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `subir limpia la ruta y los caracteres raros`() {
        listoParaSubir("informe_1_.pdf")
        controller.subir("prof", 3L, "../../informe#1?.pdf", archivo())
        verify(repo).guardar(1L, 3L, "informe_1_.pdf", "application/pdf", bytes)
    }

    // listar
    @Test // R
    fun `listar devuelve el material de la asignatura a un usuario registrado`() {
        alumno()
        cuando(repo.deAsignatura(3L)).thenReturn(listOf(resumen))
        assertEquals(listOf(resumen), controller.listar(3L, "alum"))
    }
    @Test // R
    fun `listar con alias desconocido responde 401`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.listar(3L, "nadie") }.estado)
    }
    @Test // N
    fun `listar devuelve vacio sin material`() {
        alumno()
        assertEquals(emptyList(), controller.listar(3L, "alum"))
    }

    // mios
    @Test // N
    fun `mios devuelve el material del docente`() {
        docente()
        cuando(repo.deAutor(1L)).thenReturn(listOf(resumen))
        assertEquals(listOf(resumen), controller.mios("prof"))
    }
    @Test // N
    fun `mios devuelve vacio sin material`() {
        docente()
        assertEquals(emptyList(), controller.mios("prof"))
    }
    @Test // N
    fun `mios rechaza estudiantes`() {
        alumno()
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.mios("alum") }.estado)
    }

    // descargar
    @Test // R
    fun `descargar devuelve los bytes con su tipo y nombre`() {
        alumno()
        cuando(repo.contenido(55L)).thenReturn(ArchivoContenido("clase.pdf", "application/pdf", bytes))
        val r = controller.descargar(55L, "alum")
        assertContentEquals(bytes, r.body)
        assertEquals(MediaType.APPLICATION_PDF, r.headers.contentType)
        assertEquals("clase.pdf", r.headers.contentDisposition.filename)
    }
    @Test // R
    fun `descargar un material que no existe responde 404`() {
        alumno()
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.descargar(55L, "alum") }.estado)
    }
    @Test // N
    fun `descargar usa octet-stream si el tipo es invalido`() {
        alumno()
        cuando(repo.contenido(55L)).thenReturn(ArchivoContenido("x", "no-valido", bytes))
        assertEquals(MediaType.APPLICATION_OCTET_STREAM, controller.descargar(55L, "alum").headers.contentType)
    }

    // retirar
    @Test // R
    fun `retirar pide al repositorio quitar el archivo del docente`() {
        docente()
        controller.retirar("prof", 3L, "a.pdf")
        verify(repo).retirar(1L, 3L, "a.pdf")
    }
    @Test // R
    fun `retirar con una cuenta de estudiante responde 403`() {
        alumno()
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.retirar("alum", 3L, "a.pdf") }.estado)
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `retirar con alias desconocido no modifica nada`() {
        errorDe { controller.retirar("nadie", 3L, "a.pdf") }
        verifyNoInteractions(repo)
    }

    // usuario
    @Test // N
    fun `usuario informa que no fue encontrado`() {
        assertEquals("Usuario no encontrado", errorDe { controller.listar(3L, "nadie") }.message)
    }
    @Test // N
    fun `usuario recorta el alias`() {
        alumno()
        controller.listar(3L, " alum ")
        verify(usuarios).buscarPorAlias("alum")
    }
    @Test // N
    fun `usuario se exige antes de descargar`() {
        errorDe { controller.descargar(55L, "nadie") }
        verifyNoInteractions(repo)
    }

    // usuarioConRol
    @Test // N
    fun `usuarioConRol informa que es solo para docentes`() {
        alumno()
        assertEquals("Esta acción es solo para docentes", errorDe { controller.mios("alum") }.message)
    }
    @Test // N
    fun `usuarioConRol responde 401 antes de evaluar el rol`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.mios("nadie") }.estado)
    }
    @Test // N
    fun `usuarioConRol permite al docente`() {
        docente()
        controller.mios("prof")
        verify(repo).deAutor(1L)
    }
}