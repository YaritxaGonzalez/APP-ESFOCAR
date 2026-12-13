package com.example.caso_semestral.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.AuthRepository
import com.example.caso_semestral.data.CatalogoAsignaturas
import com.example.caso_semestral.data.CuentaSinConexion
import com.example.caso_semestral.data.EnvioRegistro
import com.example.caso_semestral.data.FotoPerfilRepository
import com.example.caso_semestral.data.ResultadoLogin
import com.example.caso_semestral.data.ResultadoRegistro
import com.example.caso_semestral.data.SesionManager
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.model.Rol
import com.example.caso_semestral.validarAliasPorRol
import com.example.caso_semestral.validarLogin
import com.example.caso_semestral.validarRegistro
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Estado de la sesión: evita mostrar el login un instante mientras se lee DataStore
sealed interface EstadoSesion {
    data object Cargando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class ConSesion(val usuarioId: Int) : EstadoSesion
}

data class AuthUiState(
    val cargando: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.obtener(app)
    private val cuentas = CuentaSinConexion(app, db.usuarioDao())
    private val repo = AuthRepository(db.usuarioDao(), db.usuarioAsignaturaDao(), sinConexion = cuentas)
    private val fotoRepo = FotoPerfilRepository(app, db.usuarioDao())
    private val sesion = SesionManager(app)

    // todas las asignaturas: vienen del backend (o de la lista local si no hay red)
    val catalogo: StateFlow<List<Asignatura>> = CatalogoAsignaturas.lista

    init {
        viewModelScope.launch { CatalogoAsignaturas.cargar() }
    }

    val estadoSesion: StateFlow<EstadoSesion> = sesion.usuarioId
        .map { id -> if (id == null) EstadoSesion.SinSesion else EstadoSesion.ConSesion(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EstadoSesion.Cargando)

    // alias del usuario activo (para mostrarlo en el menú o el perfil)
    val alias: StateFlow<String> = sesion.usuarioId
        .flatMapLatest { id -> if (id == null) flowOf("") else flowOf(repo.obtenerAlias(id) ?: "") }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    // rol del usuario activo; null mientras se lee (así no se muestra por un instante la pantalla equivocada)
    val rol: StateFlow<Rol?> = sesion.usuarioId
        .flatMapLatest { id -> if (id == null) flowOf<Rol?>(null) else flowOf<Rol?>(repo.obtenerRol(id)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // sube de valor cada vez que cambian las asignaturas del usuario, para recalcular la lista
    private val refrescoAsignaturas = MutableStateFlow(0)

    // el estudiante cursa todas las asignaturas; el docente, solo las que imparte
    val asignaturas: StateFlow<List<Asignatura>> =
        combine(sesion.usuarioId, refrescoAsignaturas, catalogo) { id, _, todas -> id to todas }
            .flatMapLatest { (id, todas) ->
                if (id == null) flowOf(emptyList<Asignatura>())
                else flow {
                    emit(if (repo.obtenerRol(id) == Rol.ESTUDIANTE) todas else repo.obtenerAsignaturas(id))
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ruta de la foto de perfil del usuario activo (null = sin foto)
    val foto: StateFlow<String?> = sesion.usuarioId
        .flatMapLatest { id -> if (id == null) flowOf<String?>(null) else fotoRepo.observar(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _ui = MutableStateFlow(AuthUiState())
    val ui: StateFlow<AuthUiState> = _ui.asStateFlow()

    // ---------- registros hechos sin internet ----------

    private var avisoRed: ConnectivityManager.NetworkCallback? = null

    init {
        // cuando hay internet (al abrir la app o al volver la señal) se envían los pendientes
        runCatching {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) enviarPendientes()
                }
            }
            cm.registerDefaultNetworkCallback(callback)
            avisoRed = callback
        }
    }

    private fun enviarPendientes() {
        viewModelScope.launch {
            runCatching {
                for (pendiente in cuentas.pendientes()) {
                    val resultado = cuentas.enviar(pendiente)
                    if (resultado is EnvioRegistro.Rechazado) {
                        if (alias.value == pendiente) sesion.cerrar()
                        Toast.makeText(
                            getApplication<Application>(),
                            "No se pudo crear la cuenta $pendiente. ${resultado.mensaje}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        runCatching {
            val cm = getApplication<Application>()
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            avisoRed?.let { cm.unregisterNetworkCallback(it) }
        }
    }

    fun iniciarSesion(alias: String, password: String) {
        if (!validarLogin(alias, password)) return
        viewModelScope.launch {
            _ui.value = AuthUiState(cargando = true)
            when (val resultado = repo.iniciarSesion(alias, password)) {
                is ResultadoLogin.Exito -> {
                    sesion.iniciar(resultado.usuarioId)
                    _ui.value = AuthUiState()
                }
                is ResultadoLogin.RegistroRechazado ->
                    _ui.value = AuthUiState(error = "${resultado.mensaje} Regístrate de nuevo.")
                ResultadoLogin.CredencialesInvalidas ->
                    _ui.value = AuthUiState(error = "Usuario o contraseña incorrectos")
                ResultadoLogin.SinConexion ->
                    _ui.value = AuthUiState(
                        error = "Sin conexión. La primera vez en este teléfono necesitas internet para entrar."
                    )
                ResultadoLogin.RolNoSoportado ->
                    _ui.value = AuthUiState(error = "Esta cuenta no puede usar la app móvil")
                ResultadoLogin.ErrorServidor ->
                    _ui.value = AuthUiState(error = "El servidor respondió con un error. Inténtalo más tarde")
            }
        }
    }

    // crea la cuenta e inicia sesión.
    // El estudiante necesita código de sección y queda en todas las asignaturas; el docente las elige.
    fun registrar(
        alias: String,
        password: String,
        repetir: String,
        codigoSeccion: String,
        asignaturaIds: List<Int>,
        rol: Rol = Rol.ESTUDIANTE
    ) {
        val ids = if (rol == Rol.ESTUDIANTE && asignaturaIds.isEmpty()) catalogo.value.map { it.id }
        else asignaturaIds
        val faltaSeccion = rol == Rol.ESTUDIANTE && codigoSeccion.isBlank()
        if (!validarRegistro(alias, password, repetir) || faltaSeccion || ids.isEmpty()) {
            _ui.value = AuthUiState(error = "Revisa los datos ingresados")
            return
        }
        if (!validarAliasPorRol(alias, rol)) {
            _ui.value = AuthUiState(
                error = if (rol == Rol.DOCENTE) "El alias de docente debe ser Docente_[nombre]"
                else "El prefijo Docente_ es solo para docentes"
            )
            return
        }
        viewModelScope.launch {
            _ui.value = AuthUiState(cargando = true)
            when (val resultado = repo.registrar(alias, password, codigoSeccion, ids, rol)) {
                is ResultadoRegistro.Exito -> {
                    sesion.iniciar(resultado.usuarioId)   // el registro inicia sesión automáticamente
                    _ui.value = AuthUiState()
                }
                ResultadoRegistro.AliasEnUso ->
                    _ui.value = AuthUiState(error = "Ese alias ya está en uso. Vuelve atrás y elige otro")
                is ResultadoRegistro.DatosInvalidos ->
                    _ui.value = AuthUiState(error = resultado.mensaje)
                ResultadoRegistro.SinConexion ->
                    _ui.value = AuthUiState(error = "No se pudo conectar con el servidor. Revisa tu conexión.")
                ResultadoRegistro.ErrorServidor ->
                    _ui.value = AuthUiState(error = "El servidor respondió con un error. Inténtalo más tarde")
            }
        }
    }

    // el usuario activo (docente) se inscribe en las asignaturas elegidas, aunque ya tenga cuenta
    fun guardarAsignaturas(asignaturaIds: List<Int>) {
        val id = (estadoSesion.value as? EstadoSesion.ConSesion)?.usuarioId ?: return
        viewModelScope.launch {
            repo.guardarAsignaturas(id, asignaturaIds)
            refrescoAsignaturas.value += 1
        }
    }

    fun cambiarFoto(uri: Uri) {
        val id = (estadoSesion.value as? EstadoSesion.ConSesion)?.usuarioId ?: return
        viewModelScope.launch { fotoRepo.guardar(id, uri) }
    }

    fun quitarFoto() {
        val id = (estadoSesion.value as? EstadoSesion.ConSesion)?.usuarioId ?: return
        viewModelScope.launch { fotoRepo.quitar(id) }
    }

    fun cerrarSesion() {
        viewModelScope.launch { sesion.cerrar() }
    }

    fun limpiarError() {
        _ui.value = _ui.value.copy(error = null)
    }
}