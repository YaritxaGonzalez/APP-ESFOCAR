package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.caso_semestral.ColorDocente
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.errorAlias
import com.example.caso_semestral.errorAliasLogin
import com.example.caso_semestral.errorAsignaturas
import com.example.caso_semestral.errorCodigoSeccion
import com.example.caso_semestral.errorPassword
import com.example.caso_semestral.errorPasswordLogin
import com.example.caso_semestral.errorRepetir
import com.example.caso_semestral.model.Rol
import com.example.caso_semestral.registroPaso1Valido
import com.example.caso_semestral.viewmodel.AuthViewModel

@Composable
fun LoginScreen(vm: AuthViewModel, rol: Rol, onIrARegistro: () -> Unit, onVolver: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var alias by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var intento by remember { mutableStateOf(false) }   // se pulsó "Entrar" con datos inválidos

    // el rol viene de la pantalla de bienvenida: define el color y qué alias se aceptan
    val esDocente = rol == Rol.DOCENTE
    val color = if (esDocente) ColorDocente else VerdeInstitucional

    // las reglas viven en Validaciones.kt; aquí solo se muestran
    val errorAlias = errorAliasLogin(alias, rol)
    val errorPassword = errorPasswordLogin(password)

    val entrar: () -> Unit = {
        if (errorAlias == null && errorPassword == null) {
            vm.iniciarSesion(alias, password)
        } else {
            intento = true
        }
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
                CampoFormulario(
                    valor = alias,
                    onCambio = { alias = it; vm.limpiarError() },
                    etiqueta = "Usuario",
                    icono = Icons.Default.Person,
                    error = errorAlias,
                    mostrarErrorYa = intento,
                    marcarError = ui.error != null
                )
                CampoFormulario(
                    valor = password,
                    onCambio = { password = it; vm.limpiarError() },
                    etiqueta = "Contraseña",
                    icono = Icons.Default.Lock,
                    error = errorPassword,
                    esContrasena = true,
                    mostrarErrorYa = intento,
                    errorExterno = ui.error,
                    accion = ImeAction.Done,
                    alAceptar = entrar
                )
                Button(
                    onClick = entrar,
                    enabled = !ui.cargando,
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
                BotonOlvideClave(alias, color)   // nuevo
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

// Registro:
//   Estudiante: un solo paso (alias, contraseña y código de sección); cursa todas las asignaturas
//   Docente: paso 1 con sus datos y paso 2 con las asignaturas que imparte
@Composable
fun RegistroScreen(vm: AuthViewModel, rolInicial: Rol = Rol.ESTUDIANTE, onVolver: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var paso by remember { mutableStateOf(1) }
    var rol by remember { mutableStateOf(rolInicial) }
    var alias by remember { mutableStateOf("") }
    var codigoSeccion by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var intento by remember { mutableStateOf(false) }               // se pulsó el botón con datos inválidos
    var intentoAsignaturas by remember { mutableStateOf(false) }    // se pulsó registrar sin asignaturas
    val marcadas = remember { mutableStateListOf<Int>() }
    val asignaturas by vm.catalogo.collectAsState()

    val esDocente = rol == Rol.DOCENTE
    val color = if (esDocente) ColorDocente else VerdeInstitucional

    LaunchedEffect(Unit) { vm.limpiarError() }

    // en el paso 2, "atrás" vuelve al paso 1 en vez de salir del registro
    BackHandler(enabled = paso == 2) { paso = 1 }

    if (paso == 1) {
        // las reglas viven en Validaciones.kt; aquí solo se muestran
        val errorAlias = errorAlias(alias, rol)
        val errorPassword = errorPassword(password)
        val errorRepetir = errorRepetir(password, repetir)
        val errorCodigo = if (esDocente) null else errorCodigoSeccion(codigoSeccion)

        val continuar: () -> Unit = {
            when {
                !registroPaso1Valido(alias, password, repetir, codigoSeccion, rol) -> intento = true
                esDocente -> paso = 2
                !ui.cargando -> vm.registrar(alias, password, repetir, codigoSeccion, emptyList(), rol)
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            EncabezadoLogo(if (esDocente) "Paso 1 de 2" else "Estudiante", "Crear cuenta", color)

            Aparece {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Soy…", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = rol == Rol.ESTUDIANTE,
                            onClick = { rol = Rol.ESTUDIANTE; vm.limpiarError() },
                            label = { Text("Estudiante") }
                        )
                        FilterChip(
                            selected = rol == Rol.DOCENTE,
                            onClick = { rol = Rol.DOCENTE; vm.limpiarError() },
                            label = { Text("Docente") }
                        )
                    }

                    CampoFormulario(
                        valor = alias,
                        onCambio = { alias = it; vm.limpiarError() },
                        etiqueta = if (esDocente) "Alias (Docente_nombre)" else "Alias",
                        icono = Icons.Default.Person,
                        error = errorAlias,
                        mostrarErrorYa = intento,
                        ayuda = if (esDocente) "Ej. Docente_Maria" else "De 4 a 30 caracteres"
                    )
                    // el código de sección es solo para estudiantes
                    if (!esDocente) {
                        CampoFormulario(
                            valor = codigoSeccion,
                            onCambio = { codigoSeccion = it; vm.limpiarError() },
                            etiqueta = "Código de sección",
                            icono = Icons.Default.Groups,
                            error = errorCodigo,
                            mostrarErrorYa = intento,
                            ayuda = "Ej. SEC-A-2026"
                        )
                    }
                    CampoFormulario(
                        valor = password,
                        onCambio = { password = it },
                        etiqueta = "Contraseña",
                        icono = Icons.Default.Lock,
                        error = errorPassword,
                        esContrasena = true,
                        mostrarErrorYa = intento,
                        ayuda = "Mínimo 8 caracteres"
                    )
                    CampoFormulario(
                        valor = repetir,
                        onCambio = { repetir = it },
                        etiqueta = "Repetir contraseña",
                        icono = Icons.Default.Lock,
                        error = errorRepetir,
                        esContrasena = true,
                        mostrarErrorYa = intento,
                        accion = ImeAction.Done,
                        alAceptar = continuar
                    )

                    if (!esDocente) {
                        MensajeAnimado(
                            ui.error?.replace("Vuelve atrás y elige otro", "Elige otro"),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = continuar,
                        enabled = !ui.cargando,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = color)
                    ) {
                        AnimatedContent(targetState = ui.cargando, label = "botonContinuar") { cargando ->
                            if (cargando) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text(if (esDocente) "Continuar" else "Empezar a estudiar")
                            }
                        }
                    }
                    TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) {
                        Text("Ya tengo cuenta", color = color)
                    }
                }
            }
        }
    } else {
        // paso 2: solo docentes
        val errAsignaturas = errorAsignaturas(marcadas.toList())
        val mostrarErrorAsignaturas = intentoAsignaturas && errAsignaturas != null
        val colorAyuda by animateColorAsState(
            if (mostrarErrorAsignaturas) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            label = "colorAyudaAsignaturas"
        )

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            EncabezadoLogo("Paso 2 de 2", "Elige las asignaturas que impartes", color)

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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (mostrarErrorAsignaturas) {
                            Icon(
                                Icons.Default.Error,
                                contentDescription = "Falta elegir asignaturas",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(end = 8.dp).size(18.dp)
                            )
                        }
                        Text(
                            "Elige al menos una asignatura.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorAyuda
                        )
                    }

                    MensajeAnimado(ui.error, color = MaterialTheme.colorScheme.error)

                    Button(
                        onClick = {
                            if (errAsignaturas == null) {
                                vm.registrar(alias, password, repetir, codigoSeccion, marcadas.toList(), rol)
                            } else {
                                intentoAsignaturas = true
                            }
                        },
                        enabled = !ui.cargando,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = color)
                    ) {
                        AnimatedContent(targetState = ui.cargando, label = "botonRegistrar") { cargando ->
                            if (cargando) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text("Crear cuenta de docente")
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