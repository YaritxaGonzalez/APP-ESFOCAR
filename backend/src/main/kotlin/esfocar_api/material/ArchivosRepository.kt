package esfocar_api.material

import esfocar_api.quizzes.QuizRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

data class ArchivoResumen(
    val id: Long,
    val asignaturaId: Long,
    val nombre: String,
    val mime: String,
    val tamano: Long,
    val actualizado: String
)

class ArchivoContenido(val nombre: String, val mime: String, val bytes: ByteArray)

@Repository
class ArchivosRepository(
    private val jdbc: JdbcTemplate,
    private val quizzes: QuizRepository
) {
    private val mapper = RowMapper<ArchivoResumen> { rs, _ ->
        ArchivoResumen(
            id = rs.getLong("id"),
            asignaturaId = rs.getLong("asignatura_id"),
            nombre = rs.getString("nombre") ?: "archivo",
            mime = rs.getString("mime") ?: "application/octet-stream",
            tamano = rs.getLong("tamano"),
            actualizado = rs.getTimestamp("actualizado")?.toLocalDateTime()?.toString() ?: ""
        )
    }

    // no se lee la columna "contenido" al listar: sería pesado
    private val base = """
        SELECT d.id, u.asignatura_id, d.nombre, d.mime, d.tamano, d.actualizado
        FROM documento d JOIN unidad u ON u.id = d.unidad_id
    """.trimIndent()

    // si el docente vuelve a subir un archivo con el mismo nombre, reemplaza al anterior
    @Transactional
    fun guardar(autorId: Long, asignaturaId: Long, nombre: String, mime: String, bytes: ByteArray): Long {
        retirar(autorId, asignaturaId, nombre)
        val unidadId = quizzes.unidadPorDefecto(asignaturaId)
        return jdbc.queryForObject(
            "INSERT INTO documento (unidad_id, autor_id, nombre, mime, tamano, contenido) " +
                    "VALUES (?, ?, ?, ?, ?, ?) RETURNING id",
            Long::class.javaObjectType,
            unidadId, autorId, nombre, mime, bytes.size.toLong(), bytes
        )!!
    }

    // borrado lógico: el archivo deja de verse, pero la fila queda
    fun retirar(autorId: Long, asignaturaId: Long, nombre: String): Int =
        jdbc.update(
            "UPDATE documento SET eliminado = 1 WHERE autor_id = ? AND nombre = ? AND eliminado = 0 " +
                    "AND unidad_id IN (SELECT id FROM unidad WHERE asignatura_id = ?)",
            autorId, nombre, asignaturaId
        )

    fun deAsignatura(asignaturaId: Long): List<ArchivoResumen> =
        jdbc.query(
            "$base WHERE u.asignatura_id = ? AND d.eliminado = 0 ORDER BY d.actualizado DESC",
            mapper, asignaturaId
        )

    // todo lo que subió un docente, en todas sus asignaturas
    fun deAutor(autorId: Long): List<ArchivoResumen> =
        jdbc.query(
            "$base WHERE d.autor_id = ? AND d.eliminado = 0 ORDER BY d.actualizado DESC",
            mapper, autorId
        )

    fun resumen(id: Long): ArchivoResumen? =
        jdbc.query("$base WHERE d.id = ?", mapper, id).firstOrNull()

    fun contenido(id: Long): ArchivoContenido? =
        jdbc.query(
            "SELECT nombre, mime, contenido FROM documento WHERE id = ? AND eliminado = 0",
            RowMapper<ArchivoContenido> { rs, _ ->
                ArchivoContenido(
                    rs.getString("nombre") ?: "archivo",
                    rs.getString("mime") ?: "application/octet-stream",
                    rs.getBytes("contenido") ?: ByteArray(0)
                )
            },
            id
        ).firstOrNull()
}