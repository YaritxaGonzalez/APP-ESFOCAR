package esfocar_api

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals

class SaludControllerTest {

    private val jdbc = mock(JdbcTemplate::class.java)
    private val controller = SaludController(jdbc)
    private val sql = "SELECT COUNT(*) FROM asignatura"

    // ---------- salud ----------
    @Test
    fun `salud responde estado ok`() {
        assertEquals(mapOf("estado" to "ok"), controller.salud())
    }

    @Test
    fun `salud no consulta la base de datos`() {
        controller.salud()
        verifyNoInteractions(jdbc)
    }

    @Test
    fun `salud responde ok aunque la base este caida`() {
        cuando(jdbc.queryForObject(sql, Int::class.java)).thenThrow(RuntimeException("caida"))

        assertEquals("ok", controller.salud()["estado"])
    }

    // ---------- saludDb ----------
    @Test
    fun `saludDb informa ok y la cantidad de asignaturas`() {
        cuando(jdbc.queryForObject(sql, Int::class.java)).thenReturn(3)

        assertEquals(mapOf("estado" to "ok", "asignaturas" to 3), controller.saludDb())
    }

    @Test
    fun `saludDb informa error con el tipo y mensaje de la causa raiz`() {
        cuando(jdbc.queryForObject(sql, Int::class.java))
            .thenThrow(RuntimeException("externo", IllegalStateException("fallo de conexion")))

        val r = controller.saludDb()

        assertEquals("error", r["estado"])
        assertEquals("IllegalStateException", r["tipo"])
        assertEquals("fallo de conexion", r["mensaje"])
    }

    @Test
    fun `saludDb recorta el mensaje de error a 300 caracteres`() {
        cuando(jdbc.queryForObject(sql, Int::class.java))
            .thenThrow(RuntimeException("x".repeat(500)))

        assertEquals("x".repeat(300), controller.saludDb()["mensaje"])
    }
}