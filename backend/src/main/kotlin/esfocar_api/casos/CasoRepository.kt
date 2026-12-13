package esfocar_api.casos

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
class CasoRepository(private val jdbc: JdbcTemplate) {

    private val base = "SELECT id, asignatura_id, titulo, situacion FROM caso"

    private val mapper = RowMapper<Caso> { rs, _ ->
        Caso(
            rs.getLong("id"), rs.getLong("asignatura_id"),
            rs.getString("titulo"), rs.getString("situacion"), emptyList()
        )
    }

    private fun conAlternativas(casos: List<Caso>) = casos.map { c ->
        c.copy(
            alternativas = jdbc.query(
                "SELECT id, texto, es_correcta, retroalimentacion FROM caso_alternativa WHERE caso_id = ? ORDER BY id",
                RowMapper<Alternativa> { rs, _ ->
                    Alternativa(
                        rs.getLong("id"), rs.getString("texto"),
                        rs.getInt("es_correcta") == 1, rs.getString("retroalimentacion")
                    )
                },
                c.id
            )
        )
    }

    fun deAsignatura(asignaturaId: Long): List<Caso> =
        conAlternativas(jdbc.query("$base WHERE asignatura_id = ? ORDER BY actualizado DESC", mapper, asignaturaId))

    fun deAutor(autorId: Long): List<Caso> =
        conAlternativas(jdbc.query("$base WHERE autor_id = ? ORDER BY actualizado DESC", mapper, autorId))

    fun buscar(id: Long): Caso? =
        conAlternativas(jdbc.query("$base WHERE id = ?", mapper, id)).firstOrNull()

    fun autorDe(id: Long): Long? =
        jdbc.query("SELECT autor_id FROM caso WHERE id = ?", RowMapper<Long> { rs, _ -> rs.getLong(1) }, id)
            .firstOrNull()

    @Transactional
    fun crear(autorId: Long, c: CasoEntrada): Long {
        val id = jdbc.queryForObject(
            "INSERT INTO caso (asignatura_id, autor_id, titulo, situacion) VALUES (?, ?, ?, ?) RETURNING id",
            Long::class.javaObjectType,
            c.asignaturaId, autorId, c.titulo.trim(), c.situacion.trim()
        )!!
        insertarAlternativas(id, c.alternativas)
        return id
    }

    // al editar cambian las alternativas, así que las respuestas anteriores se descartan
    @Transactional
    fun actualizar(id: Long, c: CasoEntrada) {
        jdbc.update(
            "UPDATE caso SET asignatura_id = ?, titulo = ?, situacion = ?, actualizado = now() WHERE id = ?",
            c.asignaturaId, c.titulo.trim(), c.situacion.trim(), id
        )
        jdbc.update("DELETE FROM caso_respuesta WHERE caso_id = ?", id)
        jdbc.update("DELETE FROM caso_alternativa WHERE caso_id = ?", id)
        insertarAlternativas(id, c.alternativas)
    }

    private fun insertarAlternativas(casoId: Long, alternativas: List<AlternativaEntrada>) {
        alternativas.forEach {
            jdbc.update(
                "INSERT INTO caso_alternativa (caso_id, texto, es_correcta, retroalimentacion) VALUES (?, ?, ?, ?)",
                casoId, it.texto.trim(), if (it.correcta) 1 else 0, it.retroalimentacion.trim()
            )
        }
    }

    fun eliminar(id: Long) {
        jdbc.update("DELETE FROM caso WHERE id = ?", id)
    }

    fun responder(usuarioId: Long, casoId: Long, alternativaId: Long, correcta: Boolean) {
        jdbc.update(
            "INSERT INTO caso_respuesta (usuario_id, caso_id, alternativa_id, correcta) VALUES (?, ?, ?, ?) " +
                    "ON CONFLICT (usuario_id, caso_id) DO UPDATE SET " +
                    "alternativa_id = EXCLUDED.alternativa_id, correcta = EXCLUDED.correcta, fecha = now()",
            usuarioId, casoId, alternativaId, if (correcta) 1 else 0
        )
    }

    fun respuestasDe(usuarioId: Long): List<RespuestaCaso> =
        jdbc.query(
            "SELECT caso_id, alternativa_id, correcta FROM caso_respuesta WHERE usuario_id = ?",
            RowMapper<RespuestaCaso> { rs, _ ->
                RespuestaCaso(rs.getLong("caso_id"), rs.getLong("alternativa_id"), rs.getInt("correcta") == 1)
            },
            usuarioId
        )
}