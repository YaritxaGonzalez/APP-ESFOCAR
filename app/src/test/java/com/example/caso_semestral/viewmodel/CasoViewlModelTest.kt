package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.CasoRepository
import com.example.caso_semestral.data.DatosCasos
import com.example.caso_semestral.data.local.AppDatabase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CasoViewModelTest {

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkObject(AppDatabase.Companion)
        val db = mockk<AppDatabase>()
        every { AppDatabase.obtener(any()) } returns db
        every { db.casoLocalDao() } returns mockk()
        every { db.usuarioDao() } returns mockk()
        mockkConstructor(CasoRepository::class)
        coEvery { anyConstructed<CasoRepository>().listaLocal(any(), any()) } returns DatosCasos()
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test fun `cargar muestra el error del servidor`() {
        coEvery { anyConstructed<CasoRepository>().sincronizar("ana", listOf(1)) } returns "Falló"
        val vm = CasoViewModel(appDePrueba())

        vm.cargar("ana", listOf(1))

        assertEquals("Falló", vm.estado.value.aviso)
    }

    @Test fun `cargar sin asignaturas deja el estado vacio`() {
        val vm = CasoViewModel(appDePrueba())

        vm.cargar("ana", emptyList())

        assertEquals(EstadoCasos(), vm.estado.value)
    }

    @Test fun `responder avisa si no se pudo guardar`() {
        coEvery { anyConstructed<CasoRepository>().responder("ana", 1L, 2L) } returns false
        val vm = CasoViewModel(appDePrueba())

        vm.responder("ana", listOf(1), 1L, 2L)

        assertEquals("No se pudo guardar tu respuesta.", vm.estado.value.aviso)
        coVerify(exactly = 0) { anyConstructed<CasoRepository>().sincronizarRespuestas(any()) }
    }
}