package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.AlternativaLocalEntity
import com.example.caso_semestral.data.local.CasoConAlternativas
import com.example.caso_semestral.data.local.CasoLocalDao
import com.example.caso_semestral.data.local.CasoLocalEntity
import com.example.caso_semestral.data.local.RespuestaCasoEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.remote.CasoApi
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.RespuestaCasoEntradaDto
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DatosCasos(
    val casos: List<CasoConAlternativas> = emptyList(),
    val respuestas: Map<Long, RespuestaCasoEntity> = emptyMap()   // id del caso -> respuesta
)

class CasoRepository(
    private val dao: CasoLocalDao,
    private val usuarioDao: UsuarioDao,
    private val api: CasoApi = ClienteApi.casos
) {
    private val candado = Mutex()

    suspend fun listaLocal(alias: String, asignaturaIds: List<Int>): DatosCasos {
        val casos = dao.casosDe(asignaturaIds.map { it.toLong() })
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return DatosCasos(casos)
        return DatosCasos(casos, dao.respuestasDe(usuarioId).associateBy { it.casoId })
    }

    suspend fun caso(casoId: Long): CasoConAlternativas? = dao.caso(casoId)

    // devuelve null si todo salió bien, o el mensaje de error
    suspend fun sincronizar(alias: String, asignaturaIds: List<Int>): String? = candado.withLock {
        for (id in asignaturaIds.distinct()) {
            when (val r = llamarApi { api.deAsignatura(id.toLong(), alias) }) {
                is ResultadoQuiz.Fallo -> return@withLock r.mensaje
                is ResultadoQuiz.Exito -> dao.reemplazarAsignatura(
                    id.toLong(),
                    r.dato.map { CasoLocalEntity(it.id, it.asignaturaId, it.titulo, it.situacion) },
                    r.dato.flatMap { c ->
                        c.alternativas.map {
                            AlternativaLocalEntity(it.id, c.id, it.texto, it.correcta, it.retroalimentacion)
                        }
                    }
                )
            }
        }
        dao.borrarPendientesObsoletas()
        subirYBajarRespuestas(alias)
    }

    // corrige y guarda en el teléfono; luego se llama a sincronizarRespuestas
    suspend fun responder(alias: String, casoId: Long, alternativaId: Long): Boolean {
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return false
        val elegida = dao.caso(casoId)?.alternativas?.find { it.id == alternativaId } ?: return false
        dao.guardarRespuesta(RespuestaCasoEntity(usuarioId, casoId, alternativaId, elegida.correcta))
        return true
    }

    suspend fun sincronizarRespuestas(alias: String) {
        candado.withLock { subirYBajarRespuestas(alias) }
    }

    private suspend fun subirYBajarRespuestas(alias: String): String? {
        val usuarioId = usuarioDao.buscarPorAlias(alias)?.id ?: return null

        for (p in dao.pendientes(usuarioId)) {
            val envio = llamarApi { api.responder(p.casoId, RespuestaCasoEntradaDto(alias, p.alternativaId)) }
            if (envio is ResultadoQuiz.Exito) {
                dao.marcarSincronizada(usuarioId, p.casoId, p.alternativaId)
            }
        }

        return when (val r = llamarApi { api.respuestas(alias) }) {
            is ResultadoQuiz.Fallo -> r.mensaje
            is ResultadoQuiz.Exito -> {
                dao.reemplazarRespuestas(
                    usuarioId,
                    r.dato.map {
                        RespuestaCasoEntity(usuarioId, it.casoId, it.alternativaId, it.correcta, sincronizada = true)
                    }
                )
                null
            }
        }
    }
}