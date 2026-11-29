package com.example.caso_semestral.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.data.remote.IntentoResumenDto
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.viewmodel.QuizAlumnoViewModel

private val ColorAcierto = Color(0xFF2E7D4A)
private val ColorError = Color(0xFFC62828)
private val ColorMedio = Color(0xFFF9A825)

private val VerdeClaro = Color(0xFF8FD3A4)
private val TextoClaroA = Color(0xFFF1F1F1)

private fun textoDificultad(d: String) = when (d) {
    "FACIL" -> "Fácil"
    "DIFICIL" -> "Difícil"
    else -> "Media"
}

// =====================================================================
// Accesos en el Inicio del alumno (reemplazan el aviso "Próximamente")
// =====================================================================
@Composable
fun AccesosAlumno(onIrQuizzes: () -> Unit, onIrMaterial: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        TarjetaAcceso(
            etiqueta = "EVALUACIÓN",
            titulo = "Quizzes de mis asignaturas",
            detalle = "Responde los quizzes que publican tus docentes y revisa por qué te equivocaste.",
            icono = Icons.Default.Quiz,
            boton = "Ver quizzes",
            onClick = onIrQuizzes
        )
        TarjetaAcceso(
            etiqueta = "MATERIAL DE CLASE",
            titulo = "Material de mis docentes",
            detalle = "Descarga los archivos que suben tus docentes y estúdialos sin conexión.",
            icono = Icons.Default.Folder,
            boton = "Ver material",
            onClick = onIrMaterial
        )
    }
}

