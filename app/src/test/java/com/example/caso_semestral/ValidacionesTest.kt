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

    @Test fun `validarLogin rechaza un usuario en blanco`() =
        assertFalse(validarLogin("  ", "clave1234"))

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

    @Test fun `validarAliasPorRol rechaza el prefijo sin nombre`() =
        assertFalse(validarAliasPorRol("Docente_", Rol.DOCENTE))

    // ---------- validarTema ----------
    @Test fun `validarTema acepta temas de 3 o mas caracteres`() =
        assertTrue(validarTema("  agua "))

    @Test fun `validarTema rechaza temas demasiado cortos`() =
        assertFalse(validarTema("  ab "))

    @Test fun `validarTema rechaza solo espacios`() = assertFalse(validarTema("     "))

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

    @Test fun `registroPaso1Valido rechaza a un docente sin prefijo`() =
        assertFalse(registroPaso1Valido("maria123", "12345678", "12345678", "", Rol.DOCENTE))

    // ---------- errorAsignaturas ----------
    // REEMPLAZAR `errorAsignaturas exige al menos una`
    @Test fun `errorAsignaturas rechaza la lista vacia`() =
        assertEquals("Elige al menos una asignatura", errorAsignaturas(emptyList()))

    // NUEVA
    @Test fun `errorAsignaturas acepta una`() = assertNull(errorAsignaturas(listOf(1)))

    // NUEVA
    @Test fun `errorAsignaturas acepta varias`() = assertNull(errorAsignaturas(listOf(1, 2, 3)))

    // ---------- errorCodigoSeccion ----------
    // REEMPLAZAR `errorCodigoSeccion valida que no este vacio, sea corto y sin espacios`
    @Test fun `errorCodigoSeccion pide el codigo`() =
        assertEquals("Ingresa el código de sección", errorCodigoSeccion("  "))

    // NUEVA
    @Test fun `errorCodigoSeccion controla el maximo de 20`() {
        assertNull(errorCodigoSeccion("A".repeat(20)))
        assertEquals("Máximo 20 caracteres", errorCodigoSeccion("A".repeat(21)))
    }

    // NUEVA
    @Test fun `errorCodigoSeccion rechaza espacios internos`() =
        assertEquals("El código no lleva espacios", errorCodigoSeccion("SEC A"))

    // NUEVA
    @Test fun `errorCodigoSeccion ignora espacios en los extremos`() =
        assertNull(errorCodigoSeccion(" SEC-A-2026 "))

    // ---------- errorPasswordLogin ----------
    // REEMPLAZAR `errorPasswordLogin pide la contrasena si esta en blanco`
    @Test fun `errorPasswordLogin pide la clave vacia`() =
        assertEquals("Ingresa tu contraseña", errorPasswordLogin(""))

    // NUEVA
    @Test fun `errorPasswordLogin trata los espacios como vacio`() =
        assertEquals("Ingresa tu contraseña", errorPasswordLogin("   "))

    // NUEVA
    @Test fun `errorPasswordLogin no exige largo minimo`() = assertNull(errorPasswordLogin("1"))

    // ---------- errorPassword ----------
    // REEMPLAZAR `errorPassword valida el largo entre 8 y 64`
    @Test fun `errorPassword pide la clave vacia`() =
        assertEquals("Ingresa una contraseña", errorPassword(""))

    // NUEVA
    @Test fun `errorPassword controla el limite inferior`() {
        assertEquals("Mínimo 8 caracteres", errorPassword("a".repeat(7)))
        assertNull(errorPassword("a".repeat(8)))
    }

    // NUEVA
    @Test fun `errorPassword controla el limite superior`() {
        assertNull(errorPassword("a".repeat(64)))
        assertEquals("Máximo 64 caracteres", errorPassword("a".repeat(65)))
    }

    // ---------- errorRepetir ----------
    // REEMPLAZAR `errorRepetir avisa si esta vacia o no coincide`
    @Test fun `errorRepetir pide repetir la clave`() =
        assertEquals("Repite la contraseña", errorRepetir("12345678", ""))

    // NUEVA
    @Test fun `errorRepetir distingue mayusculas`() =
        assertEquals("Las contraseñas no coinciden", errorRepetir("Clave123", "clave123"))

    // NUEVA
    @Test fun `errorRepetir acepta claves identicas`() =
        assertNull(errorRepetir("12345678", "12345678"))

    // ---------- errorTema ----------
    // REEMPLAZAR `errorTema devuelve el mensaje solo si el tema no es valido`
    @Test fun `errorTema acepta exactamente 3 caracteres`() = assertNull(errorTema("sol"))

    // NUEVA
    @Test fun `errorTema rechaza 2 caracteres`() =
        assertEquals("Escribe al menos 3 caracteres", errorTema("ab"))

    // NUEVA
    @Test fun `errorTema no cuenta espacios sobrantes`() {
        assertTrue(errorTema("  ab  ") != null)
    }
}
