package esfocar_api.quizzes

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component

@Component
class InicializadorQuizzes(private val jdbc: JdbcTemplate) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(InicializadorQuizzes::class.java)

    override fun run(args: ApplicationArguments) {
        try {
            jdbc.execute("ALTER TABLE test ADD COLUMN IF NOT EXISTS dificultad VARCHAR(10) DEFAULT 'MEDIA'")
            jdbc.execute("ALTER TABLE test ADD COLUMN IF NOT EXISTS publicado SMALLINT DEFAULT 1")
            log.info("Tabla test lista para quizzes (columnas dificultad y publicado)")
        } catch (e: Exception) {
            log.warn("No se pudo preparar la tabla test: {}", e.javaClass.simpleName)
        }
    }
}