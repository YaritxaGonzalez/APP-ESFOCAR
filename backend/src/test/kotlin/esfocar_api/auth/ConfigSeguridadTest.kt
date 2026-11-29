package esfocar_api.auth

import org.junit.jupiter.api.Test
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ConfigSeguridadTest {

    @Test
    fun `passwordEncoder devuelve un BCryptPasswordEncoder`() {
        assertIs<BCryptPasswordEncoder>(ConfigSeguridad().passwordEncoder())
    }

    @Test
    fun `passwordEncoder codifica sin guardar el texto plano y valida la clave`() {
        val encoder = ConfigSeguridad().passwordEncoder()
        val hash = encoder.encode("clave1234")!!

        assertNotEquals("clave1234", hash)
        assertTrue(encoder.matches("clave1234", hash))
        assertFalse(encoder.matches("otraClave1", hash))
    }
}