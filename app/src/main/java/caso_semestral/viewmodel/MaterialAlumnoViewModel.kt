package com.example.caso_semestral.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.MaterialAlumnoRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.remote.ArchivoDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// docLocalId != null: el archivo ya está en el teléfono y se puede abrir sin internet
data class ItemMaterial(val archivo: ArchivoDto, val docLocalId: Int?)

data class EstadoMaterial(
    val cargando: Boolean = false,
    val items: List<ItemMaterial> = emptyList(),
    val descargandoId: Long? = null,
    val error: String? = null
)

class MaterialAlumnoViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = MaterialAlumnoRepository(app, AppDatabase.obtener(app).documentoDao())

    private val _estado = MutableStateFlow(EstadoMaterial())
    val estado: StateFlow<EstadoMaterial> = _estado.asStateFlow()

    fun cargar(usuarioId: Int, alias: String, asignaturaIds: List<Int>) {
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, error = null)
            val descargados = repo.descargados(usuarioId)
            when (val r = repo.listar(alias, asignaturaIds)) {
                is ResultadoQuiz.Exito ->
                    _estado.value = EstadoMaterial(items = r.dato.map { ItemMaterial(it, descargados[it.id]) })
                is ResultadoQuiz.Fallo ->
                    _estado.value = _estado.value.copy(cargando = false, error = r.mensaje)
            }
        }
    }

    // si ya está descargado se abre directo; si no, se descarga y luego se abre
    fun abrir(usuarioId: Int, alias: String, item: ItemMaterial, onAbrir: (Int) -> Unit) {
        val local = item.docLocalId
        if (local != null) {
            onAbrir(local)
            return
        }
        if (_estado.value.descargandoId != null) return
        viewModelScope.launch {
            _estado.value = _estado.value.copy(descargandoId = item.archivo.id, error = null)
            when (val r = repo.descargar(usuarioId, alias, item.archivo)) {
                is ResultadoQuiz.Exito -> {
                    _estado.value = _estado.value.copy(
                        descargandoId = null,
                        items = _estado.value.items.map {
                            if (it.archivo.id == item.archivo.id) it.copy(docLocalId = r.dato) else it
                        }
                    )
                    onAbrir(r.dato)
                }
                is ResultadoQuiz.Fallo ->
                    _estado.value = _estado.value.copy(descargandoId = null, error = r.mensaje)
            }
        }
    }
}