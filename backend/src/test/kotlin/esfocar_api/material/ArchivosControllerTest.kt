package esfocar_api.material

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import esfocar_api.quizzes.QuizRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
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

    private val docente = Usuario(1L, "prof", "h", "DOCENTE", null)
    private val alumno = Usuario(2L, "alum", "h", "ESTUDIANTE", 10L)

    private fun resumen() = ArchivoResumen(55L, 3L, "Apunte 1.pdf", "application/pdf", 9L, "2026-01-01T10:00")

    private fun estadoDelError(bloque: () -> Unit): HttpStatus = assertFailsWith<ErrorApi>(block = bloque).estado

    // ---------- subir ----------
    @Test
    fun `subir un PDF valido responde 201 con el resumen`() {
        val bytes = "contenido".toByteArray()
        val archivo = MockMultipartFile("archivo", "apunte.pdf", "application/pdf", bytes)
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(quizzes.asignaturaExiste(3L)).thenReturn(true)
        cuando(repo.guardar(1L, 3L, "Apunte 1.pdf", "application/pdf", bytes)).thenReturn(55L)
        cuando(repo.resumen(55L)).thenReturn(resumen())

        val r = controller.subir("prof", 3L, "Apunte 1.pdf", archivo)

        assertEquals(HttpStatus.CREATED, r.statusCode)
        assertEquals(resumen(), r.body)
    }

    @Test
    fun `subir un tipo de archivo no permitido responde 400`() {
        val archivo = MockMultipartFile("archivo", "virus.exe", "application/x-msdownload", ByteArray(5))
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(quizzes.asignaturaExiste(3L)).thenReturn(true)

        assertEquals(HttpStatus.BAD_REQUEST, estadoDelError { controller.subir("prof", 3L, null, archivo) })
    }

    // ---------- listar ----------
    @Test
    fun `listar devuelve el material de la asignatura a un usuario registrado`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        cuando(repo.deAsignatura(3L)).thenReturn(listOf(resumen()))

        assertEquals(listOf(resumen()), controller.listar(3L, "alum"))
    }

    @Test
    fun `listar con alias desconocido responde 401`() {
        assertEquals(HttpStatus.UNAUTHORIZED, estadoDelError { controller.listar(3L, "nadie") })
    }

    // ---------- descargar ----------
    @Test
    fun `descargar devuelve los bytes con su tipo y nombre`() {
        val bytes = "pdf".toByteArray()
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        cuando(repo.contenido(55L)).thenReturn(ArchivoContenido("clase.pdf", "application/pdf", bytes))

        val r = controller.descargar(55L, "alum")

        assertEquals(HttpStatus.OK, r.statusCode)
        assertContentEquals(bytes, r.body)
        assertEquals(MediaType.APPLICATION_PDF, r.headers.contentType)
        assertEquals("clase.pdf", r.headers.contentDisposition.filename)
    }

    @Test
    fun `descargar un material que no existe responde 404`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        assertEquals(HttpStatus.NOT_FOUND, estadoDelError { controller.descargar(55L, "alum") })
    }

    // ---------- retirar ----------
    @Test
    fun `retirar pide al repositorio quitar el archivo del docente`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)

        controller.retirar("prof", 3L, "a.pdf")

        verify(repo).retirar(1L, 3L, "a.pdf")
    }

    @Test
    fun `retirar con una cuenta de estudiante responde 403`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        assertEquals(HttpStatus.FORBIDDEN, estadoDelError { controller.retirar("alum", 3L, "a.pdf") })
    }
}