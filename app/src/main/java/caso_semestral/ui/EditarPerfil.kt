package com.example.caso_semestral.ui

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.data.CuentaRepository
import com.example.caso_semestral.data.EditarPerfilDto
import com.example.caso_semestral.data.local.AppDatabase
import kotlinx.coroutines.launch

class CuentaViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CuentaRepository()
    private val dao = AppDatabase.obtener(app).usuarioDao()

    var cargando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var aliasGuardado by mutableStateOf<String?>(null)   // distinto de null = se guardó bien
        private set
    var recuperada by mutableStateOf(false)              // true = la contraseña se cambió
        private set

    fun guardar(datos: EditarPerfilDto) = viewModelScope.launch {
        cargando = true
        error = null
        repo.editar(datos)
            .onSuccess { nuevo ->
                if (nuevo != datos.alias) dao.cambiarAlias(datos.alias, nuevo)
                aliasGuardado = nuevo
            }
            .onFailure { error = it.message }
        cargando = false
    }

    fun recuperar(alias: String, palabra: String, nueva: String) = viewModelScope.launch {
        cargando = true
        error = null
        repo.recuperar(alias, palabra, nueva)
            .onSuccess { recuperada = true }
            .onFailure { error = it.message }
        cargando = false
    }

    fun limpiar() {
        error = null
        aliasGuardado = null
        recuperada = false
    }
}

// ---------- Botón del perfil ----------
@Composable
fun BotonEditarPerfil(alias: String, onCerrarSesion: () -> Unit, vm: CuentaViewModel = viewModel()) {
    var abierto by remember { mutableStateOf(false) }

    // progreso del estudiante (para el docente no muestra nada)
    ProgresoSeccion(alias)

    OutlinedButton(onClick = { vm.limpiar(); abierto = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Editar perfil")
    }
    if (!abierto) return

    var nuevoAlias by remember { mutableStateOf(alias) }
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var palabra by remember { mutableStateOf("") }
    val guardado = vm.aliasGuardado

    // si cambió el alias hay que volver a entrar con el nuevo
    val cerrar = {
        abierto = false
        if (guardado != null && guardado != alias) onCerrarSesion()
    }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Editar perfil") },
        text = {
            if (guardado != null) {
                Text(if (guardado != alias) "Guardado. Cierra sesión y entra con tu nuevo alias." else "Cambios guardados.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoFormulario(valor = nuevoAlias, onCambio = { nuevoAlias = it }, etiqueta = "Alias",
                        icono = Icons.Default.Person, error = null, mostrarCorrecto = false)
                    CampoFormulario(valor = nueva, onCambio = { nueva = it }, etiqueta = "Contraseña nueva (opcional)",
                        icono = Icons.Default.Lock, error = null, esContrasena = true, mostrarCorrecto = false)
                    CampoFormulario(valor = palabra, onCambio = { palabra = it }, etiqueta = "Palabra clave (para recuperar)",
                        icono = Icons.Default.Key, error = null, mostrarCorrecto = false)
                    CampoFormulario(valor = actual, onCambio = { actual = it }, etiqueta = "Contraseña actual",
                        icono = Icons.Default.Lock, error = null, esContrasena = true, mostrarCorrecto = false)
                    vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            if (guardado != null) {
                TextButton(onClick = cerrar) { Text("Aceptar") }
            } else {
                TextButton(
                    enabled = !vm.cargando && actual.isNotBlank() && nuevoAlias.isNotBlank(),
                    onClick = { vm.guardar(EditarPerfilDto(alias, actual, nuevoAlias.trim(), nueva, palabra)) }
                ) { Text(if (vm.cargando) "Guardando..." else "Guardar") }
            }
        },
        dismissButton = {
            if (guardado == null) TextButton(onClick = cerrar) { Text("Cancelar") }
        }
    )
}

// ---------- Botón del login ----------
@Composable
fun BotonOlvideClave(aliasInicial: String, color: Color, vm: CuentaViewModel = viewModel()) {
    var abierto by remember { mutableStateOf(false) }

    TextButton(onClick = { vm.limpiar(); abierto = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Olvidé mi contraseña", color = color)
    }
    if (!abierto) return

    var alias by remember { mutableStateOf(aliasInicial) }
    var palabra by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { abierto = false },
        title = { Text("Recuperar contraseña") },
        text = {
            if (vm.recuperada) {
                Text("Listo. Ya puedes entrar con tu contraseña nueva.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoFormulario(valor = alias, onCambio = { alias = it }, etiqueta = "Alias",
                        icono = Icons.Default.Person, error = null, mostrarCorrecto = false)
                    CampoFormulario(valor = palabra, onCambio = { palabra = it }, etiqueta = "Palabra clave",
                        icono = Icons.Default.Key, error = null, mostrarCorrecto = false)
                    CampoFormulario(valor = nueva, onCambio = { nueva = it }, etiqueta = "Contraseña nueva",
                        icono = Icons.Default.Lock, error = null, esContrasena = true, mostrarCorrecto = false)
                    vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            if (vm.recuperada) {
                TextButton(onClick = { abierto = false }) { Text("Aceptar") }
            } else {
                TextButton(
                    enabled = !vm.cargando && alias.isNotBlank() && palabra.isNotBlank() && nueva.length >= 8,
                    onClick = { vm.recuperar(alias, palabra, nueva) }
                ) { Text(if (vm.cargando) "Enviando..." else "Cambiar") }
            }
        },
        dismissButton = {
            if (!vm.recuperada) TextButton(onClick = { abierto = false }) { Text("Cancelar") }
        }
    )
}