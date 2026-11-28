package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.caso_semestral.ColorDocente
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.data.CatalogoAsignaturas
import com.example.caso_semestral.model.Rol
import com.example.caso_semestral.validarAliasPorRol
import com.example.caso_semestral.validarLogin
import com.example.caso_semestral.validarRegistro
import com.example.caso_semestral.viewmodel.AuthViewModel

@Composable
fun LoginScreen(vm: AuthViewModel, rol: Rol, onIrARegistro: () -> Unit, onVolver: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var alias by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // el rol viene de la pantalla de bienvenida: define el color y qué alias se aceptan
    val esDocente = rol == Rol.DOCENTE
    val color = if (esDocente) ColorDocente else VerdeInstitucional
    val aliasOk = esDocente || validarAliasPorRol(alias, rol)
    val errorRol: String? = when {
        alias.isBlank() || aliasOk -> null
        esDocente -> "Los docentes ingresan con un alias Docente_[nombre]"
        else -> "Ese alias es de docente: vuelve atrás e ingresa como docente"
    }

    LaunchedEffect(Unit) { vm.limpiarError() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        EncabezadoLogo(
            if (esDocente) "Ingresar como docente" else "Ingresar como estudiante",
            "Iniciar sesión",
            color
        )

        Aparece {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it; vm.limpiarError() },
                    label = { Text("Usuario") },
                    singleLine = true,
                    isError = ui.error != null || errorRol != null,
                    supportingText = { MensajeAnimado(errorRol) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; vm.limpiarError() },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = ui.error != null,
                    supportingText = { MensajeAnimado(ui.error) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { vm.iniciarSesion(alias, password) },
                    enabled = validarLogin(alias, password) && aliasOk && !ui.cargando,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = color)
                ) {
                    AnimatedContent(targetState = ui.cargando, label = "botonEntrar") { cargando ->
                        if (cargando) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("Entrar")
                        }
                    }
                }
                TextButton(onClick = onIrARegistro, modifier = Modifier.fillMaxWidth()) {
                    Text("¿No tienes cuenta? Crear cuenta", color = color)
                }
                TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) {
                    Text("Cambiar perfil", color = color)
                }
            }
        }
    }
}


// Registro en 2 pasos:
//   Paso 1: alias, código de sección y contraseña (la cuenta se crea en el servidor)
//   Paso 2: asignaturas que cursa el estudiante (se guardan en el teléfono)
// Las cuentas de docente las crea el sistema, así que no se registran desde la app.
@Composable
fun RegistroScreen(vm: AuthViewModel, rolInicial: Rol = Rol.ESTUDIANTE, onVolver: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var paso by remember { mutableStateOf(1) }
    var rol by remember { mutableStateOf(rolInicial) }
    var alias by remember { mutableStateOf("") }
    var codigoSeccion by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    val marcadas = remember { mutableStateListOf<Int>() }
    val asignaturas = remember { CatalogoAsignaturas.todas() }

    val esDocente = rol == Rol.DOCENTE
    val color = if (esDocente) ColorDocente else VerdeInstitucional

    LaunchedEffect(Unit) { vm.limpiarError() }

    // en el paso 2, "atrás" vuelve al paso 1 en vez de salir del registro
    BackHandler(enabled = paso == 2) { paso = 1 }

    if (paso == 1) {
        val aliasMalo = alias.isNotEmpty() && alias.length < 4
        val passMala = password.isNotEmpty() && password.length < 8
        val repetirMalo = repetir.isNotEmpty() && repetir != password
        val aliasOk = esDocente || validarAliasPorRol(alias, rol)
        val errorRol: String? =
            if (alias.isNotEmpty() && !aliasOk) "El prefijo Docente_ es solo para docentes" else null

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            EncabezadoLogo("Paso 1 de 2", "Crear cuenta", color)

            Aparece {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Soy…", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = rol == Rol.ESTUDIANTE,
                            onClick = { rol = Rol.ESTUDIANTE },
                            label = { Text("Estudiante") }
                        )
                        FilterChip(
                            selected = rol == Rol.DOCENTE,
                            onClick = { rol = Rol.DOCENTE },
                            label = { Text("Docente") }
                        )
                    }

                    if (esDocente) {
                        // el docente no se registra: su cuenta la crea el sistema
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = ColorDocente.copy(alpha = 0.15f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Cuenta de docente", fontWeight = FontWeight.Bold, color = ColorDocente)
                                Text(
                                    "Las cuentas de docente las crea el administrador del sistema. " +
                                            "Inicia sesión con el alias y la contraseña que te entregaron.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = alias,
                            onValueChange = { alias = it; vm.limpiarError() },
                            label = { Text("Alias (mínimo 4 caracteres)") },
                            singleLine = true,
                            isError = aliasMalo || errorRol != null,
                            supportingText = {
                                MensajeAnimado(
                                    when {
                                        errorRol != null -> errorRol
                                        aliasMalo -> "Muy corto"
                                        else -> null
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = codigoSeccion,
                            onValueChange = { codigoSeccion = it; vm.limpiarError() },
                            label = { Text("Código de sección (ej. SEC-A-2026)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Contraseña (mínimo 8 caracteres)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = passMala,
                            supportingText = { MensajeAnimado(if (passMala) "Muy corta" else null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = repetir,
                            onValueChange = { repetir = it },
                            label = { Text("Repetir contraseña") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = repetirMalo,
                            supportingText = { MensajeAnimado(if (repetirMalo) "Las contraseñas no coinciden" else null) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { paso = 2 },
                            enabled = validarRegistro(alias, password, repetir) && aliasOk && codigoSeccion.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = color)
                        ) {
                            Text("Continuar")
                        }
                    }
                    TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) {
                        Text("Ya tengo cuenta", color = color)
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            EncabezadoLogo("Paso 2 de 2", "Elige tus asignaturas", color)

            Aparece {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    asignaturas.forEach { asignatura ->
                        val marcada = asignatura.id in marcadas
                        val alternar = {
                            if (marcada) marcadas.remove(asignatura.id) else marcadas.add(asignatura.id)
                            Unit
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { alternar() },
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = marcada, onCheckedChange = { alternar() })
                                Text(asignatura.nombre, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text("Elige al menos una asignatura.", style = MaterialTheme.typography.bodySmall)

                    MensajeAnimado(ui.error, color = MaterialTheme.colorScheme.error)

                    Button(
                        onClick = { vm.registrar(alias, password, repetir, codigoSeccion, marcadas.toList()) },
                        enabled = marcadas.isNotEmpty() && !ui.cargando,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = color)
                    ) {
                        AnimatedContent(targetState = ui.cargando, label = "botonRegistrar") { cargando ->
                            if (cargando) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text("Empezar a estudiar")
                            }
                        }
                    }
                    TextButton(onClick = { paso = 1 }, modifier = Modifier.fillMaxWidth()) {
                        Text("Atrás", color = color)
                    }
                }
            }
        }
    }
}