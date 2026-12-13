package com.example.caso_semestral.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.CasoRepository
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.local.CasoConAlternativas
import com.example.caso_semestral.data.local.RespuestaCasoEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoCasos(
    val cargando: Boolean = false,
    val casos: List<CasoConAlternativas> = emptyList(),
    val respuestas: Map<Long, RespuestaCasoEntity> = emptyMap(),
    val aviso: String? = null
)

class CasoViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppDatabase.obtener(app).let { db ->
        CasoRepository(db.casoLocalDao(), db.usuarioDao())
    }

    private val _estado = MutableStateFlow(EstadoCasos())
    val estado: StateFlow<EstadoCasos> = _estado.asStateFlow()

    fun cargar(alias: String, asignaturaIds: List<Int>) {
        if (asignaturaIds.isEmpty()) {
            _estado.value = EstadoCasos()
            return
        }
        viewModelScope.launch {
            mostrar(alias, asignaturaIds, cargando = true)     // lo guardado, de inmediato
            val error = repo.sincronizar(alias, asignaturaIds)
            val aviso = if (error == MSG_SIN_CONEXION) {
                "Sin conexión. Estás viendo los casos guardados en el teléfono."
            } else error
            mostrar(alias, asignaturaIds, aviso = aviso)
        }
    }

    fun responder(alias: String, asignaturaIds: List<Int>, casoId: Long, alternativaId: Long) {
        viewModelScope.launch {
            if (!repo.responder(alias, casoId, alternativaId)) {
                _estado.value = _estado.value.copy(aviso = "No se pudo guardar tu respuesta.")
                return@launch
            }
            mostrar(alias, asignaturaIds)
            repo.sincronizarRespuestas(alias)   // sin red queda pendiente
        }
    }

    private suspend fun mostrar(
        alias: String,
        asignaturaIds: List<Int>,
        cargando: Boolean = false,
        aviso: String? = null
    ) {
        val datos = repo.listaLocal(alias, asignaturaIds)
        _estado.value = EstadoCasos(cargando, datos.casos, datos.respuestas, aviso)
    }
}