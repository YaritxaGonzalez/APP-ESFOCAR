package esfocar_api.quizzes

import esfocar_api.material.ManejadorArchivos
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.multipart.MaxUploadSizeExceededException
import kotlin.test.assertEquals

class ManejadorErroresTest {

    private fun muyGrande(limite: Long = 10L * 1024 * 1024) =
        ManejadorArchivos().muyGrande(MaxUploadSizeExceededException(limite))

    // manejar
    @Test // R
    fun `manejar convierte ErrorApi en su codigo HTTP y un cuerpo con error`() {
        val r = ManejadorErrores().manejar(ErrorApi(HttpStatus.NOT_FOUND, "Quiz no encontrado"))
        assertEquals(HttpStatus.NOT_FOUND, r.statusCode)
        assertEquals(mapOf("error" to "Quiz no encontrado"), r.body)
    }
    @Test // R
    fun `manejar respeta otros codigos como 403`() {
        val r = ManejadorErrores().manejar(ErrorApi(HttpStatus.FORBIDDEN, "Solo docentes"))
        assertEquals(HttpStatus.FORBIDDEN, r.statusCode)
        assertEquals("Solo docentes", r.body!!["error"])
    }
    @Test // N
    fun `manejar conserva las tildes del mensaje`() {
        val r = ManejadorErrores().manejar(ErrorApi(HttpStatus.BAD_REQUEST, "Sección no válida"))
        assertEquals(mapOf("error" to "Sección no válida"), r.body)
    }

    // muyGrande (paquete material, sus pruebas viven en este archivo)
    @Test // R
    fun `muyGrande responde 413`() {
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, muyGrande().statusCode)
    }
    @Test // R
    fun `muyGrande informa el maximo de 10 MB`() {
        assertEquals(mapOf("error" to "El archivo supera el máximo de 10 MB"), muyGrande().body)
    }
    @Test // N
    fun `muyGrande informa 10 MB aunque el limite de la excepcion sea otro`() {
        assertEquals(mapOf("error" to "El archivo supera el máximo de 10 MB"), muyGrande(1L).body)
    }
}