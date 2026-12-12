package com.example.caso_semestral.data.remote

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

interface FotoPerfilApi {

    @GET("usuarios/{alias}/foto")
    suspend fun descargar(@Path("alias") alias: String): Response<ResponseBody>

    @Multipart
    @PUT("usuarios/{alias}/foto")
    suspend fun subir(@Path("alias") alias: String, @Part archivo: MultipartBody.Part): Response<Unit>

    @DELETE("usuarios/{alias}/foto")
    suspend fun quitar(@Path("alias") alias: String): Response<Unit>
}