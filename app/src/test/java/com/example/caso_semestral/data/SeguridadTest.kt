package com.example.caso_semestral.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeguridadTest {


    // ---------- nuevoSalt ----------
    @Test fun `nuevoSalt genera 16 bytes en hexadecimal`() =
        assertTrue(Seguridad.nuevoSalt().matches(Regex("[0-9a-f]{32}")))

    @Test fun `nuevoSalt genera valores distintos`() =
        assertNotEquals(Seguridad.nuevoSalt(), Seguridad.nuevoSalt())

    // ---------- hash ----------
    @Test fun `hash es determinista con la misma clave y salt`() {
        val salt = Seguridad.nuevoSalt()
        assertEquals(Seguridad.hash("clave1234", salt), Seguridad.hash("clave1234", salt))
    }

    @Test fun `hash cambia si cambia la clave`() {
        val salt = Seguridad.nuevoSalt()
        assertNotEquals(Seguridad.hash("clave1234", salt), Seguridad.hash("otraClave9", salt))
    }

    // ---------- coincide ----------
    @Test fun `coincide acepta la clave correcta`() {
        val salt = Seguridad.nuevoSalt()
        assertTrue(Seguridad.coincide("clave1234", salt, Seguridad.hash("clave1234", salt)))
    }

    @Test fun `coincide rechaza una clave incorrecta`() {
        val salt = Seguridad.nuevoSalt()
        assertFalse(Seguridad.coincide("incorrecta1", salt, Seguridad.hash("clave1234", salt)))
    }

    @Test fun `coincide rechaza un hash vacio`() {
        assertFalse(Seguridad.coincide("clave1234", Seguridad.nuevoSalt(), ""))
    }
}
