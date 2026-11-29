package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.IntentoEntradaDto
import com.example.caso_semestral.data.remote.IntentoResumenDto
import com.example.caso_semestral.data.remote.QuizAlumnoDto
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.data.remote.RespuestaDto
import com.example.caso_semestral.data.remote.ResultadoIntentoDto

class QuizAlumnoRepository(private val api: EsfocarApi = ClienteApi.api) {

    // los quizzes publicados en todas las asignaturas del alumno (sin códigos)
    suspend fun quizzesDe(asignaturaIds: List<Int>): ResultadoQuiz<List<QuizResumenDto>> {
        val todos = mutableListOf<QuizResumenDto>()
        for (id in asignaturaIds.distinct()) {
            when (val r = llamarApi { api.quizzesDeAsignatura(id.toLong()) }) {
                is ResultadoQuiz.Exito -> todos.addAll(r.dato)
                is ResultadoQuiz.Fallo -> return r
            }
        }
        return ResultadoQuiz.Exito(todos)
    }

    suspend fun cargar(quizId: Long): ResultadoQuiz<QuizAlumnoDto> =
        llamarApi { api.quizParaResponder(quizId) }

    // el servidor corrige: aquí solo se envía lo que el alumno eligió
    suspend fun enviar(alias: String, quizId: Long, elegidas: Map<Long, Long?>): ResultadoQuiz<ResultadoIntentoDto> {
        val respuestas = elegidas.map { (preguntaId, opcionId) -> RespuestaDto(preguntaId, opcionId) }
        return llamarApi { api.enviarIntento(quizId, IntentoEntradaDto(alias, respuestas)) }
    }

    suspend fun intentos(alias: String): ResultadoQuiz<List<IntentoResumenDto>> =
        llamarApi { api.misIntentos(alias) }
}