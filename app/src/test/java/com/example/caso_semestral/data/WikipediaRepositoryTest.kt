package com.example.caso_semestral.data

import com.example.caso_semestral.cuerpoError
import com.example.caso_semestral.data.remote.ResumenWikipedia
import com.example.caso_semestral.data.remote.WikipediaApi
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

class WikipediaRepositoryTest {

    private val api = mockk<WikipediaApi>()
    private val repo = WikipediaRepository(api)

    // ---------- buscar ----------
    @Test fun `buscar devuelve Exito con titulo descripcion y resumen`() = runTest {
        coEvery { api.resumen("Gravedad") } returns
                Response.success(ResumenWikipedia("Gravedad", "Fuerza natural", "La gravedad es..."))

        val r = repo.buscar("  Gravedad ")

        assertEquals(ResultadoTema.Exito("Gravedad", "Fuerza natural", "La gravedad es..."), r)
    }

    @Test fun `buscar devuelve NoEncontrado ante un 404`() = runTest {
        coEvery { api.resumen("zzzz") } returns Response.error(404, cuerpoError())

        assertEquals(ResultadoTema.NoEncontrado, repo.buscar("zzzz"))
    }
}