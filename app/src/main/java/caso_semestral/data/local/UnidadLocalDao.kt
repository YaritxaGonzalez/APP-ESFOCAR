package com.example.caso_semestral.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class UnidadLocalDao {

    @Query("SELECT * FROM unidades_locales WHERE asignaturaId = :asignaturaId ORDER BY orden, id")
    abstract suspend fun unidadesDe(asignaturaId: Long): List<UnidadLocalEntity>

    @Query(
        "SELECT * FROM contenido_unidad " +
                "WHERE unidadId IN (SELECT id FROM unidades_locales WHERE asignaturaId = :asignaturaId)"
    )
    abstract suspend fun contenidoDe(asignaturaId: Long): List<ContenidoUnidadEntity>

    @Query("SELECT * FROM material_locales WHERE asignaturaId = :asignaturaId ORDER BY nombre")
    abstract suspend fun materialDe(asignaturaId: Long): List<MaterialLocalEntity>

    // al borrar las unidades, su contenido se borra solo (ON DELETE CASCADE)
    @Query("DELETE FROM unidades_locales WHERE asignaturaId = :asignaturaId")
    abstract suspend fun borrarUnidadesDe(asignaturaId: Long)

    @Query("DELETE FROM material_locales WHERE asignaturaId = :asignaturaId")
    abstract suspend fun borrarMaterialDe(asignaturaId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertarUnidades(unidades: List<UnidadLocalEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertarContenido(contenido: List<ContenidoUnidadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertarMaterial(material: List<MaterialLocalEntity>)

    // lo que dice el servidor reemplaza lo guardado de esa asignatura, todo en una transacción
    @Transaction
    open suspend fun reemplazarAsignatura(
        asignaturaId: Long,
        unidades: List<UnidadLocalEntity>,
        contenido: List<ContenidoUnidadEntity>,
        material: List<MaterialLocalEntity>
    ) {
        borrarUnidadesDe(asignaturaId)
        borrarMaterialDe(asignaturaId)
        insertarUnidades(unidades)
        insertarContenido(contenido)
        insertarMaterial(material)
    }
}