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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchivosRepositoryTest {

    private val falso = JdbcFalso()
    private val quizzes = mock(QuizRepository::class.java)
    private val repo = ArchivosRepository(falso.jdbc, quizzes)

    private val fecha = Timestamp.valueOf("2026-01-01 10:00:00")

    // ---------- guardar ----------
    @Test
    fun `guardar retira el archivo anterior, inserta el nuevo y devuelve su id`() {
        val bytes = "hola!".toByteArray()
        cuando(quizzes.unidadPorDefecto(3L)).thenReturn(20L)
        falso.valor("INSERT INTO documento", 55L)
        falso.regla("UPDATE documento") { 1 }

        val id = repo.guardar(1L, 3L, "a.pdf", "application/pdf", bytes)

        assertEquals(55L, id)
        val parametros = falso.llamada("INSERT INTO documento").parametros
        assertEquals(listOf<Any?>(20L, 1L, "a.pdf", "application/pdf", 5L), parametros.take(5))
        assertContentEquals(bytes, parametros[5] as ByteArray)
        val orden = falso.llamadas.map { it.sql }
        assertTrue(
            orden.indexOfFirst { it.contains("UPDATE documento") } <
                    orden.indexOfFirst { it.contains("INSERT INTO documento") }
        )
    }

    @Test
    fun `guardar cuelga el documento de la unidad por defecto de la asignatura`() {
        cuando(quizzes.unidadPorDefecto(3L)).thenReturn(20L)
        falso.valor("INSERT INTO documento", 56L)

        repo.guardar(1L, 3L, "b.pdf", "application/pdf", ByteArray(2))

        verify(quizzes).unidadPorDefecto(3L)
        assertEquals(20L, falso.llamada("INSERT INTO documento").parametros[0])
    }

    // ---------- retirar ----------
    @Test
    fun `retirar hace borrado logico y devuelve las filas afectadas`() {
        falso.regla("UPDATE documento SET eliminado = 1") { 2 }

        assertEquals(2, repo.retirar(1L, 3L, "a.pdf"))
        assertEquals(listOf<Any?>(1L, "a.pdf", 3L), falso.llamada("UPDATE documento").parametros)
    }

    @Test
    fun `retirar sin coincidencias devuelve 0`() {
        assertEquals(0, repo.retirar(1L, 3L, "no-existe.pdf"))
    }

    // ---------- deAsignatura ----------
    @Test
    fun `deAsignatura convierte las filas en resumenes`() {
        falso.consulta(
            "WHERE u.asignatura_id = ? AND d.eliminado = 0",
            mapOf("id" to 55L, "asignatura_id" to 3L, "nombre" to "a.pdf",
                "mime" to "application/pdf", "tamano" to 9L, "actualizado" to fecha)
        )

        assertEquals(
            listOf(ArchivoResumen(55L, 3L, "a.pdf", "application/pdf", 9L, "2026-01-01T10:00")),
            repo.deAsignatura(3L)
        )
    }

    @Test
    fun `deAsignatura usa valores por defecto cuando faltan nombre, mime o fecha`() {
        falso.consulta(
            "WHERE u.asignatura_id = ? AND d.eliminado = 0",
            mapOf("id" to 1L, "asignatura_id" to 3L, "nombre" to null,
                "mime" to null, "tamano" to 0L, "actualizado" to null)
        )

        assertEquals(
            listOf(ArchivoResumen(1L, 3L, "archivo", "application/octet-stream", 0L, "")),
            repo.deAsignatura(3L)
        )
    }

    // ---------- resumen ----------
    @Test
    fun `resumen devuelve el archivo pedido`() {
        falso.consulta(
            "WHERE d.id = ?",
            mapOf("id" to 55L, "asignatura_id" to 3L, "nombre" to "a.pdf",
                "mime" to "application/pdf", "tamano" to 9L, "actualizado" to fecha)
        )

        assertEquals(55L, repo.resumen(55L)?.id)
    }

    @Test
    fun `resumen devuelve null si el archivo no existe`() {
        assertNull(repo.resumen(999L))
    }

    // ---------- contenido ----------
    @Test
    fun `contenido devuelve nombre, tipo y bytes`() {
        val bytes = "pdf".toByteArray()
        falso.consulta(
            "SELECT nombre, mime, contenido FROM documento",
            mapOf("nombre" to "clase.pdf", "mime" to "application/pdf", "contenido" to bytes)
        )

        val c = repo.contenido(55L)!!

        assertEquals("clase.pdf", c.nombre)
        assertEquals("application/pdf", c.mime)
        assertContentEquals(bytes, c.bytes)
    }

    @Test
    fun `contenido usa valores por defecto si las columnas son nulas`() {
        falso.consulta(
            "SELECT nombre, mime, contenido FROM documento",
            mapOf("nombre" to null, "mime" to null, "contenido" to null)
        )

        val c = repo.contenido(55L)!!

        assertEquals("archivo", c.nombre)
        assertEquals("application/octet-stream", c.mime)
        assertEquals(0, c.bytes.size)
    }
}