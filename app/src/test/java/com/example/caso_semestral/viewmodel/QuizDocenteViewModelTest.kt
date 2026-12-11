package com.example.caso_semestral.viewmodel

import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.BorradorStore
import com.example.caso_semestral.data.OpcionForm
import com.example.caso_semestral.data.PreguntaForm
import com.example.caso_semestral.data.QuizDocenteRepository
import com.example.caso_semestral.data.QuizForm
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.quizDocenteDto
import com.example.caso_semestral.quizResumen
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuizDocenteViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        // el ViewModel crea su propio repositorio y su propio almacén de borradores
        mockkConstructor(QuizDocenteRepository::class, BorradorStore::class)
        coEvery { anyConstructed<BorradorStore>().guardar(any(), any()) } just Runs
        coEvery { anyConstructed<BorradorStore>().borrar(any()) } just Runs
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = QuizDocenteViewModel(appDePrueba())

    // formulario que pasa validarQuizForm
    private fun formValido() = QuizForm(
        asignaturaId = 1,
        titulo = "Quiz uno",
        preguntas = listOf(PreguntaForm("¿Capital de Chile?", "", listOf(OpcionForm("Lima"), OpcionForm("Santiago")), 1))
    )

    // avanza el reloj virtual: el autoguardado espera 700 ms
    private fun avanzar(ms: Long) {
        dispatcher.scheduler.advanceTimeBy(ms)
        dispatcher.scheduler.runCurrent()
    }

    // ---------- cargarLista ----------
    @Test fun `cargarLista publica los quizzes del docente`() {
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") } returns
                ResultadoQuiz.Exito(listOf(quizResumen(1), quizResumen(2)))
        val vm = crearVm()

        vm.cargarLista("ana")

        assertEquals(listOf(quizResumen(1), quizResumen(2)), vm.lista.value.quizzes)
        assertFalse(vm.lista.value.cargando)
    }

    @Test fun `cargarLista publica el error si falla la conexion`() {
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") } returns ResultadoQuiz.Fallo("sin red")
        val vm = crearVm()

        vm.cargarLista("ana")

        assertEquals("sin red", vm.lista.value.error)
        assertFalse(vm.lista.value.cargando)
    }

    // ---------- alternarPublicado ----------
    @Test fun `alternarPublicado oculta un quiz publicado y recarga la lista`() {
        coEvery { anyConstructed<QuizDocenteRepository>().cambiarPublicado(1L, "ana", false) } returns
                ResultadoQuiz.Exito(mapOf("publicado" to false))
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") } returns
                ResultadoQuiz.Exito(listOf(quizResumen(1)))
        val vm = crearVm()

        vm.alternarPublicado("ana", quizResumen(1))   // quizResumen viene publicado = true

        coVerify { anyConstructed<QuizDocenteRepository>().cambiarPublicado(1L, "ana", false) }
        coVerify { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") }
    }

    @Test fun `alternarPublicado publica el error y no recarga si el servidor falla`() {
        coEvery { anyConstructed<QuizDocenteRepository>().cambiarPublicado(any(), any(), any()) } returns
                ResultadoQuiz.Fallo("no eres el autor")
        val vm = crearVm()

        vm.alternarPublicado("ana", quizResumen(1))

        assertEquals("no eres el autor", vm.lista.value.error)
        coVerify(exactly = 0) { anyConstructed<QuizDocenteRepository>().misQuizzes(any()) }
    }

    // ---------- eliminar ----------
    @Test fun `eliminar quita el quiz y recarga la lista`() {
        coEvery { anyConstructed<QuizDocenteRepository>().eliminar(1L, "ana") } returns ResultadoQuiz.Exito(Unit)
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") } returns ResultadoQuiz.Exito(emptyList())
        val vm = crearVm()

        vm.eliminar("ana", 1L)

        coVerify { anyConstructed<QuizDocenteRepository>().eliminar(1L, "ana") }
        assertEquals(emptyList<Any>(), vm.lista.value.quizzes)
    }

    @Test fun `eliminar publica el error si el servidor rechaza`() {
        coEvery { anyConstructed<QuizDocenteRepository>().eliminar(any(), any()) } returns ResultadoQuiz.Fallo("prohibido")
        val vm = crearVm()

        vm.eliminar("ana", 1L)

        assertEquals("prohibido", vm.lista.value.error)
    }

    // ---------- nuevoQuiz ----------
    @Test fun `nuevoQuiz sin borrador abre un formulario vacio`() {
        coEvery { anyConstructed<BorradorStore>().leer("ana") } returns null
        val vm = crearVm()

        vm.nuevoQuiz("ana")

        assertEquals(QuizForm(), vm.formulario.value.form)
        assertFalse(vm.formulario.value.restaurado)
        assertFalse(vm.formulario.value.cargando)
    }

    @Test fun `nuevoQuiz recupera el borrador guardado`() {
        val borrador = formValido().copy(titulo = "A medio escribir")
        coEvery { anyConstructed<BorradorStore>().leer("ana") } returns borrador
        val vm = crearVm()

        vm.nuevoQuiz("ana")

        assertEquals(borrador, vm.formulario.value.form)
        assertTrue(vm.formulario.value.restaurado)
    }

    // ---------- editarQuiz ----------
    @Test fun `editarQuiz carga el quiz completo en el formulario`() {
        coEvery { anyConstructed<QuizDocenteRepository>().cargarParaEditar(7L, "ana") } returns
                ResultadoQuiz.Exito(quizDocenteDto(7L))
        val vm = crearVm()

        vm.editarQuiz(7L, "ana")

        assertEquals(7L, vm.formulario.value.form.id)
        assertEquals("Quiz", vm.formulario.value.form.titulo)
        assertFalse(vm.formulario.value.cargando)
    }

    @Test fun `editarQuiz publica el error si no se puede cargar`() {
        coEvery { anyConstructed<QuizDocenteRepository>().cargarParaEditar(7L, "ana") } returns
                ResultadoQuiz.Fallo("no eres el autor")
        val vm = crearVm()

        vm.editarQuiz(7L, "ana")

        assertEquals("no eres el autor", vm.formulario.value.error)
    }

    // ---------- cambiar ----------
    @Test fun `cambiar en un quiz nuevo actualiza el formulario y autoguarda a los 700 ms`() {
        val vm = crearVm()

        vm.cambiar("ana") { it.copy(titulo = "Nuevo") }

        assertEquals("Nuevo", vm.formulario.value.form.titulo)
        assertFalse(vm.formulario.value.guardadoAuto)        // todavía no pasa el tiempo
        avanzar(701)
        assertTrue(vm.formulario.value.guardadoAuto)
        coVerify { anyConstructed<BorradorStore>().guardar("ana", match { it.titulo == "Nuevo" }) }
    }

    @Test fun `cambiar en un quiz existente no autoguarda borrador`() {
        coEvery { anyConstructed<QuizDocenteRepository>().cargarParaEditar(7L, "ana") } returns
                ResultadoQuiz.Exito(quizDocenteDto(7L))
        val vm = crearVm()
        vm.editarQuiz(7L, "ana")

        vm.cambiar("ana") { it.copy(titulo = "Editado") }
        avanzar(701)

        assertEquals("Editado", vm.formulario.value.form.titulo)
        assertFalse(vm.formulario.value.guardadoAuto)
        coVerify(exactly = 0) { anyConstructed<BorradorStore>().guardar(any(), any()) }
    }

    // ---------- descartarBorrador ----------
    @Test fun `descartarBorrador borra el borrador y deja el formulario vacio`() {
        val vm = crearVm()
        vm.cambiar("ana") { it.copy(titulo = "Algo") }

        vm.descartarBorrador("ana")

        coVerify { anyConstructed<BorradorStore>().borrar("ana") }
        assertEquals(EstadoForm(), vm.formulario.value)
    }

    @Test fun `descartarBorrador cancela el autoguardado pendiente`() {
        val vm = crearVm()
        vm.cambiar("ana") { it.copy(titulo = "Algo") }

        vm.descartarBorrador("ana")
        avanzar(701)

        coVerify(exactly = 0) { anyConstructed<BorradorStore>().guardar(any(), any()) }
    }

    // ---------- publicar ----------
    @Test fun `publicar con el formulario incompleto muestra el error y no llama al servidor`() {
        val vm = crearVm()   // el formulario vacio no tiene titulo

        vm.publicar("ana")

        assertEquals("El título debe tener al menos 3 caracteres", vm.formulario.value.error)
        coVerify(exactly = 0) { anyConstructed<QuizDocenteRepository>().guardar(any(), any()) }
    }

    @Test fun `publicar un quiz nuevo guarda en el servidor, borra el borrador y termina`() {
        coEvery { anyConstructed<QuizDocenteRepository>().guardar("ana", any()) } returns
                ResultadoQuiz.Exito(quizDocenteDto(9L))
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes("ana") } returns
                ResultadoQuiz.Exito(listOf(quizResumen(9)))
        val vm = crearVm()
        vm.cambiar("ana") { formValido() }

        vm.publicar("ana")
        avanzar(701)   // el autoguardado pendiente debio cancelarse

        assertTrue(vm.formulario.value.terminado)
        assertFalse(vm.formulario.value.guardando)
        coVerify { anyConstructed<BorradorStore>().borrar("ana") }
        coVerify(exactly = 0) { anyConstructed<BorradorStore>().guardar(any(), any()) }
        assertEquals(listOf(quizResumen(9)), vm.lista.value.quizzes)
    }

    @Test fun `publicar publica el error si el servidor falla y no termina`() {
        coEvery { anyConstructed<QuizDocenteRepository>().guardar(any(), any()) } returns ResultadoQuiz.Fallo("servidor caido")
        val vm = crearVm()
        vm.cambiar("ana") { formValido() }

        vm.publicar("ana")

        assertEquals("servidor caido", vm.formulario.value.error)
        assertFalse(vm.formulario.value.terminado)
        assertFalse(vm.formulario.value.guardando)
    }

    // ---------- terminadoAtendido ----------
    @Test fun `terminadoAtendido apaga la bandera de terminado`() {
        coEvery { anyConstructed<QuizDocenteRepository>().guardar(any(), any()) } returns
                ResultadoQuiz.Exito(quizDocenteDto(9L))
        coEvery { anyConstructed<QuizDocenteRepository>().misQuizzes(any()) } returns ResultadoQuiz.Exito(emptyList())
        val vm = crearVm()
        vm.cambiar("ana") { formValido() }
        vm.publicar("ana")

        vm.terminadoAtendido()

        assertFalse(vm.formulario.value.terminado)
    }

    @Test fun `terminadoAtendido no altera el resto del formulario`() {
        val vm = crearVm()
        vm.cambiar("ana") { it.copy(titulo = "Algo") }

        vm.terminadoAtendido()

        assertEquals("Algo", vm.formulario.value.form.titulo)
        assertNull(vm.formulario.value.error)
    }
}
