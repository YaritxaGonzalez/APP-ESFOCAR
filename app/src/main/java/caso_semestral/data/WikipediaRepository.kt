package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteWikipedia
import com.example.caso_semestral.data.remote.WikipediaApi
import com.google.gson.JsonParseException
import java.io.IOException

// Resultado de buscar un tema en Wikipedia
sealed interface ResultadoTema {
    data class Exito(val titulo: String, val descripcion: String?, val resumen: String) : ResultadoTema
    data object NoEncontrado : ResultadoTema   // 404: no existe una página con ese nombre
    data object SinConexion : ResultadoTema    // sin internet o timeout
    data object ErrorServidor : ResultadoTema  // cualquier otra respuesta inesperada
}

class WikipediaRepository(private val api: WikipediaApi = ClienteWikipedia.api) {

    suspend fun buscar(tema: String): ResultadoTema {
        val respuesta = try {
            api.resumen(tema.trim())
        } catch (e: IOException) {
            return ResultadoTema.SinConexion
        } catch (e: JsonParseException) {
            return ResultadoTema.ErrorServidor
        }

        if (respuesta.code() == 404) return ResultadoTema.NoEncontrado

        val cuerpo = respuesta.body()
        val texto = cuerpo?.extract
        if (!respuesta.isSuccessful || cuerpo == null || texto.isNullOrBlank()) {
            return ResultadoTema.ErrorServidor
        }
        return ResultadoTema.Exito(cuerpo.title ?: tema.trim(), cuerpo.description, texto)
    }
}