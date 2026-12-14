package esfocar_api.quizzes

import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.springframework.boot.ApplicationArguments
import org.springframework.jdbc.core.JdbcTemplate

class InicializadorQuizzesTest {

    private val jdbc = mock(JdbcTemplate::class.java)
    private val args = mock(ApplicationArguments::class.java)

    private val sqlDificultad = "ALTER TABLE test ADD COLUMN IF NOT EXISTS dificultad VARCHAR(10) DEFAULT 'MEDIA'"
    private val sqlPublicado = "ALTER TABLE test ADD COLUMN IF NOT EXISTS publicado SMALLINT DEFAULT 1"

    @Test // R
    fun `run agrega las columnas dificultad y publicado`() {
        InicializadorQuizzes(jdbc).run(args)
        verify(jdbc).execute(sqlDificultad)
        verify(jdbc).execute(sqlPublicado)
    }
    @Test // R
    fun `run no lanza excepcion si la base de datos falla`() {
        Mockito.doThrow(RuntimeException("sin BD")).`when`(jdbc).execute(sqlDificultad)
        InicializadorQuizzes(jdbc).run(args)
        verify(jdbc, never()).execute(sqlPublicado)
    }
    @Test // N
    fun `run no lanza excepcion si falla la segunda columna`() {
        Mockito.doThrow(RuntimeException("sin permiso")).`when`(jdbc).execute(sqlPublicado)
        InicializadorQuizzes(jdbc).run(args)
        verify(jdbc).execute(sqlDificultad)
    }
}