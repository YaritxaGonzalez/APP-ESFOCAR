package com.example.caso_semestral.data

import android.content.ContentResolver
import android.net.Uri
import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.carpetaDePrueba
import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.FotoPerfilApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

class FotoPerfilRepositoryTest {

    private val app = appDePrueba()
    private val dao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val api = mockk<FotoPerfilApi>()
    private val repo = FotoPerfilRepository(app, dao, api)

    private lateinit var actual: UsuarioEntity

    // cada prueba usa su propio id: el DataStore de pendientes se comparte entre pruebas
    private fun usuario(id: Int, foto: File? = null) {
        actual = UsuarioEntity(id = id, alias = "foto$id", passwordHash = "", salt = "", fotoRuta = foto?.absolutePath)
        coEvery { dao.buscarPorId(id) } answers { actual }
        every { dao.observarPorId(id) } answers { flowOf(actual) }
        coEvery { dao.actualizarFoto(id, any()) } answers { actual = actual.copy(fotoRuta = secondArg<String?>()) }
    }

    private fun archivoFoto(nombre: String) =
        File(carpetaDePrueba(), nombre).apply { writeBytes(byteArrayOf(1, 2, 3)) }

    // ---------- observar ----------
    @Test fun `observar entrega la ruta de la foto`() = runBlocking {
        val foto = archivoFoto("obs.jpg")
        usuario(901, foto)
        coEvery { api.descargar("foto901") } throws IOException()
        assertEquals(listOf<String?>(foto.absolutePath), repo.observar(901).toList())
    }
    @Test fun `observar guarda la foto que manda el servidor`() = runBlocking {
        usuario(902)
        coEvery { api.descargar("foto902") } returns Response.success(byteArrayOf(9, 8).toResponseBody())
        repo.observar(902).toList()
        assertNotNull(actual.fotoRuta)
        assertArrayEquals(byteArrayOf(9, 8), File(actual.fotoRuta!!).readBytes())
    }
    @Test fun `observar no reescribe una foto identica`() = runBlocking {
        usuario(903, archivoFoto("igual.jpg"))
        coEvery { api.descargar("foto903") } returns Response.success(byteArrayOf(1, 2, 3).toResponseBody())
        repo.observar(903).toList()
        coVerify(exactly = 0) { dao.actualizarFoto(any(), any()) }
    }
    @Test fun `observar borra la foto si el servidor responde 204`() = runBlocking {
        val foto = archivoFoto("quitada.jpg")
        usuario(904, foto)
        coEvery { api.descargar("foto904") } returns Response.success<ResponseBody>(204, null as ResponseBody?)
        repo.observar(904).toList()
        assertNull(actual.fotoRuta)
        assertFalse(foto.exists())
    }
    @Test fun `observar sube la foto local si el servidor responde 404`() = runBlocking {
        usuario(905, archivoFoto("antigua.jpg"))
        coEvery { api.descargar("foto905") } returns Response.error(404, cuerpoError())
        coEvery { api.subir("foto905", any()) } returns Response.success(Unit)
        repo.observar(905).toList()
        coVerify { api.subir("foto905", any()) }
    }

    // ---------- quitar ----------
    @Test fun `quitar borra la foto del telefono y del servidor`() = runBlocking {
        val foto = archivoFoto("borrar.jpg")
        usuario(906, foto)
        coEvery { api.quitar("foto906") } returns Response.success(Unit)
        repo.quitar(906)
        assertNull(actual.fotoRuta)
        assertFalse(foto.exists())
        coVerify { api.quitar("foto906") }
    }
    @Test fun `quitar sin conexion se reintenta despues`() = runBlocking {
        usuario(907, archivoFoto("pendiente.jpg"))
        coEvery { api.quitar("foto907") } throws IOException()
        repo.quitar(907)
        repo.observar(907).toList()
        coVerify(exactly = 2) { api.quitar("foto907") }
        coVerify(exactly = 0) { api.descargar(any()) }
    }

    // ---------- guardar ----------
    @Test fun `guardar devuelve false si no se puede leer la imagen`() = runBlocking {
        usuario(908)
        val uri = mockk<Uri>()
        val resolver = mockk<ContentResolver>()
        every { app.contentResolver } returns resolver
        every { resolver.openInputStream(uri) } returns null
        assertFalse(repo.guardar(908, uri))
        coVerify(exactly = 0) { dao.actualizarFoto(any(), any()) }
    }
}
