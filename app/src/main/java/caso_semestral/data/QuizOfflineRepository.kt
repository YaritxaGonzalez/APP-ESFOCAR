package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.IntentoLocalEntity
import com.example.caso_semestral.data.local.OpcionLocalEntity
import com.example.caso_semestral.data.local.PreguntaLocalEntity
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.local.QuizLocalEntity
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.IntentoEntradaDto
import com.example.caso_semestral.data.remote.QuizDescargaApi
import com.example.caso_semestral.data.remote.QuizDocenteDto
import com.example.caso_semestral.data.remote.RespuestaDto
import com.google.gson.Gson
import java.time.LocalDateTime
import java.time.ZoneOffset

class QuizOfflineRepository(
    private val dao: QuizLocalDao,
    private val api: EsfocarApi = ClienteApi.api,
    private val descargaApi: QuizDescargaApi = ClienteApi.descarga
) {

    // baja los quizzes de cada asignatura; sin conexión se conserva lo que ya estaba
    suspend fun descargarQuizzes(alias: String, asignaturaIds: List<Int>): ResultadoQuiz<Unit> {
        for (id in asignaturaIds.distinct()) {
            when (val r = llamarApi { descargaApi.descargar(id.toLong(), alias) }) {
                is ResultadoQuiz.Exito -> guardar(id.toLong(), r.dato)
                is ResultadoQuiz.Fallo -> return r
            }
        }
        return ResultadoQuiz.Exito(Unit)
    }

    private suspend fun guardar(asignaturaId: Long, quizzes: List<QuizDocenteDto>) {
        dao.reemplazarAsignatura(
            asignaturaId,
            quizzes.map { QuizLocalEntity(it.id, it.asignaturaId, it.titulo, it.descripcion, it.dificultad) },
            quizzes.flatMap { q ->
                q.preguntas.map { PreguntaLocalEntity(it.id, q.id, it.enunciado, it.explicacion) }
            },
            quizzes.flatMap { it.preguntas }.flatMap { p ->
                p.opciones.map { OpcionLocalEntity(it.id, p.id, it.texto, it.correcta, it.explicacion) }
            }
        )
    }

    // 1) envía lo respondido sin internet  2) trae el historial hecho en cualquier dispositivo
    suspend fun sincronizarIntentos(usuarioId: Int, alias: String): ResultadoQuiz<Unit> {
        for (intento in dao.pendientes(usuarioId)) {
            val respuestas = Gson()
                .fromJson(intento.respuestasJson, Array<RespuestaDto>::class.java)
                .toList()
            val envio = llamarApi { api.enviarIntento(intento.quizId, IntentoEntradaDto(alias, respuestas)) }
            if (envio is ResultadoQuiz.Exito) dao.marcarSincronizado(intento.idLocal)
        }

        return when (val r = llamarApi { api.misIntentos(alias) }) {
            is ResultadoQuiz.Fallo -> r
            is ResultadoQuiz.Exito -> {
                val historial = r.dato.map {
                    IntentoLocalEntity(
                        usuarioId = usuarioId,
                        quizId = it.quizId,
                        total = it.total,
                        aciertos = it.aciertos,
                        respuestasJson = "",
                        fecha = milisegundos(it.fecha),
                        sincronizado = true
                    )
                }
                dao.reemplazarHistorial(usuarioId, historial)
                ResultadoQuiz.Exito(Unit)
            }
        }
    }

    private fun milisegundos(fecha: String): Long =
        runCatching { LocalDateTime.parse(fecha).toInstant(ZoneOffset.UTC).toEpochMilli() }
            .getOrDefault(0L)
}