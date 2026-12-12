package com.example.caso_semestral.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.caso_semestral.ColorDocente
import com.example.caso_semestral.data.CatalogoAsignaturas
import com.example.caso_semestral.data.OpcionForm
import com.example.caso_semestral.data.PreguntaForm
import com.example.caso_semestral.data.QuizForm
import com.example.caso_semestral.data.erroresQuizForm
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.viewmodel.QuizDocenteViewModel

private fun etiquetaDificultad(d: String) = when (d) {
    "FACIL" -> "Fácil"
    "DIFICIL" -> "Difícil"
    else -> "Media"
}

// ---------- pequeñas funciones para modificar el formulario sin mutarlo ----------
private fun QuizForm.conPregunta(i: Int, f: (PreguntaForm) -> PreguntaForm) =
    copy(preguntas = preguntas.mapIndexed { k, p -> if (k == i) f(p) else p })

private fun PreguntaForm.conOpcion(j: Int, f: (OpcionForm) -> OpcionForm) =
    copy(opciones = opciones.mapIndexed { k, o -> if (k == j) f(o) else o })

private fun PreguntaForm.sinOpcion(j: Int): PreguntaForm {
    val nuevas = opciones.filterIndexed { k, _ -> k != j }
    val nuevaCorrecta = when {
        correcta == j -> 0
        correcta > j -> correcta - 1
        else -> correcta
    }
    return copy(opciones = nuevas, correcta = nuevaCorrecta)
}

// =====================================================================
// Lista de quizzes del docente
// =====================================================================
@Composable
fun MisQuizzesScreen(
    vm: QuizDocenteViewModel,
    alias: String,
    onNuevo: () -> Unit,
    onEditar: (Long) -> Unit
) {
    val estado by vm.lista.collectAsState()
    val asignaturas by CatalogoAsignaturas.lista.collectAsState()
    var porEliminar by remember { mutableStateOf<QuizResumenDto?>(null) }

    LaunchedEffect(alias) { vm.cargarLista(alias) }

    Box(Modifier.fillMaxSize()) {
        when {
            estado.cargando && estado.quizzes.isEmpty() ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))

            estado.quizzes.isEmpty() ->
                Text(
                    estado.error ?: "Aún no has creado quizzes.\nPresiona «Nuevo quiz» para empezar.",
                    textAlign = TextAlign.Center,
                    color = if (estado.error != null) MaterialTheme.colorScheme.error else Color.Unspecified,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (estado.error != null) {
                    item { Text(estado.error!!, color = MaterialTheme.colorScheme.error) }
                }
                items(estado.quizzes, key = { it.id }) { quiz ->
                    val nombre = asignaturas.find { it.id == quiz.asignaturaId.toInt() }?.nombre
                        ?: "Asignatura ${quiz.asignaturaId}"
                    TarjetaQuiz(
                        quiz = quiz,
                        nombreAsignatura = nombre,
                        onEditar = { onEditar(quiz.id) },
                        onEliminar = { porEliminar = quiz },
                        onPublicado = { vm.alternarPublicado(alias, quiz) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNuevo,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = ColorDocente,
            contentColor = Color.White,
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Nuevo quiz") }
        )
    }

    porEliminar?.let { quiz ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("Eliminar quiz") },
            text = { Text("¿Eliminar «${quiz.titulo}»? Los alumnos dejarán de verlo.") },
            confirmButton = {
                TextButton(onClick = { vm.eliminar(alias, quiz.id); porEliminar = null }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun TarjetaQuiz(
    quiz: QuizResumenDto,
    nombreAsignatura: String,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onPublicado: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(quiz.titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "$nombreAsignatura · ${etiquetaDificultad(quiz.dificultad)} · ${quiz.totalPreguntas} preguntas",
                style = MaterialTheme.typography.bodySmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = quiz.publicado, onCheckedChange = onPublicado)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (quiz.publicado) "Publicado: lo ven los alumnos" else "Oculto para los alumnos",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEditar) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Editar")
                }
                TextButton(
                    onClick = onEliminar,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Eliminar")
                }
            }
        }
    }
}

