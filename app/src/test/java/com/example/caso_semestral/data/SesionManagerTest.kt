package com.example.caso_semestral.data

import com.example.caso_semestral.appDePrueba
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SesionManagerTest {

    private val sesion = SesionManager(appDePrueba())

    // el DataStore es compartido: cada test parte sin sesión
    @Before fun limpiar() = runBlocking { sesion.cerrar() }

    // ---------- iniciar ----------
    @Test fun `iniciar guarda el id del usuario activo`() = runTest {
        sesion.iniciar(5)

        assertEquals(5, sesion.usuarioId.first())
    }

    @Test fun `iniciar con otro usuario reemplaza al anterior`() = runTest {
        sesion.iniciar(5)
        sesion.iniciar(9)

        assertEquals(9, sesion.usuarioId.first())
    }

    // ---------- cerrar ----------
    @Test fun `cerrar elimina la sesion activa`() = runTest {
        sesion.iniciar(5)

        sesion.cerrar()

        assertNull(sesion.usuarioId.first())
    }

    @Test fun `cerrar sin sesion iniciada deja el estado sin usuario`() = runTest {
        sesion.cerrar()

        assertNull(sesion.usuarioId.first())
    }
}
