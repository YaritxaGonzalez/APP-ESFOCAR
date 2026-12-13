package com.example.caso_semestral.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// v1 -> v2: rol del usuario, asignaturas por usuario y asignatura en documentos
private val MIGRACION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE usuarios ADD COLUMN rol TEXT NOT NULL DEFAULT 'ESTUDIANTE'")
        db.execSQL("ALTER TABLE documentos ADD COLUMN asignaturaId INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `usuario_asignaturas` (" +
                    "`usuarioId` INTEGER NOT NULL, `asignaturaId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`usuarioId`, `asignaturaId`), " +
                    "FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
    }
}

// v2 -> v3: foto de perfil
private val MIGRACION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE usuarios ADD COLUMN fotoRuta TEXT")
    }
}

// v3 -> v4: quizzes sin internet
private val MIGRACION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quizzes_locales` (" +
                    "`id` INTEGER NOT NULL, `asignaturaId` INTEGER NOT NULL, `titulo` TEXT NOT NULL, " +
                    "`descripcion` TEXT, `dificultad` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_quizzes_locales_asignaturaId` ON `quizzes_locales` (`asignaturaId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `preguntas_locales` (" +
                    "`id` INTEGER NOT NULL, `quizId` INTEGER NOT NULL, `enunciado` TEXT NOT NULL, " +
                    "`explicacion` TEXT, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`quizId`) REFERENCES `quizzes_locales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_preguntas_locales_quizId` ON `preguntas_locales` (`quizId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `opciones_locales` (" +
                    "`id` INTEGER NOT NULL, `preguntaId` INTEGER NOT NULL, `texto` TEXT NOT NULL, " +
                    "`correcta` INTEGER NOT NULL, `explicacion` TEXT, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`preguntaId`) REFERENCES `preguntas_locales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_opciones_locales_preguntaId` ON `opciones_locales` (`preguntaId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `intentos_locales` (" +
                    "`idLocal` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `usuarioId` INTEGER NOT NULL, " +
                    "`quizId` INTEGER NOT NULL, `total` INTEGER NOT NULL, `aciertos` INTEGER NOT NULL, " +
                    "`respuestasJson` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `sincronizado` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_intentos_locales_usuarioId` ON `intentos_locales` (`usuarioId`)")
    }
}

// v4 -> v5: casos simulados sin internet
private val MIGRACION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `casos_locales` (" +
                    "`id` INTEGER NOT NULL, `asignaturaId` INTEGER NOT NULL, `titulo` TEXT NOT NULL, " +
                    "`situacion` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_casos_locales_asignaturaId` ON `casos_locales` (`asignaturaId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `alternativas_locales` (" +
                    "`id` INTEGER NOT NULL, `casoId` INTEGER NOT NULL, `texto` TEXT NOT NULL, " +
                    "`correcta` INTEGER NOT NULL, `retroalimentacion` TEXT NOT NULL, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`casoId`) REFERENCES `casos_locales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_alternativas_locales_casoId` ON `alternativas_locales` (`casoId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `respuestas_caso` (" +
                    "`usuarioId` INTEGER NOT NULL, `casoId` INTEGER NOT NULL, `alternativaId` INTEGER NOT NULL, " +
                    "`correcta` INTEGER NOT NULL, `sincronizada` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`usuarioId`, `casoId`), " +
                    "FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
    }
}

// v5 -> v6: unidades (con su contenido y los datos del material) sin internet
private val MIGRACION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `unidades_locales` (" +
                    "`id` INTEGER NOT NULL, `asignaturaId` INTEGER NOT NULL, `orden` INTEGER NOT NULL, " +
                    "`titulo` TEXT NOT NULL, `descripcion` TEXT, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_unidades_locales_asignaturaId` ON `unidades_locales` (`asignaturaId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `contenido_unidad` (" +
                    "`unidadId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `contenidoId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`unidadId`, `tipo`, `contenidoId`), " +
                    "FOREIGN KEY(`unidadId`) REFERENCES `unidades_locales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_contenido_unidad_unidadId` ON `contenido_unidad` (`unidadId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `material_locales` (" +
                    "`id` INTEGER NOT NULL, `asignaturaId` INTEGER NOT NULL, `nombre` TEXT NOT NULL, " +
                    "`mime` TEXT NOT NULL, `tamano` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_material_locales_asignaturaId` ON `material_locales` (`asignaturaId`)")
    }
}

@Database(
    entities = [
        UsuarioEntity::class, DocumentoEntity::class, UsuarioAsignaturaEntity::class,
        QuizLocalEntity::class, PreguntaLocalEntity::class, OpcionLocalEntity::class,
        IntentoLocalEntity::class,
        CasoLocalEntity::class, AlternativaLocalEntity::class, RespuestaCasoEntity::class,
        UnidadLocalEntity::class, ContenidoUnidadEntity::class, MaterialLocalEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun usuarioDao(): UsuarioDao
    abstract fun documentoDao(): DocumentoDao
    abstract fun usuarioAsignaturaDao(): UsuarioAsignaturaDao
    abstract fun quizLocalDao(): QuizLocalDao
    abstract fun casoLocalDao(): CasoLocalDao
    abstract fun unidadLocalDao(): UnidadLocalDao

    companion object {
        @Volatile private var instancia: AppDatabase? = null

        fun obtener(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "esfocar.db"
                ).addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6)
                    .build().also { instancia = it }
            }
    }
}