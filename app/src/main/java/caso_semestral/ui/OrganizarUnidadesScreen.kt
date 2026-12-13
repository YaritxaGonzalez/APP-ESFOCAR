package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.data.local.TipoContenido
import com.example.caso_semestral.data.remote.UnidadDto
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.ItemContenido
import com.example.caso_semestral.viewmodel.OrganizarUnidadesViewModel

@Composable
fun OrganizarUnidadesScreen(
    alias: String,
    asignaturas: List<Asignatura>,
    onVolver: () -> Unit,
    vm: OrganizarUnidadesViewModel = viewModel()
) {
    val estado by vm.estado.collectAsState()
    var elegida by rememberSaveable { mutableStateOf<Int?>(null) }
    val actual = asignaturas.find { it.id == elegida } ?: asignaturas.firstOrNull()

    BackHandler { onVolver() }
    LaunchedEffect(alias, actual?.id) { actual?.let { vm.cargar(alias, it.id.toLong()) } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            TextButton(onClick = onVolver) { Text("‹ Volver al inicio") }
            Text("Organizar unidades", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        if (actual == null) {
            item { Text("Primero inscríbete en una asignatura.") }
        }

        items(asignaturas, key = { "a${it.id}" }) { a ->
            if (a.id == actual?.id) {
                Button(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text(a.nombre) }
            } else {
                OutlinedButton(
                    onClick = { elegida = a.id },
                    enabled = !estado.moviendo,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(a.nombre) }
            }
        }

        if (estado.cargando || estado.moviendo) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        estado.mensaje?.let { mensaje ->
            item {
                Text(mensaje, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { actual?.let { vm.cargar(alias, it.id.toLong()) } }) { Text("Reintentar") }
            }
        }

        estado.unidades.forEach { unidad ->
            val contenido = estado.items.filter { it.id in idsDe(unidad, it.tipo) }

            item(key = "u${unidad.id}") {
                Text(
                    "Unidad ${unidad.orden} · ${unidad.titulo}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
                if (contenido.isEmpty()) {
                    Text("Sin contenido tuyo", style = MaterialTheme.typography.bodySmall)
                }
            }

            items(contenido, key = { "${it.tipo}${it.id}" }) { item ->
                FilaContenido(
                    item = item,
                    destinos = estado.unidades.filter { it.id != unidad.id },
                    habilitado = !estado.moviendo,
                    onMover = { destino ->
                        actual?.let { vm.mover(alias, it.id.toLong(), item, destino) }
                    }
                )
            }
        }
    }
}

private fun idsDe(unidad: UnidadDto, tipo: String): List<Long> = when (tipo) {
    TipoContenido.QUIZ -> unidad.quizIds
    TipoContenido.CASO -> unidad.casoIds
    else -> unidad.materialIds
}

@Composable
private fun FilaContenido(
    item: ItemContenido,
    destinos: List<UnidadDto>,
    habilitado: Boolean,
    onMover: (Long) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when (item.tipo) {
                        TipoContenido.QUIZ -> "Quiz"
                        TipoContenido.CASO -> "Caso"
                        else -> "Archivo"
                    },
                    style = MaterialTheme.typography.labelSmall
                )
                Text(item.titulo, style = MaterialTheme.typography.titleSmall)
            }
            Box {
                TextButton(onClick = { abierto = true }, enabled = habilitado) { Text("Mover") }
                DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                    destinos.forEach { u ->
                        DropdownMenuItem(
                            text = { Text("Unidad ${u.orden} · ${u.titulo}") },
                            onClick = {
                                abierto = false
                                onMover(u.id)
                            }
                        )
                    }
                }
            }
        }
    }
}