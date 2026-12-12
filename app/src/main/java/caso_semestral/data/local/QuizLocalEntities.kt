package com.example.caso_semestral.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// Copia local de los quizzes para estudiar sin internet.
// Los id son los mismos del servidor, por eso no se autogeneran.

@Entity(
    tableName = "quizzes_locales",
    indices = [Index("asignaturaId")]
)
data class QuizLocalEntity(
    @PrimaryKey val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val descripcion: String?,
    val dificultad: String
)

@Entity(
    tableName = "preguntas_locales",
    foreignKeys = [
        ForeignKey(
            entity = QuizLocalEntity::class,
            parentColumns = ["id"],
            childColumns = ["quizId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("quizId")]
)
data class PreguntaLocalEntity(
    @PrimaryKey val id: Long,
    val quizId: Long,
    val enunciado: String,
    val explicacion: String?
)

@Entity(
    tableName = "opciones_locales",
    foreignKeys = [
        ForeignKey(
            entity = PreguntaLocalEntity::class,
            parentColumns = ["id"],
            childColumns = ["preguntaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("preguntaId")]
)
data class OpcionLocalEntity(
    @PrimaryKey val id: Long,
    val preguntaId: Long,
    val texto: String,
    val correcta: Boolean,
    val explicacion: String?
)

// Intento respondido en el teléfono. sincronizado = false mientras no llegue al servidor.
// No depende del quiz local: el historial se conserva aunque el quiz se vuelva a descargar.
@Entity(
    tableName = "intentos_locales",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id"],
            childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("usuarioId")]
)
data class IntentoLocalEntity(
    @PrimaryKey(autoGenerate = true) val idLocal: Long = 0,
    val usuarioId: Int,
    val quizId: Long,
    val total: Int,
    val aciertos: Int,
    val respuestasJson: String,   // lo que eligió el alumno, para enviarlo después
    val fecha: Long = System.currentTimeMillis(),
    val sincronizado: Boolean = false
)

// ---------- Relaciones: un quiz con sus preguntas y alternativas ----------
data class PreguntaConOpciones(
    @Embedded val pregunta: PreguntaLocalEntity,
    @Relation(parentColumn = "id", entityColumn = "preguntaId")
    val opciones: List<OpcionLocalEntity>
)

data class QuizCompleto(
    @Embedded val quiz: QuizLocalEntity,
    @Relation(entity = PreguntaLocalEntity::class, parentColumn = "id", entityColumn = "quizId")
    val preguntas: List<PreguntaConOpciones>
)