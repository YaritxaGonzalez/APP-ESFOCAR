package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface QuizDescargaApi {

    @GET("asignaturas/{id}/quizzes/descarga")
    suspend fun descargar(
        @Path("id") asignaturaId: Long,
        @Query("alias") alias: String
    ): Response<List<QuizDocenteDto>>
}