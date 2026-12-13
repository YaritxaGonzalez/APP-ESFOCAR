package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.model.Asignatura
import com.google.gson.JsonParseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

// Todas las asignaturas. Se piden al backend (GET /api/asignaturas);
// mientras llegan, o si no hay red, se usa esta lista (mismos id que en Neon).
object CatalogoAsignaturas {

    private val _lista = MutableStateFlow(
        listOf(
            Asignatura(1, "Atención a la Comunidad"),
            Asignatura(2, "Procedimientos Policiales"),
            Asignatura(3, "Primeros Auxilios")
        )
    )
    val lista: StateFlow<List<Asignatura>> = _lista.asStateFlow()

    fun todas(): List<Asignatura> = _lista.value

    // devuelve true si se actualizó la lista desde el servidor
    suspend fun cargar(api: EsfocarApi = ClienteApi.api): Boolean {
        return try {
            val respuesta = api.asignaturas()
            val cuerpo = respuesta.body()
            if (respuesta.isSuccessful && !cuerpo.isNullOrEmpty()) {
                _lista.value = cuerpo.map { Asignatura(it.id.toInt(), it.nombre ?: "Sin nombre") }
                true
            } else {
                false
            }
        } catch (e: IOException) {
            false
        } catch (e: JsonParseException) {
            false
        }
    }
}