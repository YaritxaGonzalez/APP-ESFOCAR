package esfocar_api.casos

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CasoRepositoryTest {
    private val falso = JdbcFalso()
    private val repo = CasoRepository(falso.jdbc)
    private val entrada = CasoEntrada("prof", 3L, " Caso ", " Situacion ",
        listOf(AlternativaEntrada(" a ", true, " bien "), AlternativaEntrada("b", false, "mal")))

    private fun unCaso(fragmento: String) = falso.consulta(
        fragmento, mapOf("id" to 8L, "asignatura_id" to 3L, "titulo" to "Caso", "situacion" to "S")
    )
    private fun unaAlternativa() = falso.consulta(
        "FROM caso_alternativa",
        mapOf("id" to 1L, "texto" to "a", "es_correcta" to 1, "retroalimentacion" to "bien")
    )

    // conAlternativas
    @Test // N
    fun `conAlternativas agrega las alternativas`() {
        unCaso("FROM caso WHERE")
        unaAlternativa()
        assertEquals(listOf(Alternativa(1L, "a", true, "bien")), repo.buscar(8L)!!.alternativas)
    }
    @Test // N
    fun `conAlternativas admite un caso sin alternativas`() {
        unCaso("FROM caso WHERE")
        assertTrue(repo.buscar(8L)!!.alternativas.isEmpty())
    }
    @Test // N
    fun `conAlternativas consulta por el id del caso`() {
        unCaso("FROM caso WHERE")
        repo.deAsignatura(3L)
        assertEquals(listOf<Any?>(8L), falso.llamada("FROM caso_alternativa").parametros)
    }

    // deAsignatura
    @Test // N
    fun `deAsignatura convierte las filas`() {
        unCaso("WHERE asignatura_id")
        assertEquals(8L, repo.deAsignatura(3L).single().id)
    }
    @Test // N
    fun `deAsignatura devuelve vacio`() {
        assertTrue(repo.deAsignatura(3L).isEmpty())
    }
    @Test // N
    fun `deAsignatura ordena por actualizacion`() {
        repo.deAsignatura(3L)
        assertTrue(falso.llamadas.single().sql.endsWith("ORDER BY actualizado DESC"))
    }

    // deAutor
    @Test // N
    fun `deAutor convierte las filas`() {
        unCaso("WHERE autor_id")
        assertEquals("Caso", repo.deAutor(1L).single().titulo)
    }
    @Test // N
    fun `deAutor devuelve vacio`() {
        assertTrue(repo.deAutor(1L).isEmpty())
    }
    @Test // N
    fun `deAutor consulta por el autor`() {
        repo.deAutor(1L)
        assertEquals(listOf<Any?>(1L), falso.llamada("WHERE autor_id").parametros)
    }

    // buscar
    @Test // N
    fun `buscar devuelve el caso`() {
        unCaso("FROM caso WHERE")
        assertEquals(3L, repo.buscar(8L)?.asignaturaId)
    }
    @Test // N
    fun `buscar devuelve null si no existe`() {
        assertNull(repo.buscar(8L))
    }
    @Test // N
    fun `buscar consulta por id`() {
        repo.buscar(8L)
        assertEquals(listOf<Any?>(8L), falso.llamadas.single().parametros)
    }

    // autorDe
    @Test // N
    fun `autorDe devuelve el autor`() {
        falso.consulta("SELECT autor_id", mapOf("" to 1L))
        assertEquals(1L, repo.autorDe(8L))
    }
    @Test // N
    fun `autorDe devuelve null si no existe`() {
        assertNull(repo.autorDe(8L))
    }
    @Test // N
    fun `autorDe consulta por el caso`() {
        repo.autorDe(8L)
        assertEquals(listOf<Any?>(8L), falso.llamadas.single().parametros)
    }

    // crear
    @Test // N
    fun `crear devuelve el id generado`() {
        falso.valor("INSERT INTO caso (", 8L)
        assertEquals(8L, repo.crear(1L, entrada))
    }
    @Test // N
    fun `crear recorta titulo y situacion`() {
        falso.valor("INSERT INTO caso (", 8L)
        repo.crear(1L, entrada)
        assertEquals(listOf<Any?>(3L, 1L, "Caso", "Situacion"), falso.llamada("INSERT INTO caso (").parametros)
    }
    @Test // N
    fun `crear falla sin id y no inserta alternativas`() {
        assertFailsWith<NullPointerException> { repo.crear(1L, entrada) }
        assertTrue(falso.llamadasA("INSERT INTO caso_alternativa").isEmpty())
    }

    // actualizar
    @Test // N
    fun `actualizar modifica el caso`() {
        repo.actualizar(8L, entrada)
        assertEquals(listOf<Any?>(3L, "Caso", "Situacion", 8L), falso.llamada("UPDATE caso SET").parametros)
    }
    @Test // N
    fun `actualizar descarta respuestas y alternativas anteriores`() {
        repo.actualizar(8L, entrada)
        assertEquals(listOf<Any?>(8L), falso.llamada("DELETE FROM caso_respuesta").parametros)
        assertEquals(listOf<Any?>(8L), falso.llamada("DELETE FROM caso_alternativa").parametros)
    }
    @Test // N
    fun `actualizar borra antes de insertar`() {
        repo.actualizar(8L, entrada)
        val sql = falso.llamadas.map { it.sql }
        assertTrue(sql.indexOfFirst { it.startsWith("DELETE FROM caso_alternativa") } <
                sql.indexOfFirst { it.startsWith("INSERT INTO caso_alternativa") })
    }

    // insertarAlternativas
    @Test // N
    fun `insertarAlternativas recorta los textos`() {
        repo.actualizar(8L, entrada)
        assertEquals(listOf<Any?>(8L, "a", 1, "bien"), falso.llamadasA("INSERT INTO caso_alternativa")[0].parametros)
    }
    @Test // N
    fun `insertarAlternativas guarda 0 en las incorrectas`() {
        repo.actualizar(8L, entrada)
        assertEquals(0, falso.llamadasA("INSERT INTO caso_alternativa")[1].parametros[2])
    }
    @Test // N
    fun `insertarAlternativas no inserta con lista vacia`() {
        repo.actualizar(8L, entrada.copy(alternativas = emptyList()))
        assertTrue(falso.llamadasA("INSERT INTO caso_alternativa").isEmpty())
    }

    // eliminar
    @Test // N
    fun `eliminar borra el caso indicado`() {
        repo.eliminar(8L)
        assertEquals(listOf<Any?>(8L), falso.llamada("DELETE FROM caso WHERE").parametros)
    }
    @Test // N
    fun `eliminar ejecuta una sola operacion`() {
        repo.eliminar(8L)
        assertEquals(1, falso.llamadas.size)
    }
    @Test // N
    fun `eliminar propaga el error`() {
        falso.regla("DELETE") { throw IllegalStateException("sin BD") }
        assertFailsWith<IllegalStateException> { repo.eliminar(8L) }
    }

    // responder
    @Test // N
    fun `responder guarda una respuesta correcta`() {
        repo.responder(2L, 8L, 1L, true)
        assertEquals(listOf<Any?>(2L, 8L, 1L, 1), falso.llamadas.single().parametros)
    }
    @Test // N
    fun `responder guarda una respuesta incorrecta`() {
        repo.responder(2L, 8L, 1L, false)
        assertEquals(0, falso.llamadas.single().parametros[3])
    }
    @Test // N
    fun `responder reemplaza la respuesta anterior`() {
        repo.responder(2L, 8L, 1L, true)
        assertTrue(falso.llamadas.single().sql.contains("ON CONFLICT (usuario_id, caso_id)"))
    }

    // respuestasDe
    @Test // N
    fun `respuestasDe convierte las filas`() {
        falso.consulta("FROM caso_respuesta", mapOf("caso_id" to 8L, "alternativa_id" to 1L, "correcta" to 1))
        assertEquals(listOf(RespuestaCaso(8L, 1L, true)), repo.respuestasDe(2L))
    }
    @Test // N
    fun `respuestasDe interpreta 0 como incorrecta`() {
        falso.consulta("FROM caso_respuesta", mapOf("caso_id" to 8L, "alternativa_id" to 2L, "correcta" to 0))
        assertFalse(repo.respuestasDe(2L).single().correcta)
    }
    @Test // N
    fun `respuestasDe devuelve vacio`() {
        assertTrue(repo.respuestasDe(2L).isEmpty())
    }
}