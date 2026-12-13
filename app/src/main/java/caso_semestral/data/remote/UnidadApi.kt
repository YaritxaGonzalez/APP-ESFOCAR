package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// una unidad con los id de su contenido (mismos nombres que en UnidadRepository del backend)
data class UnidadDto(
    val id: Long,
    val asignaturaId: Long,
    val orden: Int,
    val titulo: String,
    val descripcion: String?,
    val quizIds: List<Long>,
    val casoIds: List<Long>,
    val materialIds: List<Long>
)

// tipo: "QUIZ", "CASO" o "MATERIAL"
data class MoverContenidoDto(val alias: String, val tipo: String, val contenidoId: Long)

interface UnidadApi {

    @GET("unidades")
    suspend fun deAsignatura(
        @Query("asignaturaId") asignaturaId: Long,
        @Query("alias") alias: String
    ): Response<List<UnidadDto>>

    // solo docentes: deja el contenido en la unidad indicada
    @PUT("unidades/{unidadId}/contenido")
    suspend fun mover(
        @Path("unidadId") unidadId: Long,
        @Body entrada: MoverContenidoDto
    ): Response<Unit>
}