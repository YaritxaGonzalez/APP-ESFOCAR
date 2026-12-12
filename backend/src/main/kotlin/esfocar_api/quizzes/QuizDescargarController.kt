package esfocar_api.quizzes

import esfocar_api.auth.UsuarioRepository
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class QuizDescargaController(
    private val repo: QuizRepository,
    private val usuarios: UsuarioRepository
) {

    // quizzes publicados de una asignatura CON respuestas, para corregir sin internet
    @GetMapping("/asignaturas/{asignaturaId}/quizzes/descarga")
    fun descargar(
        @PathVariable("asignaturaId") asignaturaId: Long,
        @RequestParam("alias") alias: String
    ): List<QuizDocente> {
        usuarios.buscarPorAlias(alias.trim())
            ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")

        return repo.publicadosDeAsignatura(asignaturaId).map { q ->
            QuizDocente(
                id = q.id,
                asignaturaId = q.asignaturaId,
                titulo = q.titulo,
                descripcion = q.descripcion,
                dificultad = q.dificultad,
                publicado = q.publicado,
                preguntas = repo.preguntas(q.id)
            )
        }
    }
}