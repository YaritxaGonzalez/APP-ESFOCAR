package com.example.caso_semestral.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.CasoDocenteRepository
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.remote.AlternativaEntradaDto
import com.example.caso_semestral.data.remote.CasoDto
import com.example.caso_semestral.data.remote.CasoEntradaDto
import com.example.caso_semestral.errorAlternativaCaso
import com.example.caso_semestral.errorRetroalimentacion
import com.example.caso_semestral.errorSituacionCaso
import com.example.caso_semestral.errorTituloCaso
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlternativaForm(val texto: String = "", val retroalimentacion: String = "")

data class FormCaso(
    val id: Long = 0,
    val asignaturaId: Long = 0,
    val titulo: String = "",
    val situacion: String = "",
    val alternativas: List<AlternativaForm> = listOf(AlternativaForm(), AlternativaForm()),
    val correcta: Int = -1,                 // posición de la alternativa correcta
    val intentoGuardar: Boolean = false     // para mostrar todos los errores
) {
    val esValido: Boolean
        get() = asignaturaId > 0 &&
                errorTituloCaso(titulo) == null &&
                errorSituacionCaso(situacion) == null &&
                correcta in alternativas.indices &&
                alternativas.all {
                    errorAlternativaCaso(it.texto) == null && errorRetroalimentacion(it.retroalimentacion) == null
                }
}

data class EstadoCasosDocente(
    val cargando: Boolean = false,
    val casos: List<CasoDto> = emptyList(),
    val form: FormCaso? = null,             // null = se muestra la lista
    val guardando: Boolean = false,
    val mensaje: String? = null
)

class CasoDocenteViewModel(
    private val repo: CasoDocenteRepository = CasoDocenteRepository()
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoCasosDocente())
    val estado: StateFlow<EstadoCasosDocente> = _estado.asStateFlow()

    fun cargar(alias: String) {
        if (alias.isBlank()) return
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, mensaje = null) }
            when (val r = repo.listar(alias)) {
                is ResultadoQuiz.Exito -> _estado.update { it.copy(cargando = false, casos = r.dato) }
                is ResultadoQuiz.Fallo -> _estado.update { it.copy(cargando = false, mensaje = r.mensaje) }
            }
        }
    }

    fun nuevo(asignaturaId: Long) {
        _estado.update { it.copy(form = FormCaso(asignaturaId = asignaturaId), mensaje = null) }
    }

    fun editar(caso: CasoDto) {
        val form = FormCaso(
            id = caso.id,
            asignaturaId = caso.asignaturaId,
            titulo = caso.titulo,
            situacion = caso.situacion,
            alternativas = caso.alternativas.map { AlternativaForm(it.texto, it.retroalimentacion) },
            correcta = caso.alternativas.indexOfFirst { it.correcta }
        )
        _estado.update { it.copy(form = form, mensaje = null) }
    }

    fun cambiar(form: FormCaso) {
        _estado.update { it.copy(form = form, mensaje = null) }
    }

    fun agregarAlternativa() {
        val f = _estado.value.form ?: return
        if (f.alternativas.size < 4) cambiar(f.copy(alternativas = f.alternativas + AlternativaForm()))
    }

    fun quitarAlternativa(posicion: Int) {
        val f = _estado.value.form ?: return
        if (f.alternativas.size <= 2) return
        val correcta = when {
            f.correcta == posicion -> -1
            f.correcta > posicion -> f.correcta - 1
            else -> f.correcta
        }
        cambiar(f.copy(alternativas = f.alternativas.filterIndexed { i, _ -> i != posicion }, correcta = correcta))
    }

    fun cerrarFormulario() {
        _estado.update { it.copy(form = null, mensaje = null) }
    }

    fun guardar(alias: String) {
        val f = _estado.value.form ?: return
        if (_estado.value.guardando) return
        if (!f.esValido) {
            cambiar(f.copy(intentoGuardar = true))
            return
        }
        val entrada = CasoEntradaDto(
            alias = alias,
            asignaturaId = f.asignaturaId,
            titulo = f.titulo.trim(),
            situacion = f.situacion.trim(),
            alternativas = f.alternativas.mapIndexed { i, a ->
                AlternativaEntradaDto(a.texto.trim(), i == f.correcta, a.retroalimentacion.trim())
            }
        )
        viewModelScope.launch {
            _estado.update { it.copy(guardando = true, mensaje = null) }
            when (val r = repo.guardar(f.id, entrada)) {
                is ResultadoQuiz.Exito -> {
                    _estado.update { it.copy(guardando = false, form = null) }
                    cargar(alias)
                }
                is ResultadoQuiz.Fallo -> _estado.update { it.copy(guardando = false, mensaje = r.mensaje) }
            }
        }
    }

    fun eliminar(alias: String, id: Long) {
        viewModelScope.launch {
            val error = repo.eliminar(id, alias)
            if (error == null) cargar(alias) else _estado.update { it.copy(mensaje = error) }
        }
    }
}