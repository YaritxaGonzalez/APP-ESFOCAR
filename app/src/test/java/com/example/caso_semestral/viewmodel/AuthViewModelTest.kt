package com.example.caso_semestral.viewmodel

import android.net.Uri
import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.data.AuthRepository
import com.example.caso_semestral.data.CatalogoAsignaturas
import com.example.caso_semestral.data.FotoPerfilRepository
import com.example.caso_semestral.data.ResultadoLogin
import com.example.caso_semestral.data.ResultadoRegistro
import com.example.caso_semestral.data.SesionManager
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.UsuarioAsignaturaDao
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.model.Rol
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    // id del usuario con sesión iniciada; null = sin sesión (reemplaza al DataStore real)
    private val usuarioId = MutableStateFlow<Int?>(null)
    private val uri = mockk<Uri>()

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        // base de datos falsa
        mockkObject(AppDatabase.Companion)
        val db = mockk<AppDatabase>()
        every { AppDatabase.obtener(any()) } returns db
        every { db.usuarioDao() } returns mockk<UsuarioDao>(relaxed = true)
        every { db.usuarioAsignaturaDao() } returns mockk<UsuarioAsignaturaDao>(relaxed = true)

        // el catálogo es un object: no se llama al servidor
        mockkObject(CatalogoAsignaturas)
        coEvery { CatalogoAsignaturas.cargar(any()) } returns true

        // el ViewModel crea sus propios repositorios y el manejador de sesión
        mockkConstructor(AuthRepository::class, FotoPerfilRepository::class, SesionManager::class)
        every { anyConstructed<SesionManager>().usuarioId } returns usuarioId
        coEvery { anyConstructed<SesionManager>().iniciar(any()) } just Runs
        coEvery { anyConstructed<AuthRepository>().obtenerAlias(any()) } returns "cadete01"
        coEvery { anyConstructed<AuthRepository>().obtenerRol(any()) } returns Rol.ESTUDIANTE
        coEvery { anyConstructed<AuthRepository>().obtenerAsignaturas(any()) } returns emptyList()
        coEvery { anyConstructed<AuthRepository>().guardarAsignaturas(any(), any()) } returns true
        every { anyConstructed<FotoPerfilRepository>().observar(any()) } returns flowOf(null)
        coEvery { anyConstructed<FotoPerfilRepository>().guardar(any(), any()) } returns true
        coEvery { anyConstructed<FotoPerfilRepository>().quitar(any()) } just Runs
    }

    @After fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVm() = AuthViewModel(appDePrueba())

    // ---------- iniciarSesion ----------
    @Test fun `iniciarSesion con campos vacios no llama al servidor`() {
        val vm = crearVm()

        vm.iniciarSesion("", "")

        coVerify(exactly = 0) { anyConstructed<AuthRepository>().iniciarSesion(any(), any()) }
        assertEquals(AuthUiState(), vm.ui.value)
    }

    @Test fun `iniciarSesion con credenciales validas guarda la sesion`() {
        coEvery { anyConstructed<AuthRepository>().iniciarSesion("cadete01", "clave1234") } returns ResultadoLogin.Exito(5)
        val vm = crearVm()

        vm.iniciarSesion("cadete01", "clave1234")

        coVerify { anyConstructed<SesionManager>().iniciar(5) }
        assertEquals(AuthUiState(), vm.ui.value)
    }

    @Test fun `iniciarSesion con clave incorrecta muestra el error`() {
        coEvery { anyConstructed<AuthRepository>().iniciarSesion(any(), any()) } returns ResultadoLogin.CredencialesInvalidas
        val vm = crearVm()

        vm.iniciarSesion("cadete01", "mala")

        assertEquals("Usuario o contraseña incorrectos", vm.ui.value.error)
        coVerify(exactly = 0) { anyConstructed<SesionManager>().iniciar(any()) }
    }

    // ---------- registrar ----------
    @Test fun `registrar con un estudiante sin codigo de seccion pide revisar los datos`() {
        val vm = crearVm()

        vm.registrar("cadete01", "clave1234", "clave1234", "", listOf(1))

        assertEquals("Revisa los datos ingresados", vm.ui.value.error)
        coVerify(exactly = 0) { anyConstructed<AuthRepository>().registrar(any(), any(), any(), any(), any()) }
    }

    @Test fun `registrar rechaza el prefijo Docente_ en una cuenta de estudiante`() {
        val vm = crearVm()

        vm.registrar("Docente_Ana", "clave1234", "clave1234", "SEC-A-2026", listOf(1), Rol.ESTUDIANTE)

        assertEquals("El prefijo Docente_ es solo para docentes", vm.ui.value.error)
    }

    @Test fun `registrar un estudiante valido crea la cuenta e inicia sesion`() {
        coEvery {
            anyConstructed<AuthRepository>().registrar("cadete01", "clave1234", "SEC-A-2026", listOf(1, 2), Rol.ESTUDIANTE)
        } returns ResultadoRegistro.Exito(9)
        val vm = crearVm()

        vm.registrar("cadete01", "clave1234", "clave1234", "SEC-A-2026", listOf(1, 2))

        coVerify { anyConstructed<SesionManager>().iniciar(9) }   // el registro inicia sesión solo
        assertEquals(AuthUiState(), vm.ui.value)
    }

    @Test fun `registrar con un alias repetido muestra el error`() {
        coEvery { anyConstructed<AuthRepository>().registrar(any(), any(), any(), any(), any()) } returns
                ResultadoRegistro.AliasEnUso
        val vm = crearVm()

        vm.registrar("cadete01", "clave1234", "clave1234", "SEC-A-2026", listOf(1))

        assertEquals("Ese alias ya está en uso. Vuelve atrás y elige otro", vm.ui.value.error)
    }

    // ---------- guardarAsignaturas ----------
    @Test fun `guardarAsignaturas sin sesion no guarda nada`() {
        val vm = crearVm()

        vm.guardarAsignaturas(listOf(1, 2))

        coVerify(exactly = 0) { anyConstructed<AuthRepository>().guardarAsignaturas(any(), any()) }
    }

    @Test fun `guardarAsignaturas con sesion las guarda para el usuario activo`() {
        usuarioId.value = 5
        val vm = crearVm()

        vm.guardarAsignaturas(listOf(1, 2))

        coVerify { anyConstructed<AuthRepository>().guardarAsignaturas(5, listOf(1, 2)) }
    }

    // ---------- cambiarFoto ----------
    @Test fun `cambiarFoto sin sesion no guarda la foto`() {
        val vm = crearVm()

        vm.cambiarFoto(uri)

        coVerify(exactly = 0) { anyConstructed<FotoPerfilRepository>().guardar(any(), any()) }
    }

    @Test fun `cambiarFoto con sesion guarda la foto del usuario activo`() {
        usuarioId.value = 5
        val vm = crearVm()

        vm.cambiarFoto(uri)

        coVerify { anyConstructed<FotoPerfilRepository>().guardar(5, uri) }
    }

    // ---------- quitarFoto ----------
    @Test fun `quitarFoto sin sesion no borra nada`() {
        val vm = crearVm()

        vm.quitarFoto()

        coVerify(exactly = 0) { anyConstructed<FotoPerfilRepository>().quitar(any()) }
    }

    @Test fun `quitarFoto con sesion borra la foto del usuario activo`() {
        usuarioId.value = 5
        val vm = crearVm()

        vm.quitarFoto()

        coVerify { anyConstructed<FotoPerfilRepository>().quitar(5) }
    }

    // ---------- cerrarSesion ----------
    @Test fun `cerrarSesion pide al manejador de sesion cerrar`() {
        coEvery { anyConstructed<SesionManager>().cerrar() } just Runs
        val vm = crearVm()

        vm.cerrarSesion()

        coVerify { anyConstructed<SesionManager>().cerrar() }
    }

    @Test fun `cerrarSesion deja el estado en SinSesion`() {
        usuarioId.value = 5
        coEvery { anyConstructed<SesionManager>().cerrar() } coAnswers { usuarioId.value = null }
        val vm = crearVm()
        assertEquals(EstadoSesion.ConSesion(5), vm.estadoSesion.value)

        vm.cerrarSesion()

        assertEquals(EstadoSesion.SinSesion, vm.estadoSesion.value)
    }

    // ---------- limpiarError ----------
    @Test fun `limpiarError quita el mensaje de error`() {
        val vm = crearVm()
        vm.registrar("cadete01", "clave1234", "clave1234", "", listOf(1))   // genera un error
        assertEquals("Revisa los datos ingresados", vm.ui.value.error)

        vm.limpiarError()

        assertNull(vm.ui.value.error)
    }

    @Test fun `limpiarError sin error deja el estado igual`() {
        val vm = crearVm()

        vm.limpiarError()

        assertEquals(AuthUiState(), vm.ui.value)
    }
}