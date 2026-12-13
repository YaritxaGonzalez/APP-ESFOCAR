package esfocar_api.asignaturas

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when` as cuando
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AsignaturaControllerTest {

    private val repo = mock(AsignaturaRepository::class.java)
    private val controller = AsignaturaController(repo)

    @Test
    fun `listar devuelve el catalogo de asignaturas`() {
        val catalogo = listOf(Asignatura(1L, "Redes", "desc"), Asignatura(2L, null, null))
        cuando(repo.todas()).thenReturn(catalogo)

        assertEquals(catalogo, controller.listar())
    }

    @Test
    fun `listar devuelve lista vacia si no hay asignaturas`() {
        cuando(repo.todas()).thenReturn(emptyList())

        assertEquals(emptyList(), controller.listar())
    }

    @Test
    fun `listar propaga el error del repositorio`() {
        cuando(repo.todas()).thenThrow(IllegalStateException("sin conexion"))

        assertFailsWith<IllegalStateException> { controller.listar() }
    }
}