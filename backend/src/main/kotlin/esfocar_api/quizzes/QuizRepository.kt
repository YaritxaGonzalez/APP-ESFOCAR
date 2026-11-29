package esfocar_api.quizzes

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

private data class FilaPregunta(
    val preguntaId: Long,
    val enunciado: String,
    val explicacion: String?,
    val opcionId: Long,
    val texto: String,
    val correcta: Boolean,
    val feedback: String?
)

@Repository
class QuizRepository(private val jdbc: JdbcTemplate) {

    private val mapperResumen = RowMapper<QuizResumen> { rs, _ ->
        QuizResumen(
            id = rs.getLong("id"),
            asignaturaId = rs.getLong("asignatura_id"),
            titulo = rs.getString("titulo"),
            descripcion = rs.getString("descripcion"),
            dificultad = rs.getString("dificultad") ?: "MEDIA",
            totalPreguntas = rs.getInt("total_preguntas"),
            publicado = rs.getInt("publicado") == 1,
            creado = rs.getTimestamp("creado")?.toLocalDateTime()?.toString() ?: ""
        )
    }

    private val selectResumen = """
        SELECT t.id, u.asignatura_id, t.titulo, t.descripcion, t.dificultad, t.publicado, t.creado,
               (SELECT COUNT(*) FROM pregunta p WHERE p.test_id = t.id AND p.eliminado = 0) AS total_preguntas
        FROM test t JOIN unidad u ON u.id = t.unidad_id
    """.trimIndent()

    // ---------- consultas ----------

    fun asignaturaExiste(id: Long): Boolean =
        (jdbc.queryForObject("SELECT COUNT(*) FROM asignatura WHERE id = ?", Long::class.javaObjectType, id) ?: 0L) > 0L

    // lo que ve el alumno: solo quizzes publicados de esa asignatura
    fun publicadosDeAsignatura(asignaturaId: Long): List<QuizResumen> =
        jdbc.query(
            "$selectResumen WHERE u.asignatura_id = ? AND t.eliminado = 0 AND t.publicado = 1 ORDER BY t.creado DESC",
            mapperResumen, asignaturaId
        )

    // lo que ve el docente: todos sus quizzes (publicados u ocultos)
    fun deAutor(autorId: Long): List<QuizResumen> =
        jdbc.query(
            "$selectResumen WHERE t.autor_id = ? AND t.eliminado = 0 ORDER BY t.creado DESC",
            mapperResumen, autorId
        )

    fun cabecera(quizId: Long): CabeceraQuiz? =
        jdbc.query(
            """
            SELECT t.id, u.asignatura_id, t.autor_id, t.titulo, t.descripcion, t.dificultad, t.publicado
            FROM test t JOIN unidad u ON u.id = t.unidad_id
            WHERE t.id = ? AND t.eliminado = 0
            """.trimIndent(),
            RowMapper<CabeceraQuiz> { rs, _ ->
                val autor = rs.getLong("autor_id")
                CabeceraQuiz(
                    id = rs.getLong("id"),
                    asignaturaId = rs.getLong("asignatura_id"),
                    autorId = if (rs.wasNull()) null else autor,
                    titulo = rs.getString("titulo"),
                    descripcion = rs.getString("descripcion"),
                    dificultad = rs.getString("dificultad") ?: "MEDIA",
                    publicado = rs.getInt("publicado") == 1
                )
            },
            quizId
        ).firstOrNull()

    // preguntas vigentes del quiz, con sus alternativas (la vista del alumno se arma quitando lo secreto)
    fun preguntas(quizId: Long): List<PreguntaDocente> {
        val filas = jdbc.query(
            """
            SELECT p.id AS pregunta_id, p.enunciado, p.explicacion,
                   o.id AS opcion_id, o.texto, o.es_correcta, o.feedback
            FROM pregunta p JOIN opcion o ON o.pregunta_id = p.id
            WHERE p.test_id = ? AND p.eliminado = 0
            ORDER BY p.id, o.id
            """.trimIndent(),
            RowMapper<FilaPregunta> { rs, _ ->
                FilaPregunta(
                    preguntaId = rs.getLong("pregunta_id"),
                    enunciado = rs.getString("enunciado"),
                    explicacion = rs.getString("explicacion"),
                    opcionId = rs.getLong("opcion_id"),
                    texto = rs.getString("texto"),
                    correcta = rs.getInt("es_correcta") == 1,
                    feedback = rs.getString("feedback")
                )
            },
            quizId
        )
        return filas.groupBy { it.preguntaId }.map { (id, grupo) ->
            PreguntaDocente(
                id = id,
                enunciado = grupo.first().enunciado,
                explicacion = grupo.first().explicacion,
                opciones = grupo.map { OpcionDocente(it.opcionId, it.texto, it.correcta, it.feedback) }
            )
        }
    }

