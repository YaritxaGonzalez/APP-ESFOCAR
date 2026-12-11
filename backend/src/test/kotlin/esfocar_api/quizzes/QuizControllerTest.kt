package esfocar_api.quizzes

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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

    private fun entrada(alias: String = "prof", titulo: String = "Quiz de prueba") = QuizEntrada(
        alias = alias, asignaturaId = 3L, titulo = titulo, descripcion = null, dificultad = "MEDIA",
        preguntas = listOf(PreguntaEntrada("¿2+2?", null,
            listOf(OpcionEntrada("4", true), OpcionEntrada("5", false))))
    )

    private fun resumen() = QuizResumen(7L, 3L, "Quiz de prueba", null, "MEDIA", 2, true, "2026-01-01T10:00")

    private fun estadoDelError(bloque: () -> Unit): HttpStatus = assertFailsWith<ErrorApi>(block = bloque).estado

    // ---------- listarPorAsignatura ----------
    @Test
    fun `listarPorAsignatura devuelve los quizzes publicados`() {
        cuando(repo.publicadosDeAsignatura(3L)).thenReturn(listOf(resumen()))
        assertEquals(listOf(resumen()), controller.listarPorAsignatura(3L))
    }

    @Test
    fun `listarPorAsignatura devuelve lista vacia si no hay quizzes`() {
        cuando(repo.publicadosDeAsignatura(3L)).thenReturn(emptyList())
        assertEquals(emptyList(), controller.listarPorAsignatura(3L))
    }

    // ---------- verQuiz ----------
    @Test
    fun `verQuiz devuelve el quiz publicado con sus alternativas`() {
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        cuando(repo.preguntas(7L)).thenReturn(preguntas())

        val quiz = controller.verQuiz(7L)

        assertEquals(2, quiz.preguntas.size)
        assertEquals(listOf("4", "5"), quiz.preguntas[0].opciones.map { it.texto })
    }

    @Test
    fun `verQuiz de un quiz oculto responde 404`() {
        cuando(repo.cabecera(7L)).thenReturn(cabecera(publicado = false))
        assertEquals(HttpStatus.NOT_FOUND, estadoDelError { controller.verQuiz(7L) })
    }

    // ---------- responder ----------
    @Test
    fun `responder corrige las respuestas y calcula el porcentaje`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        cuando(repo.preguntas(7L)).thenReturn(preguntas())
        val corregidas = listOf(
            RespuestaCorregida(100L, 1000L, true),
            RespuestaCorregida(101L, 1011L, false)
        )
        cuando(repo.guardarIntento(2L, 3L, 7L, 2, 1, corregidas)).thenReturn(99L)

        val r = controller.responder(7L, IntentoEntrada("alum",
            listOf(RespuestaEntrada(100L, 1000L), RespuestaEntrada(101L, 1011L))))

        assertEquals(99L, r.intentoId)
        assertEquals(2, r.total)
        assertEquals(1, r.aciertos)
        assertEquals(50, r.porcentaje)
    }

    @Test
    fun `responder con una cuenta docente responde 403`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        assertEquals(HttpStatus.FORBIDDEN, estadoDelError {
            controller.responder(7L, IntentoEntrada("prof", emptyList()))
        })
    }

    // ---------- misIntentos ----------
    @Test
    fun `misIntentos devuelve los intentos del alumno`() {
        val intentos = listOf(IntentoResumen(1L, 7L, "Quiz", "2026-01-01T10:00", 2, 1))
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        cuando(repo.intentosDe(2L)).thenReturn(intentos)

        assertEquals(intentos, controller.misIntentos("alum"))
    }

    @Test
    fun `misIntentos con alias desconocido responde 401`() {
        assertEquals(HttpStatus.UNAUTHORIZED, estadoDelError { controller.misIntentos("nadie") })
    }

    // ---------- misQuizzes ----------
    @Test
    fun `misQuizzes devuelve los quizzes del docente`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.deAutor(1L)).thenReturn(listOf(resumen()))

        assertEquals(listOf(resumen()), controller.misQuizzes("prof"))
    }

    @Test
    fun `misQuizzes con una cuenta de estudiante responde 403`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        assertEquals(HttpStatus.FORBIDDEN, estadoDelError { controller.misQuizzes("alum") })
    }

    // ---------- verParaEditar ----------
    @Test
    fun `verParaEditar devuelve el quiz completo al autor`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        cuando(repo.preguntas(7L)).thenReturn(preguntas())

        val quiz = controller.verParaEditar(7L, "prof")

        assertEquals("Quiz de prueba", quiz.titulo)
        assertEquals(true, quiz.preguntas[0].opciones[0].correcta)
    }

    @Test
    fun `verParaEditar por un docente que no es el autor responde 403`() {
        cuando(usuarios.buscarPorAlias("otro")).thenReturn(otroDocente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())

        assertEquals(HttpStatus.FORBIDDEN, estadoDelError { controller.verParaEditar(7L, "otro") })
    }

    // ---------- crear ----------
    @Test
    fun `crear con datos validos guarda el quiz y lo devuelve`() {
        val e = entrada()
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.asignaturaExiste(3L)).thenReturn(true)
        cuando(repo.crear(1L, e)).thenReturn(7L)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        cuando(repo.preguntas(7L)).thenReturn(preguntas())

        val quiz = controller.crear(e)

        assertEquals(7L, quiz.id)
        assertEquals(2, quiz.preguntas.size)
    }

    @Test
    fun `crear con titulo demasiado corto responde 400`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        assertEquals(HttpStatus.BAD_REQUEST, estadoDelError { controller.crear(entrada(titulo = "ab")) })
    }

    // ---------- editar ----------
    @Test
    fun `editar actualiza el quiz cuando lo pide su autor`() {
        val e = entrada()
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())
        cuando(repo.preguntas(7L)).thenReturn(preguntas())

        val quiz = controller.editar(7L, e)

        verify(repo).actualizar(7L, 1L, e)
        assertEquals("Quiz de prueba", quiz.titulo)
    }

    @Test
    fun `editar un quiz que no existe responde 404`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        assertEquals(HttpStatus.NOT_FOUND, estadoDelError { controller.editar(7L, entrada()) })
    }

    // ---------- publicar ----------
    @Test
    fun `publicar oculta el quiz y devuelve el nuevo estado`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())

        val r = controller.publicar(7L, PublicarEntrada("prof", false))

        assertEquals(mapOf("publicado" to false), r)
        verify(repo).cambiarPublicado(7L, false)
    }

    @Test
    fun `publicar con una cuenta de estudiante responde 403`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        assertEquals(HttpStatus.FORBIDDEN, estadoDelError {
            controller.publicar(7L, PublicarEntrada("alum", true))
        })
    }

    // ---------- eliminar ----------
    @Test
    fun `eliminar borra el quiz cuando lo pide su autor`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(docente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())

        controller.eliminar(7L, "prof")

        verify(repo).eliminar(7L)
    }

    @Test
    fun `eliminar por un docente que no es el autor responde 403 y no borra`() {
        cuando(usuarios.buscarPorAlias("otro")).thenReturn(otroDocente)
        cuando(repo.cabecera(7L)).thenReturn(cabecera())

        assertEquals(HttpStatus.FORBIDDEN, estadoDelError { controller.eliminar(7L, "otro") })
        verify(repo, never()).eliminar(7L)
    }
}