package com.example.caso_semestral.data.remote

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

// ---------- Login y registro ----------
data class LoginRequest(val alias: String, val password: String)

// rol: "ESTUDIANTE" o "DOCENTE" (el docente no necesita código de sección)
data class RegistroRequest(
    val alias: String,
    val password: String,
    val codigoSeccion: String,
    val rol: String = "ESTUDIANTE"
)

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

// asignaturas que cursa el alumno o imparte el docente (se guardan en el servidor)
data class AsignaturasUsuarioRequest(val asignaturaIds: List<Long>)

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

// ---------- Quizzes (lado alumno) ----------
// el quiz para responder: NO trae cuál es la correcta
data class OpcionAlumnoDto(val id: Long, val texto: String)
data class PreguntaAlumnoDto(val id: Long, val enunciado: String, val opciones: List<OpcionAlumnoDto>)
data class QuizAlumnoDto(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String,
    val preguntas: List<PreguntaAlumnoDto>
)

data class RespuestaDto(val preguntaId: Long, val opcionId: Long?)
data class IntentoEntradaDto(val alias: String, val respuestas: List<RespuestaDto>)

// lo que devuelve el servidor al corregir: puntaje + explicaciones
data class OpcionResultadoDto(val id: Long, val texto: String, val correcta: Boolean, val explicacion: String?)
data class PreguntaResultadoDto(
    val preguntaId: Long,
    val enunciado: String,
    val explicacion: String?,
    val opcionElegidaId: Long?,
    val acertada: Boolean,
    val opciones: List<OpcionResultadoDto>
)
data class ResultadoIntentoDto(
    val intentoId: Long,
    val total: Int,
    val aciertos: Int,
    val porcentaje: Int,
    val preguntas: List<PreguntaResultadoDto>
)

data class IntentoResumenDto(
    val id: Long,
    val quizId: Long,
    val titulo: String,
    val fecha: String,
    val total: Int,
    val aciertos: Int
)

// ---------- Material ----------
data class ArchivoDto(
    val id: Long,
    val asignaturaId: Long,
    val nombre: String,
    val mime: String,
    val tamano: Long,
    val actualizado: String
)

interface EsfocarApi {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<UsuarioResponse>

    @POST("auth/registro")
    suspend fun registro(@Body request: RegistroRequest): Response<UsuarioResponse>

    @GET("asignaturas")
    suspend fun asignaturas(): Response<List<AsignaturaResponse>>

    // ----- asignaturas del usuario (cursa / imparte) -----
    @GET("usuario/asignaturas")
    suspend fun asignaturasDeUsuario(@Query("alias") alias: String): Response<List<AsignaturaResponse>>

    @PUT("usuario/asignaturas")
    suspend fun guardarAsignaturasUsuario(
        @Query("alias") alias: String,
        @Body cuerpo: AsignaturasUsuarioRequest
    ): Response<List<AsignaturaResponse>>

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

    // ----- quizzes del alumno -----
    @GET("asignaturas/{id}/quizzes")
    suspend fun quizzesDeAsignatura(@Path("id") id: Long): Response<List<QuizResumenDto>>

    @GET("quizzes/{id}")
    suspend fun quizParaResponder(@Path("id") id: Long): Response<QuizAlumnoDto>

    @POST("quizzes/{id}/intentos")
    suspend fun enviarIntento(@Path("id") id: Long, @Body intento: IntentoEntradaDto): Response<ResultadoIntentoDto>

    @GET("intentos")
    suspend fun misIntentos(@Query("alias") alias: String): Response<List<IntentoResumenDto>>

    // ----- material -----
    @GET("asignaturas/{id}/material")
    suspend fun materialDeAsignatura(@Path("id") id: Long, @Query("alias") alias: String): Response<List<ArchivoDto>>

    // todo lo que subió el docente, en todas sus asignaturas
    @GET("material/mios")
    suspend fun miMaterial(@Query("alias") alias: String): Response<List<ArchivoDto>>

    @Multipart
    @POST("material")
    suspend fun subirMaterial(
        @Query("alias") alias: String,
        @Query("asignaturaId") asignaturaId: Long,
        @Query("nombre") nombre: String,
        @Part archivo: MultipartBody.Part
    ): Response<ArchivoDto>

    // @Streaming: el archivo se lee por partes, sin cargarlo entero en memoria
    @Streaming
    @GET("material/{id}/archivo")
    suspend fun descargarMaterial(@Path("id") id: Long, @Query("alias") alias: String): Response<ResponseBody>

    @DELETE("material")
    suspend fun eliminarMaterial(
        @Query("alias") alias: String,
        @Query("asignaturaId") asignaturaId: Long,
        @Query("nombre") nombre: String
    ): Response<Unit>
}