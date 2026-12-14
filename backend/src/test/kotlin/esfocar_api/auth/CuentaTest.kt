package esfocar_api.auth

import esfocar_api.JdbcFalso
import esfocar_api.quizzes.ErrorApi
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when` as cuando
import org.springframework.boot.ApplicationArguments
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CuentaRepositoryTest {
    private val falso = JdbcFalso()
    private val repo = CuentaRepository(falso.jdbc)
    private fun ejecutar() = repo.run(mock(ApplicationArguments::class.java))

    // run
    @Test // N
    fun `run crea la tabla palabra_clave`() {
        ejecutar()
        assertTrue(falso.llamadas.single().sql.startsWith("CREATE TABLE IF NOT EXISTS palabra_clave"))
    }
    @Test // N
    fun `run referencia la tabla usuario`() {
        ejecutar()
        assertTrue(falso.llamadas.single().sql.contains("REFERENCES usuario(id)"))
    }
    @Test // N
    fun `run propaga el error de la base`() {
        falso.regla("CREATE TABLE") { throw IllegalStateException("sin BD") }
        assertFailsWith<IllegalStateException> { ejecutar() }
    }

    // hashPalabra
    @Test // N
    fun `hashPalabra devuelve el hash guardado`() {
        falso.consulta("FROM palabra_clave", mapOf("hash" to "h1"))
        assertEquals("h1", repo.hashPalabra(5L))
    }
    @Test // N
    fun `hashPalabra devuelve null sin registro`() {
        assertNull(repo.hashPalabra(5L))
    }
    @Test // N
    fun `hashPalabra consulta por el usuario`() {
        repo.hashPalabra(5L)
        assertEquals(listOf<Any?>(5L), falso.llamada("FROM palabra_clave").parametros)
    }

    // guardar
    @Test // N
    fun `guardar con todo null no modifica nada`() {
        repo.guardar(5L, null, null, null)
        assertTrue(falso.llamadas.isEmpty())
    }
    @Test // N
    fun `guardar actualiza alias y clave`() {
        repo.guardar(5L, "nuevo", "hp", null)
        assertEquals(listOf<Any?>("nuevo", 5L), falso.llamada("SET alias").parametros)
        assertEquals(listOf<Any?>("hp", 5L), falso.llamada("SET password_hash").parametros)
    }
    @Test // N
    fun `guardar inserta o actualiza la palabra clave`() {
        repo.guardar(5L, null, null, "hk")
        val llamada = falso.llamada("INSERT INTO palabra_clave")
        assertTrue(llamada.sql.contains("ON CONFLICT"))
        assertEquals(listOf<Any?>(5L, "hk"), llamada.parametros)
    }
}

class CuentaControllerTest {
    private val usuarios = mock(UsuarioRepository::class.java)
    private val cuentas = mock(CuentaRepository::class.java)
    private val encoder = mock(PasswordEncoder::class.java)
    private val controller = CuentaController(usuarios, cuentas, encoder)
    private val usuario = Usuario(1L, "prof", "h", "DOCENTE", null)

    private fun registrado() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(usuario)
        cuando(encoder.matches("actual123", "h")).thenReturn(true)
    }
    private fun conPalabra() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(usuario)
        cuando(cuentas.hashPalabra(1L)).thenReturn("hk")
        cuando(encoder.matches("perro", "hk")).thenReturn(true)
        cuando(encoder.encode("nueva1234")).thenReturn("hn")
    }
    private fun errorDe(b: () -> Unit) = assertFailsWith<ErrorApi>(block = b)
    private fun editar(alias: String? = null, clave: String? = null, palabra: String? = null) =
        controller.editar(EditarPerfil("prof", "actual123", alias, clave, palabra))
    private fun recuperar(palabra: String = "perro", clave: String = "nueva1234") =
        controller.recuperar(Recuperar(" prof ", palabra, clave))

    // editar
    @Test // N
    fun `editar cambia el alias`() {
        registrado()
        assertEquals(mapOf("alias" to "nuevo01"), editar(alias = " nuevo01 "))
        verify(cuentas).guardar(1L, "nuevo01", null, null)
    }
    @Test // N
    fun `editar ignora el mismo alias y los campos vacios`() {
        registrado()
        assertEquals(mapOf("alias" to "prof"), editar("prof", "", "  "))
        verify(cuentas).guardar(1L, null, null, null)
    }
    @Test // N
    fun `editar normaliza y cifra la palabra clave`() {
        registrado()
        cuando(encoder.encode("perro")).thenReturn("hk")
        editar(palabra = "  PERRO ")
        verify(cuentas).guardar(1L, null, null, "hk")
    }

    // recuperar
    @Test // N
    fun `recuperar cambia la clave con la palabra correcta`() {
        conPalabra()
        assertEquals(mapOf("ok" to true), recuperar(palabra = " PERRO "))
        verify(cuentas).guardar(1L, null, "hn", null)
    }
    @Test // N
    fun `recuperar sin palabra registrada responde 401`() {
        cuando(usuarios.buscarPorAlias("prof")).thenReturn(usuario)
        cuando(cuentas.hashPalabra(1L)).thenReturn(null)
        assertEquals(HttpStatus.UNAUTHORIZED, errorDe { recuperar() }.estado)
    }
    @Test // N
    fun `recuperar bloquea tras cinco fallos`() {
        conPalabra()
        repeat(5) { errorDe { recuperar(palabra = "gato") } }
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, errorDe { recuperar() }.estado)
    }

    // validarPassword
    @Test // N
    fun `validarPassword rechaza 7 caracteres`() {
        assertEquals(HttpStatus.BAD_REQUEST, errorDe { recuperar(clave = "1234567") }.estado)
        verifyNoInteractions(usuarios)
    }
    @Test // N
    fun `validarPassword rechaza 65 caracteres`() {
        registrado()
        assertEquals(HttpStatus.BAD_REQUEST, errorDe { editar(clave = "a".repeat(65)) }.estado)
    }
    @Test // N
    fun `validarPassword acepta 64 caracteres`() {
        registrado()
        val clave = "a".repeat(64)
        cuando(encoder.encode(clave)).thenReturn("h64")
        editar(clave = clave)
        verify(cuentas).guardar(1L, null, "h64", null)
    }

    // fallar
    @Test // N
    fun `fallar informa la clave actual incorrecta`() {
        val e = errorDe { editar() }
        assertEquals(HttpStatus.UNAUTHORIZED, e.estado)
        assertEquals("La contraseña actual no es correcta", e.message)
    }
    @Test // N
    fun `fallar informa conflicto si el alias ya existe`() {
        registrado()
        cuando(usuarios.buscarPorAlias("ocupado")).thenReturn(usuario.copy(id = 2L, alias = "ocupado"))
        assertEquals(HttpStatus.CONFLICT, errorDe { editar(alias = "ocupado") }.estado)
    }
    @Test // N
    fun `fallar traduce el duplicado al guardar`() {
        registrado()
        doThrow(DuplicateKeyException("dup")).`when`(cuentas).guardar(1L, "nuevo01", null, null)
        assertEquals("Ese alias ya está en uso", errorDe { editar(alias = "nuevo01") }.message)
    }
}