package esfocar_api.material

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentoPersonalRepositoryTest {
    private val falso = JdbcFalso()
    private val repo = DocumentoPersonalRepository(falso.jdbc)
    private val bytes = "abc".toByteArray()
    private val doc = DocumentoPersonal(6L, "a.pdf", "application/pdf", 3L)

    private fun existente() = falso.consulta("SELECT id, nombre, mime, tamano",
        mapOf("id" to 6L, "nombre" to "a.pdf", "mime" to "application/pdf", "tamano" to 3L))
    private fun guardar(nombre: String = "a.pdf") = repo.guardar(2L, nombre, "application/pdf", bytes)

    // deUsuario
    @Test // N
    fun `deUsuario convierte las filas`() {
        existente()
        assertEquals(listOf(doc), repo.deUsuario(2L))
    }
    @Test // N
    fun `deUsuario devuelve vacio`() {
        assertTrue(repo.deUsuario(2L).isEmpty())
    }
    @Test // N
    fun `deUsuario filtra por usuario`() {
        repo.deUsuario(2L)
        assertEquals(listOf<Any?>(2L), falso.llamadas.single().parametros)
    }

    // guardar
    @Test // N
    fun `guardar inserta un documento nuevo`() {
        falso.valor("INSERT INTO documento_personal", 6L)
        assertEquals(doc, guardar())
    }
    @Test // N
    fun `guardar no duplica el mismo nombre y tamano`() {
        existente()
        assertEquals(doc, guardar())
        assertTrue(falso.llamadasA("INSERT").isEmpty())
    }
    @Test // N
    fun `guardar falla si la base no devuelve id`() {
        assertFailsWith<NullPointerException> { guardar("b.pdf") }
    }

    // contenido
    @Test // N
    fun `contenido devuelve el archivo`() {
        falso.consulta("SELECT nombre, mime, contenido",
            mapOf("nombre" to "a.pdf", "mime" to "application/pdf", "contenido" to bytes))
        assertContentEquals(bytes, repo.contenido(6L, 2L)?.bytes)
    }
    @Test // N
    fun `contenido devuelve null si no existe`() {
        assertNull(repo.contenido(6L, 2L))
    }
    @Test // N
    fun `contenido exige id y propietario`() {
        repo.contenido(6L, 2L)
        assertEquals(listOf<Any?>(6L, 2L), falso.llamadas.single().parametros)
    }

    // eliminar
    @Test // N
    fun `eliminar envia id y propietario`() {
        repo.eliminar(6L, 2L)
        assertEquals(listOf<Any?>(6L, 2L), falso.llamada("DELETE FROM documento_personal").parametros)
    }
    @Test // N
    fun `eliminar restringe por usuario`() {
        repo.eliminar(6L, 2L)
        assertTrue(falso.llamadas.single().sql.contains("usuario_id = ?"))
    }
    @Test // N
    fun `eliminar propaga el error`() {
        falso.regla("DELETE") { throw IllegalStateException("sin BD") }
        assertFailsWith<IllegalStateException> { repo.eliminar(6L, 2L) }
    }
}