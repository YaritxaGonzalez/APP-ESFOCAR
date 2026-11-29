package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.ErrorResponse
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.PublicarDto
import com.example.caso_semestral.data.remote.QuizDocenteDto
import com.example.caso_semestral.data.remote.QuizResumenDto
import com.google.gson.Gson
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

sealed interface ResultadoQuiz<out T> {
    data class Exito<T>(val dato: T) : ResultadoQuiz<T>
    data class Fallo(val mensaje: String) : ResultadoQuiz<Nothing>
}

private const val SIN_CONEXION = "No se pudo conectar con el servidor. Revisa tu conexión."

class QuizDocenteRepository(private val api: EsfocarApi = ClienteApi.api) {

    suspend fun misQuizzes(alias: String): ResultadoQuiz<List<QuizResumenDto>> =
        llamar { api.misQuizzes(alias) }

    suspend fun cargarParaEditar(id: Long, alias: String): ResultadoQuiz<QuizDocenteDto> =
        llamar { api.quizParaEditar(id, alias) }

    // si el formulario ya tiene id se edita; si no, se crea (y queda publicado)
    suspend fun guardar(alias: String, form: QuizForm): ResultadoQuiz<QuizDocenteDto> {
        val entrada = form.aEntrada(alias)
        val id = form.id
        return if (id == null) llamar { api.crearQuiz(entrada) } else llamar { api.editarQuiz(id, entrada) }
    }

    suspend fun cambiarPublicado(id: Long, alias: String, publicado: Boolean): ResultadoQuiz<Map<String, Boolean>> =
        llamar { api.cambiarPublicado(id, PublicarDto(alias, publicado)) }

    suspend fun eliminar(id: Long, alias: String): ResultadoQuiz<Unit> {
        val respuesta = try {
            api.eliminarQuiz(id, alias)
        } catch (e: IOException) {
            return ResultadoQuiz.Fallo(SIN_CONEXION)
        }
        return if (respuesta.isSuccessful) ResultadoQuiz.Exito(Unit)
        else ResultadoQuiz.Fallo(mensajeDeError(respuesta) ?: "No se pudo eliminar el quiz")
    }

    // ejecuta una llamada y convierte el resultado (o el error) en un ResultadoQuiz
    private suspend fun <T> llamar(bloque: suspend () -> Response<T>): ResultadoQuiz<T> {
        val respuesta = try {
            bloque()
        } catch (e: IOException) {
            return ResultadoQuiz.Fallo(SIN_CONEXION)
        } catch (e: JsonParseException) {
            return ResultadoQuiz.Fallo("Respuesta inesperada del servidor")
        }
        if (!respuesta.isSuccessful) {
            return ResultadoQuiz.Fallo(mensajeDeError(respuesta) ?: "El servidor respondió con un error (${respuesta.code()})")
        }
        val cuerpo = respuesta.body() ?: return ResultadoQuiz.Fallo("Respuesta vacía del servidor")
        return ResultadoQuiz.Exito(cuerpo)
    }

    // lee el {"error": "..."} que manda el backend
    private fun mensajeDeError(respuesta: Response<*>): String? =
        runCatching {
            Gson().fromJson(respuesta.errorBody()?.string(), ErrorResponse::class.java)?.error
        }.getOrNull()
}