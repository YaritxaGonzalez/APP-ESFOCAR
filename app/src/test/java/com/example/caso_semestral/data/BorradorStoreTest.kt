package com.example.caso_semestral.data

import com.example.caso_semestral.appDePrueba
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BorradorStoreTest {

    private val store = BorradorStore(appDePrueba())

    private fun form(titulo: String) = QuizForm(
        asignaturaId = 2,
        titulo = titulo,
        descripcion = "Repaso",
        preguntas = listOf(
            PreguntaForm("¿Capital de Chile?", "", listOf(OpcionForm("Lima"), OpcionForm("Santiago", "Correcto")), 1)
        )
    )

    // el DataStore es compartido: cada test parte sin borradores
    @Before fun limpiar() = runBlocking {
        store.borrar("ana")
        store.borrar("luis")
    }

    // ---------- leer ----------
    @Test fun `leer devuelve el borrador guardado con todos sus datos`() = runTest {
        store.guardar("ana", form("Quiz uno"))

        assertEquals(form("Quiz uno"), store.leer("ana"))
    }

    @Test fun `leer devuelve null si el alias no tiene borrador`() = runTest {
        assertNull(store.leer("ana"))
    }

    // ---------- guardar ----------
    @Test fun `guardar reemplaza el borrador anterior del mismo alias`() = runTest {
        store.guardar("ana", form("Primero"))
        store.guardar("ana", form("Segundo"))

        assertEquals("Segundo", store.leer("ana")?.titulo)
    }

    @Test fun `guardar mantiene separado el borrador de cada alias`() = runTest {
        store.guardar("ana", form("De Ana"))
        store.guardar("luis", form("De Luis"))

        assertEquals("De Ana", store.leer("ana")?.titulo)
        assertEquals("De Luis", store.leer("luis")?.titulo)
    }

    // ---------- borrar ----------
    @Test fun `borrar elimina el borrador del alias`() = runTest {
        store.guardar("ana", form("Quiz uno"))

        store.borrar("ana")

        assertNull(store.leer("ana"))
    }

    @Test fun `borrar no afecta al borrador de otro alias`() = runTest {
        store.guardar("ana", form("De Ana"))
        store.guardar("luis", form("De Luis"))

        store.borrar("ana")

        assertEquals("De Luis", store.leer("luis")?.titulo)
    }
}
