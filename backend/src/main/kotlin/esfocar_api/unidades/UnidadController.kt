package esfocar_api.unidades

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import esfocar_api.quizzes.ErrorApi
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class MoverContenido(val alias: String, val tipo: String, val contenidoId: Long)

@RestController
@RequestMapping("/api/unidades")
class UnidadController(
    private val repo: UnidadRepository,
    private val usuarios: UsuarioRepository
) {
    @GetMapping
    fun listar(
        @RequestParam("asignaturaId") asignaturaId: Long,
        @RequestParam("alias") alias: String
    ): List<Unidad> {
        usuario(alias)
        return repo.deAsignatura(asignaturaId)
    }

    @PutMapping("/{unidadId}/contenido")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun mover(@PathVariable("unidadId") unidadId: Long, @RequestBody entrada: MoverContenido) {
        val docente = usuario(entrada.alias)
        if (docente.rol != "DOCENTE") throw ErrorApi(HttpStatus.FORBIDDEN, "Esta acción es solo para docentes")

        val asignaturaId = repo.asignaturaDe(unidadId)
            ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Unidad no encontrada")

        if (!repo.mover(entrada.tipo.uppercase(), entrada.contenidoId, unidadId, asignaturaId, docente.id)) {
            throw ErrorApi(HttpStatus.BAD_REQUEST, "No puedes mover ese contenido a esta unidad")
        }
    }

    private fun usuario(alias: String): Usuario =
        usuarios.buscarPorAlias(alias.trim()) ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")
}