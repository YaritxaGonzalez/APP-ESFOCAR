package esfocar_api.material

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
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

class DocumentoPersonalControllerTest {
    private val repo = mock(DocumentoPersonalRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = DocumentoPersonalController(repo, usuarios)
    private val bytes = "abc".toByteArray()
    private val doc = DocumentoPersonal(6L, "a.pdf", "application/pdf", 3L)

    private fun registrado() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(Usuario(2L, "alum", "h", "ESTUDIANTE", 1L))
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun archivo(datos: ByteArray = bytes, mime: String = "application/pdf") =
        MockMultipartFile("archivo", "a.pdf", mime, datos)

    // listar
    @Test // N
    fun `listar devuelve los documentos propios`() {
        registrado()
        cuando(repo.deUsuario(2L)).thenReturn(listOf(doc))
        assertEquals(listOf(doc), controller.listar("alum"))
    }
    @Test // N
    fun `listar devuelve vacio sin documentos`() {
        registrado()
        assertEquals(emptyList(), controller.listar("alum"))
    }
    @Test // N
    fun `listar rechaza un alias desconocido`() {
        errorDe { controller.listar("nadie") }
        verifyNoInteractions(repo)
    }

    // subir
    @Test // N
    fun `subir guarda con nombre y tipo limpios`() {
        registrado()
        cuando(repo.guardar(2L, "a.pdf", "application/pdf", bytes)).thenReturn(doc)
        val r = controller.subir("alum", "../a.pdf", archivo(mime = "application/pdf; x=1"))
        assertEquals(HttpStatus.CREATED, r.statusCode)
        assertEquals(doc, r.body)
    }
    @Test // N
    fun `subir rechaza un archivo vacio`() {
        registrado()
        val e = errorDe { controller.subir("alum", "a.pdf", archivo(ByteArray(0))) }
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `subir rechaza mas de 10 MB`() {
        registrado()
        val e = errorDe { controller.subir("alum", "a.pdf", archivo(ByteArray(10 * 1024 * 1024 + 1))) }
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, e.estado)
    }

    // descargar
    @Test // N
    fun `descargar devuelve los bytes`() {
        registrado()
        cuando(repo.contenido(6L, 2L)).thenReturn(ArchivoContenido("a.pdf", "application/pdf", bytes))
        val r = controller.descargar(6L, "alum")
        assertContentEquals(bytes, r.body)
        assertEquals(MediaType.APPLICATION_OCTET_STREAM, r.headers.contentType)
    }
    @Test // N
    fun `descargar un documento ajeno o inexistente responde 404`() {
        registrado()
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.descargar(6L, "alum") }.estado)
    }
    @Test // N
    fun `descargar rechaza un alias desconocido`() {
        errorDe { controller.descargar(6L, "nadie") }
        verifyNoInteractions(repo)
    }

    // eliminar
    @Test // N
    fun `eliminar borra el documento del usuario`() {
        registrado()
        controller.eliminar(6L, "alum")
        verify(repo).eliminar(6L, 2L)
    }
    @Test // N
    fun `eliminar rechaza un alias desconocido`() {
        errorDe { controller.eliminar(6L, "nadie") }
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `eliminar propaga el error del repositorio`() {
        registrado()
        cuando(repo.eliminar(6L, 2L)).thenThrow(IllegalStateException("sin BD"))
        assertFailsWith<IllegalStateException> { controller.eliminar(6L, "alum") }
    }

    // idDe
    @Test // N
    fun `idDe responde 401 si no existe`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.listar("nadie") }.estado)
    }
    @Test // N
    fun `idDe recorta el alias`() {
        registrado()
        controller.listar(" alum ")
        verify(usuarios).buscarPorAlias("alum")
    }
    @Test // N
    fun `idDe entrega el id al repositorio`() {
        registrado()
        controller.listar("alum")
        verify(repo).deUsuario(2L)
    }
}