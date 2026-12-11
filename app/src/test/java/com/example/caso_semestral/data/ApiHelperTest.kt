package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class ApiHelperTest {

    // ---------- llamarApi ----------
    @Test fun `llamarApi devuelve Exito con el cuerpo de la respuesta`() = runTest {
        val r = llamarApi { Response.success("hola") }
        assertEquals(ResultadoQuiz.Exito("hola"), r)
    }

    @Test fun `llamarApi devuelve Fallo de conexion ante un IOException`() = runTest {
        val r = llamarApi<String> { throw IOException("sin red") }
        assertEquals(ResultadoQuiz.Fallo(MSG_SIN_CONEXION), r)
    }

    // ---------- mensajeError ----------
    @Test fun `mensajeError lee el campo error del JSON`() {
        val resp = Response.error<String>(400, cuerpoError("""{"error":"Alias en uso"}"""))
        assertEquals("Alias en uso", mensajeError(resp))
    }

    @Test fun `mensajeError devuelve null si el cuerpo no es JSON`() {
        val resp = Response.error<String>(500, cuerpoError("texto plano"))
        assertNull(mensajeError(resp))
    }
}