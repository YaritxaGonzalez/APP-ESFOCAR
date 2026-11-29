package esfocar_api.quizzes

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import java.sql.Timestamp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuizRepositoryTest {

    private val falso = JdbcFalso()
    private val repo = QuizRepository(falso.jdbc)
    private val fecha = Timestamp.valueOf("2026-01-01 10:00:00")

    private fun pregunta(texto: String) = PreguntaEntrada(
        " $texto ", "  ",
        listOf(OpcionEntrada(" 4 ", true, "ok"), OpcionEntrada("5", false))
    )

    private fun entrada(
        titulo: String = " Quiz ",
        descripcion: String? = "  ",
        preguntas: List<PreguntaEntrada> = listOf(pregunta("¿2+2?"))
    ) = QuizEntrada("prof", 3L, titulo, descripcion, "MEDIA", preguntas)

    // ---------- asignaturaExiste ----------
    @Test
    fun `asignaturaExiste es true si la base cuenta al menos una fila`() {
        falso.valor("SELECT COUNT(*) FROM asignatura", 1L)

        assertTrue(repo.asignaturaExiste(3L))
        assertEquals(listOf<Any?>(3L), falso.llamada("SELECT COUNT(*) FROM asignatura").parametros)
    }

    @Test
    fun `asignaturaExiste es false si la cuenta es cero`() {
        falso.valor("SELECT COUNT(*) FROM asignatura", 0L)

        assertFalse(repo.asignaturaExiste(99L))
    }

    // ---------- publicadosDeAsignatura ----------
    @Test
    fun `publicadosDeAsignatura convierte las filas en resumenes`() {
        falso.consulta(
            "t.publicado = 1",
            mapOf("id" to 7L, "asignatura_id" to 3L, "titulo" to "Quiz", "descripcion" to "desc",
                "dificultad" to "FACIL", "total_preguntas" to 4, "publicado" to 1, "creado" to fecha)
        )

        assertEquals(
            listOf(QuizResumen(7L, 3L, "Quiz", "desc", "FACIL", 4, true, "2026-01-01T10:00")),
            repo.publicadosDeAsignatura(3L)
        )
    }

    @Test
    fun `publicadosDeAsignatura usa MEDIA y fecha vacia cuando faltan datos`() {
        falso.consulta(
            "t.publicado = 1",
            mapOf("id" to 8L, "asignatura_id" to 3L, "titulo" to "Sin datos", "descripcion" to null,
                "dificultad" to null, "total_preguntas" to 0, "publicado" to 0, "creado" to null)
        )

        assertEquals(
            listOf(QuizResumen(8L, 3L, "Sin datos", null, "MEDIA", 0, false, "")),
            repo.publicadosDeAsignatura(3L)
        )
    }

    // ---------- deAutor ----------
    @Test
    fun `deAutor consulta por el id del autor y convierte las filas`() {
        falso.consulta(
            "t.autor_id = ?",
            mapOf("id" to 7L, "asignatura_id" to 3L, "titulo" to "Quiz", "descripcion" to null,
                "dificultad" to "DIFICIL", "total_preguntas" to 2, "publicado" to 1, "creado" to fecha)
        )

        val lista = repo.deAutor(1L)

        assertEquals(1, lista.size)
        assertEquals("DIFICIL", lista[0].dificultad)
        assertEquals(listOf<Any?>(1L), falso.llamada("t.autor_id = ?").parametros)
    }

    @Test
    fun `deAutor devuelve lista vacia si el docente no tiene quizzes`() {
        assertEquals(emptyList(), repo.deAutor(1L))
    }

    // ---------- cabecera ----------
    @Test
    fun `cabecera devuelve los datos del quiz`() {
        falso.consulta(
            "WHERE t.id = ? AND t.eliminado = 0",
            mapOf("id" to 7L, "asignatura_id" to 3L, "autor_id" to 1L, "titulo" to "Quiz",
                "descripcion" to "desc", "dificultad" to null, "publicado" to 1)
        )

        assertEquals(CabeceraQuiz(7L, 3L, 1L, "Quiz", "desc", "MEDIA", true), repo.cabecera(7L))
    }

    @Test
    fun `cabecera devuelve null si el quiz no existe o esta eliminado`() {
        assertNull(repo.cabecera(999L))
    }

    // ---------- preguntas ----------
    @Test
    fun `preguntas agrupa las alternativas por pregunta`() {
        falso.consulta(
            "WHERE p.test_id = ? AND p.eliminado = 0",
            mapOf("pregunta_id" to 100L, "enunciado" to "¿2+2?", "explicacion" to "suma",
                "opcion_id" to 1000L, "texto" to "4", "es_correcta" to 1, "feedback" to "ok"),
            mapOf("pregunta_id" to 100L, "enunciado" to "¿2+2?", "explicacion" to "suma",
                "opcion_id" to 1001L, "texto" to "5", "es_correcta" to 0, "feedback" to null),
            mapOf("pregunta_id" to 101L, "enunciado" to "¿3+3?", "explicacion" to null,
                "opcion_id" to 1010L, "texto" to "6", "es_correcta" to 1, "feedback" to null)
        )

        val preguntas = repo.preguntas(7L)

        assertEquals(2, preguntas.size)
        assertEquals(2, preguntas[0].opciones.size)
        assertTrue(preguntas[0].opciones[0].correcta)
        assertFalse(preguntas[0].opciones[1].correcta)
        assertEquals("ok", preguntas[0].opciones[0].explicacion)
        assertEquals(1, preguntas[1].opciones.size)
    }

    @Test
    fun `preguntas devuelve lista vacia si el quiz no tiene preguntas`() {
        assertEquals(emptyList(), repo.preguntas(7L))
    }

    // ---------- intentosDe ----------
    @Test
    fun `intentosDe convierte las filas en intentos`() {
        falso.consulta(
            "FROM intento i JOIN test t",
            mapOf("id" to 1L, "test_id" to 7L, "titulo" to "Quiz", "fecha" to fecha,
                "total" to 5, "aciertos" to 4)
        )

        assertEquals(
            listOf(IntentoResumen(1L, 7L, "Quiz", "2026-01-01T10:00", 5, 4)),
            repo.intentosDe(2L)
        )
    }

    @Test
    fun `intentosDe devuelve lista vacia si el alumno no ha respondido`() {
        assertEquals(emptyList(), repo.intentosDe(2L))
    }

    // ---------- unidadPorDefecto ----------
    @Test
    fun `unidadPorDefecto reutiliza la unidad existente sin crear otra`() {
        falso.consulta("SELECT id FROM unidad WHERE asignatura_id = ?", mapOf("id" to 20L))

        assertEquals(20L, repo.unidadPorDefecto(3L))
        assertTrue(falso.llamadasA("INSERT INTO unidad").isEmpty())
    }

    @Test
    fun `unidadPorDefecto crea la unidad General si la asignatura no tiene`() {
        falso.valor("INSERT INTO unidad", 21L)

        assertEquals(21L, repo.unidadPorDefecto(3L))
        val insert = falso.llamada("INSERT INTO unidad")
        assertTrue(insert.sql.contains("'General'"))
        assertEquals(listOf<Any?>(3L), insert.parametros)
    }

    // ---------- crear ----------
    private fun prepararCrear() {
        falso.consulta("SELECT id FROM unidad", mapOf("id" to 20L))
        falso.valor("INSERT INTO test", 7L)
        falso.valor("INSERT INTO pregunta", 100L)
    }

    @Test
    fun `crear inserta el quiz, sus preguntas y alternativas limpiando los textos`() {
        prepararCrear()

        val id = repo.crear(1L, entrada())

        assertEquals(7L, id)
        assertEquals(
            listOf<Any?>(20L, 1L, "Quiz", null, "MEDIA"),
            falso.llamada("INSERT INTO test").parametros
        )
        assertEquals(
            listOf<Any?>(20L, 1L, "¿2+2?", null, 7L),
            falso.llamada("INSERT INTO pregunta").parametros
        )
        val opciones = falso.llamadasA("INSERT INTO opcion")
        assertEquals(listOf<Any?>(100L, "4", 1, "ok"), opciones[0].parametros)
        assertEquals(listOf<Any?>(100L, "5", 0, null), opciones[1].parametros)
    }

    @Test
    fun `crear con dos preguntas inserta todas las preguntas y alternativas`() {
        prepararCrear()

        repo.crear(1L, entrada(preguntas = listOf(pregunta("uno"), pregunta("dos"))))

        assertEquals(2, falso.llamadasA("INSERT INTO pregunta").size)
        assertEquals(4, falso.llamadasA("INSERT INTO opcion").size)
    }

    // ---------- actualizar ----------
    private fun prepararActualizar() {
        falso.valor("SELECT unidad_id FROM test", 20L)
        falso.valor("INSERT INTO pregunta", 101L)
    }

    @Test
    fun `actualizar cambia titulo, descripcion y dificultad del quiz`() {
        prepararActualizar()

        repo.actualizar(7L, 1L, entrada(titulo = " Nuevo ", descripcion = "detalle").copy(dificultad = "FACIL"))

        assertEquals(
            listOf<Any?>("Nuevo", "detalle", "FACIL", 7L),
            falso.llamada("UPDATE test SET titulo").parametros
        )
    }

    @Test
    fun `actualizar marca las preguntas anteriores como eliminadas y luego inserta las nuevas`() {
        prepararActualizar()

        repo.actualizar(7L, 1L, entrada())

        assertEquals(listOf<Any?>(7L), falso.llamada("UPDATE pregunta SET eliminado = 1").parametros)
        assertEquals(1, falso.llamadasA("INSERT INTO pregunta").size)
        val orden = falso.llamadas.map { it.sql }
        assertTrue(
            orden.indexOfFirst { it.contains("UPDATE pregunta") } <
                    orden.indexOfFirst { it.contains("INSERT INTO pregunta") }
        )
    }

    // ---------- cambiarPublicado ----------
    @Test
    fun `cambiarPublicado con true guarda 1`() {
        repo.cambiarPublicado(7L, true)

        assertEquals(listOf<Any?>(1, 7L), falso.llamada("UPDATE test SET publicado").parametros)
    }

    @Test
    fun `cambiarPublicado con false guarda 0`() {
        repo.cambiarPublicado(7L, false)

        assertEquals(listOf<Any?>(0, 7L), falso.llamada("UPDATE test SET publicado").parametros)
    }

    // ---------- eliminar ----------
    @Test
    fun `eliminar actualiza el quiz indicado`() {
        repo.eliminar(7L)

        assertEquals(listOf<Any?>(7L), falso.llamada("UPDATE test SET eliminado = 1").parametros)
    }

    @Test
    fun `eliminar es un borrado logico y nunca ejecuta DELETE`() {
        repo.eliminar(7L)

        assertTrue(falso.llamadas.none { it.sql.contains("DELETE") })
    }

    // ---------- guardarIntento ----------
    @Test
    fun `guardarIntento inserta el intento y devuelve su id`() {
        falso.valor("INSERT INTO intento", 99L)

        val id = repo.guardarIntento(2L, 3L, 7L, 5, 4, emptyList())

        assertEquals(99L, id)
        assertEquals(listOf<Any?>(2L, 3L, 5, 4, 7L), falso.llamada("INSERT INTO intento").parametros)
    }

    @Test
    fun `guardarIntento inserta una respuesta por cada pregunta`() {
        falso.valor("INSERT INTO intento", 99L)

        repo.guardarIntento(
            2L, 3L, 7L, 2, 1,
            listOf(RespuestaCorregida(100L, 1000L, true), RespuestaCorregida(101L, null, false))
        )

        val respuestas = falso.llamadasA("INSERT INTO respuesta")
        assertEquals(2, respuestas.size)
        assertEquals(listOf<Any?>(99L, 100L, 1000L, 1), respuestas[0].parametros)
        assertEquals(listOf<Any?>(99L, 101L, null, 0), respuestas[1].parametros)
    }
}