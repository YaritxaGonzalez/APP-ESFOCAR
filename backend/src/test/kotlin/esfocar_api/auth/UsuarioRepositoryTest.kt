package esfocar_api.auth

import esfocar_api.JdbcFalso
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as cuando
import org.springframework.jdbc.core.PreparedStatementCreator
import org.springframework.jdbc.support.KeyHolder
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.Types
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UsuarioRepositoryTest {

    private val falso = JdbcFalso()
    private val repo = UsuarioRepository(falso.jdbc)

    // ---------- buscarPorAlias ----------
    @Test
    fun `buscarPorAlias devuelve el usuario con su seccion`() {
        falso.consulta(
            "FROM usuario WHERE alias",
            mapOf("id" to 5L, "alias" to "cadete01", "password_hash" to "h", "rol" to "ESTUDIANTE", "seccion_id" to 10L)
        )

        val u = repo.buscarPorAlias("cadete01")

        assertEquals(Usuario(5L, "cadete01", "h", "ESTUDIANTE", 10L), u)
        assertEquals(listOf<Any?>("cadete01"), falso.llamada("FROM usuario WHERE alias").parametros)
    }

    @Test
    fun `buscarPorAlias devuelve null si el alias no existe`() {
        assertNull(repo.buscarPorAlias("fantasma"))
    }

    @Test   // falla hasta corregir el wasNull() del mapper (ver arreglo arriba)
    fun `buscarPorAlias deja seccionId en null para un docente`() {
        falso.consulta(
            "FROM usuario WHERE alias",
            mapOf("id" to 2L, "alias" to "docente01", "password_hash" to "h", "rol" to "DOCENTE", "seccion_id" to null)
        )

        assertNull(repo.buscarPorAlias("docente01")?.seccionId)
    }

    // ---------- seccionIdPorCodigo ----------
    @Test
    fun `seccionIdPorCodigo devuelve el id de la seccion`() {
        falso.consulta("FROM seccion WHERE codigo", mapOf("id" to 10L))

        assertEquals(10L, repo.seccionIdPorCodigo("SEC-A-2026"))
        assertEquals(listOf<Any?>("SEC-A-2026"), falso.llamada("FROM seccion WHERE codigo").parametros)
    }

    @Test
    fun `seccionIdPorCodigo devuelve null si el codigo no existe`() {
        assertNull(repo.seccionIdPorCodigo("NO-EXISTE"))
    }

    // ---------- crear ----------
    @Test
    fun `crear devuelve el id generado por la base de datos`() {
        falso.regla("PSC") { args ->
            (args[1] as KeyHolder).keyList.add(hashMapOf<String, Any>("id" to 5L))
            1
        }

        assertEquals(5L, repo.crear("ana", "hash", "ESTUDIANTE", 10L))
    }

    @Test
    fun `crear arma el INSERT y guarda la seccion nula como NULL`() {
        val ps = mock(PreparedStatement::class.java)
        val con = mock(Connection::class.java)
        cuando(
            con.prepareStatement(
                "INSERT INTO usuario (alias, password_hash, rol, seccion_id) VALUES (?, ?, ?, ?)",
                arrayOf("id")
            )
        ).thenReturn(ps)
        falso.regla("PSC") { args ->
            (args[0] as PreparedStatementCreator).createPreparedStatement(con)
            (args[1] as KeyHolder).keyList.add(hashMapOf<String, Any>("id" to 6L))
            1
        }

        repo.crear("docente01", "hash", "DOCENTE", null)

        verify(ps).setString(1, "docente01")
        verify(ps).setString(2, "hash")
        verify(ps).setString(3, "DOCENTE")
        verify(ps).setNull(4, Types.NUMERIC)
    }

    // ---------- asignarDocenteASeccionA ----------
    @Test
    fun `asignarDocenteASeccionA envia el id del docente`() {
        repo.asignarDocenteASeccionA(7L)

        assertEquals(listOf<Any?>(7L), falso.llamada("INSERT INTO docente_seccion").parametros)
    }

    @Test
    fun `asignarDocenteASeccionA usa la seccion SEC-A-2026 y todas las asignaturas`() {
        repo.asignarDocenteASeccionA(7L)

        val sql = falso.llamada("INSERT INTO docente_seccion").sql
        assertTrue(sql.contains("SEC-A-2026"))
        assertTrue(sql.contains("CROSS JOIN asignatura"))
    }
}