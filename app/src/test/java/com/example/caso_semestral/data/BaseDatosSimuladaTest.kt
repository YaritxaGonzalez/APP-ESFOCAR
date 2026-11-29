package com.example.caso_semestral.data

import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.model.Estudiante
import com.example.caso_semestral.model.Rol
import com.example.caso_semestral.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

class BaseDatosSimuladaTest {

    private val db = BaseDatosSimulada()

    // las listas son compartidas entre pruebas: cada prueba usa códigos propios
    private companion object {
        val contador = AtomicInteger(70_000)
    }

    private fun usuarioNuevo(): Usuario {
        val c = contador.incrementAndGet()
        return Usuario(c, "usuario_$c", "clave", LocalDate.of(2026, 1, 1), Rol.ESTUDIANTE)
    }

    private fun estudianteNuevo(asignaturas: List<Asignatura> = emptyList()): Estudiante {
        val c = contador.incrementAndGet()
        return Estudiante(c, usuarioNuevo(), asignaturas)
    }

    // ---------- getAsignaturas ----------
    @Test fun `getAsignaturas devuelve las tres asignaturas demo`() =
        assertEquals(3, db.getAsignaturas().size)

    @Test fun `getAsignaturas tiene nombres que empiezan con Asignatura demo`() =
        assertTrue(db.getAsignaturas().all { it.nombre.startsWith("Asignatura demo") })

    // ---------- getUnidades ----------
    @Test fun `getUnidades devuelve seis unidades`() =
        assertEquals(6, db.getUnidades().size)

    @Test fun `getUnidades tiene tres unidades en la asignatura 1`() =
        assertEquals(3, db.getUnidades().count { it.asignatura.id == 1 })

    // ---------- getContenidos ----------
    @Test fun `getContenidos devuelve seis contenidos`() =
        assertEquals(6, db.getContenidos().size)

    @Test fun `getContenidos pertenece siempre a una unidad existente`() {
        val ids = db.getUnidades().map { it.id }
        assertTrue(db.getContenidos().all { it.unidad.id in ids })
    }

    // ---------- getUsuarios ----------
    @Test fun `getUsuarios incluye al estudiante y al docente de prueba`() {
        val alias = db.getUsuarios().map { it.alias }
        assertTrue("cadete_romero" in alias && "docente_demo" in alias)
    }

    @Test fun `getUsuarios asigna el rol correcto a cada cuenta de prueba`() {
        assertEquals(Rol.ESTUDIANTE, db.getUsuarios().first { it.alias == "cadete_romero" }.rol)
        assertEquals(Rol.DOCENTE, db.getUsuarios().first { it.alias == "docente_demo" }.rol)
    }

    // ---------- getEstudiantes ----------
    @Test fun `getEstudiantes incluye al estudiante de prueba con dos asignaturas`() =
        assertEquals(2, db.getEstudiantes().first { it.usuario.alias == "cadete_romero" }.cantidadAsignaturas())

    @Test fun `getEstudiantes tiene al estudiante de prueba ligado a su cuenta`() =
        assertTrue(db.getEstudiantes().any { it.usuario.alias == "cadete_romero" })

    // ---------- getDocentes ----------
    @Test fun `getDocentes incluye al docente de prueba con dos asignaturas`() =
        assertEquals(2, db.getDocentes().first { it.usuario.alias == "docente_demo" }.cantidadAsignaturas())

    @Test fun `getDocentes tiene un usuario con rol DOCENTE`() =
        assertEquals(Rol.DOCENTE, db.getDocentes().first { it.usuario.alias == "docente_demo" }.usuario.rol)

    // ---------- addUsuario ----------
    @Test fun `addUsuario aumenta en uno la cantidad de usuarios`() {
        val antes = db.getUsuarios().size
        db.addUsuario(usuarioNuevo())
        assertEquals(antes + 1, db.getUsuarios().size)
    }

    @Test fun `addUsuario deja el usuario disponible por su alias`() {
        val nuevo = usuarioNuevo()
        db.addUsuario(nuevo)
        assertTrue(db.getUsuarios().any { it.alias == nuevo.alias })
    }

    // ---------- addEstudiante ----------
    @Test fun `addEstudiante aumenta en uno la cantidad de estudiantes`() {
        val antes = db.getEstudiantes().size
        db.addEstudiante(estudianteNuevo())
        assertEquals(antes + 1, db.getEstudiantes().size)
    }

    @Test fun `addEstudiante conserva las asignaturas indicadas`() {
        val nuevo = estudianteNuevo(listOf(Asignatura(1, "A")))
        db.addEstudiante(nuevo)
        assertEquals(1, db.getEstudiantes().first { it.codigo == nuevo.codigo }.cantidadAsignaturas())
    }

    // ---------- updateEstudiante ----------
    @Test fun `updateEstudiante reemplaza al estudiante con el mismo codigo`() {
        val nuevo = estudianteNuevo()
        db.addEstudiante(nuevo)

        db.updateEstudiante(nuevo.copy(asignaturas = listOf(Asignatura(2, "B"), Asignatura(3, "C"))))

        assertEquals(2, db.getEstudiantes().first { it.codigo == nuevo.codigo }.cantidadAsignaturas())
    }

    @Test fun `updateEstudiante con un codigo inexistente no agrega nada`() {
        val antes = db.getEstudiantes().size
        db.updateEstudiante(estudianteNuevo())
        assertEquals(antes, db.getEstudiantes().size)
    }
}