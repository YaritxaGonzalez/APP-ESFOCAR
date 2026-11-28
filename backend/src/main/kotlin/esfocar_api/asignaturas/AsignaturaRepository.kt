package esfocar_api.asignaturas

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository

data class Asignatura(
    val id: Long,
    val nombre: String?,
    val descripcion: String?
)

@Repository
class AsignaturaRepository(private val jdbc: JdbcTemplate) {

    fun todas(): List<Asignatura> =
        jdbc.query(
            "SELECT id, nombre, descripcion FROM asignatura ORDER BY id",
            RowMapper<Asignatura> { rs, _ ->
                Asignatura(
                    id = rs.getLong("id"),
                    nombre = rs.getString("nombre"),
                    descripcion = rs.getString("descripcion")
                )
            }
        )
}