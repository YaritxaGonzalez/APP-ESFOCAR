package com.example.caso_semestral.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class QuizLocalDao {

    // ---------- quizzes descargados ----------

    @Query("SELECT * FROM quizzes_locales WHERE asignaturaId IN (:asignaturaIds) ORDER BY titulo")
    abstract suspend fun quizzesDe(asignaturaIds: List<Long>): List<QuizLocalEntity>

    @Transaction
    @Query("SELECT * FROM quizzes_locales WHERE id = :quizId")
    abstract suspend fun quizCompleto(quizId: Long): QuizCompleto?

    @Query("DELETE FROM quizzes_locales WHERE asignaturaId = :asignaturaId")
    abstract suspend fun borrarDeAsignatura(asignaturaId: Long)

    @Insert
    abstract suspend fun insertarQuizzes(quizzes: List<QuizLocalEntity>)

    @Insert
    abstract suspend fun insertarPreguntas(preguntas: List<PreguntaLocalEntity>)

    @Insert
    abstract suspend fun insertarOpciones(opciones: List<OpcionLocalEntity>)

    @Transaction
    open suspend fun reemplazarAsignatura(
        asignaturaId: Long,
        quizzes: List<QuizLocalEntity>,
        preguntas: List<PreguntaLocalEntity>,
        opciones: List<OpcionLocalEntity>
    ) {
        borrarDeAsignatura(asignaturaId)
        insertarQuizzes(quizzes)
        insertarPreguntas(preguntas)
        insertarOpciones(opciones)
    }

    // ---------- intentos ----------

    @Insert
    abstract suspend fun insertarIntento(intento: IntentoLocalEntity): Long

    @Insert
    abstract suspend fun insertarIntentos(intentos: List<IntentoLocalEntity>)

    @Query("SELECT * FROM intentos_locales WHERE usuarioId = :usuarioId ORDER BY fecha DESC")
    abstract suspend fun intentosDe(usuarioId: Int): List<IntentoLocalEntity>

    @Query("SELECT * FROM intentos_locales WHERE usuarioId = :usuarioId AND sincronizado = 0 ORDER BY fecha")
    abstract suspend fun pendientes(usuarioId: Int): List<IntentoLocalEntity>

    @Query("UPDATE intentos_locales SET sincronizado = 1 WHERE idLocal = :idLocal")
    abstract suspend fun marcarSincronizado(idLocal: Long)

    @Query("DELETE FROM intentos_locales WHERE usuarioId = :usuarioId AND sincronizado = 1")
    abstract suspend fun borrarSincronizados(usuarioId: Int)

    // el historial del servidor manda; los pendientes de envío no se tocan
    @Transaction
    open suspend fun reemplazarHistorial(usuarioId: Int, intentos: List<IntentoLocalEntity>) {
        borrarSincronizados(usuarioId)
        insertarIntentos(intentos)
    }
}