package com.example.caso_semestral.ui

import com.example.caso_semestral.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Test

class RutasTest {

    // ---------- visor ----------
    @Test fun `visor arma la ruta con el id del documento`() =
        assertEquals("visor/5", Rutas.visor(5))

    @Test fun `visor admite el id 0`() =
        assertEquals("visor/0", Rutas.visor(0))

    // ---------- quizForm ----------
    @Test fun `quizForm arma la ruta con el id del quiz`() =
        assertEquals("quiz_form/12", Rutas.quizForm(12L))

    @Test fun `quizForm con id 0 representa un quiz nuevo`() =
        assertEquals("quiz_form/0", Rutas.quizForm(0L))

    // ---------- quizResolver ----------
    @Test fun `quizResolver arma la ruta con el id del quiz`() =
        assertEquals("quiz_resolver/7", Rutas.quizResolver(7L))

    @Test fun `quizResolver acepta ids grandes`() =
        assertEquals("quiz_resolver/9000000000", Rutas.quizResolver(9_000_000_000L))

    // ---------- login ----------
    @Test fun `login para docente usa el rol en minusculas`() =
        assertEquals("login/docente", Rutas.login(Rol.DOCENTE))

    @Test fun `login para estudiante usa el rol en minusculas`() =
        assertEquals("login/estudiante", Rutas.login(Rol.ESTUDIANTE))

    // ---------- registro ----------
    @Test fun `registro para docente usa el rol en minusculas`() =
        assertEquals("registro/docente", Rutas.registro(Rol.DOCENTE))

    @Test fun `registro para estudiante usa el rol en minusculas`() =
        assertEquals("registro/estudiante", Rutas.registro(Rol.ESTUDIANTE))

    // ---------- rolDe ----------
    @Test fun `rolDe convierte docente en Rol DOCENTE`() =
        assertEquals(Rol.DOCENTE, Rutas.rolDe("docente"))

    @Test fun `rolDe asume ESTUDIANTE ante null o texto desconocido`() {
        assertEquals(Rol.ESTUDIANTE, Rutas.rolDe(null))
        assertEquals(Rol.ESTUDIANTE, Rutas.rolDe("otra-cosa"))
    }
}