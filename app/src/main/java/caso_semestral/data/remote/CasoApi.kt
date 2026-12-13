package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

data class AlternativaDto(val id: Long, val texto: String, val correcta: Boolean, val retroalimentacion: String)

data class CasoDto(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val situacion: String,
    val alternativas: List<AlternativaDto>
)

data class RespuestaCasoEntradaDto(val alias: String, val alternativaId: Long)

data class RespuestaCasoDto(val casoId: Long, val alternativaId: Long, val correcta: Boolean)

interface CasoApi {

    @GET("casos")
    suspend fun deAsignatura(
        @Query("asignaturaId") asignaturaId: Long,
        @Query("alias") alias: String
    ): Response<List<CasoDto>>

    @PUT("casos/{id}/respuesta")
    suspend fun responder(
        @Path("id") casoId: Long,
        @Body entrada: RespuestaCasoEntradaDto
    ): Response<RespuestaCasoDto>

    @GET("casos/respuestas")
    suspend fun respuestas(@Query("alias") alias: String): Response<List<RespuestaCasoDto>>
}