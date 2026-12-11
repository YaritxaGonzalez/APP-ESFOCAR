package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.remote.ArchivoDto
import com.example.caso_semestral.data.remote.EsfocarApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.RandomAccessFile

class MaterialDocenteRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private val api = mockk<EsfocarApi>()
    private val repo = MaterialDocenteRepository(api)
    private val dto = ArchivoDto(12L, 3L, "a.pdf", "application/pdf", 5L, "")

    // ---------- subir ----------
    @Test fun `subir rechaza archivos de mas de 10 MB sin llamar al servidor`() = runTest {
        val grande = tmp.newFile("grande.pdf")
        RandomAccessFile(grande, "rw").use { it.setLength(MaterialDocenteRepository.MAX_BYTES + 1) }

        val r = repo.subir("prof", 3, grande, "grande.pdf", "application/pdf")

        assertEquals(ResultadoQuiz.Fallo("supera los 10 MB que se pueden compartir"), r)
        coVerify(exactly = 0) { api.subirMaterial(any(), any(), any(), any()) }
    }

    @Test fun `subir envia el archivo y devuelve el material publicado`() = runTest {
        val archivo = tmp.newFile("a.pdf").apply { writeText("hola") }
        coEvery { api.subirMaterial("prof", 3L, "a.pdf", any()) } returns Response.success(dto)

        assertEquals(ResultadoQuiz.Exito(dto), repo.subir("prof", 3, archivo, "a.pdf", "application/pdf"))
    }

    // ---------- retirar ----------
    @Test fun `retirar devuelve Exito cuando el servidor acepta`() = runTest {
        coEvery { api.eliminarMaterial("prof", 3L, "a.pdf") } returns Response.success(Unit)

        assertEquals(ResultadoQuiz.Exito(Unit), repo.retirar("prof", 3, "a.pdf"))
    }

    @Test fun `retirar devuelve mensaje por defecto si el servidor falla sin detalle`() = runTest {
        coEvery { api.eliminarMaterial("prof", 3L, "a.pdf") } returns Response.error(500, cuerpoError())

        assertEquals(ResultadoQuiz.Fallo("No se pudo eliminar del servidor"), repo.retirar("prof", 3, "a.pdf"))
    }
}