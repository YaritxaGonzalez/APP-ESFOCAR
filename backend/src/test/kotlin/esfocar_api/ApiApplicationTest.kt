package esfocar_api

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockStatic
import org.springframework.boot.SpringApplication
import org.springframework.context.ConfigurableApplicationContext
import kotlin.test.assertFailsWith

// Todas NUEVAS
class ApiApplicationTest {
    private fun conSpringFalso(vararg args: String, fallo: RuntimeException? = null) {
        mockStatic(SpringApplication::class.java).use { spring ->
            val stub = spring.`when`<ConfigurableApplicationContext> {
                SpringApplication.run(ApiApplication::class.java, *args)
            }
            if (fallo != null) stub.thenThrow(fallo)
            else stub.thenReturn(mock(ConfigurableApplicationContext::class.java))

            main(arrayOf(*args))

            spring.verify { SpringApplication.run(ApiApplication::class.java, *args) }
        }
    }

    // ===== main =====
    @Test fun `main arranca la aplicacion sin argumentos`() = conSpringFalso()

    @Test fun `main entrega los argumentos a Spring`() = conSpringFalso("--server.port=0")

    @Test fun `main propaga el fallo de arranque`() {
        assertFailsWith<IllegalStateException> {
            conSpringFalso(fallo = IllegalStateException("sin BD"))
        }
    }
}
