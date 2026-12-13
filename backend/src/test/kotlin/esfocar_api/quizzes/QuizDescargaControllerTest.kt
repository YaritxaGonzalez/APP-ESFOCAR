package esfocar_api.quizzes

import esfocar_api.auth.Usuario
import esfocar_api.auth.UsuarioRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.http.HttpStatus
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class QuizDescargaControllerTest {

    private val repo = mock(QuizRepository::class.java)
    private val usuarios = mock(UsuarioRepository::class.java)
    private val controller = QuizDescargaController(repo, usuarios)
    private val alumno = Usuario(2L, "alum", "h", "ESTUDIANTE", 10L)

    @Test // N
    fun `descargar entrega los quizzes publicados con sus respuestas`() {
        val preguntas = listOf(
            PreguntaDocente(100L, "¿2+2?", "suma", listOf(OpcionDocente(1000L, "4", true, "ok")))
        )
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        cuando(repo.publicadosDeAsignatura(3L)).thenReturn(
            listOf(QuizResumen(7L, 3L, "Quiz", null, "MEDIA", 1, true, ""))
        )
        cuando(repo.preguntas(7L)).thenReturn(preguntas)

        assertEquals(
            listOf(QuizDocente(7L, 3L, "Quiz", null, "MEDIA", true, preguntas)),
            controller.descargar(3L, "alum")
        )
    }
    @Test // N
    fun `descargar con alias desconocido responde 401 sin consultar quizzes`() {
        val e = assertFailsWith<ErrorApi> { controller.descargar(3L, "nadie") }
        assertEquals(HttpStatus.UNAUTHORIZED, e.estado)
        verifyNoInteractions(repo)
    }
    @Test // N
    fun `descargar recorta el alias y devuelve lista vacia sin quizzes`() {
        cuando(usuarios.buscarPorAlias("alum")).thenReturn(alumno)
        assertEquals(emptyList(), controller.descargar(3L, "  alum "))
    }
}