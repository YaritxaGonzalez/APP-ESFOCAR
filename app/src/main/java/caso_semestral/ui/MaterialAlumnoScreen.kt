package com.example.caso_semestral.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.MaterialAlumnoViewModel
import java.util.Locale

private fun iconoMaterial(mime: String): ImageVector = when {
    mime == "application/pdf" -> Icons.Default.PictureAsPdf
    mime.startsWith("image/") -> Icons.Default.Image
    else -> Icons.Default.Description
}

private fun tamanoLegible(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun MaterialAlumnoScreen(
    vm: MaterialAlumnoViewModel,
    usuarioId: Int,
    alias: String,
    asignaturas: List<Asignatura>,
    onAbrir: (Int) -> Unit,
    onIrDocumentos: () -> Unit
) {
    var pestana by rememberSaveable { mutableStateOf(0) }
    var enDetalle by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        // dentro de una unidad se ocultan las pestañas
        if (!enDetalle) {
            TabRow(selectedTabIndex = pestana) {
                Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text("Por unidad") })
                Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text("Todo el material") })
            }
        }
        if (pestana == 0) {
            UnidadesScreen(
                usuarioId = usuarioId,
                alias = alias,
                asignaturas = asignaturas,
                onAbrir = onAbrir,
                onDetalle = { enDetalle = it }
            )
        } else {
            TodoElMaterial(vm, usuarioId, alias, asignaturas, onAbrir, onIrDocumentos)
        }
    }
}

// Material que suben los docentes: se descarga una vez y luego se abre sin internet
@Composable
private fun TodoElMaterial(
    vm: MaterialAlumnoViewModel,
    usuarioId: Int,
    alias: String,
    asignaturas: List<Asignatura>,
    onAbrir: (Int) -> Unit,
    onIrDocumentos: () -> Unit
) {
    val estado by vm.estado.collectAsState()
    val ids = asignaturas.map { it.id }

    LaunchedEffect(usuarioId, alias, ids) { vm.cargar(usuarioId, alias, ids) }

    Column(Modifier.fillMaxSize()) {
        if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

        estado.error?.let { mensaje ->
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(mensaje, color = MaterialTheme.colorScheme.error)
                    Text(
                        "Lo que ya descargaste sigue disponible en la pestaña Documentos.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = onIrDocumentos) { Text("Ir a Documentos") }
                }
            }
        }

        when {
            asignaturas.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Aún no tienes asignaturas asociadas a tu cuenta.",
                    textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp)
                )
            }

            estado.items.isEmpty() && !estado.cargando && estado.error == null ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Tus docentes aún no han subido material para tus asignaturas.",
                        textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp)
                    )
                }

            else -> {
                val porAsignatura = estado.items.groupBy { it.archivo.asignaturaId }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    porAsignatura.forEach { (asignaturaId, lista) ->
                        item(key = "asignatura_$asignaturaId") {
                            Text(
                                asignaturas.find { it.id == asignaturaId.toInt() }?.nombre ?: "Asignatura $asignaturaId",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(lista, key = { it.archivo.id }) { item ->
                            Card(
                                onClick = { vm.abrir(usuarioId, alias, item, onAbrir) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(iconoMaterial(item.archivo.mime), contentDescription = null, tint = VerdeInstitucional)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.archivo.nombre,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            tamanoLegible(item.archivo.tamano) +
                                                    if (item.docLocalId != null) " · Disponible sin conexión"
                                                    else " · Toca para descargar",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    when {
                                        estado.descargandoId == item.archivo.id ->
                                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                        item.docLocalId != null ->
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Descargado", tint = VerdeInstitucional)
                                        else ->
                                            Icon(Icons.Default.Download, contentDescription = "Descargar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}