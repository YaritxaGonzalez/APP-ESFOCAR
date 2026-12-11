package esfocar_api.asignaturas

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

data class Asignatura(
    val id: Long,
    val nombre: String?,
    val descripcion: String?
)

@Repository
class AsignaturaRepository(private val jdbc: JdbcTemplate) {

    private val mapper = RowMapper<Asignatura> { rs, _ ->
        Asignatura(
            id = rs.getLong("id"),
            nombre = rs.getString("nombre"),
            descripcion = rs.getString("descripcion")
        )
    }

    fun todas(): List<Asignatura> =
        jdbc.query("SELECT id, nombre, descripcion FROM asignatura ORDER BY id", mapper)

    // asignaturas en las que está inscrito el usuario (cursa o imparte)
    fun deUsuario(usuarioId: Long): List<Asignatura> =
        jdbc.query(
            """
            SELECT a.id, a.nombre, a.descripcion
            FROM asignatura a JOIN usuario_asignatura ua ON ua.asignatura_id = a.id
            WHERE ua.usuario_id = ? ORDER BY a.id
            """.trimIndent(),
            mapper, usuarioId
        )

    // deja al usuario inscrito exactamente en estas asignaturas, todo en una transacción
    @Transactional
    fun reemplazarDeUsuario(usuarioId: Long, asignaturaIds: List<Long>) {
        jdbc.update("DELETE FROM usuario_asignatura WHERE usuario_id = ?", usuarioId)
        asignaturaIds.forEach {
            jdbc.update(
                "INSERT INTO usuario_asignatura (usuario_id, asignatura_id) VALUES (?, ?)",
                usuarioId, it
            )
        }
    }
}