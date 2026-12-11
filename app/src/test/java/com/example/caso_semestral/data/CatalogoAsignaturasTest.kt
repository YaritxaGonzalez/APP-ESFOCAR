package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.AsignaturaResponse
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.model.Asignatura
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class CatalogoAsignaturasTest {

    private val api = mockk<EsfocarApi>()
    private lateinit var original: List<Asignatura>

    @Before fun guardarEstado() {
        original = CatalogoAsignaturas.todas()
    }

    // el catálogo es un singleton: se restaura para no afectar otras pruebas
    @After fun restaurarEstado() {
        runBlocking {
            val respaldo = original.map { AsignaturaResponse(it.id.toLong(), it.nombre, null) }
            coEvery { api.asignaturas() } returns Response.success(respaldo)
            CatalogoAsignaturas.cargar(api)
        }
    }

    // ---------- todas ----------
    @Test fun `todas devuelve el valor actual de la lista`() =
        assertEquals(CatalogoAsignaturas.lista.value, CatalogoAsignaturas.todas())

    @Test fun `todas refleja la lista del servidor despues de cargar`() = runTest {
        coEvery { api.asignaturas() } returns Response.success(listOf(AsignaturaResponse(10L, "Redes", null)))

        CatalogoAsignaturas.cargar(api)

        assertEquals(listOf(Asignatura(10, "Redes")), CatalogoAsignaturas.todas())
    }

    // ---------- cargar ----------
    @Test fun `cargar actualiza la lista y usa Sin nombre cuando falta el nombre`() = runTest {
        coEvery { api.asignaturas() } returns Response.success(
            listOf(AsignaturaResponse(10L, "Redes", null), AsignaturaResponse(11L, null, null))
        )

        val actualizado = CatalogoAsignaturas.cargar(api)

        assertTrue(actualizado)
        assertEquals(listOf(Asignatura(10, "Redes"), Asignatura(11, "Sin nombre")), CatalogoAsignaturas.todas())
    }

    @Test fun `cargar sin conexion devuelve false y conserva la lista`() = runTest {
        val antes = CatalogoAsignaturas.todas()
        coEvery { api.asignaturas() } throws IOException("sin red")

        assertFalse(CatalogoAsignaturas.cargar(api))
        assertEquals(antes, CatalogoAsignaturas.todas())
    }
}