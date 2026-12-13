package esfocar_api.quizzes

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuizControllerTest {

    private val repo = mock(QuizRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = QuizController(repo, usuarios)

    private val docente = Usuario(1L, "prof", "h", "DOCENTE", null)
    private val otroDocente = Usuario(9L, "otro", "h", "DOCENTE", null)
    private val alumno = Usuario(2L, "alum", "h", "ESTUDIANTE", 10L)

    private fun cabecera(publicado: Boolean = true, autor: Long? = 1L) =
        CabeceraQuiz(7L, 3L, autor, "Quiz de prueba", "desc", "MEDIA", publicado)

    private fun preguntas() = listOf(
        PreguntaDocente(100L, "¿2+2?", "suma", listOf(
            OpcionDocente(1000L, "4", true, "ok"), OpcionDocente(1001L, "5", false, null))),
        PreguntaDocente(101L, "¿3+3?", null, listOf(
            OpcionDocente(1010L, "6", true, null), OpcionDocente(1011L, "7", false, null)))
    )

    private fun preguntaValida() = PreguntaEntrada(
        "¿2+2?", null, listOf(OpcionEntrada("4", true), OpcionEntrada("5", false))
    )

    private fun entrada(titulo: String = "Quiz de prueba") =
        QuizEntrada("prof", 3L, titulo, null, "MEDIA", listOf(preguntaValida()))

    private fun resumen() =
        QuizResumen(7L, 3L, "Quiz de prueba", null, "MEDIA", 2, true, "2026-01-01T10:00")

    private fun conUsuario(u: Usuario) {
        cuando(usuarios.buscarPorAlias(u.alias)).thenReturn(u)
    }

    private fun conQuiz(c: CabeceraQuiz = cabecera()) {
        cuando(repo.cabecera(7L)).thenReturn(c)
        cuando(repo.preguntas(7L)).thenReturn(preguntas())
    }

    private fun errorDe(bloque: () -> Unit): ErrorApi = assertFailsWith<ErrorApi>(block = bloque)

    private fun sinLlamadasA(metodo: String) =
        assertTrue(mockingDetails(repo).invocations.none { it.method.name == metodo })

    private fun errorAlCrear(q: QuizEntrada): ErrorApi {
        conUsuario(docente)
        return errorDe { controller.crear(q) }
    }

    // listarPorAsignatura
    @Test // R
    fun `listarPorAsignatura devuelve los quizzes publicados`() {
        cuando(repo.publicadosDeAsignatura(3L)).thenReturn(listOf(resumen()))
        assertEquals(listOf(resumen()), controller.listarPorAsignatura(3L))
    }
    @Test // R
    fun `listarPorAsignatura devuelve lista vacia si no hay quizzes`() {
        assertEquals(emptyList(), controller.listarPorAsignatura(3L))
    }
    @Test // N
    fun `listarPorAsignatura propaga el error del repositorio`() {
        cuando(repo.publicadosDeAsignatura(3L)).thenThrow(IllegalStateException("sin BD"))
        assertFailsWith<IllegalStateException> { controller.listarPorAsignatura(3L) }
    }

    // verQuiz
    @Test // R
    fun `verQuiz devuelve el quiz publicado con sus alternativas`() {
        conQuiz()
        val quiz = controller.verQuiz(7L)
        assertEquals(2, quiz.preguntas.size)
        assertEquals(listOf("4", "5"), quiz.preguntas[0].opciones.map { it.texto })
    }
    @Test // R
    fun `verQuiz de un quiz oculto responde 404`() {
        conQuiz(cabecera(publicado = false))
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.verQuiz(7L) }.estado)
    }
    @Test // N
    fun `verQuiz de un quiz inexistente responde 404`() {
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.verQuiz(999L) }.estado)
    }

    // responder
    @Test // R
    fun `responder corrige las respuestas y calcula el porcentaje`() {
        conUsuario(alumno)
        conQuiz()
        val corregidas = listOf(
            RespuestaCorregida(100L, 1000L, true), RespuestaCorregida(101L, 1011L, false)
        )
        cuando(repo.guardarIntento(2L, 3L, 7L, 2, 1, corregidas)).thenReturn(99L)

        val r = controller.responder(7L, IntentoEntrada("alum",
            listOf(RespuestaEntrada(100L, 1000L), RespuestaEntrada(101L, 1011L))))

        assertEquals(99L, r.intentoId)
        assertEquals(2, r.total)
        assertEquals(1, r.aciertos)
        assertEquals(50, r.porcentaje)
    }
    @Test // R
    fun `responder con una cuenta docente responde 403`() {
        conUsuario(docente)
        val e = errorDe { controller.responder(7L, IntentoEntrada("prof", emptyList())) }
        assertEquals(HttpStatus.FORBIDDEN, e.estado)
    }
    @Test // N
    fun `responder trata como no respondida una alternativa de otra pregunta`() {
        conUsuario(alumno)
        conQuiz()
        val r = controller.responder(7L, IntentoEntrada("alum", listOf(RespuestaEntrada(100L, 1010L))))
        assertEquals(0, r.aciertos)
        assertEquals(0, r.porcentaje)
        assertNull(r.preguntas[0].opcionElegidaId)
    }

    // misIntentos
    @Test // R
    fun `misIntentos devuelve los intentos del alumno`() {
        val intentos = listOf(IntentoResumen(1L, 7L, "Quiz", "2026-01-01T10:00", 2, 1))
        conUsuario(alumno)
        cuando(repo.intentosDe(2L)).thenReturn(intentos)
        assertEquals(intentos, controller.misIntentos("alum"))
    }
    @Test // R
    fun `misIntentos con alias desconocido responde 401`() {
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { controller.misIntentos("nadie") }.estado)
    }
    @Test // N
    fun `misIntentos con una cuenta docente responde 403`() {
        conUsuario(docente)
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.misIntentos("prof") }.estado)
        verifyNoInteractions(repo)
    }

    // misQuizzes
    @Test // R
    fun `misQuizzes devuelve los quizzes del docente`() {
        conUsuario(docente)
        cuando(repo.deAutor(1L)).thenReturn(listOf(resumen()))
        assertEquals(listOf(resumen()), controller.misQuizzes("prof"))
    }
    @Test // R
    fun `misQuizzes con una cuenta de estudiante responde 403`() {
        conUsuario(alumno)
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.misQuizzes("alum") }.estado)
    }
    @Test // N
    fun `misQuizzes devuelve lista vacia si el docente no tiene quizzes`() {
        conUsuario(docente)
        assertEquals(emptyList(), controller.misQuizzes("prof"))
    }

    // verParaEditar
    @Test // R
    fun `verParaEditar devuelve el quiz completo al autor`() {
        conUsuario(docente)
        conQuiz()
        val quiz = controller.verParaEditar(7L, "prof")
        assertEquals("Quiz de prueba", quiz.titulo)
        assertTrue(quiz.preguntas[0].opciones[0].correcta)
    }
    @Test // R
    fun `verParaEditar por un docente que no es el autor responde 403`() {
        conUsuario(otroDocente)
        conQuiz()
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.verParaEditar(7L, "otro") }.estado)
    }
    @Test // N
    fun `verParaEditar con una cuenta de estudiante responde 403`() {
        conUsuario(alumno)
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.verParaEditar(7L, "alum") }.estado)
        verifyNoInteractions(repo)
    }

    // crear
    @Test // R
    fun `crear con datos validos guarda el quiz y lo devuelve`() {
        val e = entrada()
        conUsuario(docente)
        conQuiz()
        cuando(repo.asignaturaExiste(3L)).thenReturn(true)
        cuando(repo.crear(1L, e)).thenReturn(7L)
        val quiz = controller.crear(e)
        assertEquals(7L, quiz.id)
        assertEquals(2, quiz.preguntas.size)
    }
    @Test // R
    fun `crear con titulo demasiado corto responde 400`() {
        assertEquals(HttpStatus.BAD_REQUEST, errorAlCrear(entrada(titulo = "ab")).estado)
    }
    @Test // N
    fun `crear en una asignatura inexistente responde 400 y no guarda`() {
        val e = errorAlCrear(entrada())
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
        assertEquals("La asignatura no existe", e.message)
        sinLlamadasA("crear")
    }

    // editar
    @Test // R
    fun `editar actualiza el quiz cuando lo pide su autor`() {
        val e = entrada()
        conUsuario(docente)
        conQuiz()
        val quiz = controller.editar(7L, e)
        verify(repo).actualizar(7L, 1L, e)
        assertEquals("Quiz de prueba", quiz.titulo)
    }
    @Test // R
    fun `editar un quiz que no existe responde 404`() {
        conUsuario(docente)
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.editar(7L, entrada()) }.estado)
    }
    @Test // N
    fun `editar con datos invalidos responde 400 y no actualiza`() {
        conUsuario(docente)
        conQuiz()
        val e = errorDe { controller.editar(7L, entrada(titulo = "ab")) }
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
        sinLlamadasA("actualizar")
    }

    // publicar
    @Test // R
    fun `publicar oculta el quiz y devuelve el nuevo estado`() {
        conUsuario(docente)
        conQuiz()
        val r = controller.publicar(7L, PublicarEntrada("prof", false))
        assertEquals(mapOf("publicado" to false), r)
        verify(repo).cambiarPublicado(7L, false)
    }
    @Test // R
    fun `publicar con una cuenta de estudiante responde 403`() {
        conUsuario(alumno)
        val e = errorDe { controller.publicar(7L, PublicarEntrada("alum", true)) }
        assertEquals(HttpStatus.FORBIDDEN, e.estado)
    }
    @Test // N
    fun `publicar por un docente que no es el autor no cambia el estado`() {
        conUsuario(otroDocente)
        conQuiz()
        val e = errorDe { controller.publicar(7L, PublicarEntrada("otro", true)) }
        assertEquals(HttpStatus.FORBIDDEN, e.estado)
        sinLlamadasA("cambiarPublicado")
    }

    // eliminar
    @Test // R
    fun `eliminar borra el quiz cuando lo pide su autor`() {
        conUsuario(docente)
        conQuiz()
        controller.eliminar(7L, "prof")
        verify(repo).eliminar(7L)
    }
    @Test // R
    fun `eliminar por un docente que no es el autor responde 403 y no borra`() {
        conUsuario(otroDocente)
        conQuiz()
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.eliminar(7L, "otro") }.estado)
        verify(repo, never()).eliminar(7L)
    }
    @Test // N
    fun `eliminar un quiz inexistente responde 404 y no borra`() {
        conUsuario(docente)
        assertEquals(HttpStatus.NOT_FOUND, errorDe { controller.eliminar(7L, "prof") }.estado)
        verify(repo, never()).eliminar(7L)
    }

    // usuarioConRol (privado)
    @Test // N
    fun `usuarioConRol informa usuario no encontrado`() {
        val e = errorDe { controller.misQuizzes("nadie") }
        assertEquals(HttpStatus.UNAUTHORIZED, e.estado)
        assertEquals("Usuario no encontrado", e.message)
    }
    @Test // N
    fun `usuarioConRol indica que la accion es solo para docentes`() {
        conUsuario(alumno)
        assertEquals("Esta acción es solo para docentes", errorDe { controller.misQuizzes("alum") }.message)
    }
    @Test // N
    fun `usuarioConRol ignora los espacios alrededor del alias`() {
        conUsuario(docente)
        controller.misQuizzes("  prof  ")
        verify(usuarios).buscarPorAlias("prof")
    }

    // quizDelDocente (privado)
    @Test // N
    fun `quizDelDocente informa quiz no encontrado`() {
        conUsuario(docente)
        assertEquals("Quiz no encontrado", errorDe { controller.verParaEditar(7L, "prof") }.message)
    }
    @Test // N
    fun `quizDelDocente indica que solo el autor puede modificar`() {
        conUsuario(otroDocente)
        conQuiz()
        val e = errorDe { controller.verParaEditar(7L, "otro") }
        assertEquals("Solo el autor puede modificar este quiz", e.message)
    }
    @Test // N
    fun `quizDelDocente rechaza un quiz sin autor`() {
        conUsuario(docente)
        conQuiz(cabecera(autor = null))
        assertEquals(HttpStatus.FORBIDDEN, errorDe { controller.verParaEditar(7L, "prof") }.estado)
    }

    // quizDocente (privado)
    @Test // N
    fun `quizDocente copia todos los datos de la cabecera`() {
        conUsuario(docente)
        conQuiz()
        assertEquals(
            QuizDocente(7L, 3L, "Quiz de prueba", "desc", "MEDIA", true, preguntas()),
            controller.verParaEditar(7L, "prof")
        )
    }
    @Test // N
    fun `quizDocente conserva el estado oculto`() {
        conUsuario(docente)
        conQuiz(cabecera(publicado = false))
        assertFalse(controller.verParaEditar(7L, "prof").publicado)
    }
    @Test // N
    fun `quizDocente admite un quiz sin preguntas`() {
        conUsuario(docente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        assertTrue(controller.verParaEditar(7L, "prof").preguntas.isEmpty())
    }

    // invalido (privado)
    @Test // N
    fun `invalido responde 400 con el mensaje de dificultad`() {
        val e = errorAlCrear(entrada().copy(dificultad = "EXTREMA"))
        assertEquals(HttpStatus.BAD_REQUEST, e.estado)
        assertEquals("La dificultad debe ser FACIL, MEDIA o DIFICIL", e.message)
    }
    @Test // N
    fun `invalido indica el numero de la pregunta con error`() {
        val q = entrada().copy(preguntas = listOf(preguntaValida(), preguntaValida().copy(enunciado = " ")))
        assertEquals(
            "Pregunta 2: el enunciado es obligatorio (máximo 1000 caracteres)",
            errorAlCrear(q).message
        )
    }
    @Test // N
    fun `invalido indica el numero de la alternativa con error`() {
        val p = preguntaValida().copy(
            opciones = listOf(OpcionEntrada("4", true), OpcionEntrada("  ", false))
        )
        assertEquals(
            "Pregunta 1, alternativa 2: el texto es obligatorio (máximo 500 caracteres)",
            errorAlCrear(entrada().copy(preguntas = listOf(p))).message
        )
    }

    // validar (privado)
    @Test // N
    fun `validar rechaza una descripcion de mas de 300 caracteres`() {
        val e = errorAlCrear(entrada().copy(descripcion = "a".repeat(301)))
        assertEquals("La descripción no puede superar los 300 caracteres", e.message)
    }
    @Test // N
    fun `validar rechaza mas de 30 preguntas`() {
        val e = errorAlCrear(entrada().copy(preguntas = List(31) { preguntaValida() }))
        assertEquals("El quiz debe tener entre 1 y 30 preguntas", e.message)
    }
    @Test // N
    fun `validar exige exactamente una alternativa correcta`() {
        val p = preguntaValida().copy(
            opciones = listOf(OpcionEntrada("4", true), OpcionEntrada("5", true))
        )
        val e = errorAlCrear(entrada().copy(preguntas = listOf(p)))
        assertEquals("Pregunta 1: debe haber exactamente una alternativa correcta", e.message)
    }
}