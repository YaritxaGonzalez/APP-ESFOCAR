package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

// Solo los campos de la respuesta de Wikipedia que usa la app
data class ResumenWikipedia(
    val title: String?,
    val description: String?,
    val extract: String?
)

interface WikipediaApi {

    // GET https://es.wikipedia.org/api/rest_v1/page/summary/{titulo}
    @GET("page/summary/{titulo}")
    suspend fun resumen(@Path("titulo") titulo: String): Response<ResumenWikipedia>
}