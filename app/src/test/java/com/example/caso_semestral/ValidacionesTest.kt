package com.example.caso_semestral

import com.example.caso_semestral.model.Rol
import org.junit.Assert.assertFalse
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
}