package com.example.caso_semestral.ui

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.data.CasoRepository
import com.example.caso_semestral.data.CatalogoAsignaturas
import com.example.caso_semestral.data.MSG_SIN_CONEXION
import com.example.caso_semestral.data.QuizEstudioRepository
import com.example.caso_semestral.data.UnidadRepository
import com.example.caso_semestral.data.local.AppDatabase
import com.example.caso_semestral.model.Rol
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ProgresoUnidad(val titulo: String, val hechas: Int, val total: Int)

data class ProgresoAsignatura(val nombre: String, val unidades: List<ProgresoUnidad>) {
    val hechas: Int get() = unidades.sumOf { it.hechas }
    val total: Int get() = unidades.sumOf { it.total }
}

data class EstadoProgreso(
    val visible: Boolean = false,               // solo los estudiantes tienen progreso
    val cargando: Boolean = false,
    val asignaturas: List<ProgresoAsignatura> = emptyList(),
    val promedioQuiz: Int? = null,              // promedio del mejor intento de cada quiz
    val casosResueltos: Int = 0,
    val casosCorrectos: Int = 0,
    val aviso: String? = null
)

class ProgresoViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.obtener(app)
    private val unidades = UnidadRepository(db.unidadLocalDao(), db.quizLocalDao(), db.casoLocalDao())
    private val casos = CasoRepository(db.casoLocalDao(), db.usuarioDao())
    private val quizzes = QuizEstudioRepository(db.quizLocalDao(), db.usuarioDao())

    var estado by mutableStateOf(EstadoProgreso())
        private set

    fun cargar(alias: String) {
        viewModelScope.launch {
            val usuario = db.usuarioDao().buscarPorAlias(alias) ?: return@launch
            if (usuario.rol == Rol.DOCENTE.name) {
                estado = EstadoProgreso()
                return@launch
            }
            val ids = db.usuarioAsignaturaDao().idsDe(usuario.id)

            // 1) lo guardado se muestra de inmediato
            estado = calcular(usuario.id, ids).copy(cargando = true)

            // 2) se sincroniza y se vuelve a calcular
            val errores = listOfNotNull(
                casos.sincronizar(alias, ids),
                quizzes.sincronizar(alias, ids),
                unidades.sincronizar(alias, ids)
            )
            val aviso = if (MSG_SIN_CONEXION in errores) {
                "Sin conexión. Este es el progreso guardado en el teléfono."
            } else errores.firstOrNull()

            estado = calcular(usuario.id, ids).copy(aviso = aviso)
        }
    }

    private suspend fun calcular(usuarioId: Int, ids: List<Int>): EstadoProgreso {
        val intentos = db.quizLocalDao().intentosDe(usuarioId)
        val respuestas = db.casoLocalDao().respuestasDe(usuarioId).associateBy { it.casoId }
        val respondidos = intentos.map { it.quizId }.toSet()
        val nombres = CatalogoAsignaturas.todas().associate { it.id to it.nombre }

        val quizIds = mutableSetOf<Long>()
        val casoIds = mutableSetOf<Long>()

        val asignaturas = ids.map { id ->
            val lista = unidades.unidadesDe(id).map { u ->
                quizIds.addAll(u.quizzes.map { it.id })
                casoIds.addAll(u.casos.map { it.id })
                ProgresoUnidad(
                    titulo = u.unidad.titulo,
                    hechas = u.quizzes.count { it.id in respondidos } + u.casos.count { it.id in respuestas },
                    total = u.quizzes.size + u.casos.size
                )
            }
            ProgresoAsignatura(nombres[id] ?: "Asignatura $id", lista)
        }

        // solo cuentan los quizzes y casos que siguen disponibles
        val mejores = intentos
            .filter { it.quizId in quizIds && it.total > 0 }
            .groupBy { it.quizId }
            .map { (_, grupo) -> grupo.maxOf { it.aciertos * 100f / it.total } }
        val resueltos = respuestas.values.filter { it.casoId in casoIds }

        return EstadoProgreso(
            visible = true,
            asignaturas = asignaturas,
            promedioQuiz = if (mejores.isEmpty()) null else mejores.average().roundToInt(),
            casosResueltos = resueltos.size,
            casosCorrectos = resueltos.count { it.correcta }
        )
    }
}

@Composable
fun ProgresoSeccion(alias: String, vm: ProgresoViewModel = viewModel()) {
    LaunchedEffect(alias) { vm.cargar(alias) }

    val estado = vm.estado
    if (!estado.visible) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mi progreso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            estado.aviso?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            Text("Promedio en quizzes: ${estado.promedioQuiz?.let { "$it%" } ?: "sin intentos"}")
            Text("Casos correctos: ${estado.casosCorrectos} de ${estado.casosResueltos} resueltos")

            estado.asignaturas.forEach { a ->
                HorizontalDivider()
                Barra(a.nombre, a.hechas, a.total, destacada = true)
                a.unidades.forEach { u -> Barra(u.titulo, u.hechas, u.total) }
            }
        }
    }
}

@Composable
private fun Barra(titulo: String, hechas: Int, total: Int, destacada: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (total == 0) "$titulo · sin actividades" else "$titulo · $hechas de $total",
            style = if (destacada) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall
        )
        if (total > 0) {
            LinearProgressIndicator(
                progress = { hechas.toFloat() / total },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}