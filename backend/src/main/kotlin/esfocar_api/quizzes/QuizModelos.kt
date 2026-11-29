package esfocar_api.quizzes

import org.springframework.http.HttpStatus

// Error con código HTTP; el manejador lo convierte en {"error": "mensaje"}
class ErrorApi(val estado: HttpStatus, mensaje: String) : RuntimeException(mensaje)

// ---------- Lo que envía el docente al crear o editar ----------
data class OpcionEntrada(val texto: String, val correcta: Boolean, val explicacion: String? = null)

data class PreguntaEntrada(
    val enunciado: String,
    val explicacion: String? = null,
    val opciones: List<OpcionEntrada>
)

data class QuizEntrada(
    val alias: String,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String? = null,
    val dificultad: String = "MEDIA",      // FACIL, MEDIA o DIFICIL
    val preguntas: List<PreguntaEntrada>
)

data class PublicarEntrada(val alias: String, val publicado: Boolean)

// ---------- Resumen para las listas ----------
data class QuizResumen(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val totalPreguntas: Int,
    val publicado: Boolean,
    val creado: String
)

// ---------- Vista del alumno: SIN respuestas correctas ni explicaciones ----------
data class OpcionAlumno(val id: Long, val texto: String)
data class PreguntaAlumno(val id: Long, val enunciado: String, val opciones: List<OpcionAlumno>)
data class QuizAlumno(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val preguntas: List<PreguntaAlumno>
)

// ---------- Vista del docente: con respuestas y explicaciones ----------
data class OpcionDocente(val id: Long, val texto: String, val correcta: Boolean, val explicacion: String?)
data class PreguntaDocente(
    val id: Long,
    val enunciado: String,
    val explicacion: String?,
    val opciones: List<OpcionDocente>
)
data class QuizDocente(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val publicado: Boolean,
    val preguntas: List<PreguntaDocente>
)

// ---------- Intentos del alumno ----------
data class RespuestaEntrada(val preguntaId: Long, val opcionId: Long?)
data class IntentoEntrada(val alias: String, val respuestas: List<RespuestaEntrada>)

data class OpcionResultado(val id: Long, val texto: String, val correcta: Boolean, val explicacion: String?)
data class PreguntaResultado(
    val preguntaId: Long,
    val enunciado: String,
    val explicacion: String?,
    val opcionElegidaId: Long?,
    val acertada: Boolean,
    val opciones: List<OpcionResultado>
)

// el puntaje: aciertos de total (y su porcentaje)
data class ResultadoIntento(
    val intentoId: Long,
    val total: Int,
    val aciertos: Int,
    val porcentaje: Int,
    val preguntas: List<PreguntaResultado>
)

data class IntentoResumen(
    val id: Long,
    val quizId: Long,
    val titulo: String,
    val fecha: String,
    val total: Int,
    val aciertos: Int
)

// ---------- Uso interno del backend ----------
data class CabeceraQuiz(
    val id: Long,
    val asignaturaId: Long,
    val autorId: Long?,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val publicado: Boolean
)

data class RespuestaCorregida(val preguntaId: Long, val opcionId: Long?, val correcta: Boolean)