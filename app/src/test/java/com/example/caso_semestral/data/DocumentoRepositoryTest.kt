package com.example.caso_semestral.data

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import com.example.caso_semestral.appDePrueba
import com.example.caso_semestral.carpetaDePrueba
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

class DocumentoRepositoryTest {

    private val dao = mockk<DocumentoDao>()
    private val resolver = mockk<ContentResolver>()
    private val uri = mockk<Uri>()
    private val repo = DocumentoRepository(
        appDePrueba().also { every { it.contentResolver } returns resolver },
        dao
    )
    private val creados = mutableListOf<File>()   // archivos que hay que borrar al terminar

    @After fun limpiar() = creados.forEach { it.delete() }

    private fun doc(ruta: String = "/no/existe.pdf") = DocumentoEntity(
        id = 5, usuarioId = 1, nombre = "guia.pdf", rutaInterna = ruta,
        mime = "application/pdf", tamanoBytes = 10, fecha = 0
    )

    // simula el archivo que el usuario eligió en el selector de Android
    private fun elegirArchivo(nombre: String, mime: String, contenido: InputStream) {
        val cursor = mockk<Cursor>(relaxed = true)
        every { cursor.getColumnIndex(any()) } returns 0
        every { cursor.moveToFirst() } returns true
        every { cursor.getString(0) } returns nombre
        every { resolver.query(uri, null, null, null, null) } returns cursor
        every { resolver.openInputStream(uri) } returns contenido
        every { resolver.getType(uri) } returns mime
    }

    // flujo que entrega N bytes sin guardarlos en memoria (para probar el límite de 20 MB)
    private fun flujoDe(bytes: Long) = object : InputStream() {
        var restantes = bytes
        override fun read(): Int = if (restantes-- > 0) 0 else -1
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (restantes <= 0) return -1
            val n = minOf(len.toLong(), restantes).toInt()
            restantes -= n
            return n
        }
    }

    // ---------- listar ----------
    @Test fun `listar entrega los documentos del usuario`() = runTest {
        every { dao.listar(1) } returns flowOf(listOf(doc()))

        assertEquals(listOf(doc()), repo.listar(1).first())
    }

    @Test fun `listar entrega lista vacia si el usuario no tiene documentos`() = runTest {
        every { dao.listar(2) } returns flowOf(emptyList())

        assertEquals(emptyList<DocumentoEntity>(), repo.listar(2).first())
    }

    // ---------- obtener ----------
    @Test fun `obtener devuelve el documento del usuario`() = runTest {
        coEvery { dao.obtener(5, 1) } returns doc()

        assertEquals(doc(), repo.obtener(5, 1))
    }

    @Test fun `obtener devuelve null si el documento es de otro usuario`() = runTest {
        coEvery { dao.obtener(5, 2) } returns null

        assertNull(repo.obtener(5, 2))
    }

    // ---------- cargar ----------
    @Test fun `cargar copia el archivo, limpia el nombre y guarda los metadatos`() = runTest {
        elegirArchivo("apuntes clase!.pdf", "application/pdf", ByteArrayInputStream("hola".toByteArray()))
        coEvery { dao.insertar(any()) } returns 4L

        val cargado = repo.cargar(usuarioId = 1, uri = uri, asignaturaId = 3)!!
        creados += File(cargado.rutaInterna)

        assertEquals(4, cargado.id)                          // el id lo asigna Room
        assertEquals("apuntes clase_.pdf", cargado.nombre)   // "!" no es un caracter seguro
        assertEquals("application/pdf", cargado.mime)
        assertEquals(4L, cargado.tamanoBytes)
        assertEquals(3, cargado.asignaturaId)
        assertTrue(File(cargado.rutaInterna).exists())
    }

    @Test fun `cargar devuelve null y no registra nada si supera los 20 MB`() = runTest {
        elegirArchivo("grande.pdf", "application/pdf", flujoDe(DocumentoRepository.MAX_BYTES + 1))

        val cargado = repo.cargar(usuarioId = 1, uri = uri)

        assertNull(cargado)
        coVerify(exactly = 0) { dao.insertar(any()) }
    }

    // ---------- eliminar ----------
    @Test fun `eliminar borra el archivo fisico y el registro`() = runTest {
        val archivo = File(carpetaDePrueba(), "para_borrar.pdf").apply { writeText("x") }
        creados += archivo
        coEvery { dao.eliminar(any()) } just Runs

        repo.eliminar(doc(archivo.absolutePath))

        assertFalse(archivo.exists())
        coVerify { dao.eliminar(doc(archivo.absolutePath)) }
    }

    @Test fun `eliminar igual quita el registro si el archivo ya no existe`() = runTest {
        coEvery { dao.eliminar(any()) } just Runs

        repo.eliminar(doc("/ruta/que/no/existe.pdf"))

        coVerify { dao.eliminar(doc("/ruta/que/no/existe.pdf")) }
    }
}
