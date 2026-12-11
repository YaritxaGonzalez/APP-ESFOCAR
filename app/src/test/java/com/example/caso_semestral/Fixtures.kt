package com.example.caso_semestral

import com.example.caso_semestral.data.remote.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody

internal fun cuerpoError(json: String = ""): ResponseBody =
    json.toResponseBody("application/json".toMediaType())

internal fun quizResumen(id: Long = 1L, asignaturaId: Long = 1L) =
    QuizResumenDto(id, asignaturaId, "Quiz $id", null, "MEDIA", 3, true, "2026-01-01T10:00")

internal fun intentoResumen(id: Long, quizId: Long, aciertos: Int) =
    IntentoResumenDto(id, quizId, "Quiz $quizId", "2026-01-01T10:00", 5, aciertos)

internal fun quizAlumno(id: Long = 7L) = QuizAlumnoDto(
    id, 1L, "Quiz", null, "MEDIA",
    listOf(
        PreguntaAlumnoDto(1L, "P1", listOf(OpcionAlumnoDto(10L, "a"), OpcionAlumnoDto(11L, "b"))),
        PreguntaAlumnoDto(2L, "P2", listOf(OpcionAlumnoDto(20L, "a"), OpcionAlumnoDto(21L, "b")))
    )
)

internal fun resultadoIntento() = ResultadoIntentoDto(1L, 2, 1, 50, emptyList())

internal fun quizDocenteDto(id: Long = 7L) = QuizDocenteDto(
    id, 2L, "Quiz", null, "FACIL", true,
    listOf(
        PreguntaDocenteDto(
            1L, "¿Capital de Chile?", null,
            listOf(
                OpcionDocenteDto(10L, "Lima", false, null),
                OpcionDocenteDto(11L, "Santiago", true, "Correcto")
            )
        )
    )
)