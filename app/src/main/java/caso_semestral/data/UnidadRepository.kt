package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.CasoLocalDao
import com.example.caso_semestral.data.local.CasoLocalEntity
import com.example.caso_semestral.data.local.ContenidoUnidadEntity
import com.example.caso_semestral.data.local.MaterialLocalEntity
import com.example.caso_semestral.data.local.QuizLocalDao
import com.example.caso_semestral.data.local.QuizLocalEntity
import com.example.caso_semestral.data.local.TipoContenido
import com.example.caso_semestral.data.local.UnidadLocalDao
import com.example.caso_semestral.data.local.UnidadLocalEntity
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.UnidadApi
import com.example.caso_semestral.data.remote.UnidadDto
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Una unidad con su contenido ya resuelto, lista para mostrarse
data class UnidadDetalle(
    val unidad: UnidadLocalEntity,
    val quizzes: List<QuizLocalEntity> = emptyList(),
    val casos: List<CasoLocalEntity> = emptyList(),
    val material: List<MaterialLocalEntity> = emptyList()
)

// Todo se lee del teléfono; el servidor solo se usa para sincronizar
class UnidadRepository(
    private val dao: UnidadLocalDao,
    private val quizDao: QuizLocalDao,
    private val casoDao: CasoLocalDao,
    private val api: UnidadApi = ClienteApi.unidades,
    private val materialApi: EsfocarApi = ClienteApi.api
) {
    private val candado = Mutex()

    // Las unidades de una asignatura, cada una con sus quizzes, casos y material.
    // Lo que todavía no se descargó (un quiz, por ejemplo) no aparece hasta que se sincronice.
    suspend fun unidadesDe(asignaturaId: Int): List<UnidadDetalle> {
        val id = asignaturaId.toLong()
        val unidades = dao.unidadesDe(id)
        if (unidades.isEmpty()) return emptyList()

        val contenido = dao.contenidoDe(id).groupBy { it.unidadId }
        val quizzes = quizDao.quizzesDe(listOf(id))                  // ya vienen ordenados por título
        val casos = casoDao.casosDe(listOf(id)).map { it.caso }      // ídem
        val material = dao.materialDe(id)                            // ordenado por nombre

        return unidades.map { unidad ->
            val items = contenido[unidad.id].orEmpty()
            fun ids(tipo: String) = items.filter { it.tipo == tipo }.map { it.contenidoId }.toSet()

            UnidadDetalle(
                unidad = unidad,
                quizzes = quizzes.filter { it.id in ids(TipoContenido.QUIZ) },
                casos = casos.filter { it.id in ids(TipoContenido.CASO) },
                material = material.filter { it.id in ids(TipoContenido.MATERIAL) }
            )
        }
    }

    // Devuelve null si todo salió bien, o el mensaje de error. Sin conexión se conserva lo guardado.
    // Por asignatura es todo o nada: si falla la lista de unidades o la del material, no se cambia nada de ella.
    suspend fun sincronizar(alias: String, asignaturaIds: List<Int>): String? = candado.withLock {
        for (id in asignaturaIds.distinct()) {
            val unidades = when (val r = llamarApi { api.deAsignatura(id.toLong(), alias) }) {
                is ResultadoQuiz.Fallo -> return@withLock r.mensaje
                is ResultadoQuiz.Exito -> r.dato
            }
            val archivos = when (val r = llamarApi { materialApi.materialDeAsignatura(id.toLong(), alias) }) {
                is ResultadoQuiz.Fallo -> return@withLock r.mensaje
                is ResultadoQuiz.Exito -> r.dato
            }

            dao.reemplazarAsignatura(
                id.toLong(),
                unidades.map { UnidadLocalEntity(it.id, it.asignaturaId, it.orden, it.titulo, it.descripcion) },
                unidades.flatMap { contenidoDe(it) },
                archivos.map { MaterialLocalEntity(it.id, it.asignaturaId, it.nombre, it.mime, it.tamano) }
            )
        }
        null
    }

    private fun contenidoDe(u: UnidadDto): List<ContenidoUnidadEntity> =
        u.quizIds.map { ContenidoUnidadEntity(u.id, TipoContenido.QUIZ, it) } +
                u.casoIds.map { ContenidoUnidadEntity(u.id, TipoContenido.CASO, it) } +
                u.materialIds.map { ContenidoUnidadEntity(u.id, TipoContenido.MATERIAL, it) }
}