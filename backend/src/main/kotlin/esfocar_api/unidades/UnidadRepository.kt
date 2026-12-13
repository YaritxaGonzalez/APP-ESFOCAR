package esfocar_api.unidades

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

data class Unidad(
    val id: Long,
    val asignaturaId: Long,
    val orden: Int,
    val titulo: String,
    val descripcion: String?,
    val quizIds: List<Long> = emptyList(),
    val casoIds: List<Long> = emptyList(),
    val materialIds: List<Long> = emptyList()
)

@Repository
class UnidadRepository(private val jdbc: JdbcTemplate) {

    // cada unidad con los id de su contenido
    fun deAsignatura(asignaturaId: Long): List<Unidad> {
        val unidades = jdbc.query(
            "SELECT id, asignatura_id, orden, titulo, descripcion FROM unidad WHERE asignatura_id = ? ORDER BY orden, id",
            RowMapper<Unidad> { rs, _ ->
                Unidad(
                    rs.getLong("id"), rs.getLong("asignatura_id"), rs.getInt("orden"),
                    rs.getString("titulo"), rs.getString("descripcion")
                )
            },
            asignaturaId
        )
        if (unidades.isEmpty()) return unidades

        val quizzes = pares("SELECT id, unidad_id FROM test WHERE eliminado = 0 AND unidad_id IN $EN_ASIGNATURA", asignaturaId)
        val material = pares("SELECT id, unidad_id FROM documento WHERE eliminado = 0 AND unidad_id IN $EN_ASIGNATURA", asignaturaId)
        val casos = pares("SELECT id, unidad_id FROM caso WHERE asignatura_id = ?", asignaturaId)

        // un caso sin unidad (o de otra asignatura) se muestra en la primera
        val propias = unidades.map { it.id }.toSet()
        val primera = unidades.first().id

        return unidades.map { u ->
            u.copy(
                quizIds = quizzes.filter { it.second == u.id }.map { it.first },
                materialIds = material.filter { it.second == u.id }.map { it.first },
                casoIds = casos.filter { (if (it.second in propias) it.second else primera) == u.id }.map { it.first }
            )
        }
    }

    // (id del contenido, id de su unidad)
    private fun pares(sql: String, asignaturaId: Long): List<Pair<Long, Long>> =
        jdbc.query(sql, RowMapper<Pair<Long, Long>> { rs, _ -> rs.getLong(1) to rs.getLong(2) }, asignaturaId)

    fun asignaturaDe(unidadId: Long): Long? =
        jdbc.query(
            "SELECT asignatura_id FROM unidad WHERE id = ?",
            RowMapper<Long> { rs, _ -> rs.getLong(1) },
            unidadId
        ).firstOrNull()

    // false si no existe, no es del docente o es de otra asignatura
    @Transactional
    fun mover(tipo: String, contenidoId: Long, unidadId: Long, asignaturaId: Long, autorId: Long): Boolean {
        val filas = when (tipo) {
            "QUIZ" -> jdbc.update(
                "UPDATE test SET unidad_id = ? WHERE id = ? AND autor_id = ? AND unidad_id IN $EN_ASIGNATURA",
                unidadId, contenidoId, autorId, asignaturaId
            ).also {
                if (it > 0) jdbc.update("UPDATE pregunta SET unidad_id = ? WHERE test_id = ?", unidadId, contenidoId)
            }
            "MATERIAL" -> jdbc.update(
                "UPDATE documento SET unidad_id = ? WHERE id = ? AND autor_id = ? AND unidad_id IN $EN_ASIGNATURA",
                unidadId, contenidoId, autorId, asignaturaId
            )
            "CASO" -> jdbc.update(
                "UPDATE caso SET unidad_id = ? WHERE id = ? AND autor_id = ? AND asignatura_id = ?",
                unidadId, contenidoId, autorId, asignaturaId
            )
            else -> 0
        }
        return filas > 0
    }

    private companion object {
        const val EN_ASIGNATURA = "(SELECT id FROM unidad WHERE asignatura_id = ?)"
    }
}