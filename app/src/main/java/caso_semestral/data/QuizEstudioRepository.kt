package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.IntentoLocalEntity
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.remote.IntentoResumenDto
import com.example.caso_semestral.data.remote.OpcionAlumnoDto
import com.example.caso_semestral.data.remote.OpcionResultadoDto
import com.example.caso_semestral.data.remote.PreguntaAlumnoDto
import com.example.caso_semestral.data.remote.PreguntaResultadoDto
import com.example.caso_semestral.data.remote.QuizAlumnoDto
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.data.remote.RespuestaDto
import com.example.caso_semestral.data.remote.ResultadoIntentoDto
import com.google.gson.Gson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

data class DatosQuizzes(
    val quizzes: List<QuizResumenDto> = emptyList(),
    val mejor: Map<Long, IntentoResumenDto> = emptyMap()
)

// Todo se lee del teléfono; el servidor solo se usa para sincronizar
class QuizEstudioRepository(
    private val dao: QuizLocalDao,
    private val usuarioDao: UsuarioDao,
    private val offline: QuizOfflineRepository = QuizOfflineRepository(dao)
) {
    // evita que dos sincronizaciones envíen el mismo intento
    private val candado = Mutex()

    suspend fun listaLocal(alias: String, asignaturaIds: List<Int>): DatosQuizzes {
        val quizzes = dao.quizzesDe(asignaturaIds.map { it.toLong() }).map {
            val total = dao.quizCompleto(it.id)?.preguntas?.size ?: 0
            QuizResumenDto(it.id, it.asignaturaId, it.titulo, it.descripcion, it.dificultad, total, true, "")
        }
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return DatosQuizzes(quizzes)
        val mejor = dao.intentosDe(usuarioId)
            .groupBy { it.quizId }
            .mapValues { (_, grupo) ->
                val i = grupo.maxBy { it.aciertos }
                IntentoResumenDto(i.idLocal, i.quizId, "", "", i.total, i.aciertos)
            }
        return DatosQuizzes(quizzes, mejor)
    }

    // devuelve null si todo salió bien, o el mensaje de error
    suspend fun sincronizar(alias: String, asignaturaIds: List<Int>): String? = candado.withLock {
        val intentos = subirYBajarIntentos(alias)
        val descarga = offline.descargarQuizzes(alias, asignaturaIds)
        (descarga as? ResultadoQuiz.Fallo)?.mensaje ?: (intentos as? ResultadoQuiz.Fallo)?.mensaje
    }

    suspend fun sincronizarIntentos(alias: String) {
        candado.withLock { subirYBajarIntentos(alias) }
    }

    private suspend fun subirYBajarIntentos(alias: String): ResultadoQuiz<Unit>? {
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return null
        return offline.sincronizarIntentos(usuarioId, alias)
    }

    suspend fun quiz(quizId: Long): QuizAlumnoDto? {
        val c = dao.quizCompleto(quizId) ?: return null
        val preguntas = c.preguntas.sortedBy { it.pregunta.id }.map { p ->
            PreguntaAlumnoDto(
                p.pregunta.id,
                p.pregunta.enunciado,
                p.opciones.sortedBy { it.id }.map { OpcionAlumnoDto(it.id, it.texto) }
            )
        }
        return QuizAlumnoDto(
            c.quiz.id, c.quiz.asignaturaId, c.quiz.titulo,
            c.quiz.descripcion, c.quiz.dificultad, preguntas
        )
    }

    // corrige en el teléfono y deja el intento pendiente de envío
    suspend fun responder(alias: String, quizId: Long, elegidas: Map<Long, Long>): ResultadoIntentoDto? {
        val c = dao.quizCompleto(quizId) ?: return null
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return null

        val detalle = c.preguntas.sortedBy { it.pregunta.id }.map { p ->
            val elegida = elegidas[p.pregunta.id]
            PreguntaResultadoDto(
                p.pregunta.id,
                p.pregunta.enunciado,
                p.pregunta.explicacion,
                elegida,
                p.opciones.any { it.id == elegida && it.correcta },
                p.opciones.sortedBy { it.id }
                    .map { OpcionResultadoDto(it.id, it.texto, it.correcta, it.explicacion) }
            )
        }
        if (detalle.isEmpty()) return null

        val total = detalle.size
        val aciertos = detalle.count { it.acertada }
        val respuestas = detalle.map { RespuestaDto(it.preguntaId, it.opcionElegidaId) }
        val idLocal = dao.insertarIntento(
            IntentoLocalEntity(
                usuarioId = usuarioId,
                quizId = quizId,
                total = total,
                aciertos = aciertos,
                respuestasJson = Gson().toJson(respuestas)
            )
        )
        return ResultadoIntentoDto(idLocal, total, aciertos, (aciertos * 100f / total).roundToInt(), detalle)
    }
}