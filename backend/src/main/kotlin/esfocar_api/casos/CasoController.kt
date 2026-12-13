package esfocar_api.casos

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/casos")
class CasoController(
    private val repo: CasoRepository,
    private val usuarios: UsuarioRepository
) {
    @GetMapping
    fun deAsignatura(@RequestParam("asignaturaId") asignaturaId: Long, @RequestParam("alias") alias: String): List<Caso> {
        usuario(alias)
        return repo.deAsignatura(asignaturaId)
    }

    @GetMapping("/mios")
    fun mios(@RequestParam("alias") alias: String): List<Caso> = repo.deAutor(docente(alias).id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun crear(@RequestBody entrada: CasoEntrada): Caso {
        val autor = docente(entrada.alias)
        validar(entrada)
        return repo.buscar(repo.crear(autor.id, entrada))!!
    }

    @PutMapping("/{id}")
    fun editar(@PathVariable("id") id: Long, @RequestBody entrada: CasoEntrada): Caso {
        comprobarAutor(id, docente(entrada.alias))
        validar(entrada)
        repo.actualizar(id, entrada)
        return repo.buscar(id)!!
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@PathVariable("id") id: Long, @RequestParam("alias") alias: String) {
        comprobarAutor(id, docente(alias))
        repo.eliminar(id)
    }

    @PutMapping("/{id}/respuesta")
    fun responder(@PathVariable("id") id: Long, @RequestBody entrada: RespuestaCasoEntrada): RespuestaCaso {
        val u = usuario(entrada.alias)
        val caso = repo.buscar(id) ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Caso no encontrado")
        val elegida = caso.alternativas.find { it.id == entrada.alternativaId }
            ?: throw ErrorApi(HttpStatus.BAD_REQUEST, "La alternativa no pertenece al caso")
        repo.responder(u.id, id, elegida.id, elegida.correcta)
        return RespuestaCaso(id, elegida.id, elegida.correcta)
    }

    @GetMapping("/respuestas")
    fun respuestas(@RequestParam("alias") alias: String): List<RespuestaCaso> =
        repo.respuestasDe(usuario(alias).id)

    private fun usuario(alias: String): Usuario =
        usuarios.buscarPorAlias(alias.trim()) ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")

    private fun docente(alias: String): Usuario = usuario(alias).also {
        if (it.rol != "DOCENTE") throw ErrorApi(HttpStatus.FORBIDDEN, "Esta acción es solo para docentes")
    }

    private fun comprobarAutor(id: Long, docente: Usuario) {
        val autor = repo.autorDe(id) ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Caso no encontrado")
        if (autor != docente.id) throw ErrorApi(HttpStatus.FORBIDDEN, "Solo el autor puede modificar este caso")
    }

    private fun validar(c: CasoEntrada) {
        fun invalido(mensaje: String): Nothing = throw ErrorApi(HttpStatus.BAD_REQUEST, mensaje)

        if (c.titulo.trim().length !in 3..150) invalido("El título debe tener entre 3 y 150 caracteres")
        if (c.situacion.trim().length !in 10..1000) invalido("La situación debe tener entre 10 y 1000 caracteres")
        if (c.alternativas.size !in 2..4) invalido("Debe haber entre 2 y 4 alternativas")
        if (c.alternativas.count { it.correcta } != 1) invalido("Debe haber exactamente una alternativa correcta")
        if (c.alternativas.any { it.texto.isBlank() || it.texto.length > 500 }) {
            invalido("Cada alternativa necesita un texto de hasta 500 caracteres")
        }
        if (c.alternativas.any { it.retroalimentacion.isBlank() || it.retroalimentacion.length > 1000 }) {
            invalido("Cada alternativa necesita retroalimentación de hasta 1000 caracteres")
        }
    }
}