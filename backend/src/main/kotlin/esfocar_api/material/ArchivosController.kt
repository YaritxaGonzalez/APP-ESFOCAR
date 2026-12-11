package esfocar_api.material

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import esfocar_api.quizzes.QuizRepository
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.MultipartFile
import java.io.File

@RestController
@RequestMapping("/api")
class ArchivosController(
    private val repo: ArchivosRepository,
    private val quizzes: QuizRepository,
    private val usuarios: UsuarioRepository
) {
    private val maxBytes = 10L * 1024 * 1024

    // el docente sube un archivo a una asignatura; lo ven los alumnos que la cursan
    @PostMapping("/material", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun subir(
        @RequestParam("alias") alias: String,
        @RequestParam("asignaturaId") asignaturaId: Long,
        @RequestParam("nombre", required = false) nombre: String?,
        @RequestParam("archivo") archivo: MultipartFile
    ): ResponseEntity<ArchivoResumen> {
        val docente = usuarioConRol(alias, "DOCENTE")
        if (!quizzes.asignaturaExiste(asignaturaId)) throw ErrorApi(HttpStatus.BAD_REQUEST, "La asignatura no existe")
        if (archivo.isEmpty) throw ErrorApi(HttpStatus.BAD_REQUEST, "El archivo está vacío")
        if (archivo.size > maxBytes) throw ErrorApi(HttpStatus.PAYLOAD_TOO_LARGE, "El archivo supera el máximo de 10 MB")

        val mime = (archivo.contentType ?: "application/octet-stream").substringBefore(";").trim()
        if (mime != "application/pdf" && !mime.startsWith("image/") && mime != "text/plain") {
            throw ErrorApi(HttpStatus.BAD_REQUEST, "Solo se permiten PDF, imágenes o texto")
        }

        // el nombre llega aparte (en la URL) para que las tildes no se dañen
        val bruto = nombre?.takeIf { it.isNotBlank() } ?: archivo.originalFilename ?: "archivo"
        val limpio = File(bruto).name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(150).ifBlank { "archivo" }

        val id = repo.guardar(docente.id, asignaturaId, limpio, mime, archivo.bytes)
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.resumen(id)!!)
    }

    // lista del material de una asignatura (solo usuarios registrados)
    @GetMapping("/asignaturas/{asignaturaId}/material")
    fun listar(
        @PathVariable("asignaturaId") asignaturaId: Long,
        @RequestParam("alias") alias: String
    ): List<ArchivoResumen> {
        usuario(alias)
        return repo.deAsignatura(asignaturaId)
    }

    // todo lo que subió este docente, en todas sus asignaturas (se ve igual desde cualquier teléfono)
    @GetMapping("/material/mios")
    fun mios(@RequestParam("alias") alias: String): List<ArchivoResumen> {
        val docente = usuarioConRol(alias, "DOCENTE")
        return repo.deAutor(docente.id)
    }

    @GetMapping("/material/{id}/archivo")
    fun descargar(
        @PathVariable("id") id: Long,
        @RequestParam("alias") alias: String
    ): ResponseEntity<ByteArray> {
        usuario(alias)
        val a = repo.contenido(id) ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Material no encontrado")
        val tipo = runCatching { MediaType.parseMediaType(a.mime) }.getOrDefault(MediaType.APPLICATION_OCTET_STREAM)
        return ResponseEntity.ok()
            .contentType(tipo)
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.inline().filename(a.nombre, Charsets.UTF_8).build().toString()
            )
            .body(a.bytes)
    }

    // el docente retira un archivo suyo (si no existe, no pasa nada)
    @DeleteMapping("/material")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun retirar(
        @RequestParam("alias") alias: String,
        @RequestParam("asignaturaId") asignaturaId: Long,
        @RequestParam("nombre") nombre: String
    ) {
        val docente = usuarioConRol(alias, "DOCENTE")
        repo.retirar(docente.id, asignaturaId, nombre)
    }

    private fun usuario(alias: String): Usuario =
        usuarios.buscarPorAlias(alias.trim()) ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")

    private fun usuarioConRol(alias: String, rol: String): Usuario {
        val u = usuario(alias)
        if (u.rol != rol) throw ErrorApi(HttpStatus.FORBIDDEN, "Esta acción es solo para docentes")
        return u
    }
}

// archivo demasiado grande: Spring lo rechaza antes de llegar al controlador
@RestControllerAdvice
class ManejadorArchivos {

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun muyGrande(e: MaxUploadSizeExceededException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(mapOf("error" to "El archivo supera el máximo de 10 MB"))
}