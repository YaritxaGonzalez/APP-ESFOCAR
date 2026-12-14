package com.example.caso_semestral.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelosTest {

    private val usuario = Usuario(1, "Docente_Ana", "hash", LocalDate.of(2026, 1, 1), Rol.DOCENTE)
    private val redes = Asignatura(1, "Redes")
    private val bd = Asignatura(2, "Bases de datos")

    // ---------- Docente.cantidadAsignaturas ----------
    @Test fun `Docente cantidadAsignaturas cuenta las que imparte`() =
        assertEquals(2, Docente(1, usuario, listOf(redes, bd)).cantidadAsignaturas())

    @Test fun `Docente cantidadAsignaturas es 0 sin asignaturas`() =
        assertEquals(0, Docente(1, usuario, emptyList()).cantidadAsignaturas())

    @Test fun `Docente cantidadAsignaturas cuenta una sola`() {
        assertEquals(1, Docente(1, usuario, listOf(redes)).cantidadAsignaturas())
    }

    // ---------- Docente.imparte ----------
    @Test fun `Docente imparte es true para una de sus asignaturas`() =
        assertTrue(Docente(1, usuario, listOf(redes)).imparte(Asignatura(1, "otro nombre")))

    @Test fun `Docente imparte es false para una asignatura ajena`() =
        assertFalse(Docente(1, usuario, listOf(redes)).imparte(bd))

    @Test fun `Docente imparte es false sin asignaturas`() {
        assertFalse(Docente(1, usuario, emptyList()).imparte(redes))
    }

    // ---------- Estudiante.cantidadAsignaturas ----------
    @Test fun `Estudiante cantidadAsignaturas cuenta las que cursa`() =
        assertEquals(2, Estudiante(1, usuario, listOf(redes, bd)).cantidadAsignaturas())

    @Test fun `Estudiante cantidadAsignaturas es 0 sin asignaturas`() =
        assertEquals(0, Estudiante(1, usuario, emptyList()).cantidadAsignaturas())

    @Test fun `Estudiante cantidadAsignaturas cuenta una sola`() {
        assertEquals(1, Estudiante(1, usuario, listOf(redes)).cantidadAsignaturas())
    }
}
