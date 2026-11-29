package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.OpcionEntradaDto
import com.example.caso_semestral.data.remote.PreguntaEntradaDto
import com.example.caso_semestral.data.remote.QuizDocenteDto
import com.example.caso_semestral.data.remote.QuizEntradaDto

// ---------- El formulario del docente (lo que se edita en pantalla) ----------
data class OpcionForm(val texto: String = "", val explicacion: String = "")

data class PreguntaForm(
    val enunciado: String = "",
    val explicacion: String = "",
    val opciones: List<OpcionForm> = listOf(OpcionForm(), OpcionForm()),
    val correcta: Int = 0          // posición de la alternativa correcta
)

data class QuizForm(
    val id: Long? = null,          // null = quiz nuevo
    val asignaturaId: Int? = null,
    val titulo: String = "",
    val descripcion: String = "",
    val dificultad: String = "MEDIA",
    val preguntas: List<PreguntaForm> = listOf(PreguntaForm())
)

// Devuelve el primer error del formulario, o null si está todo bien
fun validarQuizForm(q: QuizForm): String? {
    if (q.titulo.trim().length < 3) return "El título debe tener al menos 3 caracteres"
    if (q.asignaturaId == null) return "Elige la asignatura del quiz"
    if (q.preguntas.isEmpty()) return "Agrega al menos una pregunta"
    q.preguntas.forEachIndexed { i, p ->
        val n = i + 1
        if (p.enunciado.isBlank()) return "Pregunta $n: escribe el enunciado"
        if (p.opciones.size < 2) return "Pregunta $n: necesita al menos 2 alternativas"
        if (p.opciones.any { it.texto.isBlank() }) return "Pregunta $n: todas las alternativas deben tener texto"
        if (p.correcta !in p.opciones.indices) return "Pregunta $n: marca la alternativa correcta"
    }
    return null
}

// formulario -> lo que se envía al servidor
fun QuizForm.aEntrada(alias: String) = QuizEntradaDto(
    alias = alias,
    asignaturaId = (asignaturaId ?: 0).toLong(),
    titulo = titulo.trim(),
    descripcion = descripcion.trim().ifBlank { null },
    dificultad = dificultad,
    preguntas = preguntas.map { p ->
        PreguntaEntradaDto(
            enunciado = p.enunciado.trim(),
            explicacion = p.explicacion.trim().ifBlank { null },
            opciones = p.opciones.mapIndexed { j, o ->
                OpcionEntradaDto(o.texto.trim(), j == p.correcta, o.explicacion.trim().ifBlank { null })
            }
        )
    }
)

// lo que responde el servidor -> formulario (para editar un quiz ya publicado)
fun QuizDocenteDto.aForm() = QuizForm(
    id = id,
    asignaturaId = asignaturaId.toInt(),
    titulo = titulo,
    descripcion = descripcion ?: "",
    dificultad = dificultad,
    preguntas = preguntas.map { p ->
        PreguntaForm(
            enunciado = p.enunciado,
            explicacion = p.explicacion ?: "",
            opciones = p.opciones.map { OpcionForm(it.texto, it.explicacion ?: "") },
            correcta = p.opciones.indexOfFirst { it.correcta }.coerceAtLeast(0)
        )
    }
)