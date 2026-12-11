package esfocar_api.asignaturas

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

data class AsignaturasUsuarioRequest(val asignaturaIds: List<Long> = emptyList())

@RestController
@RequestMapping("/api/usuario/asignaturas")
class UsuarioAsignaturasController(
    private val asignaturas: AsignaturaRepository,
    private val usuarios: UsuarioRepository
) {
    private val maxAsignaturas = 50

    @GetMapping
    fun listar(@RequestParam("alias") alias: String): List<Asignatura> =
        asignaturas.deUsuario(usuario(alias).id)

    // reemplaza la lista completa del usuario por la que llega
    @PutMapping
    fun reemplazar(
        @RequestParam("alias") alias: String,
        @RequestBody req: AsignaturasUsuarioRequest
    ): List<Asignatura> {
        val u = usuario(alias)
        val ids = req.asignaturaIds.distinct()
        if (ids.size > maxAsignaturas) throw ErrorApi(HttpStatus.BAD_REQUEST, "Demasiadas asignaturas")

        val validos = asignaturas.todas().map { it.id }.toSet()
        if (!validos.containsAll(ids)) throw ErrorApi(HttpStatus.BAD_REQUEST, "Alguna asignatura no existe")

        asignaturas.reemplazarDeUsuario(u.id, ids)
        return asignaturas.deUsuario(u.id)
    }

    private fun usuario(alias: String): Usuario =
        usuarios.buscarPorAlias(alias.trim()) ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")
}