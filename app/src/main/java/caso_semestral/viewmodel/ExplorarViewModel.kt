package com.example.caso_semestral.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.ResultadoTema
import com.example.caso_semestral.data.WikipediaRepository
import com.example.caso_semestral.validarTema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoTema(
    val cargando: Boolean = false,
    val resultado: ResultadoTema? = null
)

class ExplorarViewModel(
    private val repo: WikipediaRepository = WikipediaRepository()
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoTema())
    val estado: StateFlow<EstadoTema> = _estado.asStateFlow()

    fun buscar(tema: String) {
        if (!validarTema(tema)) return
        viewModelScope.launch {
            _estado.value = EstadoTema(cargando = true)
            _estado.value = EstadoTema(resultado = repo.buscar(tema))
        }
    }
}