package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.data.local.CasoConAlternativas
import com.example.caso_semestral.data.local.RespuestaCasoEntity
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.CasoViewModel

@Composable
fun CasosAlumnoScreen(
    alias: String,
    asignaturas: List<Asignatura>,
    vm: CasoViewModel = viewModel()
) {
    val estado by vm.estado.collectAsState()
    val ids = asignaturas.map { it.id }
    var abierto by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(alias, ids) { vm.cargar(alias, ids) }

    val caso = estado.casos.find { it.caso.id == abierto }
    if (caso != null) {
        BackHandler { abierto = null }
        DetalleCaso(
            item = caso,
            respuesta = estado.respuestas[caso.caso.id],
            onConfirmar = { alternativaId -> vm.responder(alias, ids, caso.caso.id, alternativaId) },
            onVolver = { abierto = null }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        when {
            estado.cargando && estado.casos.isEmpty() ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))

            estado.casos.isEmpty() ->
                Text(
                    estado.aviso ?: "Todavía no hay casos para tus asignaturas.",
                    Modifier.align(Alignment.Center).padding(24.dp)
                )

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                estado.aviso?.let { aviso ->
                    item { Text(aviso, color = MaterialTheme.colorScheme.error) }
                }
                items(estado.casos, key = { it.caso.id }) { c ->
                    val respuesta = estado.respuestas[c.caso.id]
                    Card(onClick = { abierto = c.caso.id }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                asignaturas.find { it.id == c.caso.asignaturaId.toInt() }?.nombre ?: "Asignatura",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(c.caso.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                when (respuesta?.correcta) {
                                    true -> "Resuelto correctamente"
                                    false -> "Por repasar"
                                    null -> "Pendiente"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetalleCaso(
    item: CasoConAlternativas,
    respuesta: RespuestaCasoEntity?,
    onConfirmar: (Long) -> Unit,
    onVolver: () -> Unit,
    textoVolver: String = "Volver a los casos"
) {
    var elegida by rememberSaveable(item.caso.id) { mutableStateOf<Long?>(null) }
    var reintentando by rememberSaveable(item.caso.id) { mutableStateOf(false) }

    // si ya respondió (y no está reintentando) se muestra la corrección
    val corregido = respuesta != null && !reintentando
    val marcada = if (corregido) respuesta?.alternativaId else elegida

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(item.caso.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(item.caso.situacion, style = MaterialTheme.typography.bodyLarge)

        item.alternativas.sortedBy { it.id }.forEach { a ->
            val seleccionada = marcada == a.id
            OutlinedCard(
                Modifier.fillMaxWidth().selectable(selected = seleccionada, enabled = !corregido) { elegida = a.id }
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = seleccionada, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(a.texto, Modifier.weight(1f))
                        if (corregido && (seleccionada || a.correcta)) {
                            Icon(
                                if (a.correcta) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                contentDescription = if (a.correcta) "Correcta" else "Incorrecta",
                                tint = if (a.correcta) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = corregido && (seleccionada || a.correcta),
                        enter = expandVertically() + fadeIn()
                    ) {
                        Text(a.retroalimentacion, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (corregido) {
            OutlinedButton(
                onClick = { reintentando = true; elegida = null },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Intentar de nuevo") }
        } else {
            Button(
                onClick = {
                    elegida?.let {
                        onConfirmar(it)
                        reintentando = false
                    }
                },
                enabled = elegida != null,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Confirmar respuesta") }
        }

        TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text(textoVolver) }
    }
}