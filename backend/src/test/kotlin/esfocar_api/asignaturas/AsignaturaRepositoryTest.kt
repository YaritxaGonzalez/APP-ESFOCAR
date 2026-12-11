package esfocar_api.asignaturas

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AsignaturaRepositoryTest {

    private val falso = JdbcFalso()
    private val repo = AsignaturaRepository(falso.jdbc)

    // ---------- todas ----------
    @Test
    fun `todas convierte las filas en asignaturas y admite campos nulos`() {
        falso.consulta(
            "FROM asignatura",
            mapOf("id" to 1L, "nombre" to "Redes", "descripcion" to "Capa 1 a 7"),
            mapOf("id" to 2L, "nombre" to null, "descripcion" to null)
        )

        assertEquals(
            listOf(Asignatura(1L, "Redes", "Capa 1 a 7"), Asignatura(2L, null, null)),
            repo.todas()
        )
    }

    @Test
    fun `todas devuelve lista vacia si no hay filas`() {
        assertEquals(emptyList(), repo.todas())
    }
}