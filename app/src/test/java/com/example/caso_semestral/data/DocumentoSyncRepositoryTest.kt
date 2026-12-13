package com.example.caso_semestral.data

import android.content.Context
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.DocumentoPersonalApi
import com.example.caso_semestral.data.remote.DocumentoPersonalDto
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.File
import java.io.IOException

class DocumentoSyncRepositoryTest {

    @get:Rule val carpeta = TemporaryFolder()

    private val context = mockk<Context>()
    private val documentoDao = mockk<DocumentoDao>()
    private val usuarioDao = mockk<UsuarioDao>()
    private val api = mockk<DocumentoPersonalApi>()

    @Before fun setUp() {
        every { context.applicationContext } returns context
        every { context.filesDir } returns carpeta.root
        coEvery { usuarioDao.buscarPorId(3) } returns
                UsuarioEntity(id = 3, alias = "ana", passwordHash = "", salt = "")
        coEvery { documentoDao.insertar(any()) } returns 1L
        coEvery { documentoDao.eliminar(any()) } just Runs
    }

    private fun repo() = DocumentoSyncRepository(context, documentoDao, usuarioDao, api)

    private fun documento(nombre: String, archivo: File) =
        DocumentoEntity(1, 3, nombre, archivo.absolutePath, "application/pdf", archivo.length())

    @Test fun `un docente no sincroniza documentos personales`() = runTest {
        coEvery { usuarioDao.buscarPorId(3) } returns
                UsuarioEntity(id = 3, alias = "Docente_Ana", passwordHash = "", salt = "", rol = "DOCENTE")

        repo().sincronizar(3)

        coVerify(exactly = 0) { api.listar(any()) }
    }

    @Test fun `sin conexion no se toca nada`() = runTest {
        coEvery { api.listar("ana") } throws IOException()

        repo().sincronizar(3)

        coVerify(exactly = 0) { documentoDao.eliminar(any()) }
    }

    @Test fun `descarga lo que solo esta en el servidor`() = runTest {
        coEvery { api.listar("ana") } returns
                Response.success(listOf(DocumentoPersonalDto(5L, "guia.pdf", "application/pdf", 9L)))
        coEvery { documentoDao.listar(3) } returns flowOf(emptyList())
        coEvery { api.descargar(5L, "ana") } returns Response.success("contenido".toResponseBody())

        repo().sincronizar(3)

        coVerify { documentoDao.insertar(match { it.nombre == "p5_guia.pdf" }) }
    }

    @Test fun `sube lo que solo esta en el telefono`() = runTest {
        val archivo = carpeta.newFile("apunte.pdf").apply { writeText("abc") }
        coEvery { api.listar("ana") } returns Response.success(emptyList())
        coEvery { documentoDao.listar(3) } returns flowOf(listOf(documento("123_apunte.pdf", archivo)))
        coEvery { api.subir("ana", "123_apunte.pdf", any()) } returns
                Response.success(DocumentoPersonalDto(9L, "123_apunte.pdf", "application/pdf", 3L))

        repo().sincronizar(3)

        coVerify { documentoDao.insertar(match { it.nombre == "p9_123_apunte.pdf" }) }
    }

    @Test fun `elimina lo que se borro en otro dispositivo`() = runTest {
        val archivo = carpeta.newFile("p7_viejo.pdf")
        coEvery { api.listar("ana") } returns Response.success(emptyList())
        coEvery { documentoDao.listar(3) } returns flowOf(listOf(documento("p7_viejo.pdf", archivo)))

        repo().sincronizar(3)

        assertFalse(archivo.exists())
    }
}