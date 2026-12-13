package com.example.caso_semestral.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class CasoLocalDao {

    @Transaction
    @Query("SELECT * FROM casos_locales WHERE asignaturaId IN (:asignaturaIds) ORDER BY titulo")
    abstract suspend fun casosDe(asignaturaIds: List<Long>): List<CasoConAlternativas>

    @Transaction
    @Query("SELECT * FROM casos_locales WHERE id = :casoId")
    abstract suspend fun caso(casoId: Long): CasoConAlternativas?

    @Query("DELETE FROM casos_locales WHERE asignaturaId = :asignaturaId")
    abstract suspend fun borrarDeAsignatura(asignaturaId: Long)

    @Insert
    abstract suspend fun insertarCasos(casos: List<CasoLocalEntity>)

    @Insert
    abstract suspend fun insertarAlternativas(alternativas: List<AlternativaLocalEntity>)

    @Transaction
    open suspend fun reemplazarAsignatura(
        asignaturaId: Long,
        casos: List<CasoLocalEntity>,
        alternativas: List<AlternativaLocalEntity>
    ) {
        borrarDeAsignatura(asignaturaId)
        insertarCasos(casos)
        insertarAlternativas(alternativas)
    }

    // ---------- respuestas ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardarRespuesta(respuesta: RespuestaCasoEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertarRespuestas(respuestas: List<RespuestaCasoEntity>)

    @Query("SELECT * FROM respuestas_caso WHERE usuarioId = :usuarioId")
    abstract suspend fun respuestasDe(usuarioId: Int): List<RespuestaCasoEntity>

    @Query("SELECT * FROM respuestas_caso WHERE usuarioId = :usuarioId AND sincronizada = 0")
    abstract suspend fun pendientes(usuarioId: Int): List<RespuestaCasoEntity>

    @Query(
        "UPDATE respuestas_caso SET sincronizada = 1 " +
                "WHERE usuarioId = :usuarioId AND casoId = :casoId AND alternativaId = :alternativaId"
    )
    abstract suspend fun marcarSincronizada(usuarioId: Int, casoId: Long, alternativaId: Long)

    // descarta respuestas pendientes a casos que el docente editó o eliminó
    @Query(
        "DELETE FROM respuestas_caso WHERE sincronizada = 0 " +
                "AND alternativaId NOT IN (SELECT id FROM alternativas_locales)"
    )
    abstract suspend fun borrarPendientesObsoletas()

    @Query("DELETE FROM respuestas_caso WHERE usuarioId = :usuarioId AND sincronizada = 1")
    abstract suspend fun borrarSincronizadas(usuarioId: Int)

    @Transaction
    open suspend fun reemplazarRespuestas(usuarioId: Int, respuestas: List<RespuestaCasoEntity>) {
        borrarSincronizadas(usuarioId)
        insertarRespuestas(respuestas)   // las pendientes se conservan
    }
}