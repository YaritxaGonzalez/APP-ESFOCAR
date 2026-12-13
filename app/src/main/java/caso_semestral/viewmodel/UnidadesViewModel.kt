package com.example.caso_semestral.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.CasoRepository
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.MaterialAlumnoRepository
import com.example.caso_semestral.data.QuizEstudioRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.UnidadDetalle
import com.example.caso_semestral.data.UnidadRepository
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.MaterialLocalEntity
import com.example.caso_semestral.data.remote.ArchivoDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoUnidades(
    val cargando: Boolean = false,
    val unidades: Map<Int, List<UnidadDetalle>> = emptyMap(),   // id de asignatura -> sus unidades
    val descargados: Map<Long, Int> = emptyMap(),               // id en el servidor -> id local
    val descargandoId: Long? = null,
    val aviso: String? = null
)

class UnidadesViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.obtener(app)
    private val repo = UnidadRepository(db.unidadLocalDao(), db.quizLocalDao(), db.casoLocalDao())
    private val casos = CasoRepository(db.casoLocalDao(), db.usuarioDao())
    private val quizzes = QuizEstudioRepository(db.quizLocalDao(), db.usuarioDao())
    private val material = MaterialAlumnoRepository(app, db.documentoDao())

    private val _estado = MutableStateFlow(EstadoUnidades())
    val estado: StateFlow<EstadoUnidades> = _estado.asStateFlow()

    fun cargar(usuarioId: Int, alias: String, asignaturaIds: List<Int>) {
        if (asignaturaIds.isEmpty()) {
            _estado.value = EstadoUnidades()
            return
        }
        viewModelScope.launch {
            // 1) lo guardado se muestra de inmediato
            _estado.update { it.copy(cargando = true, aviso = null) }
            mostrar(usuarioId, asignaturaIds)

            // 2) se sincroniza todo y se vuelve a leer
            val errores = listOfNotNull(
                casos.sincronizar(alias, asignaturaIds),
                quizzes.sincronizar(alias, asignaturaIds),
                repo.sincronizar(alias, asignaturaIds)
            )
            mostrar(usuarioId, asignaturaIds)

            val aviso = if (MSG_SIN_CONEXION in errores) {
                "Sin conexión. Estás viendo lo guardado en el teléfono."
            } else errores.firstOrNull()
            _estado.update { it.copy(cargando = false, aviso = aviso) }
        }
    }

    // si ya está descargado se abre directo; si no, se descarga y luego se abre
    fun abrirMaterial(usuarioId: Int, alias: String, m: MaterialLocalEntity, onAbrir: (Int) -> Unit) {
        val local = _estado.value.descargados[m.id]
        if (local != null) {
            onAbrir(local)
            return
        }
        if (_estado.value.descargandoId != null) return
        viewModelScope.launch {
            _estado.update { it.copy(descargandoId = m.id, aviso = null) }
            val archivo = ArchivoDto(m.id, m.asignaturaId, m.nombre, m.mime, m.tamano, "")
            when (val r = material.descargar(usuarioId, alias, archivo)) {
                is ResultadoQuiz.Exito -> {
                    _estado.update {
                        it.copy(descargandoId = null, descargados = it.descargados + (m.id to r.dato))
                    }
                    onAbrir(r.dato)
                }
                is ResultadoQuiz.Fallo ->
                    _estado.update { it.copy(descargandoId = null, aviso = r.mensaje) }
            }
        }
    }

    private suspend fun mostrar(usuarioId: Int, asignaturaIds: List<Int>) {
        val unidades = asignaturaIds.associateWith { repo.unidadesDe(it) }
        val descargados = material.descargados(usuarioId)
        _estado.update { it.copy(unidades = unidades, descargados = descargados) }
    }
}