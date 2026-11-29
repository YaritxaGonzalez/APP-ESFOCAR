package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.data.ResultadoTema
import com.example.caso_semestral.data.WikipediaRepository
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorarViewModelTest {

    private val repo = mockk<WikipediaRepository>()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    // ---------- buscar ----------
    @Test fun `buscar con un tema valido publica el resultado`() {
        val exito = ResultadoTema.Exito("Gravedad", "Fuerza", "Texto")
        coEvery { repo.buscar("Gravedad") } returns exito
        val vm = ExplorarViewModel(repo)

        vm.buscar("Gravedad")

        assertEquals(EstadoTema(cargando = false, resultado = exito), vm.estado.value)
    }

    @Test fun `buscar con un tema muy corto no consulta al repositorio`() {
        val vm = ExplorarViewModel(repo)

        vm.buscar("ab")

        assertEquals(EstadoTema(), vm.estado.value)
        coVerify(exactly = 0) { repo.buscar(any()) }
    }
}