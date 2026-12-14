package com.example.caso_semestral.data

import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsuarioRepositoryTest {

    private val repo = UsuarioRepository()

    // la base simulada se comparte entre pruebas: cada prueba usa su propio alias
    private fun aliasUnico() = "alias_${System.nanoTime()}"

    // ---------- obtenerAsignaturas ----------
    @Test fun `obtenerAsignaturas devuelve las tres asignaturas demo`() =
        assertEquals(3, repo.obtenerAsignaturas().size)

    @Test fun `obtenerAsignaturas devuelve ids distintos`() =
        assertEquals(listOf(1, 2, 3), repo.obtenerAsignaturas().map { it.id })

    @Test fun `obtenerAsignaturas devuelve nombres distintos`() {
        assertEquals(3, repo.obtenerAsignaturas().map { it.nombre }.toSet().size)
    }

    // ---------- obtenerUnidades ----------
    @Test fun `obtenerUnidades devuelve las unidades de la asignatura A`() =
        assertEquals(3, repo.obtenerUnidades(Asignatura(1, "A")).size)

    @Test fun `obtenerUnidades de una asignatura inexistente devuelve lista vacia`() =
        assertTrue(repo.obtenerUnidades(Asignatura(99, "X")).isEmpty())

    @Test fun `obtenerUnidades filtra por id y no por nombre`() {
        assertEquals(listOf(4, 5), repo.obtenerUnidades(Asignatura(2, "otro")).map { it.id })
    }

    // ---------- obtenerContenidos ----------
    @Test fun `obtenerContenidos devuelve los contenidos de la unidad 1`() {
        val unidad = repo.obtenerUnidades(Asignatura(1, "A")).first { it.id == 1 }
        assertEquals(2, repo.obtenerContenidos(unidad).size)
    }

    @Test fun `obtenerContenidos de una unidad sin contenidos devuelve lista vacia`() {
        val unidad = repo.obtenerUnidades(Asignatura(1, "A")).first { it.id == 3 }
        assertTrue(repo.obtenerContenidos(unidad).isEmpty())
    }

    @Test fun `obtenerContenidos devuelve solo los de esa unidad`() {
        val unidad = repo.obtenerUnidades(Asignatura(1, "A")).first { it.id == 2 }
        assertEquals(listOf(3, 4), repo.obtenerContenidos(unidad).map { it.id })
    }

    // ---------- obtenerUsuario ----------
    @Test fun `obtenerUsuario encuentra al estudiante de prueba`() =
        assertEquals(Rol.ESTUDIANTE, repo.obtenerUsuario("cadete_romero")?.rol)

    @Test fun `obtenerUsuario devuelve null si el alias no existe`() =
        assertNull(repo.obtenerUsuario("no_existe_xyz"))

    @Test fun `obtenerUsuario distingue mayusculas`() {
        assertNull(repo.obtenerUsuario("CADETE_ROMERO"))
    }

    // ---------- obtenerEstudiante ----------
    @Test fun `obtenerEstudiante devuelve al estudiante con sus asignaturas`() =
        assertEquals(2, repo.obtenerEstudiante("cadete_romero")?.cantidadAsignaturas())

    @Test fun `obtenerEstudiante devuelve null para un docente`() =
        assertNull(repo.obtenerEstudiante("docente_demo"))

    @Test fun `obtenerEstudiante devuelve null con un alias desconocido`() {
        assertNull(repo.obtenerEstudiante(aliasUnico()))
    }

    // ---------- obtenerDocente ----------
    @Test fun `obtenerDocente devuelve al docente de prueba`() =
        assertNotNull(repo.obtenerDocente("docente_demo"))

    @Test fun `obtenerDocente devuelve null para un estudiante`() =
        assertNull(repo.obtenerDocente("cadete_romero"))

    @Test fun `obtenerDocente devuelve null con un alias desconocido`() {
        assertNull(repo.obtenerDocente(aliasUnico()))
    }

    // ---------- existeAlias ----------
    @Test fun `existeAlias es true para un alias registrado`() =
        assertTrue(repo.existeAlias("cadete_romero"))

    @Test fun `existeAlias es false para un alias libre`() =
        assertFalse(repo.existeAlias(aliasUnico()))

    @Test fun `existeAlias es false con texto vacio`() {
        assertFalse(repo.existeAlias(""))
    }

    // ---------- registrar ----------
    @Test fun `registrar crea la cuenta y el estudiante sin asignaturas`() {
        val alias = aliasUnico()

        assertTrue(repo.registrar(alias, "clave1234"))
        assertTrue(repo.existeAlias(alias))
        assertEquals(0, repo.obtenerEstudiante(alias)?.cantidadAsignaturas())
    }

    @Test fun `registrar con un alias repetido devuelve false`() =
        assertFalse(repo.registrar("cadete_romero", "clave1234"))

    @Test fun `registrar asigna el rol estudiante`() {
        val alias = aliasUnico()
        repo.registrar(alias, "clave1234")
        assertEquals(Rol.ESTUDIANTE, repo.obtenerUsuario(alias)?.rol)
    }

    // ---------- actualizarAsignaturas ----------
    @Test fun `actualizarAsignaturas guarda las asignaturas elegidas`() {
        val alias = aliasUnico()
        repo.registrar(alias, "clave1234")
        val elegidas = listOf(Asignatura(1, "A"), Asignatura(3, "C"))

        repo.actualizarAsignaturas(alias, elegidas)

        assertEquals(elegidas, repo.obtenerEstudiante(alias)?.asignaturas)
    }

    @Test fun `actualizarAsignaturas ignora un alias que no existe`() {
        val alias = aliasUnico()

        repo.actualizarAsignaturas(alias, listOf(Asignatura(1, "A")))

        assertNull(repo.obtenerEstudiante(alias))
    }

    @Test fun `actualizarAsignaturas reemplaza la seleccion anterior`() {
        val alias = aliasUnico()
        repo.registrar(alias, "clave1234")
        repo.actualizarAsignaturas(alias, listOf(Asignatura(1, "A")))
        repo.actualizarAsignaturas(alias, listOf(Asignatura(2, "B")))
        assertEquals(listOf(2), repo.obtenerEstudiante(alias)?.asignaturas?.map { it.id })
    }

    // ---------- iniciarSesion ----------
    @Test fun `iniciarSesion acepta alias y clave correctos`() =
        assertTrue(repo.iniciarSesion("cadete_romero", "123456Abcdef"))

    @Test fun `iniciarSesion rechaza una clave incorrecta`() =
        assertFalse(repo.iniciarSesion("cadete_romero", "incorrecta"))

    @Test fun `iniciarSesion rechaza un alias desconocido`() {
        assertFalse(repo.iniciarSesion(aliasUnico(), "123456Abcdef"))
    }
}
