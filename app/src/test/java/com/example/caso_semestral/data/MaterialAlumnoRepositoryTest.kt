package com.example.caso_semestral.data

import android.content.Context
import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import com.example.caso_semestral.data.remote.ArchivoDto
import com.example.caso_semestral.data.remote.EsfocarApi
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.File
import java.io.IOException

class MaterialAlumnoRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private val dao = mockk<DocumentoDao>()
    private val api = mockk<EsfocarApi>()
    private val ctx = mockk<Context>()
    private lateinit var repo: MaterialAlumnoRepository

    private fun archivo(id: Long = 12L) = ArchivoDto(id, 3L, "apunte.pdf", "application/pdf", 9L, "")

    private fun doc(id: Int, nombre: String, ruta: String, asignaturaId: Int = 0) =
        DocumentoEntity(
            id = id, usuarioId = 5, nombre = nombre, rutaInterna = ruta, mime = "application/pdf",
            tamanoBytes = 1, asignaturaId = asignaturaId
        )

    @Before fun setUp() {
        every { ctx.applicationContext } returns ctx
        every { ctx.filesDir } returns tmp.root
        repo = MaterialAlumnoRepository(ctx, dao, api)
    }

    // ---------- listar ----------
    @Test fun `listar junta el material de las asignaturas sin repetir consultas`() = runTest {
        coEvery { api.materialDeAsignatura(1L, "ana") } returns Response.success(listOf(archivo(1)))
        coEvery { api.materialDeAsignatura(2L, "ana") } returns Response.success(listOf(archivo(2)))

        val r = repo.listar("ana", listOf(1, 2, 1))

        assertEquals(ResultadoQuiz.Exito(listOf(archivo(1), archivo(2))), r)
        coVerify(exactly = 1) { api.materialDeAsignatura(1L, "ana") }
    }

    @Test fun `listar devuelve Fallo si una asignatura falla`() = runTest {
        coEvery { api.materialDeAsignatura(1L, "ana") } returns
                Response.error(500, cuerpoError("""{"error":"Servidor caído"}"""))

        assertEquals(ResultadoQuiz.Fallo("Servidor caído"), repo.listar("ana", listOf(1)))
    }

    // ---------- descargados ----------
    @Test fun `descargados relaciona el id del servidor con el documento local`() = runTest {
        val existente = tmp.newFile("m12_apunte.pdf")
        every { dao.listar(5) } returns flowOf(listOf(doc(4, "m12_apunte.pdf", existente.absolutePath)))

        assertEquals(mapOf(12L to 4), repo.descargados(5))
    }

    @Test fun `descargados ignora archivos borrados y documentos propios del usuario`() = runTest {
        val existente = tmp.newFile("foto.png")
        every { dao.listar(5) } returns flowOf(
            listOf(
                doc(5, "m13_borrado.pdf", File(tmp.root, "no-existe").absolutePath),
                doc(6, "foto.png", existente.absolutePath)
            )
        )

        assertTrue(repo.descargados(5).isEmpty())
    }

    // ---------- descargar ----------
    @Test fun `descargar guarda el archivo en el telefono y devuelve el id local`() = runTest {
        coEvery { api.descargarMaterial(12L, "ana") } returns Response.success("contenido".toResponseBody(null))
        coEvery { dao.insertar(any()) } returns 9L

        val r = repo.descargar(5, "ana", archivo())

        val destino = File(tmp.root, "documentos/5/m12_apunte.pdf")
        assertEquals(ResultadoQuiz.Exito(9), r)
        assertTrue(destino.exists())
        assertEquals("contenido", destino.readText())
        coVerify { dao.insertar(match { it.nombre == "m12_apunte.pdf" && it.asignaturaId == 3 }) }
    }

    @Test fun `descargar devuelve Fallo y no registra nada si el servidor responde 404`() = runTest {
        coEvery { api.descargarMaterial(12L, "ana") } returns
                Response.error(404, cuerpoError("""{"error":"Material no encontrado"}"""))

        val r = repo.descargar(5, "ana", archivo())

        assertEquals(ResultadoQuiz.Fallo("Material no encontrado"), r)
        coVerify(exactly = 0) { dao.insertar(any()) }
    }

    // ---------- sincronizarPropio (docente) ----------
    @Test fun `sincronizarPropio baja lo que esta en el servidor y falta en el telefono`() = runTest {
        coEvery { api.miMaterial("ana") } returns Response.success(listOf(archivo(21)))
        every { dao.listar(5) } returns flowOf(emptyList())
        coEvery { api.descargarMaterial(21L, "ana") } returns Response.success("contenido".toResponseBody(null))
        coEvery { dao.insertar(any()) } returns 9L

        val r = repo.sincronizarPropio(5, "ana")

        assertEquals(ResultadoQuiz.Exito(1), r)
        assertTrue(File(tmp.root, "documentos/5/m21_apunte.pdf").exists())
    }

    @Test fun `sincronizarPropio no vuelve a bajar lo que el docente subio desde este telefono`() = runTest {
        val propio = tmp.newFile("abc_apunte.pdf")
        coEvery { api.miMaterial("ana") } returns Response.success(listOf(archivo(21)))
        every { dao.listar(5) } returns flowOf(listOf(doc(4, "abc_apunte.pdf", propio.absolutePath, asignaturaId = 3)))

        val r = repo.sincronizarPropio(5, "ana")

        assertEquals(ResultadoQuiz.Exito(0), r)
        coVerify(exactly = 0) { api.descargarMaterial(any(), any()) }
    }

    @Test fun `sincronizarPropio quita lo que vino del servidor y ya no existe alli`() = runTest {
        val viejo = tmp.newFile("m30_viejo.pdf")
        val soloLocal = tmp.newFile("xyz_pendiente.pdf")
        coEvery { api.miMaterial("ana") } returns Response.success(emptyList())
        every { dao.listar(5) } returns flowOf(
            listOf(
                doc(7, "m30_viejo.pdf", viejo.absolutePath, asignaturaId = 3),
                doc(8, "xyz_pendiente.pdf", soloLocal.absolutePath, asignaturaId = 3)
            )
        )
        coEvery { dao.eliminar(any()) } just Runs

        val r = repo.sincronizarPropio(5, "ana")

        assertEquals(ResultadoQuiz.Exito(0), r)
        assertFalse(viejo.exists())
        assertTrue(soloLocal.exists())
        coVerify(exactly = 1) { dao.eliminar(match { it.id == 7 }) }
    }

    @Test fun `sincronizarPropio vuelve a bajar un archivo del servidor cuyo archivo local se perdio`() = runTest {
        coEvery { api.miMaterial("ana") } returns Response.success(listOf(archivo(21)))
        every { dao.listar(5) } returns flowOf(
            listOf(doc(7, "m21_apunte.pdf", File(tmp.root, "no-existe").absolutePath, asignaturaId = 3))
        )
        coEvery { dao.eliminar(any()) } just Runs
        coEvery { api.descargarMaterial(21L, "ana") } returns Response.success("contenido".toResponseBody(null))
        coEvery { dao.insertar(any()) } returns 9L

        val r = repo.sincronizarPropio(5, "ana")

        assertEquals(ResultadoQuiz.Exito(1), r)
        coVerify { dao.eliminar(match { it.id == 7 }) }
    }

    @Test fun `sincronizarPropio no cambia nada si no hay conexion`() = runTest {
        coEvery { api.miMaterial("ana") } throws IOException()

        val r = repo.sincronizarPropio(5, "ana")

        assertTrue(r is ResultadoQuiz.Fallo)
        coVerify(exactly = 0) { dao.eliminar(any()) }
        coVerify(exactly = 0) { dao.insertar(any()) }
    }
}