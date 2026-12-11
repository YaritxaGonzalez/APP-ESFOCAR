package esfocar_api.quizzes

import esfocar_api.material.ManejadorArchivos
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.multipart.MaxUploadSizeExceededException
import kotlin.test.assertEquals

class ManejadorErroresTest {

    // ---------- ManejadorErrores.manejar ----------
    @Test
    fun `manejar convierte ErrorApi en su codigo HTTP y un cuerpo con error`() {
        val r = ManejadorErrores().manejar(ErrorApi(HttpStatus.NOT_FOUND, "Quiz no encontrado"))

        assertEquals(HttpStatus.NOT_FOUND, r.statusCode)
        assertEquals(mapOf("error" to "Quiz no encontrado"), r.body)
    }

    @Test
    fun `manejar respeta otros codigos como 403`() {
        val r = ManejadorErrores().manejar(ErrorApi(HttpStatus.FORBIDDEN, "Solo docentes"))

        assertEquals(HttpStatus.FORBIDDEN, r.statusCode)
        assertEquals("Solo docentes", r.body!!["error"])
    }

    // ---------- ManejadorArchivos.muyGrande ----------
    @Test
    fun `muyGrande responde 413`() {
        val r = ManejadorArchivos().muyGrande(MaxUploadSizeExceededException(10L * 1024 * 1024))
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, r.statusCode)
    }

    @Test
    fun `muyGrande informa el maximo de 10 MB`() {
        val r = ManejadorArchivos().muyGrande(MaxUploadSizeExceededException(10L * 1024 * 1024))
        assertEquals(mapOf("error" to "El archivo supera el máximo de 10 MB"), r.body)
    }
}