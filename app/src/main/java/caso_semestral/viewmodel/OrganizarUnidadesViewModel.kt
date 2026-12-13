package com.example.caso_semestral.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.llamarApi
import com.example.caso_semestral.data.local.TipoContenido
import com.example.caso_semestral.data.mensajeError
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.MoverContenidoDto
import com.example.caso_semestral.data.remote.UnidadDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

// un quiz, caso o archivo del docente
data class ItemContenido(val tipo: String, val id: Long, val titulo: String)

data class EstadoOrganizar(
    val cargando: Boolean = false,
    val moviendo: Boolean = false,
    val unidades: List<UnidadDto> = emptyList(),
    val items: List<ItemContenido> = emptyList(),
    val mensaje: String? = null
)

class OrganizarUnidadesViewModel : ViewModel() {

    private val _estado = MutableStateFlow(EstadoOrganizar())
    val estado: StateFlow<EstadoOrganizar> = _estado.asStateFlow()

    private var carga: Job? = null

    fun cargar(alias: String, asignaturaId: Long) {
        carga?.cancel()
        _estado.value = EstadoOrganizar(cargando = true)
        carga = viewModelScope.launch { leer(alias, asignaturaId) }
    }

    fun mover(alias: String, asignaturaId: Long, item: ItemContenido, unidadId: Long) {
        if (_estado.value.moviendo) return
        _estado.update { it.copy(moviendo = true, mensaje = null) }
        viewModelScope.launch {
            val error = try {
                val r = ClienteApi.unidades.mover(unidadId, MoverContenidoDto(alias, item.tipo, item.id))
                if (r.isSuccessful) null else mensajeError(r) ?: "No se pudo mover el contenido"
            } catch (e: IOException) {
                MSG_SIN_CONEXION
            }
            if (error == null) leer(alias, asignaturaId)
            else _estado.update { it.copy(moviendo = false, mensaje = error) }
        }
    }

    private suspend fun leer(alias: String, asignaturaId: Long) {
        val unidades = llamarApi { ClienteApi.unidades.deAsignatura(asignaturaId, alias) }
        val quizzes = llamarApi { ClienteApi.api.misQuizzes(alias) }
        val casos = llamarApi { ClienteApi.casos.mios(alias) }
        val material = llamarApi { ClienteApi.api.miMaterial(alias) }

        val fallo = listOf(unidades, quizzes, casos, material)
            .filterIsInstance<ResultadoQuiz.Fallo>()
            .firstOrNull()
        if (fallo != null) {
            _estado.value = EstadoOrganizar(mensaje = fallo.mensaje)
            return
        }

        val items = mutableListOf<ItemContenido>()
        (quizzes as ResultadoQuiz.Exito).dato
            .filter { it.asignaturaId == asignaturaId }
            .forEach { items.add(ItemContenido(TipoContenido.QUIZ, it.id, it.titulo)) }
        (casos as ResultadoQuiz.Exito).dato
            .filter { it.asignaturaId == asignaturaId }
            .forEach { items.add(ItemContenido(TipoContenido.CASO, it.id, it.titulo)) }
        (material as ResultadoQuiz.Exito).dato
            .filter { it.asignaturaId == asignaturaId }
            .forEach { items.add(ItemContenido(TipoContenido.MATERIAL, it.id, it.nombre)) }

        _estado.value = EstadoOrganizar(
            unidades = (unidades as ResultadoQuiz.Exito).dato,
            items = items
        )
    }
}