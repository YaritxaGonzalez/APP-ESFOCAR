package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.ErrorResponse
import com.google.gson.Gson
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.PUT
import java.io.IOException

// mismos nombres que en CuentaController del backend
data class EditarPerfilDto(
    val alias: String,
    val passwordActual: String,
    val nuevoAlias: String?,
    val nuevaPassword: String?,
    val palabraClave: String?
)
data class RecuperarDto(val alias: String, val palabraClave: String, val nuevaPassword: String)

interface CuentaApi {
    @PUT("cuenta/perfil")
    suspend fun editar(@Body cuerpo: EditarPerfilDto): Response<Map<String, String>>

    @POST("cuenta/recuperar")
    suspend fun recuperar(@Body cuerpo: RecuperarDto): Response<Map<String, Boolean>>
}

class CuentaRepository(private val api: CuentaApi = ClienteApi.cuenta) {

    // devuelve el alias con el que quedó la cuenta
    suspend fun editar(datos: EditarPerfilDto): Result<String> =
        pedir { api.editar(datos) }.map { it["alias"] ?: datos.alias }

    suspend fun recuperar(alias: String, palabra: String, nueva: String): Result<Unit> =
        pedir { api.recuperar(RecuperarDto(alias.trim(), palabra, nueva)) }.map { }

    // éxito, o falla con el mensaje que manda el servidor
    private suspend fun <T> pedir(llamada: suspend () -> Response<T>): Result<T> =
        try {
            val r = llamada()
            val cuerpo = r.body()
            if (r.isSuccessful && cuerpo != null) {
                Result.success(cuerpo)
            } else {
                val mensaje = runCatching {
                    Gson().fromJson(r.errorBody()?.string(), ErrorResponse::class.java)?.error
                }.getOrNull()
                Result.failure(Exception(mensaje ?: "Error ${r.code()} del servidor"))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Sin conexión con el servidor"))
        }
}