// =====================================================================
// Formulario: crear o editar un quiz
// =====================================================================
@Composable
fun QuizFormScreen(
    vm: QuizDocenteViewModel,
    alias: String,
    quizId: Long,                 // 0 = quiz nuevo
    onTerminar: () -> Unit
) {
    val estado by vm.formulario.collectAsState()
    val asignaturas by CatalogoAsignaturas.lista.collectAsState()
    var verPrevia by remember { mutableStateOf(false) }
    var intento by remember { mutableStateOf(false) }     // se pulsó publicar: se muestran todos los errores
    val form = estado.form
    val cambiar: ((QuizForm) -> QuizForm) -> Unit = { f -> vm.cambiar(alias, f) }

    LaunchedEffect(quizId, alias) {
        if (quizId == 0L) vm.nuevoQuiz(alias) else vm.editarQuiz(quizId, alias)
    }
    // al publicar bien, se vuelve a la lista
    LaunchedEffect(estado.terminado) {
        if (estado.terminado) {
            vm.terminadoAtendido()
            onTerminar()
        }
    }

    if (estado.cargando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    // las reglas viven en QuizForm.kt; aquí solo se muestran
    val errores = erroresQuizForm(form)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (estado.restaurado) {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recuperamos tu borrador.", modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.descartarBorrador(alias) }) { Text("Empezar de cero") }
                }
            }
        }

        CampoFormulario(
            valor = form.titulo,
            onCambio = { v -> cambiar { it.copy(titulo = v.take(150)) } },
            etiqueta = "Título del quiz",
            icono = Icons.Default.Title,
            error = errores.titulo,
            mostrarErrorYa = intento,
            ayuda = "Mínimo 3 caracteres"
        )
        CampoFormulario(
            valor = form.descripcion,
            onCambio = { v -> cambiar { it.copy(descripcion = v.take(300)) } },
            etiqueta = "Descripción (opcional)",
            icono = Icons.Default.Description,
            error = null,
            multilinea = true,
            mostrarCorrecto = false
        )

        Text("Asignatura", fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            asignaturas.forEach { a ->
                FilterChip(
                    selected = form.asignaturaId == a.id,
                    onClick = { cambiar { it.copy(asignaturaId = a.id) } },
                    enabled = form.id == null,       // un quiz ya publicado no cambia de asignatura
                    label = { Text(a.nombre) }
                )
            }
        }
        AvisoError(if (intento) errores.asignatura else null)

        Text("Dificultad", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("FACIL" to "Fácil", "MEDIA" to "Media", "DIFICIL" to "Difícil").forEach { (valor, texto) ->
                FilterChip(
                    selected = form.dificultad == valor,
                    onClick = { cambiar { it.copy(dificultad = valor) } },
                    label = { Text(texto) }
                )
            }
        }

        // ---------- preguntas ----------
        form.preguntas.forEachIndexed { i, p ->
            val errPregunta = errores.preguntas.getOrNull(i)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Pregunta ${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (form.preguntas.size > 1) {
                            IconButton(onClick = {
                                cambiar { q -> q.copy(preguntas = q.preguntas.filterIndexed { k, _ -> k != i }) }
                            }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar pregunta") }
                        }
                    }
                    CampoFormulario(
                        valor = p.enunciado,
                        onCambio = { v -> cambiar { q -> q.conPregunta(i) { it.copy(enunciado = v.take(1000)) } } },
                        etiqueta = "Enunciado",
                        icono = Icons.Default.Quiz,
                        error = errPregunta?.enunciado,
                        mostrarErrorYa = intento,
                        multilinea = true
                    )

                    Text("Alternativas (marca la correcta)", style = MaterialTheme.typography.labelLarge)
                    p.opciones.forEachIndexed { j, o ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = p.correcta == j,
                                onClick = { cambiar { q -> q.conPregunta(i) { it.copy(correcta = j) } } }
                            )
                            CampoFormulario(
                                valor = o.texto,
                                onCambio = { v ->
                                    cambiar { q -> q.conPregunta(i) { pr -> pr.conOpcion(j) { it.copy(texto = v.take(500)) } } }
                                },
                                etiqueta = "Alternativa ${j + 1}",
                                icono = Icons.Default.Edit,
                                error = errPregunta?.opciones?.getOrNull(j),
                                mostrarErrorYa = intento,
                                modifier = Modifier.weight(1f)
                            )
                            if (p.opciones.size > 2) {
                                IconButton(onClick = { cambiar { q -> q.conPregunta(i) { it.sinOpcion(j) } } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Quitar alternativa")
                                }
                            }
                        }
                        // solo las incorrectas llevan explicación
                        if (p.correcta != j) {
                            CampoFormulario(
                                valor = o.explicacion,
                                onCambio = { v ->
                                    cambiar { q -> q.conPregunta(i) { pr -> pr.conOpcion(j) { it.copy(explicacion = v.take(1000)) } } }
                                },
                                etiqueta = "¿Por qué es incorrecta? (opcional)",
                                icono = Icons.Default.Lightbulb,
                                error = null,
                                mostrarCorrecto = false,
                                modifier = Modifier.padding(start = 48.dp)
                            )
                        }
                    }
                    AvisoError(if (intento) errPregunta?.alternativas ?: errPregunta?.correcta else null)

                    if (p.opciones.size < 6) {
                        TextButton(onClick = {
                            cambiar { q -> q.conPregunta(i) { it.copy(opciones = it.opciones + OpcionForm()) } }
                        }) { Text("+ Agregar alternativa") }
                    }

                    CampoFormulario(
                        valor = p.explicacion,
                        onCambio = { v -> cambiar { q -> q.conPregunta(i) { it.copy(explicacion = v.take(1000)) } } },
                        etiqueta = "Explicación general (opcional)",
                        icono = Icons.Default.Lightbulb,
                        error = null,
                        mostrarCorrecto = false
                    )
                }
            }
        }

        AvisoError(if (intento) errores.sinPreguntas else null)

        if (form.preguntas.size < 30) {
            OutlinedButton(
                onClick = { cambiar { it.copy(preguntas = it.preguntas + PreguntaForm()) } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Agregar pregunta")
            }
        }

        // resumen: el primer problema del formulario (o el error que devolvió el servidor)
        AvisoError(estado.error)

        if (form.id == null) {
            Text(
                if (estado.guardadoAuto) "Borrador guardado en este teléfono" else "Se guarda solo mientras escribes",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { verPrevia = true }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("Vista previa")
            }
            Button(
                onClick = {
                    intento = true
                    vm.publicar(alias)
                },
                enabled = !estado.guardando,
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ColorDocente)
            ) {
                if (estado.guardando) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(if (form.id == null) "Publicar quiz" else "Guardar cambios", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (verPrevia) VistaPreviaDialog(form) { verPrevia = false }
}

// Vista previa: el quiz como lo verá el alumno; con el interruptor se ven las respuestas y explicaciones
@Composable
private fun VistaPreviaDialog(form: QuizForm, onCerrar: () -> Unit) {
    var verRespuestas by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Vista previa") },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(form.titulo.ifBlank { "(sin título)" }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Dificultad: ${etiquetaDificultad(form.dificultad)}", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = verRespuestas, onCheckedChange = { verRespuestas = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Ver respuestas y explicaciones")
                }
                form.preguntas.forEachIndexed { i, p ->
                    Text("${i + 1}. ${p.enunciado.ifBlank { "(sin enunciado)" }}", fontWeight = FontWeight.SemiBold)
                    p.opciones.forEachIndexed { j, o ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = verRespuestas && j == p.correcta, onClick = null)
                            Spacer(Modifier.width(6.dp))
                            Text(o.texto.ifBlank { "(vacía)" })
                        }
                        if (verRespuestas && j != p.correcta && o.explicacion.isNotBlank()) {
                            Text("↳ ${o.explicacion}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (verRespuestas && p.explicacion.isNotBlank()) {
                        Text("Explicación: ${p.explicacion}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    )
}