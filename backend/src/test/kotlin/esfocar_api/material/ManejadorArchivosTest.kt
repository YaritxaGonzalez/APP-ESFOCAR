package esfocar_api.material

import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.multipart.MaxUploadSizeExceededException
import kotlin.test.assertEquals

// Todas NUEVAS
class ManejadorArchivosTest {
    private fun responder(maximo: Long = 10L) =
        ManejadorArchivos().muyGrande(MaxUploadSizeExceededException(maximo))

    // ===== muyGrande =====
    @Test fun `muyGrande responde 413`() =
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, responder().statusCode)

    @Test fun `muyGrande informa el maximo de 10 MB`() =
        assertEquals(mapOf("error" to "El archivo supera el máximo de 10 MB"), responder().body)

    @Test fun `muyGrande mantiene el mensaje con cualquier limite`() =
        assertEquals(responder(1L).body, responder(-1L).body)
}
