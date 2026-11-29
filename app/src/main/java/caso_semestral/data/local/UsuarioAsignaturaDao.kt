package com.example.caso_semestral.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class UsuarioAsignaturaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertar(items: List<UsuarioAsignaturaEntity>)

    @Query("SELECT asignaturaId FROM usuario_asignaturas WHERE usuarioId = :usuarioId ORDER BY asignaturaId")
    abstract suspend fun idsDe(usuarioId: Int): List<Int>

    @Query("DELETE FROM usuario_asignaturas WHERE usuarioId = :usuarioId")
    abstract suspend fun borrarDe(usuarioId: Int)

    // deja al usuario inscrito exactamente en estas asignaturas (borra las demás), todo junto
    @Transaction
    open suspend fun reemplazar(usuarioId: Int, items: List<UsuarioAsignaturaEntity>) {
        borrarDe(usuarioId)
        insertar(items)
    }
}