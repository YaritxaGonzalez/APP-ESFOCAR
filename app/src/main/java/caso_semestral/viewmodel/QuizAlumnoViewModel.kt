package com.example.caso_semestral.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.QuizEstudioRepository
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.data.remote.IntentoResumenDto
import com.example.caso_semestral.data.remote.QuizAlumnoDto
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.example.caso_semestral.data.remote.ResultadoIntentoDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoListaAlumno(
    val cargando: Boolean = false,
    val quizzes: List<QuizResumenDto> = emptyList(),
    val mejor: Map<Long, IntentoResumenDto> = emptyMap(),   // id del quiz -> su mejor intento
    val error: String? = null
)

data class EstadoResolver(
    val cargando: Boolean = false,
    val quiz: QuizAlumnoDto? = null,
    val elegidas: Map<Long, Long> = emptyMap(),             // id de pregunta -> id de alternativa
    val indice: Int = 0,
    val enviando: Boolean = false,
    val error: String? = null,
    val resultado: ResultadoIntentoDto? = null
)

class QuizAlumnoViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppDatabase.obtener(app).let { db ->
        QuizEstudioRepository(db.quizLocalDao(), db.usuarioDao())
    }

    private val _lista = MutableStateFlow(EstadoListaAlumno())
    val lista: StateFlow<EstadoListaAlumno> = _lista.asStateFlow()

    private val _resolver = MutableStateFlow(EstadoResolver())
    val resolver: StateFlow<EstadoResolver> = _resolver.asStateFlow()

    // ---------- lista ----------

    fun cargarLista(alias: String, asignaturaIds: List<Int>) {
        if (asignaturaIds.isEmpty()) {
            _lista.value = EstadoListaAlumno()
            return
        }
        viewModelScope.launch {
            // 1) lo guardado se muestra de inmediato
            val antes = repo.listaLocal(alias, asignaturaIds)
            _lista.value = EstadoListaAlumno(cargando = true, quizzes = antes.quizzes, mejor = antes.mejor)

            // 2) se sincroniza y se vuelve a leer
            val error = repo.sincronizar(alias, asignaturaIds)
            val despues = repo.listaLocal(alias, asignaturaIds)
            val aviso = when {
                error == null || despues.quizzes.isEmpty() -> error
                error == MSG_SIN_CONEXION -> "Sin conexión. Estás viendo los quizzes guardados en el teléfono."
                else -> "$error Mostrando lo guardado en el teléfono."
            }
            _lista.value = EstadoListaAlumno(quizzes = despues.quizzes, mejor = despues.mejor, error = aviso)
        }
    }

    // ---------- responder ----------

    fun abrir(quizId: Long) {
        _resolver.value = EstadoResolver(cargando = true)
        viewModelScope.launch {
            val quiz = repo.quiz(quizId)
            _resolver.value = if (quiz != null) EstadoResolver(quiz = quiz)
            else EstadoResolver(error = "Este quiz no está guardado en el teléfono. Conéctate y vuelve a abrir la lista.")
        }
    }

    fun asegurar(quizId: Long) {
        val e = _resolver.value
        if (e.quiz?.id != quizId && !e.cargando && e.error == null) abrir(quizId)
    }

    fun elegir(preguntaId: Long, opcionId: Long) {
        _resolver.value = _resolver.value.copy(elegidas = _resolver.value.elegidas + (preguntaId to opcionId))
    }

    fun moverA(indice: Int) {
        val quiz = _resolver.value.quiz ?: return
        _resolver.value = _resolver.value.copy(indice = indice.coerceIn(0, maxOf(0, quiz.preguntas.lastIndex)))
    }

    fun enviar(alias: String) {
        val e = _resolver.value
        val quiz = e.quiz ?: return
        if (e.enviando) return
        _resolver.value = e.copy(enviando = true, error = null)
        viewModelScope.launch {
            val resultado = repo.responder(alias, quiz.id, e.elegidas)
            if (resultado == null) {
                _resolver.value = _resolver.value.copy(enviando = false, error = "No se pudo guardar tu intento.")
            } else {
                _resolver.value = _resolver.value.copy(enviando = false, resultado = resultado)
                repo.sincronizarIntentos(alias)   // si no hay red, queda pendiente
            }
        }
    }
}