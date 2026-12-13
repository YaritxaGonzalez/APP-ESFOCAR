package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.data.remote.CasoDto
import com.example.caso_semestral.errorAlternativaCaso
import com.example.caso_semestral.errorRetroalimentacion
import com.example.caso_semestral.errorSituacionCaso
import com.example.caso_semestral.errorTituloCaso
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.CasoDocenteViewModel
import com.example.caso_semestral.viewmodel.FormCaso

@Composable
fun CasosDocenteScreen(
    alias: String,
    asignaturas: List<Asignatura>,
    vm: CasoDocenteViewModel = viewModel()
) {
    val estado by vm.estado.collectAsState()
    var porEliminar by remember { mutableStateOf<CasoDto?>(null) }

    LaunchedEffect(alias) { vm.cargar(alias) }

    val form = estado.form
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(visible = estado.mensaje != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(estado.mensaje.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        }

        if (form != null) {
            BackHandler { vm.cerrarFormulario() }
            Formulario(form, asignaturas, estado.guardando, alias, vm)
        } else {
            Button(
                onClick = { vm.nuevo(asignaturas.first().id.toLong()) },
                enabled = asignaturas.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Nuevo caso") }

            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!estado.cargando && estado.casos.isEmpty()) Text("Todavía no has creado casos.")

            estado.casos.forEach { caso ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(caso.titulo, fontWeight = FontWeight.Bold)
                            Text(
                                asignaturas.find { it.id == caso.asignaturaId.toInt() }?.nombre ?: "Asignatura",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { vm.editar(caso) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { porEliminar = caso }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            }
        }
    }

    porEliminar?.let { caso ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("Eliminar caso") },
            text = { Text("¿Eliminar \"${caso.titulo}\"? También se borran las respuestas de los alumnos.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.eliminar(alias, caso.id)
                    porEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun Formulario(
    form: FormCaso,
    asignaturas: List<Asignatura>,
    guardando: Boolean,
    alias: String,
    vm: CasoDocenteViewModel
) {
    Text(
        if (form.id == 0L) "Nuevo caso" else "Editar caso",
        style = MaterialTheme.typography.headlineSmall
    )
    if (form.id != 0L) Text("Al guardar se reinician las respuestas de los alumnos.")

    asignaturas.forEach { a ->
        FilterChip(
            selected = form.asignaturaId == a.id.toLong(),
            onClick = { vm.cambiar(form.copy(asignaturaId = a.id.toLong())) },
            label = { Text(a.nombre) }
        )
    }

    CampoFormulario(
        valor = form.titulo,
        onCambio = { vm.cambiar(form.copy(titulo = it)) },
        etiqueta = "Título",
        icono = Icons.Default.Title,
        error = errorTituloCaso(form.titulo),
        mostrarErrorYa = form.intentoGuardar,
        modifier = Modifier.fillMaxWidth()
    )
    CampoFormulario(
        valor = form.situacion,
        onCambio = { vm.cambiar(form.copy(situacion = it)) },
        etiqueta = "Situación",
        icono = Icons.Default.Description,
        error = errorSituacionCaso(form.situacion),
        mostrarErrorYa = form.intentoGuardar,
        multilinea = true,
        modifier = Modifier.fillMaxWidth()
    )

    form.alternativas.forEachIndexed { i, alternativa ->
        fun actualizar(nueva: com.example.caso_semestral.viewmodel.AlternativaForm) {
            vm.cambiar(form.copy(alternativas = form.alternativas.mapIndexed { j, a -> if (i == j) nueva else a }))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = form.correcta == i, onClick = { vm.cambiar(form.copy(correcta = i)) })
            Text("Alternativa ${i + 1} (marca la correcta)", Modifier.weight(1f))
            if (form.alternativas.size > 2) {
                IconButton(onClick = { vm.quitarAlternativa(i) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Quitar alternativa")
                }
            }
        }
        CampoFormulario(
            valor = alternativa.texto,
            onCambio = { actualizar(alternativa.copy(texto = it)) },
            etiqueta = "Texto de la alternativa",
            icono = Icons.Default.Check,
            error = errorAlternativaCaso(alternativa.texto),
            mostrarErrorYa = form.intentoGuardar,
            modifier = Modifier.fillMaxWidth()
        )
        CampoFormulario(
            valor = alternativa.retroalimentacion,
            onCambio = { actualizar(alternativa.copy(retroalimentacion = it)) },
            etiqueta = "Retroalimentación",
            icono = Icons.Default.Info,
            error = errorRetroalimentacion(alternativa.retroalimentacion),
            mostrarErrorYa = form.intentoGuardar,
            multilinea = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    AnimatedVisibility(visible = form.intentoGuardar && form.correcta < 0) {
        Row {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text("Marca cuál es la alternativa correcta", color = MaterialTheme.colorScheme.error)
        }
    }

    if (form.alternativas.size < 4) {
        TextButton(onClick = { vm.agregarAlternativa() }) { Text("Agregar alternativa") }
    }
    Button(onClick = { vm.guardar(alias) }, enabled = !guardando, modifier = Modifier.fillMaxWidth()) {
        Text(if (guardando) "Guardando…" else "Guardar caso")
    }
    OutlinedButton(onClick = { vm.cerrarFormulario() }, modifier = Modifier.fillMaxWidth()) {
        Text("Cancelar")
    }
}