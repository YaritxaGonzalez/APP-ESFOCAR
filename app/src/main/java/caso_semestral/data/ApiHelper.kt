package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ErrorResponse
import com.google.gson.Gson
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

internal const val MSG_SIN_CONEXION = "No se pudo conectar con el servidor. Revisa tu conexión."

// ejecuta una llamada y convierte el resultado (o el error) en un ResultadoQuiz
internal suspend fun <T> llamarApi(bloque: suspend () -> Response<T>): ResultadoQuiz<T> {
    val respuesta = try {
        bloque()
    } catch (e: IOException) {
        return ResultadoQuiz.Fallo(MSG_SIN_CONEXION)
    } catch (e: JsonParseException) {
        return ResultadoQuiz.Fallo("Respuesta inesperada del servidor")
    }
    if (!respuesta.isSuccessful) {
        return ResultadoQuiz.Fallo(mensajeError(respuesta) ?: "El servidor respondió con un error (${respuesta.code()})")
    }
    val cuerpo = respuesta.body() ?: return ResultadoQuiz.Fallo("Respuesta vacía del servidor")
    return ResultadoQuiz.Exito(cuerpo)
}

// lee el {"error": "..."} que manda el backend
internal fun mensajeError(respuesta: Response<*>): String? =
    runCatching {
        Gson().fromJson(respuesta.errorBody()?.string(), ErrorResponse::class.java)?.error
    }.getOrNull()