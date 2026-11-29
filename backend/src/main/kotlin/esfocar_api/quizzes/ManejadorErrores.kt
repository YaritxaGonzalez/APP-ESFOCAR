package esfocar_api.quizzes

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class ManejadorErrores {

    @ExceptionHandler(ErrorApi::class)
    fun manejar(e: ErrorApi): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(e.estado).body(mapOf("error" to (e.message ?: "Error")))
}