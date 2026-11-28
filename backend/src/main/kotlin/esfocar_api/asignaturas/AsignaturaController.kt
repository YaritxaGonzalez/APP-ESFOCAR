package esfocar_api.asignaturas

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/asignaturas")
class AsignaturaController(private val repo: AsignaturaRepository) {

    // catálogo público de asignaturas (lo usa la app al registrarse)
    @GetMapping
    fun listar(): List<Asignatura> = repo.todas()
}