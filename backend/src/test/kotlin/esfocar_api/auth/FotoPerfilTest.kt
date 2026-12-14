package esfocar_api.auth

import esfocar_api.JdbcFalso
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FotoPerfilRepositoryTest {
    private val falso = JdbcFalso()
    private val repo = FotoPerfilRepository(falso.jdbc)

    // buscar
    @Test // N
    fun `buscar devuelve los bytes`() {
        val bytes = byteArrayOf(1, 2)
        falso.consulta("FROM foto_perfil", mapOf("contenido" to bytes))
        assertContentEquals(bytes, repo.buscar(5L)?.contenido)
    }
    @Test // N
    fun `buscar distingue una foto quitada`() {
        falso.consulta("FROM foto_perfil", mapOf("contenido" to null))
        val fila = assertNotNull(repo.buscar(5L))
        assertNull(fila.contenido)
    }
    @Test // N
    fun `buscar devuelve null si nunca se subio`() {
        assertNull(repo.buscar(5L))
    }

    // guardar
    @Test // N
    fun `guardar envia usuario y contenido`() {
        val bytes = byteArrayOf(3)
        repo.guardar(5L, bytes)
        assertEquals(listOf<Any?>(5L, bytes), falso.llamada("INSERT INTO foto_perfil").parametros)
    }
    @Test // N
    fun `guardar admite contenido null`() {
        repo.guardar(5L, null)
        assertEquals(listOf<Any?>(5L, null), falso.llamada("INSERT INTO foto_perfil").parametros)
    }
    @Test // N
    fun `guardar reemplaza si ya existe`() {
        repo.guardar(5L, null)
        assertTrue(falso.llamadas.single().sql.contains("ON CONFLICT (usuario_id) DO UPDATE"))
    }
}

class FotoPerfilControllerTest {
    private val fotos = mock(FotoPerfilRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = FotoPerfilController(fotos, usuarios)

    private fun registrado() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(Usuario(1L, "prof", "h", "DOCENTE", null))
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun archivo(bytes: ByteArray) = MockMultipartFile("archivo", "f.jpg", "image/jpeg", bytes)

    // ver
    @Test // N
    fun `ver devuelve 200 con la imagen`() {
        registrado()
        val bytes = byteArrayOf(1)
        cuando(fotos.buscar(1L)).thenReturn(FilaFoto(bytes))
        val r = controller.ver("prof")
        assertEquals(HttpStatus.OK, r.statusCode)
        assertEquals(MediaType.IMAGE_JPEG, r.headers.contentType)
        assertContentEquals(bytes, r.body)
    }
    @Test // N
    fun `ver devuelve 204 si la quitaron`() {
        registrado()
        cuando(fotos.buscar(1L)).thenReturn(FilaFoto(null))
        assertEquals(HttpStatus.NO_CONTENT, controller.ver("prof").statusCode)
    }
    @Test // N
    fun `ver devuelve 404 si nunca se subio`() {
        registrado()
        assertEquals(HttpStatus.NOT_FOUND, controller.ver("prof").statusCode)
    }

    // subir
    @Test // N
    fun `subir guarda la foto`() {
        registrado()
        val bytes = byteArrayOf(1, 2)
        controller.subir("prof", archivo(bytes))
        verify(fotos).guardar(1L, bytes)
    }
    @Test // N
    fun `subir rechaza un archivo vacio`() {
        assertEquals(HttpStatus.BAD_REQUEST, errorDe { controller.subir("prof", archivo(ByteArray(0))) }.estado)
        verifyNoInteractions(fotos)
    }
    @Test // N
    fun `subir rechaza mas de 2 MB`() {
        val grande = archivo(ByteArray(2 * 1024 * 1024 + 1))
        assertEquals(HttpStatus.BAD_REQUEST, errorDe { controller.subir("prof", grande) }.estado)
        verifyNoInteractions(fotos)
    }

    // quitar
    @Test // N
    fun `quitar guarda null`() {
        registrado()
        controller.quitar("prof")
        verify(fotos).guardar(1L, null)
    }
    @Test // N
    fun `quitar con alias desconocido no toca las fotos`() {
        errorDe { controller.quitar("nadie") }
        verifyNoInteractions(fotos)
    }
    @Test // N
    fun `quitar propaga el error del repositorio`() {
        registrado()
        cuando(fotos.guardar(1L, null)).thenThrow(IllegalStateException("sin BD"))
        assertFailsWith<IllegalStateException> { controller.quitar("prof") }
    }

    // idDe
    @Test // N
    fun `idDe responde 401 con alias desconocido`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.ver("nadie") }.estado)
    }
    @Test // N
    fun `idDe recorta el alias`() {
        registrado()
        controller.ver("  prof ")
        verify(usuarios).buscarPorAlias("prof")
    }
    @Test // N
    fun `idDe usa el id del usuario`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(Usuario(9L, "alum", "h", "ESTUDIANTE", 1L))
        controller.quitar("alum")
        verify(fotos).guardar(9L, null)
    }
}