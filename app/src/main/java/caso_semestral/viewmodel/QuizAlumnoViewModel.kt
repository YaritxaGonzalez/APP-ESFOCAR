package com.example.caso_semestral.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.caso_semestral.data.QuizAlumnoRepository
import com.example.caso_semestral.data.ResultadoQuiz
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
    val resultado: ResultadoIntentoDto? = null              // llega cuando el servidor corrige
)

class QuizAlumnoViewModel : ViewModel() {

    private val repo = QuizAlumnoRepository()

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
            _lista.value = _lista.value.copy(cargando = true, error = null)
            val quizzes = repo.quizzesDe(asignaturaIds)
            val intentos = repo.intentos(alias)
            when (quizzes) {
                is ResultadoQuiz.Fallo -> _lista.value = _lista.value.copy(cargando = false, error = quizzes.mensaje)
                is ResultadoQuiz.Exito -> {
                    val intentosLista = when (intentos) {
                        is ResultadoQuiz.Exito -> intentos.dato
                        is ResultadoQuiz.Fallo -> emptyList()
                    }
                    val mejor = intentosLista
                        .groupBy { it.quizId }
                        .mapValues { (_, grupo) -> grupo.maxBy { it.aciertos } }
                    _lista.value = EstadoListaAlumno(quizzes = quizzes.dato, mejor = mejor)
                }
            }
        }
    }

    // ---------- responder ----------

    // empieza un intento nuevo: el estado se reinicia en el acto, antes de abrir la pantalla
    fun abrir(quizId: Long) {
        _resolver.value = EstadoResolver(cargando = true)
        viewModelScope.launch {
            when (val r = repo.cargar(quizId)) {
                is ResultadoQuiz.Exito -> _resolver.value = EstadoResolver(quiz = r.dato)
                is ResultadoQuiz.Fallo -> _resolver.value = EstadoResolver(error = r.mensaje)
            }
        }
    }

    // por si la pantalla se abre sin pasar por la lista (ej. el sistema recreó la app)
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
            val elegidas: Map<Long, Long?> = quiz.preguntas.associate { it.id to e.elegidas[it.id] }
            when (val r = repo.enviar(alias, quiz.id, elegidas)) {
                is ResultadoQuiz.Exito -> _resolver.value = _resolver.value.copy(enviando = false, resultado = r.dato)
                is ResultadoQuiz.Fallo -> _resolver.value = _resolver.value.copy(enviando = false, error = r.mensaje)
            }
        }
    }
}