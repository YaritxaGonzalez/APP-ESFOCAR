package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.QuizAlumnoRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.intentoResumen
import com.example.caso_semestral.quizAlumno
import com.example.caso_semestral.quizResumen
import com.example.caso_semestral.resultadoIntento
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockkConstructor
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
class QuizAlumnoViewModelTest {

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkConstructor(QuizAlumnoRepository::class)   // el ViewModel crea su propio repositorio
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun repo() = io.mockk.MockKMatcherScope::class.let { }   // (no se usa; ver anyConstructed abajo)

    // ---------- cargarLista ----------
    @Test fun `cargarLista sin asignaturas deja el estado vacio`() {
        val vm = QuizAlumnoViewModel()

        vm.cargarLista("ana", emptyList())

        assertEquals(EstadoListaAlumno(), vm.lista.value)
    }

    @Test fun `cargarLista carga los quizzes y el mejor intento de cada uno`() {
        val peor = intentoResumen(1, 7, 2)
        val mejor = intentoResumen(2, 7, 4)
        coEvery { anyConstructed<QuizAlumnoRepository>().quizzesDe(listOf(1)) } returns
                ResultadoQuiz.Exito(listOf(quizResumen(7)))
        coEvery { anyConstructed<QuizAlumnoRepository>().intentos("ana") } returns
                ResultadoQuiz.Exito(listOf(peor, mejor))
        val vm = QuizAlumnoViewModel()

        vm.cargarLista("ana", listOf(1))

        assertEquals(listOf(quizResumen(7)), vm.lista.value.quizzes)
        assertEquals(mejor, vm.lista.value.mejor[7L])
        assertFalse(vm.lista.value.cargando)
    }

    // ---------- abrir ----------
    @Test fun `abrir carga el quiz para responder`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        val vm = QuizAlumnoViewModel()

        vm.abrir(7L)

        assertEquals(quizAlumno(), vm.resolver.value.quiz)
        assertFalse(vm.resolver.value.cargando)
    }

    @Test fun `abrir publica el error si falla la carga`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Fallo("Quiz no encontrado")
        val vm = QuizAlumnoViewModel()

        vm.abrir(7L)

        assertEquals("Quiz no encontrado", vm.resolver.value.error)
        assertNull(vm.resolver.value.quiz)
    }

    // ---------- asegurar ----------
    @Test fun `asegurar abre el quiz si todavia no esta cargado`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        val vm = QuizAlumnoViewModel()

        vm.asegurar(7L)

        assertEquals(7L, vm.resolver.value.quiz?.id)
    }

    @Test fun `asegurar no vuelve a cargar un quiz que ya esta abierto`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        val vm = QuizAlumnoViewModel()
        vm.abrir(7L)

        vm.asegurar(7L)

        coVerify(exactly = 1) { anyConstructed<QuizAlumnoRepository>().cargar(7L) }
    }

    // ---------- elegir ----------
    @Test fun `elegir guarda la alternativa de la pregunta`() {
        val vm = QuizAlumnoViewModel()

        vm.elegir(1L, 10L)

        assertEquals(mapOf(1L to 10L), vm.resolver.value.elegidas)
    }

    @Test fun `elegir otra alternativa de la misma pregunta reemplaza la anterior`() {
        val vm = QuizAlumnoViewModel()

        vm.elegir(1L, 10L)
        vm.elegir(1L, 11L)

        assertEquals(mapOf(1L to 11L), vm.resolver.value.elegidas)
    }

    // ---------- moverA ----------
    @Test fun `moverA no hace nada si no hay quiz cargado`() {
        val vm = QuizAlumnoViewModel()

        vm.moverA(3)

        assertEquals(0, vm.resolver.value.indice)
    }

    @Test fun `moverA limita el indice al rango de preguntas`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        val vm = QuizAlumnoViewModel()
        vm.abrir(7L)

        vm.moverA(5)
        assertEquals(1, vm.resolver.value.indice)   // el quiz tiene 2 preguntas

        vm.moverA(-3)
        assertEquals(0, vm.resolver.value.indice)
    }

    // ---------- enviar ----------
    @Test fun `enviar manda las respuestas y guarda el resultado`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        coEvery { anyConstructed<QuizAlumnoRepository>().enviar("ana", 7L, mapOf(1L to 10L, 2L to null)) } returns
                ResultadoQuiz.Exito(resultadoIntento())
        val vm = QuizAlumnoViewModel()
        vm.abrir(7L)
        vm.elegir(1L, 10L)   // la pregunta 2 queda sin responder

        vm.enviar("ana")

        assertEquals(resultadoIntento(), vm.resolver.value.resultado)
        assertFalse(vm.resolver.value.enviando)
    }

    @Test fun `enviar publica el error si no hay conexion`() {
        coEvery { anyConstructed<QuizAlumnoRepository>().cargar(7L) } returns ResultadoQuiz.Exito(quizAlumno())
        coEvery { anyConstructed<QuizAlumnoRepository>().enviar(any(), any(), any()) } returns
                ResultadoQuiz.Fallo(MSG_SIN_CONEXION)
        val vm = QuizAlumnoViewModel()
        vm.abrir(7L)

        vm.enviar("ana")

        assertEquals(MSG_SIN_CONEXION, vm.resolver.value.error)
        assertNull(vm.resolver.value.resultado)
    }
}