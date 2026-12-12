package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.DatosQuizzes
import com.example.caso_semestral.data.QuizEstudioRepository
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.quizAlumno
import com.example.caso_semestral.quizResumen
import com.example.caso_semestral.resultadoIntento
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuizAlumnoViewModelTest {

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkObject(AppDatabase.Companion)
        val db = mockk<AppDatabase>()
        every { AppDatabase.obtener(any()) } returns db
        every { db.quizLocalDao() } returns mockk()
        every { db.usuarioDao() } returns mockk()
        mockkConstructor(QuizEstudioRepository::class)
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = QuizAlumnoViewModel(appDePrueba())

    private fun conQuizGuardado() {
        coEvery { anyConstructed<QuizEstudioRepository>().quiz(7L) } returns quizAlumno()
    }

    @Test fun `cargarLista sin asignaturas deja el estado vacio`() {
        val vm = crearVm()

        vm.cargarLista("ana", emptyList())

        assertEquals(EstadoListaAlumno(), vm.lista.value)
    }

    @Test fun `cargarLista sin conexion conserva lo guardado y avisa`() {
        coEvery { anyConstructed<QuizEstudioRepository>().listaLocal("ana", listOf(1)) } returns
                DatosQuizzes(listOf(quizResumen(7)))
        coEvery { anyConstructed<QuizEstudioRepository>().sincronizar("ana", listOf(1)) } returns "Sin red."
        val vm = crearVm()

        vm.cargarLista("ana", listOf(1))

        assertEquals(listOf(quizResumen(7)), vm.lista.value.quizzes)
        assertEquals("Sin red. Mostrando lo guardado en el teléfono.", vm.lista.value.error)
    }

    @Test fun `abrir carga el quiz guardado`() {
        conQuizGuardado()
        val vm = crearVm()

        vm.abrir(7L)

        assertEquals(quizAlumno(), vm.resolver.value.quiz)
    }

    @Test fun `abrir avisa si el quiz no esta guardado`() {
        coEvery { anyConstructed<QuizEstudioRepository>().quiz(7L) } returns null
        val vm = crearVm()

        vm.abrir(7L)

        assertNull(vm.resolver.value.quiz)
        assertNotNull(vm.resolver.value.error)
    }

    @Test fun `asegurar no vuelve a cargar un quiz abierto`() {
        conQuizGuardado()
        val vm = crearVm()
        vm.abrir(7L)

        vm.asegurar(7L)

        coVerify(exactly = 1) { anyConstructed<QuizEstudioRepository>().quiz(7L) }
    }

    @Test fun `elegir reemplaza la alternativa anterior`() {
        val vm = crearVm()

        vm.elegir(1L, 10L)
        vm.elegir(1L, 11L)

        assertEquals(mapOf(1L to 11L), vm.resolver.value.elegidas)
    }

    @Test fun `moverA limita el indice al rango de preguntas`() {
        conQuizGuardado()
        val vm = crearVm()
        vm.abrir(7L)

        vm.moverA(5)
        assertEquals(1, vm.resolver.value.indice)

        vm.moverA(-3)
        assertEquals(0, vm.resolver.value.indice)
    }

    @Test fun `enviar corrige y luego sincroniza`() {
        conQuizGuardado()
        coEvery { anyConstructed<QuizEstudioRepository>().responder("ana", 7L, mapOf(1L to 10L)) } returns
                resultadoIntento()
        coEvery { anyConstructed<QuizEstudioRepository>().sincronizarIntentos("ana") } just Runs
        val vm = crearVm()
        vm.abrir(7L)
        vm.elegir(1L, 10L)

        vm.enviar("ana")

        assertEquals(resultadoIntento(), vm.resolver.value.resultado)
        coVerify { anyConstructed<QuizEstudioRepository>().sincronizarIntentos("ana") }
    }

    @Test fun `enviar avisa si no se pudo guardar`() {
        conQuizGuardado()
        coEvery { anyConstructed<QuizEstudioRepository>().responder(any(), any(), any()) } returns null
        val vm = crearVm()
        vm.abrir(7L)

        vm.enviar("ana")

        assertNull(vm.resolver.value.resultado)
        assertNotNull(vm.resolver.value.error)
    }
}