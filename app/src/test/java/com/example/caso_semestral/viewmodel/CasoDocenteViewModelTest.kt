package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.data.CasoDocenteRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CasoDocenteViewModelTest {

    private val repo = mockk<CasoDocenteRepository>()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `guardar con datos vacios muestra los errores y no envia`() {
        val vm = CasoDocenteViewModel(repo)
        vm.nuevo(1L)

        vm.guardar("docente")

        assertTrue(vm.estado.value.form!!.intentoGuardar)
        coVerify(exactly = 0) { repo.guardar(any(), any()) }
    }

    @Test fun `quitar una alternativa anterior mantiene la correcta`() {
        val vm = CasoDocenteViewModel(repo)
        vm.nuevo(1L)
        vm.agregarAlternativa()
        vm.cambiar(vm.estado.value.form!!.copy(correcta = 2))

        vm.quitarAlternativa(0)

        assertEquals(1, vm.estado.value.form!!.correcta)
    }

    @Test fun `eliminar muestra el error del servidor`() {
        coEvery { repo.eliminar(5L, "docente") } returns "No permitido"
        val vm = CasoDocenteViewModel(repo)

        vm.eliminar("docente", 5L)

        assertEquals("No permitido", vm.estado.value.mensaje)
    }
}