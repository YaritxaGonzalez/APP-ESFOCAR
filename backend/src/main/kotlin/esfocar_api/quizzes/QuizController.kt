package esfocar_api.quizzes

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class QuizController(
    private val repo: QuizRepository,
    private val usuarios: UsuarioRepository
) {

    private val dificultades = listOf("FACIL", "MEDIA", "DIFICIL")

    // ================= ALUMNO =================

    // quizzes publicados de una asignatura (sin código: lo ven todos los que cursan la asignatura)
    @GetMapping("/asignaturas/{asignaturaId}/quizzes")
    fun listarPorAsignatura(@PathVariable("asignaturaId") asignaturaId: Long): List<QuizResumen> =
        repo.publicadosDeAsignatura(asignaturaId)

    // el quiz para responder: NO incluye cuál es la correcta ni las explicaciones
    @GetMapping("/quizzes/{id}")
    fun verQuiz(@PathVariable("id") id: Long): QuizAlumno {
        val c = repo.cabecera(id)?.takeIf { it.publicado }
            ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Quiz no encontrado")
        val preguntas = repo.preguntas(id).map { p ->
            PreguntaAlumno(p.id, p.enunciado, p.opciones.map { OpcionAlumno(it.id, it.texto) })
        }
        return QuizAlumno(c.id, c.asignaturaId, c.titulo, c.descripcion, c.dificultad, preguntas)
    }

    // el alumno envía sus respuestas y el servidor corrige: devuelve el puntaje y las explicaciones
    @PostMapping("/quizzes/{id}/intentos")
    fun responder(@PathVariable("id") id: Long, @RequestBody entrada: IntentoEntrada): ResultadoIntento {
        val alumno = usuarioConRol(entrada.alias, "ESTUDIANTE")
        val c = repo.cabecera(id)?.takeIf { it.publicado }
            ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Quiz no encontrado")
        val preguntas = repo.preguntas(id)
        if (preguntas.isEmpty()) throw ErrorApi(HttpStatus.BAD_REQUEST, "El quiz no tiene preguntas")

        val elegidas = entrada.respuestas.associate { it.preguntaId to it.opcionId }
        val corregidas = preguntas.map { p ->
            // si la alternativa enviada no pertenece a la pregunta, se toma como no respondida
            val elegida = elegidas[p.id]?.takeIf { e -> p.opciones.any { it.id == e } }
            RespuestaCorregida(p.id, elegida, p.opciones.any { it.id == elegida && it.correcta })
        }
        val total = preguntas.size
        val aciertos = corregidas.count { it.correcta }
        val intentoId = repo.guardarIntento(alumno.id, c.asignaturaId, id, total, aciertos, corregidas)

        val detalle = preguntas.map { p ->
            val corregida = corregidas.first { it.preguntaId == p.id }
            PreguntaResultado(
                preguntaId = p.id,
                enunciado = p.enunciado,
                explicacion = p.explicacion,
                opcionElegidaId = corregida.opcionId,
                acertada = corregida.correcta,
                opciones = p.opciones.map { OpcionResultado(it.id, it.texto, it.correcta, it.explicacion) }
            )
        }
        return ResultadoIntento(intentoId, total, aciertos, Math.round(aciertos * 100f / total), detalle)
    }

    // los intentos (con su puntaje) del alumno que pregunta
    @GetMapping("/intentos")
    fun misIntentos(@RequestParam("alias") alias: String): List<IntentoResumen> {
        val alumno = usuarioConRol(alias, "ESTUDIANTE")
        return repo.intentosDe(alumno.id)
    }

    // ================= DOCENTE =================

    // todos los quizzes del docente (publicados u ocultos)
    @GetMapping("/quizzes/mios")
    fun misQuizzes(@RequestParam("alias") alias: String): List<QuizResumen> {
        val docente = usuarioConRol(alias, "DOCENTE")
        return repo.deAutor(docente.id)
    }

    // el quiz completo (con respuestas correctas y explicaciones) para editarlo o verlo en vista previa
    @GetMapping("/quizzes/{id}/editar")
    fun verParaEditar(@PathVariable("id") id: Long, @RequestParam("alias") alias: String): QuizDocente {
        val docente = usuarioConRol(alias, "DOCENTE")
        return quizDocente(quizDelDocente(id, docente))
    }

    // crear y publicar: queda visible para todos los alumnos de la asignatura
    @PostMapping("/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    fun crear(@RequestBody entrada: QuizEntrada): QuizDocente {
        val docente = usuarioConRol(entrada.alias, "DOCENTE")
        validar(entrada)
        if (!repo.asignaturaExiste(entrada.asignaturaId)) {
            throw ErrorApi(HttpStatus.BAD_REQUEST, "La asignatura no existe")
        }
        val id = repo.crear(docente.id, entrada)
        return quizDocente(repo.cabecera(id)!!)
    }

    // editar un quiz (reemplaza título, dificultad y preguntas)
    @PutMapping("/quizzes/{id}")
    fun editar(@PathVariable("id") id: Long, @RequestBody entrada: QuizEntrada): QuizDocente {
        val docente = usuarioConRol(entrada.alias, "DOCENTE")
        quizDelDocente(id, docente)
        validar(entrada)
        repo.actualizar(id, docente.id, entrada)
        return quizDocente(repo.cabecera(id)!!)
    }

    // ocultar o volver a publicar
    @PatchMapping("/quizzes/{id}/publicado")
    fun publicar(@PathVariable("id") id: Long, @RequestBody entrada: PublicarEntrada): Map<String, Boolean> {
        val docente = usuarioConRol(entrada.alias, "DOCENTE")
        quizDelDocente(id, docente)
        repo.cambiarPublicado(id, entrada.publicado)
        return mapOf("publicado" to entrada.publicado)
    }

    @DeleteMapping("/quizzes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@PathVariable("id") id: Long, @RequestParam("alias") alias: String) {
        val docente = usuarioConRol(alias, "DOCENTE")
        quizDelDocente(id, docente)
        repo.eliminar(id)
    }

    // ================= apoyo =================

    // el servidor confía en el alias que manda la app, pero comprueba que exista y tenga el rol correcto
    private fun usuarioConRol(alias: String, rol: String): Usuario {
        val usuario = usuarios.buscarPorAlias(alias.trim())
            ?: throw ErrorApi(HttpStatus.UNAUTHORIZED, "Usuario no encontrado")
        if (usuario.rol != rol) {
            val quien = if (rol == "DOCENTE") "docentes" else "estudiantes"
            throw ErrorApi(HttpStatus.FORBIDDEN, "Esta acción es solo para $quien")
        }
        return usuario
    }

    // solo el autor puede modificar su quiz
    private fun quizDelDocente(id: Long, docente: Usuario): CabeceraQuiz {
        val c = repo.cabecera(id) ?: throw ErrorApi(HttpStatus.NOT_FOUND, "Quiz no encontrado")
        if (c.autorId != docente.id) {
            throw ErrorApi(HttpStatus.FORBIDDEN, "Solo el autor puede modificar este quiz")
        }
        return c
    }

    private fun quizDocente(c: CabeceraQuiz) = QuizDocente(
        id = c.id,
        asignaturaId = c.asignaturaId,
        titulo = c.titulo,
        descripcion = c.descripcion,
        dificultad = c.dificultad,
        publicado = c.publicado,
        preguntas = repo.preguntas(c.id)
    )

    private fun invalido(mensaje: String): Nothing = throw ErrorApi(HttpStatus.BAD_REQUEST, mensaje)

    private fun validar(q: QuizEntrada) {
        if (q.titulo.trim().length !in 3..150) invalido("El título debe tener entre 3 y 150 caracteres")
        if ((q.descripcion?.trim()?.length ?: 0) > 300) invalido("La descripción no puede superar los 300 caracteres")
        if (q.dificultad !in dificultades) invalido("La dificultad debe ser FACIL, MEDIA o DIFICIL")
        if (q.preguntas.isEmpty() || q.preguntas.size > 30) invalido("El quiz debe tener entre 1 y 30 preguntas")

        q.preguntas.forEachIndexed { indice, p ->
            val n = indice + 1
            if (p.enunciado.isBlank() || p.enunciado.trim().length > 1000) {
                invalido("Pregunta $n: el enunciado es obligatorio (máximo 1000 caracteres)")
            }
            if ((p.explicacion?.trim()?.length ?: 0) > 1000) {
                invalido("Pregunta $n: la explicación no puede superar los 1000 caracteres")
            }
            if (p.opciones.size !in 2..6) invalido("Pregunta $n: debe tener entre 2 y 6 alternativas")
            if (p.opciones.count { it.correcta } != 1) {
                invalido("Pregunta $n: debe haber exactamente una alternativa correcta")
            }
            p.opciones.forEachIndexed { j, o ->
                if (o.texto.isBlank() || o.texto.trim().length > 500) {
                    invalido("Pregunta $n, alternativa ${j + 1}: el texto es obligatorio (máximo 500 caracteres)")
                }
                if ((o.explicacion?.trim()?.length ?: 0) > 1000) {
                    invalido("Pregunta $n, alternativa ${j + 1}: la explicación no puede superar los 1000 caracteres")
                }
            }
        }
    }
}