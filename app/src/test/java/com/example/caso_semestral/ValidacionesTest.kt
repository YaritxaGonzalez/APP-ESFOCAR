package com.example.caso_semestral

import com.example.caso_semestral.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionesTest {

    // ---------- validarLogin ----------
    @Test fun `validarLogin acepta usuario y clave con texto`() =
        assertTrue(validarLogin("cadete01", "clave1234"))

    @Test fun `validarLogin rechaza una clave en blanco`() =
        assertFalse(validarLogin("cadete01", "   "))

    // ---------- validarRegistro ----------
    @Test fun `validarRegistro acepta datos correctos`() =
        assertTrue(validarRegistro("cadete01", "12345678", "12345678"))

    @Test fun `validarRegistro rechaza claves que no coinciden`() =
        assertFalse(validarRegistro("cadete01", "12345678", "87654321"))

    @Test fun `validarRegistro rechaza alias con caracteres que el servidor no acepta`() =
        assertFalse(validarRegistro("cadete 01", "12345678", "12345678"))

    @Test fun `validarRegistro rechaza claves de mas de 64 caracteres`() {
        val larga = "a".repeat(65)
        assertFalse(validarRegistro("cadete01", larga, larga))
    }

    // ---------- validarAliasPorRol ----------
    @Test fun `validarAliasPorRol acepta alias Docente_nombre para docentes`() =
        assertTrue(validarAliasPorRol("Docente_Maria", Rol.DOCENTE))

    @Test fun `validarAliasPorRol rechaza el prefijo Docente_ en estudiantes`() =
        assertFalse(validarAliasPorRol("Docente_Pedro", Rol.ESTUDIANTE))

    // ---------- validarTema ----------
    @Test fun `validarTema acepta temas de 3 o mas caracteres`() =
        assertTrue(validarTema("  agua "))

    @Test fun `validarTema rechaza temas demasiado cortos`() =
        assertFalse(validarTema("  ab "))

    @Test fun `errorTema devuelve el mensaje solo si el tema no es valido`() {
        assertNull(errorTema("agua"))
        assertEquals("Escribe al menos 3 caracteres", errorTema("ab"))
    }

    // ---------- errorAliasLogin ----------
    @Test fun `errorAliasLogin pide el usuario si esta en blanco`() =
        assertEquals("Ingresa tu usuario", errorAliasLogin("  ", Rol.ESTUDIANTE))

    @Test fun `errorAliasLogin avisa al estudiante que usa un alias de docente`() =
        assertEquals(
            "Ese alias es de docente: vuelve atrás e ingresa como docente",
            errorAliasLogin("Docente_Ana", Rol.ESTUDIANTE)
        )

    @Test fun `errorAliasLogin acepta cualquier alias de docente`() =
        assertNull(errorAliasLogin("docente01", Rol.DOCENTE))

    @Test fun `errorPasswordLogin pide la contrasena si esta en blanco`() {
        assertEquals("Ingresa tu contraseña", errorPasswordLogin(""))
        assertNull(errorPasswordLogin("clave1234"))
    }

    // ---------- errorAlias ----------
    @Test fun `errorAlias acepta un alias correcto`() =
        assertNull(errorAlias("cadete01", Rol.ESTUDIANTE))

    @Test fun `errorAlias avisa cuando esta vacio, corto o largo`() {
        assertEquals("Ingresa un alias", errorAlias("", Rol.ESTUDIANTE))
        assertEquals("Mínimo 4 caracteres", errorAlias("abc", Rol.ESTUDIANTE))
        assertEquals("Máximo 30 caracteres", errorAlias("a".repeat(31), Rol.ESTUDIANTE))
    }

    @Test fun `errorAlias rechaza caracteres no permitidos`() =
        assertEquals("Solo letras, números, punto, guion y guion bajo", errorAlias("cadete 01", Rol.ESTUDIANTE))

    @Test fun `errorAlias exige el prefijo Docente_ a los docentes`() {
        assertEquals("Debe ser Docente_[nombre] (ej. Docente_Maria)", errorAlias("maria123", Rol.DOCENTE))
        assertNull(errorAlias("Docente_Maria", Rol.DOCENTE))
    }

    @Test fun `errorAlias no deja a un estudiante usar el prefijo Docente_`() =
        assertEquals("El prefijo Docente_ es solo para docentes", errorAlias("Docente_Pedro", Rol.ESTUDIANTE))

    // ---------- errorPassword / errorRepetir ----------
    @Test fun `errorPassword valida el largo entre 8 y 64`() {
        assertEquals("Ingresa una contraseña", errorPassword(""))
        assertEquals("Mínimo 8 caracteres", errorPassword("1234567"))
        assertNull(errorPassword("12345678"))
        assertEquals("Máximo 64 caracteres", errorPassword("a".repeat(65)))
    }

    @Test fun `errorRepetir avisa si esta vacia o no coincide`() {
        assertEquals("Repite la contraseña", errorRepetir("12345678", ""))
        assertEquals("Las contraseñas no coinciden", errorRepetir("12345678", "87654321"))
        assertNull(errorRepetir("12345678", "12345678"))
    }

    // ---------- errorCodigoSeccion ----------
    @Test fun `errorCodigoSeccion valida que no este vacio, sea corto y sin espacios`() {
        assertEquals("Ingresa el código de sección", errorCodigoSeccion("  "))
        assertEquals("Máximo 20 caracteres", errorCodigoSeccion("A".repeat(21)))
        assertEquals("El código no lleva espacios", errorCodigoSeccion("SEC A 2026"))
        assertNull(errorCodigoSeccion(" SEC-A-2026 "))
    }

    // ---------- errorAsignaturas ----------
    @Test fun `errorAsignaturas exige al menos una`() {
        assertEquals("Elige al menos una asignatura", errorAsignaturas(emptyList()))
        assertNull(errorAsignaturas(listOf(1)))
    }

    // ---------- registroPaso1Valido ----------
    @Test fun `registroPaso1Valido exige codigo de seccion solo a los estudiantes`() {
        assertFalse(registroPaso1Valido("cadete01", "12345678", "12345678", "", Rol.ESTUDIANTE))
        assertTrue(registroPaso1Valido("cadete01", "12345678", "12345678", "SEC-A-2026", Rol.ESTUDIANTE))
        assertTrue(registroPaso1Valido("Docente_Ana", "12345678", "12345678", "", Rol.DOCENTE))
    }

    @Test fun `registroPaso1Valido rechaza si cualquier campo falla`() {
        assertFalse(registroPaso1Valido("abc", "12345678", "12345678", "SEC-A-2026", Rol.ESTUDIANTE))
        assertFalse(registroPaso1Valido("cadete01", "1234", "1234", "SEC-A-2026", Rol.ESTUDIANTE))
        assertFalse(registroPaso1Valido("cadete01", "12345678", "otra-clave", "SEC-A-2026", Rol.ESTUDIANTE))
    }
}