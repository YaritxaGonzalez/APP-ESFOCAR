package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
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

data class AlternativaEntradaDto(val texto: String, val correcta: Boolean, val retroalimentacion: String)

data class CasoEntradaDto(
    val alias: String,
    val asignaturaId: Long,
    val titulo: String,
    val situacion: String,
    val alternativas: List<AlternativaEntradaDto>
)

data class RespuestaCasoEntradaDto(val alias: String, val alternativaId: Long)

data class RespuestaCasoDto(val casoId: Long, val alternativaId: Long, val correcta: Boolean)

interface CasoApi {

    // ---------- alumno ----------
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

    // ---------- docente ----------
    @GET("casos/mios")
    suspend fun mios(@Query("alias") alias: String): Response<List<CasoDto>>

    @POST("casos")
    suspend fun crear(@Body entrada: CasoEntradaDto): Response<CasoDto>

    @PUT("casos/{id}")
    suspend fun editar(@Path("id") id: Long, @Body entrada: CasoEntradaDto): Response<CasoDto>

    @DELETE("casos/{id}")
    suspend fun eliminar(@Path("id") id: Long, @Query("alias") alias: String): Response<Unit>
}