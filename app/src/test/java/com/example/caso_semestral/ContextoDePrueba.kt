package com.example.caso_semestral

import android.app.Application
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Files

// Una sola carpeta temporal para toda la ejecución de los tests.
// Los DataStore (sesion, borradores) son singletons del proceso, así que todos
// los tests deben apuntar al mismo filesDir o se pisarían entre sí.
private val carpetaFiles: File by lazy {
    Files.createTempDirectory("esfocar_test").toFile().apply { deleteOnExit() }
}

internal fun carpetaDePrueba(): File = carpetaFiles

// Application falsa: su applicationContext es ella misma y su filesDir es la carpeta temporal
internal fun appDePrueba(): Application = mockk<Application>().also { app ->
    every { app.applicationContext } returns app
    every { app.filesDir } returns carpetaFiles
}
