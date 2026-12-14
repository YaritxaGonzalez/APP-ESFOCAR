package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.remote.ArchivoDto
import com.example.caso_semestral.data.remote.CasoApi
import com.example.caso_semestral.data.remote.CasoDto
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.MoverContenidoDto
import com.example.caso_semestral.data.remote.UnidadApi
import com.example.caso_semestral.data.remote.UnidadDto
import com.example.caso_semestral.quizResumen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class OrganizarUnidadesViewModelTest {

    private val unidades = mockk<UnidadApi>()
    private val api = mockk<EsfocarApi>()
    private val casos = mockk<CasoApi>()
    private val unidad = UnidadDto(3L, 1L, 1, "Unidad 1", null, emptyList(), emptyList(), emptyList())
    private val item = ItemContenido("QUIZ", 7L, "Quiz 7")

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkObject(ClienteApi)
        every { ClienteApi.unidades } returns unidades
        every { ClienteApi.api } returns api
        every { ClienteApi.casos } returns casos
        coEvery { unidades.deAsignatura(1L, "prof") } returns Response.success(listOf(unidad))
        coEvery { api.misQuizzes("prof") } returns
                Response.success(listOf(quizResumen(7L, 1L), quizResumen(8L, 2L)))
        coEvery { casos.mios("prof") } returns
                Response.success(listOf(CasoDto(9L, 1L, "Caso 9", "Situacion", emptyList())))
        coEvery { api.miMaterial("prof") } returns
                Response.success(listOf(ArchivoDto(5L, 1L, "guia.pdf", "application/pdf", 100L, "2026-01-01")))
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private val vm by lazy { OrganizarUnidadesViewModel() }

    // ---------- cargar ----------
    @Test fun `cargar publica las unidades`() {
        vm.cargar("prof", 1L)
        assertEquals(listOf(unidad), vm.estado.value.unidades)
    }
    @Test fun `cargar publica el fallo del servidor`() {
        coEvery { casos.mios("prof") } throws IOException()
        vm.cargar("prof", 1L)
        assertEquals(MSG_SIN_CONEXION, vm.estado.value.mensaje)
        assertTrue(vm.estado.value.items.isEmpty())
    }
    @Test fun `cargar indica que esta cargando`() {
        coEvery { unidades.deAsignatura(1L, "prof") } coAnswers { CompletableDeferred<Nothing>().await() }
        vm.cargar("prof", 1L)
        assertTrue(vm.estado.value.cargando)
    }

    // ---------- leer ----------
    @Test fun `leer filtra por asignatura`() {
        vm.cargar("prof", 1L)
        assertFalse(vm.estado.value.items.any { it.id == 8L })
    }
    @Test fun `leer junta quizzes, casos y material en orden`() {
        vm.cargar("prof", 1L)
        assertEquals(listOf("QUIZ", "CASO", "MATERIAL"), vm.estado.value.items.map { it.tipo })
    }
    @Test fun `leer usa el nombre del archivo como titulo`() {
        vm.cargar("prof", 1L)
        assertEquals("guia.pdf", vm.estado.value.items.last().titulo)
    }

    // ---------- mover ----------
    @Test fun `mover envia el contenido y recarga`() {
        coEvery { unidades.mover(any(), any()) } returns Response.success(Unit)
        vm.mover("prof", 1L, item, 3L)
        coVerify { unidades.mover(3L, MoverContenidoDto("prof", "QUIZ", 7L)) }
        assertEquals(listOf(unidad), vm.estado.value.unidades)
    }
    @Test fun `mover publica el error del servidor`() {
        coEvery { unidades.mover(any(), any()) } returns Response.error(403, cuerpoError("""{"error":"Sin permiso"}"""))
        vm.mover("prof", 1L, item, 3L)
        assertEquals("Sin permiso", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.moviendo)
    }
    @Test fun `mover informa falta de conexion`() {
        coEvery { unidades.mover(any(), any()) } throws IOException()
        vm.mover("prof", 1L, item, 3L)
        assertEquals(MSG_SIN_CONEXION, vm.estado.value.mensaje)
    }
}
