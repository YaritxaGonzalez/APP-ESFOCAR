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

// ---------- Errores por campo ----------
// null = el campo está bien; si no, el mensaje que se muestra bajo ese campo.
const val TITULO_QUIZ_MIN = 3

data class ErroresPregunta(
    val enunciado: String? = null,
    val opciones: List<String?> = emptyList(),   // un mensaje por alternativa (null = bien)
    val alternativas: String? = null,            // problema general: menos de 2 alternativas
    val correcta: String? = null
) {
    val hayErrores: Boolean
        get() = enunciado != null || alternativas != null || correcta != null || opciones.any { it != null }
}

data class ErroresQuiz(
    val titulo: String? = null,
    val asignatura: String? = null,
    val sinPreguntas: String? = null,
    val preguntas: List<ErroresPregunta> = emptyList()
) {
    val hayErrores: Boolean
        get() = titulo != null || asignatura != null || sinPreguntas != null || preguntas.any { it.hayErrores }
}

// Todas las reglas del formulario, campo por campo. La pantalla solo muestra el resultado.
fun erroresQuizForm(q: QuizForm): ErroresQuiz = ErroresQuiz(
    titulo = if (q.titulo.trim().length < TITULO_QUIZ_MIN) "Mínimo $TITULO_QUIZ_MIN caracteres" else null,
    asignatura = if (q.asignaturaId == null) "Elige la asignatura del quiz" else null,
    sinPreguntas = if (q.preguntas.isEmpty()) "Agrega al menos una pregunta" else null,
    preguntas = q.preguntas.map { p ->
        ErroresPregunta(
            enunciado = if (p.enunciado.isBlank()) "Escribe el enunciado" else null,
            opciones = p.opciones.map { if (it.texto.isBlank()) "Escribe el texto de la alternativa" else null },
            alternativas = if (p.opciones.size < 2) "Necesita al menos 2 alternativas" else null,
            correcta = if (p.correcta !in p.opciones.indices) "Marca la alternativa correcta" else null
        )
    }
)

// Devuelve el primer error del formulario (con el texto largo), o null si está todo bien
fun validarQuizForm(q: QuizForm): String? {
    val e = erroresQuizForm(q)
    if (e.titulo != null) return "El título debe tener al menos $TITULO_QUIZ_MIN caracteres"
    if (e.asignatura != null) return "Elige la asignatura del quiz"
    if (e.sinPreguntas != null) return "Agrega al menos una pregunta"
    e.preguntas.forEachIndexed { i, p ->
        val n = i + 1
        if (p.enunciado != null) return "Pregunta $n: escribe el enunciado"
        if (p.alternativas != null) return "Pregunta $n: necesita al menos 2 alternativas"
        if (p.opciones.any { it != null }) return "Pregunta $n: todas las alternativas deben tener texto"
        if (p.correcta != null) return "Pregunta $n: marca la alternativa correcta"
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