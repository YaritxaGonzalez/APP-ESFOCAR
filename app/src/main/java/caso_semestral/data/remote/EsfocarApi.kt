package com.example.caso_semestral.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// ---------- Login y registro ----------
data class LoginRequest(val alias: String, val password: String)

data class RegistroRequest(val alias: String, val password: String, val codigoSeccion: String)

data class UsuarioResponse(
    val id: Long,
    val alias: String,
    val rol: String,
    val seccionId: Long?
)

data class AsignaturaResponse(
    val id: Long,
    val nombre: String?,
    val descripcion: String?
)

// el backend responde {"error": "mensaje"} cuando algo falla
data class ErrorResponse(val error: String?)

// ---------- Quizzes (lado docente) ----------
data class OpcionEntradaDto(val texto: String, val correcta: Boolean, val explicacion: String?)

data class PreguntaEntradaDto(
    val enunciado: String,
    val explicacion: String?,
    val opciones: List<OpcionEntradaDto>
)

data class QuizEntradaDto(
    val alias: String,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val preguntas: List<PreguntaEntradaDto>
)

data class PublicarDto(val alias: String, val publicado: Boolean)

data class QuizResumenDto(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val totalPreguntas: Int,
    val publicado: Boolean,
    val creado: String
)

data class OpcionDocenteDto(val id: Long, val texto: String, val correcta: Boolean, val explicacion: String?)

data class PreguntaDocenteDto(
    val id: Long,
    val enunciado: String,
    val explicacion: String?,
    val opciones: List<OpcionDocenteDto>
)

data class QuizDocenteDto(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val publicado: Boolean,
    val preguntas: List<PreguntaDocenteDto>
)

interface EsfocarApi {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<UsuarioResponse>

    @POST("auth/registro")
    suspend fun registro(@Body request: RegistroRequest): Response<UsuarioResponse>

    @GET("asignaturas")
    suspend fun asignaturas(): Response<List<AsignaturaResponse>>

    // ----- quizzes del docente -----
    @GET("quizzes/mios")
    suspend fun misQuizzes(@Query("alias") alias: String): Response<List<QuizResumenDto>>

    @GET("quizzes/{id}/editar")
    suspend fun quizParaEditar(@Path("id") id: Long, @Query("alias") alias: String): Response<QuizDocenteDto>

    @POST("quizzes")
    suspend fun crearQuiz(@Body quiz: QuizEntradaDto): Response<QuizDocenteDto>

    @PUT("quizzes/{id}")
    suspend fun editarQuiz(@Path("id") id: Long, @Body quiz: QuizEntradaDto): Response<QuizDocenteDto>

    @PATCH("quizzes/{id}/publicado")
    suspend fun cambiarPublicado(@Path("id") id: Long, @Body cuerpo: PublicarDto): Response<Map<String, Boolean>>

    @DELETE("quizzes/{id}")
    suspend fun eliminarQuiz(@Path("id") id: Long, @Query("alias") alias: String): Response<Unit>
}