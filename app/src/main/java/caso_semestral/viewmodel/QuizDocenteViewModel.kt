package com.example.caso_semestral.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.BorradorStore
import com.example.caso_semestral.data.QuizDocenteRepository
import com.example.caso_semestral.data.QuizForm
import com.example.caso_semestral.data.ResultadoQuiz
import com.example.caso_semestral.data.aForm
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.data.validarQuizForm
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoMisQuizzes(
    val cargando: Boolean = false,
    val quizzes: List<QuizResumenDto> = emptyList(),
    val error: String? = null
)

data class EstadoForm(
    val form: QuizForm = QuizForm(),
    val cargando: Boolean = false,     // leyendo el borrador o el quiz a editar
    val guardando: Boolean = false,    // enviando al servidor
    val error: String? = null,
    val guardadoAuto: Boolean = false, // el borrador ya quedó guardado en el teléfono
    val restaurado: Boolean = false,   // se recuperó un borrador anterior
    val terminado: Boolean = false     // se publicó bien: la pantalla debe cerrarse
)

class QuizDocenteViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = QuizDocenteRepository()
    private val borradores = BorradorStore(app)

    private val _lista = MutableStateFlow(EstadoMisQuizzes())
    val lista: StateFlow<EstadoMisQuizzes> = _lista.asStateFlow()

    private val _formulario = MutableStateFlow(EstadoForm())
    val formulario: StateFlow<EstadoForm> = _formulario.asStateFlow()

    private var jobAuto: Job? = null

    // ---------- lista de quizzes ----------

    fun cargarLista(alias: String) {
        viewModelScope.launch {
            _lista.value = _lista.value.copy(cargando = true, error = null)
            when (val r = repo.misQuizzes(alias)) {
                is ResultadoQuiz.Exito -> _lista.value = EstadoMisQuizzes(quizzes = r.dato)
                is ResultadoQuiz.Fallo -> _lista.value = _lista.value.copy(cargando = false, error = r.mensaje)
            }
        }
    }

    // ocultar o volver a publicar
    fun alternarPublicado(alias: String, quiz: QuizResumenDto) {
        viewModelScope.launch {
            when (val r = repo.cambiarPublicado(quiz.id, alias, !quiz.publicado)) {
                is ResultadoQuiz.Exito -> cargarLista(alias)
                is ResultadoQuiz.Fallo -> _lista.value = _lista.value.copy(error = r.mensaje)
            }
        }
    }

    fun eliminar(alias: String, id: Long) {
        viewModelScope.launch {
            when (val r = repo.eliminar(id, alias)) {
                is ResultadoQuiz.Exito -> cargarLista(alias)
                is ResultadoQuiz.Fallo -> _lista.value = _lista.value.copy(error = r.mensaje)
            }
        }
    }

    // ---------- formulario ----------

    // quiz nuevo: si había un borrador guardado se recupera
    fun nuevoQuiz(alias: String) {
        jobAuto?.cancel()
        viewModelScope.launch {
            _formulario.value = EstadoForm(cargando = true)
            val borrador = borradores.leer(alias)
            _formulario.value = EstadoForm(form = borrador ?: QuizForm(), restaurado = borrador != null)
        }
    }

    // editar un quiz ya publicado: se trae completo desde el servidor
    fun editarQuiz(id: Long, alias: String) {
        jobAuto?.cancel()
        viewModelScope.launch {
            _formulario.value = EstadoForm(cargando = true)
            when (val r = repo.cargarParaEditar(id, alias)) {
                is ResultadoQuiz.Exito -> _formulario.value = EstadoForm(form = r.dato.aForm())
                is ResultadoQuiz.Fallo -> _formulario.value = EstadoForm(error = r.mensaje)
            }
        }
    }

    // cada cambio del formulario pasa por aquí; si es un quiz nuevo, se autoguarda
    fun cambiar(alias: String, transformar: (QuizForm) -> QuizForm) {
        val nuevo = transformar(_formulario.value.form)
        _formulario.value = _formulario.value.copy(form = nuevo, error = null, guardadoAuto = false)
        if (nuevo.id == null) {
            jobAuto?.cancel()
            jobAuto = viewModelScope.launch {
                delay(700)   // espera a que el docente deje de escribir
                borradores.guardar(alias, nuevo)
                _formulario.value = _formulario.value.copy(guardadoAuto = true)
            }
        }
    }

    fun descartarBorrador(alias: String) {
        jobAuto?.cancel()
        viewModelScope.launch {
            borradores.borrar(alias)
            _formulario.value = EstadoForm()
        }
    }

    // valida y publica (si es un quiz nuevo) o guarda los cambios (si ya existía)
    fun publicar(alias: String) {
        val form = _formulario.value.form
        val problema = validarQuizForm(form)
        if (problema != null) {
            _formulario.value = _formulario.value.copy(error = problema)
            return
        }
        viewModelScope.launch {
            _formulario.value = _formulario.value.copy(guardando = true, error = null)
            when (val r = repo.guardar(alias, form)) {
                is ResultadoQuiz.Exito -> {
                    jobAuto?.cancel()                       // antes de borrar, para que no reescriba el borrador
                    if (form.id == null) borradores.borrar(alias)
                    _formulario.value = _formulario.value.copy(guardando = false, terminado = true)
                    cargarLista(alias)
                }
                is ResultadoQuiz.Fallo ->
                    _formulario.value = _formulario.value.copy(guardando = false, error = r.mensaje)
            }
        }
    }

    fun terminadoAtendido() {
        _formulario.value = _formulario.value.copy(terminado = false)
    }
}