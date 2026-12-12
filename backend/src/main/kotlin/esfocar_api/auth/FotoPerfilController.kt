package esfocar_api.auth

import esfocar_api.quizzes.ErrorApi
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

// contenido null = el usuario quitó su foto
class FilaFoto(val contenido: ByteArray?)

@Repository
class FotoPerfilRepository(private val jdbc: JdbcTemplate) {

    fun buscar(usuarioId: Long): FilaFoto? =
        jdbc.query(
            "SELECT contenido FROM foto_perfil WHERE usuario_id = ?",
            RowMapper<FilaFoto> { rs, _ -> FilaFoto(rs.getBytes("contenido")) },
            usuarioId
        ).firstOrNull()

    fun guardar(usuarioId: Long, contenido: ByteArray?) {
        jdbc.update(
            "INSERT INTO foto_perfil (usuario_id, contenido) VALUES (?, ?) " +
                    "ON CONFLICT (usuario_id) DO UPDATE SET contenido = EXCLUDED.contenido",
            usuarioId, contenido
        )
    }
}

@RestController
@RequestMapping("/api/usuarios/{alias}/foto")
class FotoPerfilController(
    private val fotos: FotoPerfilRepository,
    private val usuarios: UsuarioRepository
) {
    // 200 = hay foto, 204 = la quitaron, 404 = nunca se subió
    @GetMapping
    fun ver(@PathVariable("alias") alias: String): ResponseEntity<ByteArray> {
        val fila = fotos.buscar(idDe(alias)) ?: return ResponseEntity.notFound().build()
        val bytes = fila.contenido ?: return ResponseEntity.noContent().build()
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(bytes)
    }

    @PutMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun subir(@PathVariable("alias") alias: String, @RequestParam("archivo") archivo: MultipartFile) {
        if (archivo.isEmpty || archivo.size > 2L * 1024 * 1024) {
            throw ErrorApi(HttpStatus.BAD_REQUEST, "La foto no es válida (máximo 2 MB)")
        }
        fotos.guardar(idDe(alias), archivo.bytes)
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun quitar(@PathVariable("alias") alias: String) {
        fotos.guardar(idDe(alias), null)
    }

    private fun idDe(alias: String): Long =
        usuarios.buscarPorAlias(alias.trim())?.id
            ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")
}