package esfocar_api.quizzes

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import java.sql.Timestamp
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuizRepositoryTest {

    private val falso = JdbcFalso()
    private val repo = QuizRepository(falso.jdbc)
    private val fecha = Timestamp.valueOf("2026-01-01 10:00:00")

    private fun pregunta(texto: String, explicacion: String = "  ") = PreguntaEntrada(
        " $texto ", explicacion,
        listOf(OpcionEntrada(" 4 ", true, "ok"), OpcionEntrada("5", false))
    )

    private fun entrada(
        titulo: String = " Quiz ",
        descripcion: String? = "  ",
        preguntas: List<PreguntaEntrada> = listOf(pregunta("¿2+2?"))
    ) = QuizEntrada("prof", 3L, titulo, descripcion, "MEDIA", preguntas)

    private fun filaResumen(
        dificultad: String? = "FACIL", publicado: Int = 1, creado: Timestamp? = fecha
    ) = mapOf<String, Any?>(
        "id" to 7L, "asignatura_id" to 3L, "titulo" to "Quiz", "descripcion" to null,
        "dificultad" to dificultad, "total_preguntas" to 4, "publicado" to publicado, "creado" to creado
    )

    private fun filaCabecera(autor: Long?) = mapOf<String, Any?>(
        "id" to 7L, "asignatura_id" to 3L, "autor_id" to autor, "titulo" to "Quiz",
        "descripcion" to "desc", "dificultad" to null, "publicado" to 1
    )

    private fun filaPregunta(pregunta: Long, opcion: Long, correcta: Int) = mapOf<String, Any?>(
        "pregunta_id" to pregunta, "enunciado" to "¿2+2?", "explicacion" to "suma",
        "opcion_id" to opcion, "texto" to "t$opcion", "es_correcta" to correcta, "feedback" to null
    )

    private fun filaIntento(cuando: Timestamp?) = mapOf<String, Any?>(
        "id" to 1L, "test_id" to 7L, "titulo" to "Quiz", "fecha" to cuando, "total" to 5, "aciertos" to 4
    )

    private fun prepararCrear() {
        falso.consulta("SELECT id FROM unidad", mapOf("id" to 20L))
        falso.valor("INSERT INTO test", 7L)
        falso.valor("INSERT INTO pregunta", 100L)
    }

    private fun prepararActualizar() {
        falso.valor("SELECT unidad_id FROM test", 20L)
        falso.valor("INSERT INTO pregunta", 101L)
    }

    // asignaturaExiste
    @Test // R
    fun `asignaturaExiste es true si la base cuenta al menos una fila`() {
        falso.valor("SELECT COUNT(*) FROM asignatura", 1L)
        assertTrue(repo.asignaturaExiste(3L))
        assertEquals(listOf<Any?>(3L), falso.llamada("SELECT COUNT(*) FROM asignatura").parametros)
    }
    @Test // R
    fun `asignaturaExiste es false si la cuenta es cero`() {
        falso.valor("SELECT COUNT(*) FROM asignatura", 0L)
        assertFalse(repo.asignaturaExiste(99L))
    }
    @Test // N
    fun `asignaturaExiste es false si la consulta devuelve null`() {
        assertFalse(repo.asignaturaExiste(99L))
    }

    // publicadosDeAsignatura
    @Test // R
    fun `publicadosDeAsignatura convierte las filas en resumenes`() {
        falso.consulta("t.publicado = 1", filaResumen())
        assertEquals(
            listOf(QuizResumen(7L, 3L, "Quiz", null, "FACIL", 4, true, "2026-01-01T10:00")),
            repo.publicadosDeAsignatura(3L)
        )
    }
    @Test // R
    fun `publicadosDeAsignatura usa MEDIA y fecha vacia cuando faltan datos`() {
        falso.consulta("t.publicado = 1", filaResumen(dificultad = null, creado = null))
        val r = repo.publicadosDeAsignatura(3L).single()
        assertEquals("MEDIA", r.dificultad)
        assertEquals("", r.creado)
    }
    @Test // N
    fun `publicadosDeAsignatura filtra por asignatura y excluye eliminados`() {
        repo.publicadosDeAsignatura(3L)
        val llamada = falso.llamada("t.publicado = 1")
        assertTrue(llamada.sql.contains("t.eliminado = 0"))
        assertEquals(listOf<Any?>(3L), llamada.parametros)
    }

    // deAutor
    @Test // R
    fun `deAutor consulta por el id del autor y convierte las filas`() {
        falso.consulta("t.autor_id = ?", filaResumen(dificultad = "DIFICIL"))
        assertEquals("DIFICIL", repo.deAutor(1L).single().dificultad)
        assertEquals(listOf<Any?>(1L), falso.llamada("t.autor_id = ?").parametros)
    }
    @Test // R
    fun `deAutor devuelve lista vacia si el docente no tiene quizzes`() {
        assertEquals(emptyList(), repo.deAutor(1L))
    }
    @Test // N
    fun `deAutor incluye los quizzes ocultos`() {
        falso.consulta("t.autor_id = ?", filaResumen(publicado = 0))
        assertFalse(repo.deAutor(1L).single().publicado)
        assertFalse(falso.llamada("t.autor_id = ?").sql.contains("t.publicado = 1"))
    }

    // cabecera
    @Test // R
    fun `cabecera devuelve los datos del quiz`() {
        falso.consulta("WHERE t.id = ?", filaCabecera(1L))
        assertEquals(CabeceraQuiz(7L, 3L, 1L, "Quiz", "desc", "MEDIA", true), repo.cabecera(7L))
    }
    @Test // R
    fun `cabecera devuelve null si el quiz no existe o esta eliminado`() {
        assertNull(repo.cabecera(999L))
    }
    @Test // N (falla hasta corregir el wasNull de QuizRepository.cabecera)
    fun `cabecera deja autorId en null si el quiz no tiene autor`() {
        falso.consulta("WHERE t.id = ?", filaCabecera(null))
        assertNull(repo.cabecera(7L)!!.autorId)
    }

    // preguntas
    @Test // R
    fun `preguntas agrupa las alternativas por pregunta`() {
        falso.consulta(
            "WHERE p.test_id = ?",
            filaPregunta(100L, 1000L, 1), filaPregunta(100L, 1001L, 0), filaPregunta(101L, 1010L, 1)
        )
        val preguntas = repo.preguntas(7L)
        assertEquals(listOf(100L, 101L), preguntas.map { it.id })
        assertEquals(listOf(true, false), preguntas[0].opciones.map { it.correcta })
        assertEquals(1, preguntas[1].opciones.size)
    }
    @Test // R
    fun `preguntas devuelve lista vacia si el quiz no tiene preguntas`() {
        assertEquals(emptyList(), repo.preguntas(7L))
    }
    @Test // N
    fun `preguntas filtra por quiz y excluye las eliminadas`() {
        repo.preguntas(7L)
        val llamada = falso.llamada("WHERE p.test_id = ?")
        assertTrue(llamada.sql.contains("p.eliminado = 0"))
        assertEquals(listOf<Any?>(7L), llamada.parametros)
    }

    // intentosDe
    @Test // R
    fun `intentosDe convierte las filas en intentos`() {
        falso.consulta("FROM intento i JOIN test t", filaIntento(fecha))
        assertEquals(
            listOf(IntentoResumen(1L, 7L, "Quiz", "2026-01-01T10:00", 5, 4)),
            repo.intentosDe(2L)
        )
    }
    @Test // R
    fun `intentosDe devuelve lista vacia si el alumno no ha respondido`() {
        assertEquals(emptyList(), repo.intentosDe(2L))
    }
    @Test // N
    fun `intentosDe usa fecha vacia si no hay fecha`() {
        falso.consulta("FROM intento i JOIN test t", filaIntento(null))
        assertEquals("", repo.intentosDe(2L).single().fecha)
    }

    // unidadPorDefecto
    @Test // R
    fun `unidadPorDefecto reutiliza la unidad existente sin crear otra`() {
        falso.consulta("SELECT id FROM unidad WHERE asignatura_id = ?", mapOf("id" to 20L))
        assertEquals(20L, repo.unidadPorDefecto(3L))
        assertTrue(falso.llamadasA("INSERT INTO unidad").isEmpty())
    }
    @Test // R
    fun `unidadPorDefecto crea la unidad General si la asignatura no tiene`() {
        falso.valor("INSERT INTO unidad", 21L)
        assertEquals(21L, repo.unidadPorDefecto(3L))
        val insert = falso.llamada("INSERT INTO unidad")
        assertTrue(insert.sql.contains("'General'"))
        assertEquals(listOf<Any?>(3L), insert.parametros)
    }
    @Test // N
    fun `unidadPorDefecto falla si la insercion no devuelve id`() {
        assertFailsWith<NullPointerException> { repo.unidadPorDefecto(3L) }
    }

    // crear
    @Test // R
    fun `crear inserta el quiz, sus preguntas y alternativas limpiando los textos`() {
        prepararCrear()
        assertEquals(7L, repo.crear(1L, entrada()))
        assertEquals(listOf<Any?>(20L, 1L, "Quiz", null, "MEDIA"), falso.llamada("INSERT INTO test").parametros)
        assertEquals(listOf<Any?>(20L, 1L, "¿2+2?", null, 7L), falso.llamada("INSERT INTO pregunta").parametros)
        val opciones = falso.llamadasA("INSERT INTO opcion")
        assertEquals(listOf<Any?>(100L, "4", 1, "ok"), opciones[0].parametros)
        assertEquals(listOf<Any?>(100L, "5", 0, null), opciones[1].parametros)
    }
    @Test // R
    fun `crear con dos preguntas inserta todas las preguntas y alternativas`() {
        prepararCrear()
        repo.crear(1L, entrada(preguntas = listOf(pregunta("uno"), pregunta("dos"))))
        assertEquals(2, falso.llamadasA("INSERT INTO pregunta").size)
        assertEquals(4, falso.llamadasA("INSERT INTO opcion").size)
    }
    @Test // N
    fun `crear no inserta preguntas si falla la insercion del quiz`() {
        falso.consulta("SELECT id FROM unidad", mapOf("id" to 20L))
        assertFailsWith<NullPointerException> { repo.crear(1L, entrada()) }
        assertTrue(falso.llamadasA("INSERT INTO pregunta").isEmpty())
    }

    // actualizar
    @Test // R
    fun `actualizar cambia titulo, descripcion y dificultad del quiz`() {
        prepararActualizar()
        repo.actualizar(7L, 1L, entrada(titulo = " Nuevo ", descripcion = "detalle").copy(dificultad = "FACIL"))
        assertEquals(
            listOf<Any?>("Nuevo", "detalle", "FACIL", 7L),
            falso.llamada("UPDATE test SET titulo").parametros
        )
    }
    @Test // R
    fun `actualizar marca las preguntas anteriores como eliminadas y luego inserta las nuevas`() {
        prepararActualizar()
        repo.actualizar(7L, 1L, entrada())
        assertEquals(listOf<Any?>(7L), falso.llamada("UPDATE pregunta SET eliminado = 1").parametros)
        val orden = falso.llamadas.map { it.sql }
        assertTrue(
            orden.indexOfFirst { it.contains("UPDATE pregunta") } <
                    orden.indexOfFirst { it.contains("INSERT INTO pregunta") }
        )
    }
    @Test // N
    fun `actualizar no modifica nada si el quiz no tiene unidad`() {
        assertFailsWith<NullPointerException> { repo.actualizar(7L, 1L, entrada()) }
        assertTrue(falso.llamadas.none { it.metodo == "update" })
    }

    // insertarPreguntas (privado, a traves de crear)
    @Test // N
    fun `insertarPreguntas guarda la explicacion sin espacios sobrantes`() {
        prepararCrear()
        repo.crear(1L, entrada(preguntas = listOf(pregunta("uno", "  porque si  "))))
        assertEquals("porque si", falso.llamada("INSERT INTO pregunta").parametros[3])
    }
    @Test // N
    fun `insertarPreguntas asocia cada alternativa con su pregunta`() {
        falso.consulta("SELECT id FROM unidad", mapOf("id" to 20L))
        falso.valor("INSERT INTO test", 7L)
        var siguiente = 100L
        falso.regla("INSERT INTO pregunta") { siguiente++ }
        repo.crear(1L, entrada(preguntas = listOf(pregunta("uno"), pregunta("dos"))))
        assertEquals(
            listOf<Any?>(100L, 100L, 101L, 101L),
            falso.llamadasA("INSERT INTO opcion").map { it.parametros[0] }
        )
    }
    @Test // N
    fun `insertarPreguntas no inserta alternativas si no hay preguntas`() {
        prepararCrear()
        repo.crear(1L, entrada(preguntas = emptyList()))
        assertTrue(falso.llamadasA("INSERT INTO pregunta").isEmpty())
        assertTrue(falso.llamadasA("INSERT INTO opcion").isEmpty())
    }

    // cambiarPublicado
    @Test // R
    fun `cambiarPublicado con true guarda 1`() {
        repo.cambiarPublicado(7L, true)
        assertEquals(listOf<Any?>(1, 7L), falso.llamada("UPDATE test SET publicado").parametros)
    }
    @Test // R
    fun `cambiarPublicado con false guarda 0`() {
        repo.cambiarPublicado(7L, false)
        assertEquals(listOf<Any?>(0, 7L), falso.llamada("UPDATE test SET publicado").parametros)
    }
    @Test // N
    fun `cambiarPublicado ejecuta una sola actualizacion`() {
        repo.cambiarPublicado(7L, true)
        assertEquals("update", falso.llamadas.single().metodo)
    }

    // eliminar
    @Test // R
    fun `eliminar actualiza el quiz indicado`() {
        repo.eliminar(7L)
        assertEquals(listOf<Any?>(7L), falso.llamada("UPDATE test SET eliminado = 1").parametros)
    }
    @Test // R
    fun `eliminar es un borrado logico y nunca ejecuta DELETE`() {
        repo.eliminar(7L)
        assertTrue(falso.llamadas.none { it.sql.contains("DELETE") })
    }
    @Test // N
    fun `eliminar ejecuta una sola actualizacion`() {
        repo.eliminar(7L)
        assertEquals("update", falso.llamadas.single().metodo)
    }

    // guardarIntento
    @Test // R
    fun `guardarIntento inserta el intento y devuelve su id`() {
        falso.valor("INSERT INTO intento", 99L)
        assertEquals(99L, repo.guardarIntento(2L, 3L, 7L, 5, 4, emptyList()))
        assertEquals(listOf<Any?>(2L, 3L, 5, 4, 7L), falso.llamada("INSERT INTO intento").parametros)
    }
    @Test // R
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
    @Test // N
    fun `guardarIntento no inserta respuestas si falla el intento`() {
        assertFailsWith<NullPointerException> {
            repo.guardarIntento(2L, 3L, 7L, 1, 1, listOf(RespuestaCorregida(100L, 1000L, true)))
        }
        assertTrue(falso.llamadasA("INSERT INTO respuesta").isEmpty())
    }
}