    fun intentosDe(usuarioId: Long): List<IntentoResumen> =
        jdbc.query(
            """
            SELECT i.id, i.test_id, t.titulo, i.fecha, i.total, i.aciertos
            FROM intento i JOIN test t ON t.id = i.test_id
            WHERE i.usuario_id = ?
            ORDER BY i.fecha DESC
            """.trimIndent(),
            RowMapper<IntentoResumen> { rs, _ ->
                IntentoResumen(
                    id = rs.getLong("id"),
                    quizId = rs.getLong("test_id"),
                    titulo = rs.getString("titulo"),
                    fecha = rs.getTimestamp("fecha")?.toLocalDateTime()?.toString() ?: "",
                    total = rs.getInt("total"),
                    aciertos = rs.getInt("aciertos")
                )
            },
            usuarioId
        )

    // ---------- escritura ----------

    // cada asignatura tiene una unidad "General" de la que cuelgan sus quizzes; se crea la primera vez
    fun unidadPorDefecto(asignaturaId: Long): Long {
        val existente = jdbc.query(
            "SELECT id FROM unidad WHERE asignatura_id = ? ORDER BY orden, id LIMIT 1",
            RowMapper<Long> { rs, _ -> rs.getLong("id") },
            asignaturaId
        ).firstOrNull()
        if (existente != null) return existente
        return jdbc.queryForObject(
            "INSERT INTO unidad (asignatura_id, orden, titulo, descripcion) VALUES (?, 1, 'General', 'Unidad general') RETURNING id",
            Long::class.javaObjectType, asignaturaId
        )!!
    }

    @Transactional
    fun crear(autorId: Long, q: QuizEntrada): Long {
        val unidadId = unidadPorDefecto(q.asignaturaId)
        val quizId = jdbc.queryForObject(
            "INSERT INTO test (unidad_id, autor_id, titulo, descripcion, dificultad, publicado) " +
                    "VALUES (?, ?, ?, ?, ?, 1) RETURNING id",
            Long::class.javaObjectType,
            unidadId, autorId, q.titulo.trim(), q.descripcion?.trim()?.ifBlank { null }, q.dificultad
        )!!
        insertarPreguntas(quizId, unidadId, autorId, q.preguntas)
        return quizId
    }

    @Transactional
    fun actualizar(quizId: Long, autorId: Long, q: QuizEntrada) {
        val unidadId = jdbc.queryForObject(
            "SELECT unidad_id FROM test WHERE id = ?", Long::class.javaObjectType, quizId
        )!!
        jdbc.update(
            "UPDATE test SET titulo = ?, descripcion = ?, dificultad = ? WHERE id = ?",
            q.titulo.trim(), q.descripcion?.trim()?.ifBlank { null }, q.dificultad, quizId
        )
        // las preguntas anteriores se marcan como eliminadas (no se borran) para que los intentos viejos conserven su historial
        jdbc.update("UPDATE pregunta SET eliminado = 1 WHERE test_id = ?", quizId)
        insertarPreguntas(quizId, unidadId, autorId, q.preguntas)
    }

    private fun insertarPreguntas(quizId: Long, unidadId: Long, autorId: Long, preguntas: List<PreguntaEntrada>) {
        preguntas.forEach { p ->
            val preguntaId = jdbc.queryForObject(
                "INSERT INTO pregunta (unidad_id, autor_id, enunciado, explicacion, test_id) " +
                        "VALUES (?, ?, ?, ?, ?) RETURNING id",
                Long::class.javaObjectType,
                unidadId, autorId, p.enunciado.trim(), p.explicacion?.trim()?.ifBlank { null }, quizId
            )!!
            p.opciones.forEach { o ->
                jdbc.update(
                    "INSERT INTO opcion (pregunta_id, texto, es_correcta, feedback) VALUES (?, ?, ?, ?)",
                    preguntaId, o.texto.trim(), if (o.correcta) 1 else 0, o.explicacion?.trim()?.ifBlank { null }
                )
            }
        }
    }

    fun cambiarPublicado(quizId: Long, publicado: Boolean) {
        jdbc.update("UPDATE test SET publicado = ? WHERE id = ?", if (publicado) 1 else 0, quizId)
    }

    fun eliminar(quizId: Long) {
        jdbc.update("UPDATE test SET eliminado = 1 WHERE id = ?", quizId)
    }

    @Transactional
    fun guardarIntento(
        usuarioId: Long,
        asignaturaId: Long,
        quizId: Long,
        total: Int,
        aciertos: Int,
        respuestas: List<RespuestaCorregida>
    ): Long {
        val intentoId = jdbc.queryForObject(
            "INSERT INTO intento (usuario_id, asignatura_id, total, aciertos, test_id) " +
                    "VALUES (?, ?, ?, ?, ?) RETURNING id",
            Long::class.javaObjectType,
            usuarioId, asignaturaId, total, aciertos, quizId
        )!!
        respuestas.forEach { r ->
            jdbc.update(
                "INSERT INTO respuesta (intento_id, pregunta_id, opcion_id, correcta) VALUES (?, ?, ?, ?)",
                intentoId, r.preguntaId, r.opcionId, if (r.correcta) 1 else 0
            )
        }
        return intentoId
    }
}