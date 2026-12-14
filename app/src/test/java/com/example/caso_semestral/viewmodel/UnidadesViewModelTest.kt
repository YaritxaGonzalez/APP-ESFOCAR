package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.CasoRepository
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.MaterialAlumnoRepository
import com.example.caso_semestral.data.QuizEstudioRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.UnidadDetalle
import com.example.caso_semestral.data.UnidadRepository
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.MaterialLocalEntity
import com.example.caso_semestral.data.local.UnidadLocalEntity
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnidadesViewModelTest {

    private val archivo = MaterialLocalEntity(5L, 1L, "guia.pdf", "application/pdf", 100L)
    private val detalle = UnidadDetalle(UnidadLocalEntity(1L, 1L, 1, "Unidad 1", null))

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkObject(AppDatabase.Companion)
        every { AppDatabase.obtener(any()) } returns mockk<AppDatabase>(relaxed = true)
        mockkConstructor(
            UnidadRepository::class, CasoRepository::class,
            QuizEstudioRepository::class, MaterialAlumnoRepository::class
        )
        coEvery { anyConstructed<CasoRepository>().sincronizar(any(), any()) } returns null
        coEvery { anyConstructed<QuizEstudioRepository>().sincronizar(any(), any()) } returns null
        coEvery { anyConstructed<UnidadRepository>().sincronizar(any(), any()) } returns null
        coEvery { anyConstructed<UnidadRepository>().unidadesDe(any()) } returns listOf(detalle)
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargados(1) } returns mapOf(5L to 40)
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = UnidadesViewModel(appDePrueba())

    // ---------- abrirMaterial ----------
    @Test fun `abrirMaterial abre directo lo ya descargado`() {
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        var abierto: Int? = null
        vm.abrirMaterial(1, "ana", archivo) { abierto = it }
        assertEquals(40, abierto)
    }
    @Test fun `abrirMaterial descarga y luego abre`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargar(any(), any(), any()) } returns ResultadoQuiz.Exito(77)
        val vm = crearVm()
        var abierto: Int? = null
        vm.abrirMaterial(1, "ana", archivo) { abierto = it }
        assertEquals(77, abierto)
        assertEquals(77, vm.estado.value.descargados[5L])
    }
    @Test fun `abrirMaterial publica el error de descarga`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargar(any(), any(), any()) } returns ResultadoQuiz.Fallo("sin espacio")
        val vm = crearVm()
        var abierto: Int? = null
        vm.abrirMaterial(1, "ana", archivo) { abierto = it }
        assertNull(abierto)
        assertEquals("sin espacio", vm.estado.value.aviso)
        assertNull(vm.estado.value.descargandoId)
    }

    // ---------- cargar ----------
    @Test fun `cargar sin asignaturas deja el estado vacio`() {
        val vm = crearVm()
        vm.cargar(1, "ana", emptyList())
        assertEquals(EstadoUnidades(), vm.estado.value)
    }
    @Test fun `cargar avisa que esta sin conexion`() {
        coEvery { anyConstructed<UnidadRepository>().sincronizar(any(), any()) } returns MSG_SIN_CONEXION
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        assertEquals("Sin conexión. Estás viendo lo guardado en el teléfono.", vm.estado.value.aviso)
    }
    @Test fun `cargar muestra el primer error`() {
        coEvery { anyConstructed<CasoRepository>().sincronizar(any(), any()) } returns "fallo casos"
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        assertEquals("fallo casos", vm.estado.value.aviso)
        assertFalse(vm.estado.value.cargando)
    }

    // ---------- mostrar ----------
    @Test fun `mostrar publica las unidades por asignatura`() {
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        assertEquals(listOf(detalle), vm.estado.value.unidades[1])
    }
    @Test fun `mostrar publica los archivos descargados`() {
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        assertEquals(mapOf(5L to 40), vm.estado.value.descargados)
    }
    @Test fun `mostrar lee antes y despues de sincronizar`() {
        crearVm().cargar(1, "ana", listOf(1))
        coVerify(exactly = 2) { anyConstructed<UnidadRepository>().unidadesDe(1) }
    }
}
