package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.MaterialAlumnoRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.remote.ArchivoDto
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
class MaterialAlumnoViewModelTest {

    private val guia = ArchivoDto(5L, 1L, "guia.pdf", "application/pdf", 100L, "2026-01-01")
    private val ppt = ArchivoDto(6L, 1L, "clase.pptx", "application/vnd.ms-powerpoint", 200L, "2026-01-02")

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // el ViewModel pide la base de datos y crea su propio repositorio
        mockkObject(AppDatabase.Companion)
        val db = mockk<AppDatabase>()
        every { AppDatabase.obtener(any()) } returns db
        every { db.documentoDao() } returns mockk<DocumentoDao>()
        mockkConstructor(MaterialAlumnoRepository::class)
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = MaterialAlumnoViewModel(appDePrueba())

    // ---------- cargar ----------
    @Test fun `cargar marca como descargados los archivos que ya estan en el telefono`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargados(1) } returns mapOf(5L to 40)
        coEvery { anyConstructed<MaterialAlumnoRepository>().listar("ana", listOf(1)) } returns
                ResultadoQuiz.Exito(listOf(guia, ppt))
        val vm = crearVm()

        vm.cargar(1, "ana", listOf(1))

        assertEquals(listOf(ItemMaterial(guia, 40), ItemMaterial(ppt, null)), vm.estado.value.items)
        assertFalse(vm.estado.value.cargando)
    }

    @Test fun `cargar publica el error si el servidor falla`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargados(1) } returns emptyMap()
        coEvery { anyConstructed<MaterialAlumnoRepository>().listar(any(), any()) } returns ResultadoQuiz.Fallo("sin red")
        val vm = crearVm()

        vm.cargar(1, "ana", listOf(1))

        assertEquals("sin red", vm.estado.value.error)
        assertFalse(vm.estado.value.cargando)
    }

    // ---------- abrir ----------
    @Test fun `abrir un archivo ya descargado lo abre sin volver a descargarlo`() {
        val vm = crearVm()
        var abierto: Int? = null

        vm.abrir(1, "ana", ItemMaterial(guia, 40)) { abierto = it }

        assertEquals(40, abierto)
        coVerify(exactly = 0) { anyConstructed<MaterialAlumnoRepository>().descargar(any(), any(), any()) }
    }

    @Test fun `abrir un archivo nuevo lo descarga, actualiza la lista y lo abre`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargados(1) } returns emptyMap()
        coEvery { anyConstructed<MaterialAlumnoRepository>().listar("ana", listOf(1)) } returns
                ResultadoQuiz.Exito(listOf(guia))
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargar(1, "ana", guia) } returns ResultadoQuiz.Exito(77)
        val vm = crearVm()
        vm.cargar(1, "ana", listOf(1))
        var abierto: Int? = null

        vm.abrir(1, "ana", ItemMaterial(guia, null)) { abierto = it }

        assertEquals(77, abierto)
        assertNull(vm.estado.value.descargandoId)
        assertEquals(77, vm.estado.value.items.first().docLocalId)
    }

    @Test fun `abrir publica el error y no abre nada si la descarga falla`() {
        coEvery { anyConstructed<MaterialAlumnoRepository>().descargar(any(), any(), any()) } returns
                ResultadoQuiz.Fallo("No se pudo descargar el archivo")
        val vm = crearVm()
        var abierto: Int? = null

        vm.abrir(1, "ana", ItemMaterial(guia, null)) { abierto = it }

        assertNull(abierto)
        assertEquals("No se pudo descargar el archivo", vm.estado.value.error)
        assertNull(vm.estado.value.descargandoId)
    }
}
