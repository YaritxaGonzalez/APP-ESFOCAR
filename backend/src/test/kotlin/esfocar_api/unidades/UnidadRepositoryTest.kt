package esfocar_api.unidades

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when` as cuando
import org.springframework.jdbc.core.RowMapper
import java.sql.ResultSet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnidadRepositoryTest {
    private val falso = JdbcFalso()
    private val repo = UnidadRepository(falso.jdbc)

    private fun unidades(vararg ids: Long) = falso.consulta(
        "orden, titulo",
        *ids.map {
            mapOf<String, Any?>("id" to it, "asignatura_id" to 3L, "orden" to 1, "titulo" to "U$it", "descripcion" to null)
        }.toTypedArray()
    )

    // pares() lee por indice, por eso necesita su propio ResultSet
    @Suppress("UNCHECKED_CAST")
    private fun pares(fragmento: String, vararg filas: Pair<Long, Long>) {
        val resultados = filas.map { (id, unidad) ->
            mock(ResultSet::class.java).also {
                cuando(it.getLong(1)).thenReturn(id)
                cuando(it.getLong(2)).thenReturn(unidad)
            }
        }
        falso.regla(fragmento) { args ->
            resultados.mapIndexed { i, rs -> (args[1] as RowMapper<Any?>).mapRow(rs, i) }
        }
    }

    // deAsignatura
    @Test // N
    fun `deAsignatura sin unidades no consulta contenidos`() {
        assertTrue(repo.deAsignatura(3L).isEmpty())
        assertEquals(1, falso.llamadas.size)
    }
    @Test // N
    fun `deAsignatura reparte quizzes y material por unidad`() {
        unidades(10L, 11L)
        pares("FROM test", 100L to 11L)
        pares("FROM documento", 200L to 10L)
        val r = repo.deAsignatura(3L)
        assertEquals(listOf(100L), r[1].quizIds)
        assertEquals(listOf(200L), r[0].materialIds)
    }
    @Test // N
    fun `deAsignatura pone en la primera los casos sin unidad propia`() {
        unidades(10L, 11L)
        pares("FROM caso", 300L to 0L, 301L to 11L)
        val r = repo.deAsignatura(3L)
        assertEquals(listOf(300L), r[0].casoIds)
        assertEquals(listOf(301L), r[1].casoIds)
    }

    // pares
    @Test // N
    fun `pares consulta los tres tipos con la asignatura`() {
        unidades(10L)
        repo.deAsignatura(3L)
        assertEquals(4, falso.llamadas.size)
        assertTrue(falso.llamadas.all { it.parametros == listOf<Any?>(3L) })
    }
    @Test // N
    fun `pares excluye quizzes y material eliminados`() {
        unidades(10L)
        repo.deAsignatura(3L)
        assertTrue(falso.llamada("FROM test").sql.contains("eliminado = 0"))
        assertTrue(falso.llamada("FROM documento").sql.contains("eliminado = 0"))
    }
    @Test // N
    fun `pares conserva varios contenidos de una unidad`() {
        unidades(10L)
        pares("FROM test", 100L to 10L, 101L to 10L)
        assertEquals(listOf(100L, 101L), repo.deAsignatura(3L).single().quizIds)
    }

    // asignaturaDe
    @Test // N
    fun `asignaturaDe devuelve el id`() {
        falso.consulta("SELECT asignatura_id FROM unidad", mapOf("" to 3L))
        assertEquals(3L, repo.asignaturaDe(4L))
    }
    @Test // N
    fun `asignaturaDe devuelve null si no existe`() {
        assertNull(repo.asignaturaDe(4L))
    }
    @Test // N
    fun `asignaturaDe consulta por la unidad`() {
        repo.asignaturaDe(4L)
        assertEquals(listOf<Any?>(4L), falso.llamadas.single().parametros)
    }

    // mover
    @Test // N
    fun `mover un quiz mueve tambien sus preguntas`() {
        falso.regla("UPDATE test") { 1 }
        assertTrue(repo.mover("QUIZ", 7L, 4L, 3L, 1L))
        assertEquals(listOf<Any?>(4L, 7L), falso.llamada("UPDATE pregunta").parametros)
    }
    @Test // N
    fun `mover un quiz ajeno no toca las preguntas`() {
        assertFalse(repo.mover("QUIZ", 7L, 4L, 3L, 1L))
        assertTrue(falso.llamadasA("UPDATE pregunta").isEmpty())
    }
    @Test // N
    fun `mover con un tipo desconocido no modifica nada`() {
        assertFalse(repo.mover("OTRO", 7L, 4L, 3L, 1L))
        assertTrue(falso.llamadas.isEmpty())
    }
}