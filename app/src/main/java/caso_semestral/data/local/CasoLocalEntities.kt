package com.example.caso_semestral.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "casos_locales", indices = [Index("asignaturaId")])
data class CasoLocalEntity(
    @PrimaryKey val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val situacion: String
)

@Entity(
    tableName = "alternativas_locales",
    foreignKeys = [
        ForeignKey(
            entity = CasoLocalEntity::class,
            parentColumns = ["id"],
            childColumns = ["casoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("casoId")]
)
data class AlternativaLocalEntity(
    @PrimaryKey val id: Long,
    val casoId: Long,
    val texto: String,
    val correcta: Boolean,
    val retroalimentacion: String
)

// última respuesta de cada usuario a cada caso
@Entity(
    tableName = "respuestas_caso",
    primaryKeys = ["usuarioId", "casoId"],
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id"],
            childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class RespuestaCasoEntity(
    val usuarioId: Int,
    val casoId: Long,
    val alternativaId: Long,
    val correcta: Boolean,
    val sincronizada: Boolean = false
)

data class CasoConAlternativas(
    @Embedded val caso: CasoLocalEntity,
    @Relation(parentColumn = "id", entityColumn = "casoId")
    val alternativas: List<AlternativaLocalEntity>
)