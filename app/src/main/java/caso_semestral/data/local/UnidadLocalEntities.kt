package com.example.caso_semestral.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "unidades_locales", indices = [Index("asignaturaId")])
data class UnidadLocalEntity(
    @PrimaryKey val id: Long,
    val asignaturaId: Long,
    val orden: Int,
    val titulo: String,
    val descripcion: String?
)

// Tipos de contenido de una unidad (los mismos que usa el servidor)
object TipoContenido {
    const val QUIZ = "QUIZ"
    const val CASO = "CASO"
    const val MATERIAL = "MATERIAL"
}

// Qué contiene cada unidad: el id de un quiz, de un caso o de un archivo
@Entity(
    tableName = "contenido_unidad",
    primaryKeys = ["unidadId", "tipo", "contenidoId"],
    foreignKeys = [
        ForeignKey(
            entity = UnidadLocalEntity::class,
            parentColumns = ["id"],
            childColumns = ["unidadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("unidadId")]
)
data class ContenidoUnidadEntity(
    val unidadId: Long,
    val tipo: String,
    val contenidoId: Long
)

// Datos de los archivos de cada asignatura, para verlos en la unidad aunque no haya internet
// (el archivo en sí se descarga aparte, al abrirlo)
@Entity(tableName = "material_locales", indices = [Index("asignaturaId")])
data class MaterialLocalEntity(
    @PrimaryKey val id: Long,
    val asignaturaId: Long,
    val nombre: String,
    val mime: String,
    val tamano: Long
)