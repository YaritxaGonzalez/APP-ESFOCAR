package esfocar_api.material

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository

data class DocumentoPersonal(val id: Long, val nombre: String, val mime: String, val tamano: Long)

@Repository
class DocumentoPersonalRepository(private val jdbc: JdbcTemplate) {

    private val mapper = RowMapper<DocumentoPersonal> { rs, _ ->
        DocumentoPersonal(
            id = rs.getLong("id"),
            nombre = rs.getString("nombre"),
            mime = rs.getString("mime"),
            tamano = rs.getLong("tamano")
        )
    }

    // no lee "contenido": sería pesado para una lista
    fun deUsuario(usuarioId: Long): List<DocumentoPersonal> =
        jdbc.query(
            "SELECT id, nombre, mime, tamano FROM documento_personal WHERE usuario_id = ? ORDER BY creado DESC",
            mapper, usuarioId
        )

    // si ya existe (mismo nombre y tamaño) no se duplica, por si la app reintenta
    fun guardar(usuarioId: Long, nombre: String, mime: String, bytes: ByteArray): DocumentoPersonal {
        val tamano = bytes.size.toLong()
        val existente = deUsuario(usuarioId).find { it.nombre == nombre && it.tamano == tamano }
        if (existente != null) return existente

        val id = jdbc.queryForObject(
            "INSERT INTO documento_personal (usuario_id, nombre, mime, tamano, contenido) " +
                    "VALUES (?, ?, ?, ?, ?) RETURNING id",
            Long::class.javaObjectType,
            usuarioId, nombre, mime, tamano, bytes
        )!!
        return DocumentoPersonal(id, nombre, mime, tamano)
    }

    // solo devuelve el archivo si pertenece a ese usuario
    fun contenido(id: Long, usuarioId: Long): ArchivoContenido? =
        jdbc.query(
            "SELECT nombre, mime, contenido FROM documento_personal WHERE id = ? AND usuario_id = ?",
            RowMapper<ArchivoContenido> { rs, _ ->
                ArchivoContenido(rs.getString("nombre"), rs.getString("mime"), rs.getBytes("contenido"))
            },
            id, usuarioId
        ).firstOrNull()

    fun eliminar(id: Long, usuarioId: Long) {
        jdbc.update("DELETE FROM documento_personal WHERE id = ? AND usuario_id = ?", id, usuarioId)
    }
}