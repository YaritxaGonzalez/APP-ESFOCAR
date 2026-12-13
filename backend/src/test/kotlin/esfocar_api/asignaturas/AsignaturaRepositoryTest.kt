package esfocar_api.asignaturas

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AsignaturaRepositoryTest {

    private val falso = JdbcFalso()
    private val repo = AsignaturaRepository(falso.jdbc)

    private fun fila(id: Long, nombre: String?, descripcion: String?) =
        mapOf<String, Any?>("id" to id, "nombre" to nombre, "descripcion" to descripcion)

    // ---------- todas ----------
    @Test
    fun `todas convierte las filas en asignaturas y admite campos nulos`() {
        falso.consulta("FROM asignatura", fila(1L, "Redes", "Capa 1 a 7"), fila(2L, null, null))

        assertEquals(
            listOf(Asignatura(1L, "Redes", "Capa 1 a 7"), Asignatura(2L, null, null)),
            repo.todas()
        )
    }

    @Test
    fun `todas devuelve lista vacia si no hay filas`() {
        assertEquals(emptyList(), repo.todas())
    }

    @Test
    fun `todas consulta ordenando por id y sin parametros`() {
        repo.todas()

        val llamada = falso.llamada("FROM asignatura")
        assertTrue(llamada.sql.endsWith("ORDER BY id"))
        assertTrue(llamada.parametros.isEmpty())
    }

    // ---------- deUsuario ----------
    @Test
    fun `deUsuario devuelve las asignaturas inscritas`() {
        falso.consulta("JOIN usuario_asignatura", fila(3L, "Armamento", null))

        assertEquals(listOf(Asignatura(3L, "Armamento", null)), repo.deUsuario(5L))
    }

    @Test
    fun `deUsuario filtra por el id del usuario`() {
        repo.deUsuario(5L)

        val llamada = falso.llamada("JOIN usuario_asignatura")
        assertTrue(llamada.sql.contains("ua.usuario_id = ?"))
        assertEquals(listOf<Any?>(5L), llamada.parametros)
    }

    @Test
    fun `deUsuario devuelve lista vacia si no tiene inscripciones`() {
        assertEquals(emptyList(), repo.deUsuario(99L))
    }

    // ---------- reemplazarDeUsuario ----------
    @Test
    fun `reemplazarDeUsuario borra primero y luego inserta cada asignatura`() {
        repo.reemplazarDeUsuario(5L, listOf(1L, 2L))

        assertTrue(falso.llamadas.first().sql.startsWith("DELETE FROM usuario_asignatura"))
        assertEquals(
            listOf(listOf<Any?>(5L, 1L), listOf<Any?>(5L, 2L)),
            falso.llamadasA("INSERT INTO usuario_asignatura").map { it.parametros }
        )
    }

    @Test
    fun `reemplazarDeUsuario con lista vacia solo borra`() {
        repo.reemplazarDeUsuario(5L, emptyList())

        assertEquals(1, falso.llamadas.size)
        assertEquals(listOf<Any?>(5L), falso.llamada("DELETE FROM usuario_asignatura").parametros)
    }

    @Test
    fun `reemplazarDeUsuario propaga el error de insercion`() {
        falso.regla("INSERT INTO usuario_asignatura") {
            throw DataIntegrityViolationException("asignatura inexistente")
        }

        assertFailsWith<DataIntegrityViolationException> {
            repo.reemplazarDeUsuario(5L, listOf(999L))
        }
    }
}