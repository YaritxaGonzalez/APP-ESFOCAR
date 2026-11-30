package com.example.caso_semestral.viewmodel

import android.net.Uri
import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.DocumentoRepository
import com.example.caso_semestral.data.MaterialDocenteRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.ArchivoDto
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentosViewModelTest {

    private val usuarioDao = mockk<UsuarioDao>()
    private val uri = mockk<Uri>()

    // nombre "abc_guia.pdf": el prefijo antes del "_" no se envia al servidor
    private fun doc(asignaturaId: Int = 0) = DocumentoEntity(
        id = 5, usuarioId = 1, nombre = "abc_guia.pdf", rutaInterna = "/tmp/abc_guia.pdf",
        mime = "application/pdf", tamanoBytes = 10, fecha = 0, asignaturaId = asignaturaId
    )

    private fun docente() = UsuarioEntity(id = 1, alias = "Docente_Ana", passwordHash = "", salt = "", rol = "DOCENTE")
    private fun estudiante() = UsuarioEntity(id = 1, alias = "cadete01", passwordHash = "", salt = "", rol = "ESTUDIANTE")

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // el ViewModel pide la base de datos y crea sus propios repositorios
        mockkObject(AppDatabase.Companion)
        val db = mockk<AppDatabase>()
        every { AppDatabase.obtener(any()) } returns db
        every { db.documentoDao() } returns mockk<DocumentoDao>()
        every { db.usuarioDao() } returns usuarioDao
        mockkConstructor(DocumentoRepository::class, MaterialDocenteRepository::class)
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = DocumentosViewModel(appDePrueba())

    // ---------- establecerUsuario ----------
    @Test fun `establecerUsuario con un id muestra los documentos de ese usuario`() = runTest {
        every { anyConstructed<DocumentoRepository>().listar(1) } returns flowOf(listOf(doc()))
        val vm = crearVm()
        // la lista solo se calcula mientras alguien la observa (WhileSubscribed)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.documentos.collect { } }

        vm.establecerUsuario(1)

        assertEquals(listOf(doc()), vm.documentos.value)
    }

    @Test fun `establecerUsuario con null limpia el documento seleccionado`() {
        coEvery { anyConstructed<DocumentoRepository>().obtener(5, 1) } returns doc()
        val vm = crearVm()
        vm.establecerUsuario(1)
        vm.seleccionar(5)

        vm.establecerUsuario(null)   // cierre de sesión

        assertNull(vm.seleccionado.value)
    }

    // ---------- cargar ----------
    @Test fun `cargar sin usuario activo no hace nada`() {
        val vm = crearVm()

        vm.cargar(uri)

        assertNull(vm.mensaje.value)
        coVerify(exactly = 0) { anyConstructed<DocumentoRepository>().cargar(any(), any(), any()) }
    }

    @Test fun `cargar avisa si el archivo no se pudo guardar`() {
        coEvery { anyConstructed<DocumentoRepository>().cargar(1, uri, 0) } returns null
        val vm = crearVm()
        vm.establecerUsuario(1)

        vm.cargar(uri)

        assertEquals("No se pudo cargar (máximo 20 MB)", vm.mensaje.value)
        assertFalse(vm.ocupado.value)
    }

    @Test fun `cargar un documento personal solo lo guarda en el telefono`() {
        coEvery { anyConstructed<DocumentoRepository>().cargar(1, uri, 0) } returns doc()
        val vm = crearVm()
        vm.establecerUsuario(1)

        vm.cargar(uri)

        assertEquals("Documento cargado", vm.mensaje.value)
        coVerify(exactly = 0) { anyConstructed<MaterialDocenteRepository>().subir(any(), any(), any(), any(), any()) }
    }

    @Test fun `cargar como docente con asignatura tambien publica el material`() {
        coEvery { anyConstructed<DocumentoRepository>().cargar(1, uri, 3) } returns doc(asignaturaId = 3)
        coEvery { usuarioDao.buscarPorId(1) } returns docente()
        coEvery {
            anyConstructed<MaterialDocenteRepository>().subir("Docente_Ana", 3, any(), "guia.pdf", "application/pdf")
        } returns ResultadoQuiz.Exito(ArchivoDto(9L, 3L, "guia.pdf", "application/pdf", 10L, "2026-01-01"))
        val vm = crearVm()
        vm.establecerUsuario(1)

        vm.cargar(uri, asignaturaId = 3)

        assertEquals("Material publicado: tus alumnos ya pueden verlo", vm.mensaje.value)
    }

    // ---------- eliminar ----------
    @Test fun `eliminar borra el documento y limpia la seleccion`() {
        coEvery { anyConstructed<DocumentoRepository>().obtener(5, 1) } returns doc()
        coEvery { anyConstructed<DocumentoRepository>().eliminar(doc()) } just Runs
        val vm = crearVm()
        vm.establecerUsuario(1)
        vm.seleccionar(5)

        vm.eliminar(doc())

        assertNull(vm.seleccionado.value)
        assertEquals("Documento eliminado", vm.mensaje.value)
    }

    @Test fun `eliminar un material de docente tambien lo retira del servidor`() {
        coEvery { anyConstructed<DocumentoRepository>().eliminar(any()) } just Runs
        coEvery { usuarioDao.buscarPorId(1) } returns docente()
        coEvery { anyConstructed<MaterialDocenteRepository>().retirar("Docente_Ana", 3, "guia.pdf") } returns
                ResultadoQuiz.Exito(Unit)
        val vm = crearVm()

        vm.eliminar(doc(asignaturaId = 3))

        assertEquals("Material eliminado también para tus alumnos", vm.mensaje.value)
    }

    @Test fun `eliminar avisa si el servidor no pudo retirar el material`() {
        coEvery { anyConstructed<DocumentoRepository>().eliminar(any()) } just Runs
        coEvery { usuarioDao.buscarPorId(1) } returns docente()
        coEvery { anyConstructed<MaterialDocenteRepository>().retirar(any(), any(), any()) } returns
                ResultadoQuiz.Fallo("sin red")
        val vm = crearVm()

        vm.eliminar(doc(asignaturaId = 3))

        assertEquals("Se eliminó de tu teléfono, pero no del servidor: sin red", vm.mensaje.value)
    }

    // ---------- seleccionar ----------
    @Test fun `seleccionar publica el documento del usuario activo`() {
        coEvery { anyConstructed<DocumentoRepository>().obtener(5, 1) } returns doc()
        val vm = crearVm()
        vm.establecerUsuario(1)

        vm.seleccionar(5)

        assertEquals(doc(), vm.seleccionado.value)
    }

    @Test fun `seleccionar sin usuario activo no consulta nada`() {
        val vm = crearVm()

        vm.seleccionar(5)

        assertNull(vm.seleccionado.value)
        coVerify(exactly = 0) { anyConstructed<DocumentoRepository>().obtener(any(), any()) }
    }

    // ---------- mensajeMostrado ----------
    @Test fun `mensajeMostrado limpia el mensaje pendiente`() {
        coEvery { anyConstructed<DocumentoRepository>().cargar(1, uri, 0) } returns null
        val vm = crearVm()
        vm.establecerUsuario(1)
        vm.cargar(uri)

        vm.mensajeMostrado()

        assertNull(vm.mensaje.value)
    }

    @Test fun `mensajeMostrado sin mensaje deja el estado igual`() {
        val vm = crearVm()

        vm.mensajeMostrado()

        assertNull(vm.mensaje.value)
    }
}
