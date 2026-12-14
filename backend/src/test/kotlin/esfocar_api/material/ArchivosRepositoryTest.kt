package esfocar_api.material

import esfocar_api.JdbcFalso
import esfocar_api.quizzes.QuizRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as cuando
import java.sql.Timestamp
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchivosRepositoryTest {
    private val falso = JdbcFalso()
    private val quizzes = mock(QuizRepository::class.java)
    private val repo = ArchivosRepository(falso.jdbc, quizzes)
    private val fecha = Timestamp.valueOf("2026-01-01 10:00:00")
    private val esperado = ArchivoResumen(55L, 3L, "a.pdf", "application/pdf", 9L, "2026-01-01T10:00")

    private fun fila(nombre: String? = "a.pdf", mime: String? = "application/pdf", cuando: Timestamp? = fecha) =
        mapOf<String, Any?>("id" to 55L, "asignatura_id" to 3L, "nombre" to nombre,
            "mime" to mime, "tamano" to 9L, "actualizado" to cuando)

    private fun guardar(datos: ByteArray = ByteArray(2)): Long {
        cuando(quizzes.unidadPorDefecto(3L)).thenReturn(20L)
        return repo.guardar(1L, 3L, "a.pdf", "application/pdf", datos)
    }

    // guardar
    @Test // R
    fun `guardar retira el archivo anterior, inserta el nuevo y devuelve su id`() {
        falso.valor("INSERT INTO documento", 55L)
        assertEquals(55L, guardar())
        val sql = falso.llamadas.map { it.sql }
        assertTrue(sql.indexOfFirst { it.startsWith("UPDATE documento") } <
                sql.indexOfFirst { it.startsWith("INSERT INTO documento") })
    }
    @Test // R
    fun `guardar cuelga el documento de la unidad por defecto de la asignatura`() {
        falso.valor("INSERT INTO documento", 56L)
        val datos = "hola!".toByteArray()
        guardar(datos)
        verify(quizzes).unidadPorDefecto(3L)
        val p = falso.llamada("INSERT INTO documento").parametros
        assertEquals(listOf<Any?>(20L, 1L, "a.pdf", "application/pdf", 5L), p.take(5))
        assertContentEquals(datos, p[5] as ByteArray)
    }
    @Test // N
    fun `guardar falla si la base no devuelve id`() {
        assertFailsWith<NullPointerException> { guardar() }
    }

    // retirar
    @Test // R
    fun `retirar hace borrado logico y devuelve las filas afectadas`() {
        falso.regla("UPDATE documento SET eliminado = 1") { 2 }
        assertEquals(2, repo.retirar(1L, 3L, "a.pdf"))
        assertEquals(listOf<Any?>(1L, "a.pdf", 3L), falso.llamada("UPDATE documento").parametros)
    }
    @Test // R
    fun `retirar sin coincidencias devuelve 0`() {
        assertEquals(0, repo.retirar(1L, 3L, "no-existe.pdf"))
    }
    @Test // N
    fun `retirar nunca borra filas`() {
        repo.retirar(1L, 3L, "a.pdf")
        assertTrue(falso.llamadas.none { it.sql.contains("DELETE") })
    }

    // deAsignatura
    @Test // R
    fun `deAsignatura convierte las filas en resumenes`() {
        falso.consulta("u.asignatura_id = ?", fila())
        assertEquals(listOf(esperado), repo.deAsignatura(3L))
    }
    @Test // R
    fun `deAsignatura usa valores por defecto cuando faltan nombre, mime o fecha`() {
        falso.consulta("u.asignatura_id = ?", fila(null, null, null))
        assertEquals(
            listOf(esperado.copy(nombre = "archivo", mime = "application/octet-stream", actualizado = "")),
            repo.deAsignatura(3L)
        )
    }
    @Test // N
    fun `deAsignatura excluye eliminados y no lee el contenido`() {
        repo.deAsignatura(3L)
        val sql = falso.llamadas.single().sql
        assertTrue(sql.contains("d.eliminado = 0"))
        assertTrue(!sql.contains("contenido"))
    }

    // deAutor
    @Test // N
    fun `deAutor convierte las filas`() {
        falso.consulta("d.autor_id = ?", fila())
        assertEquals(listOf(esperado), repo.deAutor(1L))
    }
    @Test // N
    fun `deAutor devuelve vacio`() {
        assertTrue(repo.deAutor(1L).isEmpty())
    }
    @Test // N
    fun `deAutor consulta por el autor sin eliminados`() {
        repo.deAutor(1L)
        val llamada = falso.llamada("d.autor_id = ?")
        assertTrue(llamada.sql.contains("d.eliminado = 0"))
        assertEquals(listOf<Any?>(1L), llamada.parametros)
    }

    // resumen
    @Test // R
    fun `resumen devuelve el archivo pedido`() {
        falso.consulta("WHERE d.id = ?", fila())
        assertEquals(esperado, repo.resumen(55L))
    }
    @Test // R
    fun `resumen devuelve null si el archivo no existe`() {
        assertNull(repo.resumen(999L))
    }
    @Test // N
    fun `resumen consulta por id`() {
        repo.resumen(55L)
        assertEquals(listOf<Any?>(55L), falso.llamadas.single().parametros)
    }

    // contenido
    @Test // R
    fun `contenido devuelve nombre, tipo y bytes`() {
        val datos = "pdf".toByteArray()
        falso.consulta("SELECT nombre, mime, contenido",
            mapOf("nombre" to "clase.pdf", "mime" to "application/pdf", "contenido" to datos))
        val c = repo.contenido(55L)!!
        assertEquals("clase.pdf", c.nombre)
        assertEquals("application/pdf", c.mime)
        assertContentEquals(datos, c.bytes)
    }
    @Test // R
    fun `contenido usa valores por defecto si las columnas son nulas`() {
        falso.consulta("SELECT nombre, mime, contenido",
            mapOf("nombre" to null, "mime" to null, "contenido" to null))
        val c = repo.contenido(55L)!!
        assertEquals("archivo", c.nombre)
        assertEquals("application/octet-stream", c.mime)
        assertEquals(0, c.bytes.size)
    }
    @Test // N
    fun `contenido devuelve null si no existe`() {
        assertNull(repo.contenido(999L))
    }
}