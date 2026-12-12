package com.example.caso_semestral.data.remote

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

data class DocumentoPersonalDto(val id: Long, val nombre: String, val mime: String, val tamano: Long)

interface DocumentoPersonalApi {

    @GET("documentos-personales")
    suspend fun listar(@Query("alias") alias: String): Response<List<DocumentoPersonalDto>>

    @Multipart
    @POST("documentos-personales")
    suspend fun subir(
        @Query("alias") alias: String,
        @Query("nombre") nombre: String,
        @Part archivo: MultipartBody.Part
    ): Response<DocumentoPersonalDto>

    @Streaming
    @GET("documentos-personales/{id}/archivo")
    suspend fun descargar(@Path("id") id: Long, @Query("alias") alias: String): Response<ResponseBody>

    @DELETE("documentos-personales/{id}")
    suspend fun eliminar(@Path("id") id: Long, @Query("alias") alias: String): Response<Unit>
}