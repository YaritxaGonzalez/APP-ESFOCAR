package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.data.UnidadDetalle
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.CasoViewModel
import com.example.caso_semestral.viewmodel.QuizAlumnoViewModel
import com.example.caso_semestral.viewmodel.UnidadesViewModel

@Composable
fun UnidadesScreen(
    usuarioId: Int,
    alias: String,
    asignaturas: List<Asignatura>,
    onAbrir: (Int) -> Unit,
    onDetalle: (Boolean) -> Unit,
    vm: UnidadesViewModel = viewModel(),
    quizVm: QuizAlumnoViewModel = viewModel(),
    casoVm: CasoViewModel = viewModel()
) {
    val estado by vm.estado.collectAsState()
    val estadoCasos by casoVm.estado.collectAsState()
    val ids = asignaturas.map { it.id }

    var unidadId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quizId by rememberSaveable { mutableStateOf<Long?>(null) }
    var verResultado by rememberSaveable { mutableStateOf(false) }
    var casoId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(usuarioId, alias, ids) { vm.cargar(usuarioId, alias, ids) }

    val enDetalle = unidadId != null
    LaunchedEffect(enDetalle) { onDetalle(enDetalle) }

    // ---------- resolviendo un quiz ----------
    val quiz = quizId
    if (quiz != null) {
        if (verResultado) {
            val cerrar = { quizId = null; verResultado = false }
            BackHandler { cerrar() }
            ResultadoQuizScreen(
                vm = quizVm,
                onVolver = cerrar,
                onReintentar = { id -> quizVm.abrir(id); verResultado = false }
            )
        } else {
            ResolverQuizScreen(
                vm = quizVm,
                alias = alias,
                quizId = quiz,
                onResultado = { verResultado = true },
                onSalir = { quizId = null }
            )
        }
        return
    }

    // ---------- resolviendo un caso ----------
    val caso = casoId
    if (caso != null) {
        BackHandler { casoId = null }
        LaunchedEffect(caso) { casoVm.cargar(alias, ids) }
        val item = estadoCasos.casos.find { it.caso.id == caso }
        if (item == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            DetalleCaso(
                item = item,
                respuesta = estadoCasos.respuestas[caso],
                onConfirmar = { alternativaId -> casoVm.responder(alias, ids, caso, alternativaId) },
                onVolver = { casoId = null },
                textoVolver = "Volver a la unidad"
            )
        }
        return
    }

    // ---------- contenido de una unidad ----------
    val detalle = estado.unidades.values.flatten().find { it.unidad.id == unidadId }
    if (detalle != null) {
        BackHandler { unidadId = null }
        ContenidoDeUnidad(
            detalle = detalle,
            descargados = estado.descargados,
            descargandoId = estado.descargandoId,
            aviso = estado.aviso,
            onQuiz = { id -> quizVm.abrir(id); verResultado = false; quizId = id },
            onCaso = { id -> casoId = id },
            onMaterial = { m -> vm.abrirMaterial(usuarioId, alias, m, onAbrir) },
            onVolver = { unidadId = null }
        )
        return
    }

    // ---------- lista de unidades ----------
    Column(Modifier.fillMaxSize()) {
        if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            estado.aviso?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

            if (asignaturas.isEmpty()) {
                item { Text("Aún no tienes asignaturas asociadas a tu cuenta.") }
            } else if (!estado.cargando && estado.unidades.values.all { it.isEmpty() }) {
                item { Text("Todavía no hay unidades guardadas. Conéctate para descargarlas.") }
            }

            asignaturas.forEach { asignatura ->
                val lista = estado.unidades[asignatura.id].orEmpty()
                if (lista.isNotEmpty()) {
                    item(key = "a${asignatura.id}") {
                        Text(
                            asignatura.nombre,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = VerdeInstitucional,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(lista, key = { "u${it.unidad.id}" }) { u ->
                        Card(onClick = { unidadId = u.unidad.id }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Unidad ${u.unidad.orden}", style = MaterialTheme.typography.labelMedium)
                                Text(u.unidad.titulo, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Quizzes: ${u.quizzes.size} · Casos: ${u.casos.size} · Archivos: ${u.material.size}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContenidoDeUnidad(
    detalle: UnidadDetalle,
    descargados: Map<Long, Int>,
    descargandoId: Long?,
    aviso: String?,
    onQuiz: (Long) -> Unit,
    onCaso: (Long) -> Unit,
    onMaterial: (com.example.caso_semestral.data.local.MaterialLocalEntity) -> Unit,
    onVolver: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(detalle.unidad.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            detalle.unidad.descripcion?.let { Text(it) }
        }
        aviso?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

        if (detalle.quizzes.isEmpty() && detalle.casos.isEmpty() && detalle.material.isEmpty()) {
            item { Text("Esta unidad todavía no tiene contenido.") }
        }

        if (detalle.quizzes.isNotEmpty()) item { Subtitulo("Quizzes") }
        items(detalle.quizzes, key = { "q${it.id}" }) { q ->
            Fila(Icons.Default.Quiz, q.titulo) { onQuiz(q.id) }
        }

        if (detalle.casos.isNotEmpty()) item { Subtitulo("Casos") }
        items(detalle.casos, key = { "c${it.id}" }) { c ->
            Fila(Icons.Default.Gavel, c.titulo) { onCaso(c.id) }
        }

        if (detalle.material.isNotEmpty()) item { Subtitulo("Material") }
        items(detalle.material, key = { "m${it.id}" }) { m ->
            val estadoArchivo = when {
                descargandoId == m.id -> "Descargando..."
                m.id in descargados -> "Disponible sin conexión"
                else -> "Toca para descargar"
            }
            val icono = when {
                m.id in descargados -> Icons.Default.CheckCircle
                descargandoId == m.id -> Icons.Default.Download
                else -> Icons.Default.Description
            }
            Fila(icono, m.nombre, estadoArchivo) { onMaterial(m) }
        }

        item {
            TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver a las unidades") }
        }
    }
}

@Composable
private fun Subtitulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        color = VerdeInstitucional,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun Fila(icono: ImageVector, titulo: String, detalle: String? = null, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, contentDescription = null, tint = VerdeInstitucional)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall)
                detalle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}