@Composable
private fun TarjetaAcceso(
    etiqueta: String,
    titulo: String,
    detalle: String,
    icono: ImageVector,
    boton: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = VerdeInstitucional)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(etiqueta, color = VerdeClaro, fontSize = 11.sp)
                    Text(titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(detalle, color = TextoClaroA, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2E7D4A)),
                    contentAlignment = Alignment.Center
                ) { Icon(icono, contentDescription = null, tint = Color.White) }
            }
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = VerdeInstitucional)
            ) { Text(boton, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun MensajeVacio(texto: String, modifier: Modifier = Modifier, esError: Boolean = false) {
    Text(
        texto,
        textAlign = TextAlign.Center,
        color = if (esError) MaterialTheme.colorScheme.error else Color.Unspecified,
        modifier = modifier.padding(32.dp)
    )
}

// =====================================================================
// Lista de quizzes de las asignaturas del alumno
// =====================================================================
@Composable
fun QuizzesAlumnoScreen(
    vm: QuizAlumnoViewModel,
    alias: String,
    asignaturas: List<Asignatura>,
    onResponder: (Long) -> Unit
) {
    val estado by vm.lista.collectAsState()
    val ids = asignaturas.map { it.id }

    LaunchedEffect(alias, ids) { vm.cargarLista(alias, ids) }

    Box(Modifier.fillMaxSize()) {
        when {
            asignaturas.isEmpty() ->
                MensajeVacio("Aún no tienes asignaturas asociadas a tu cuenta.", Modifier.align(Alignment.Center))

            estado.cargando && estado.quizzes.isEmpty() ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))

            estado.quizzes.isEmpty() ->
                MensajeVacio(
                    estado.error ?: "Tus docentes aún no han publicado quizzes para tus asignaturas.",
                    Modifier.align(Alignment.Center),
                    esError = estado.error != null
                )

            else -> {
                val porAsignatura = estado.quizzes.groupBy { it.asignaturaId }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (estado.error != null) {
                        item(key = "error") { Text(estado.error!!, color = MaterialTheme.colorScheme.error) }
                    }
                    porAsignatura.forEach { (asignaturaId, lista) ->
                        item(key = "asignatura_$asignaturaId") {
                            Text(
                                asignaturas.find { it.id == asignaturaId.toInt() }?.nombre ?: "Asignatura $asignaturaId",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional
                            )
                        }
                        items(lista, key = { it.id }) { quiz ->
                            TarjetaQuizAlumno(quiz, estado.mejor[quiz.id]) { onResponder(quiz.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaQuizAlumno(quiz: QuizResumenDto, mejor: IntentoResumenDto?, onResponder: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(quiz.titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (!quiz.descripcion.isNullOrBlank()) {
                Text(quiz.descripcion, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(textoDificultad(quiz.dificultad)) })
                AssistChip(onClick = {}, label = { Text("${quiz.totalPreguntas} preguntas") })
            }
            Text(
                if (mejor == null) "Aún no lo has respondido"
                else "Tu mejor puntaje: ${mejor.aciertos} de ${mejor.total}",
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                onClick = onResponder,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VerdeInstitucional)
            ) { Text(if (mejor == null) "Responder" else "Intentar de nuevo", fontWeight = FontWeight.Bold) }
        }
    }
}

// =====================================================================
// Responder el quiz: una pregunta por pantalla
// =====================================================================
@Composable
fun ResolverQuizScreen(
    vm: QuizAlumnoViewModel,
    alias: String,
    quizId: Long,
    onResultado: () -> Unit,
    onSalir: () -> Unit
) {
    val estado by vm.resolver.collectAsState()
    var confirmarSalida by remember { mutableStateOf(false) }
    var confirmarEnvio by remember { mutableStateOf(false) }
    val quiz = estado.quiz?.takeIf { it.id == quizId }

    LaunchedEffect(quizId) { vm.asegurar(quizId) }
    // cuando el servidor devuelve la corrección, se pasa a la pantalla de resultado
    LaunchedEffect(estado.resultado) {
        if (estado.resultado != null && quiz != null) onResultado()
    }
    // el botón atrás del sistema pide confirmación para no perder las respuestas
    BackHandler(enabled = quiz != null && estado.resultado == null) { confirmarSalida = true }

    when {
        quiz == null && estado.error != null -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(estado.error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { vm.abrir(quizId) }) { Text("Reintentar") }
        }

        quiz == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        quiz.preguntas.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MensajeVacio("Este quiz no tiene preguntas.")
        }

        else -> {
            val total = quiz.preguntas.size
            val i = estado.indice.coerceIn(0, total - 1)
            val pregunta = quiz.preguntas[i]

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(quiz.titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Pregunta ${i + 1} de $total", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { (i + 1f) / total }, modifier = Modifier.fillMaxWidth())

                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Text(pregunta.enunciado, fontSize = 17.sp, modifier = Modifier.padding(16.dp))
                }

                pregunta.opciones.forEach { opcion ->
                    val elegida = estado.elegidas[pregunta.id] == opcion.id
                    Card(
                        onClick = { vm.elegir(pregunta.id, opcion.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (elegida) VerdeInstitucional.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = elegida, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(opcion.texto, modifier = Modifier.weight(1f))
                        }
                    }
                }

                estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { vm.moverA(i - 1) },
                        enabled = i > 0,
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Anterior") }

                    if (i < total - 1) {
                        Button(
                            onClick = { vm.moverA(i + 1) },
                            modifier = Modifier.weight(1f).height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VerdeInstitucional)
                        ) { Text("Siguiente") }
                    } else {
                        Button(
                            onClick = {
                                if (estado.elegidas.size < total) confirmarEnvio = true else vm.enviar(alias)
                            },
                            enabled = !estado.enviando,
                            modifier = Modifier.weight(1f).height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VerdeInstitucional)
                        ) {
                            if (estado.enviando) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text("Enviar respuestas", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(
                    "Respondidas: ${estado.elegidas.size} de $total",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            title = { Text("¿Salir del quiz?") },
            text = { Text("Perderás las respuestas que llevas.") },
            confirmButton = {
                TextButton(onClick = { confirmarSalida = false; onSalir() }) { Text("Salir") }
            },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Seguir") } }
        )
    }

    if (confirmarEnvio) {
        val total = quiz?.preguntas?.size ?: 0
        AlertDialog(
            onDismissRequest = { confirmarEnvio = false },
            title = { Text("Hay preguntas sin responder") },
            text = { Text("Respondiste ${estado.elegidas.size} de $total. Las que dejes en blanco contarán como incorrectas.") },
            confirmButton = {
                TextButton(onClick = { confirmarEnvio = false; vm.enviar(alias) }) { Text("Enviar igual") }
            },
            dismissButton = { TextButton(onClick = { confirmarEnvio = false }) { Text("Volver") } }
        )
    }
}

// =====================================================================
// Resultado: puntaje + cada pregunta con sus explicaciones
// =====================================================================
@Composable
fun ResultadoQuizScreen(
    vm: QuizAlumnoViewModel,
    onVolver: () -> Unit,
    onReintentar: (Long) -> Unit
) {
    val estado by vm.resolver.collectAsState()
    val resultado = estado.resultado

    if (resultado == null) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No hay un resultado para mostrar.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onVolver) { Text("Volver a los quizzes") }
        }
        return
    }

    val colorPuntaje = when {
        resultado.porcentaje >= 70 -> ColorAcierto
        resultado.porcentaje >= 40 -> ColorMedio
        else -> ColorError
    }
    val mensaje = when {
        resultado.porcentaje >= 70 -> "¡Excelente trabajo!"
        resultado.porcentaje >= 40 -> "Vas bien. Revisa las explicaciones para mejorar."
        else -> "Repasa el material y vuelve a intentarlo."
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ----- el puntaje -----
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colorPuntaje.copy(alpha = 0.18f))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Tu puntaje", style = MaterialTheme.typography.labelLarge)
                Text("${resultado.aciertos} de ${resultado.total}", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = colorPuntaje)
                Text("${resultado.porcentaje}% de respuestas correctas")
                Text(mensaje, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }

        // ----- el detalle de cada pregunta -----
        resultado.preguntas.forEachIndexed { indice, p ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (p.acertada) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (p.acertada) ColorAcierto else ColorError
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Pregunta ${indice + 1} · " + if (p.acertada) "Correcta" else "Incorrecta",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(p.enunciado, fontWeight = FontWeight.SemiBold)
                    if (p.opcionElegidaId == null) {
                        Text("No respondiste esta pregunta.", style = MaterialTheme.typography.bodySmall)
                    }

                    p.opciones.forEach { o ->
                        val elegida = o.id == p.opcionElegidaId
                        val color = when {
                            o.correcta -> ColorAcierto
                            elegida -> ColorError
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    when {
                                        o.correcta -> Icons.Default.CheckCircle
                                        elegida -> Icons.Default.Cancel
                                        else -> Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(o.texto, color = color, fontWeight = if (o.correcta || elegida) FontWeight.SemiBold else FontWeight.Normal)
                                    if (o.correcta) Text("Respuesta correcta", color = color, style = MaterialTheme.typography.labelSmall)
                                    else if (elegida) Text("Tu respuesta", color = color, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            // por qué una alternativa incorrecta lo es
                            if (!o.correcta && !o.explicacion.isNullOrBlank()) {
                                Text(
                                    "↳ ${o.explicacion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 28.dp, top = 2.dp)
                                )
                            }
                        }
                    }

                    if (!p.explicacion.isNullOrBlank()) {
                        HorizontalDivider()
                        Text("Explicación: ${p.explicacion}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onVolver, modifier = Modifier.weight(1f).height(52.dp)) { Text("Mis quizzes") }
            Button(
                onClick = {
                    val id = estado.quiz?.id
                    if (id != null) {
                        vm.abrir(id)        // empieza un intento nuevo, con el estado limpio
                        onReintentar(id)
                    } else {
                        onVolver()
                    }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VerdeInstitucional)
            ) { Text("Reintentar") }
        }
        Spacer(Modifier.height(16.dp))
    }
}