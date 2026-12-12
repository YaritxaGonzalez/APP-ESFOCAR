package esfocar_api.material

import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.io.File

@RestController
@RequestMapping("/api/documentos-personales")
class DocumentoPersonalController(
    private val repo: DocumentoPersonalRepository,
    private val usuarios: UsuarioRepository
) {
    private val maxBytes = 10L * 1024 * 1024

    @GetMapping
    fun listar(@RequestParam("alias") alias: String): List<DocumentoPersonal> =
        repo.deUsuario(idDe(alias))

    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun subir(
        @RequestParam("alias") alias: String,
        @RequestParam("nombre") nombre: String,
        @RequestParam("archivo") archivo: MultipartFile
    ): ResponseEntity<DocumentoPersonal> {
        val usuarioId = idDe(alias)
        if (archivo.isEmpty) throw ErrorApi(HttpStatus.BAD_REQUEST, "El archivo está vacío")
        if (archivo.size > maxBytes) throw ErrorApi(HttpStatus.PAYLOAD_TOO_LARGE, "El archivo supera el máximo de 10 MB")

        val limpio = File(nombre).name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(150).ifBlank { "archivo" }
        val mime = (archivo.contentType ?: "application/octet-stream").substringBefore(";").trim().take(100)

        return ResponseEntity.status(HttpStatus.CREATED).body(repo.guardar(usuarioId, limpio, mime, archivo.bytes))
    }

    @GetMapping("/{id}/archivo")
    fun descargar(@PathVariable("id") id: Long, @RequestParam("alias") alias: String): ResponseEntity<ByteArray> {
        val a = repo.contenido(id, idDe(alias))
            ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Documento no encontrado")
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).body(a.bytes)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@PathVariable("id") id: Long, @RequestParam("alias") alias: String) {
        repo.eliminar(id, idDe(alias))
    }

    private fun idDe(alias: String): Long =
        usuarios.buscarPorAlias(alias.trim())?.id
            ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")
}