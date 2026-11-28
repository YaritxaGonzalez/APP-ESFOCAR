package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.model.Asignatura
import com.google.gson.JsonParseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

// Asignaturas disponibles para elegir al registrarse.
// Se piden al backend (GET /api/asignaturas); mientras llegan, o si no hay red,
// se usa la lista local de la base simulada.
object CatalogoAsignaturas {

    private val _lista = MutableStateFlow(BaseDatosSimulada().getAsignaturas())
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