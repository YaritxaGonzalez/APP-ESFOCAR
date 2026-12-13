package com.example.caso_semestral.data

import android.content.Context
import android.content.SharedPreferences
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.model.Rol
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuentaSinConexionTest {

    private val context = mockk<Context>()
    private val dao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val cuenta = CuentaSinConexion(context, dao, mockk<EsfocarApi>())

    private val salt = Seguridad.nuevoSalt()
    private val usuario = UsuarioEntity(
        id = 4, alias = "cadete01",
        passwordHash = Seguridad.hash("clave1234", salt), salt = salt
    )

    private fun existe(u: UsuarioEntity? = usuario) {
        coEvery { dao.buscarPorAlias("cadete01") } returns u
    }

    private fun preferencias(contenido: Map<String, String>): SharedPreferences {
        val prefs = mockk<SharedPreferences>()
        every { prefs.all } returns contenido
        every { context.getSharedPreferences("registros_pendientes", Context.MODE_PRIVATE) } returns prefs
        return prefs
    }

    // ---------- ingresar ----------
    @Test fun `ingresar acepta la clave correcta`() = runTest {
        existe()
        assertEquals(ResultadoLogin.Exito(4), cuenta.ingresar("cadete01", "clave1234"))
    }
    @Test fun `ingresar rechaza la clave incorrecta`() = runTest {
        existe()
        assertEquals(ResultadoLogin.CredencialesInvalidas, cuenta.ingresar("cadete01", "mala12345"))
    }
    @Test fun `ingresar sin hash guardado pide conexion`() = runTest {
        existe(usuario.copy(passwordHash = ""))
        assertEquals(ResultadoLogin.SinConexion, cuenta.ingresar("cadete01", "clave1234"))
    }

    // ---------- olvidarClave ----------
    @Test fun `olvidarClave borra la clave que coincide`() = runTest {
        existe()
        cuenta.olvidarClave("cadete01", "clave1234")
        coVerify { dao.actualizarClave(4, "", "") }
    }
    @Test fun `olvidarClave conserva una clave distinta`() = runTest {
        existe()
        cuenta.olvidarClave("cadete01", "otra12345")
        coVerify(exactly = 0) { dao.actualizarClave(any(), any(), any()) }
    }
    @Test fun `olvidarClave ignora un alias desconocido`() = runTest {
        existe(null)
        cuenta.olvidarClave("cadete01", "clave1234")
        coVerify(exactly = 0) { dao.actualizarClave(any(), any(), any()) }
    }

    // ---------- pendientes ----------
    @Test fun `pendientes devuelve lista vacia`() {
        preferencias(emptyMap())
        assertTrue(cuenta.pendientes().isEmpty())
    }
    @Test fun `pendientes devuelve los alias guardados`() {
        preferencias(mapOf("ana01" to "{}", "luis01" to "{}"))
        assertEquals(setOf("ana01", "luis01"), cuenta.pendientes().toSet())
    }
    @Test fun `pendientes lee las preferencias privadas`() {
        preferencias(emptyMap())
        cuenta.pendientes()
        verify { context.getSharedPreferences("registros_pendientes", Context.MODE_PRIVATE) }
    }

    // ---------- recordarClave ----------
    @Test fun `recordarClave guarda un hash verificable`() = runTest {
        val hash = slot<String>()
        val sal = slot<String>()
        cuenta.recordarClave(4, "clave1234")
        coVerify { dao.actualizarClave(4, capture(hash), capture(sal)) }
        assertTrue(Seguridad.coincide("clave1234", sal.captured, hash.captured))
    }
    @Test fun `recordarClave no guarda la clave en texto plano`() = runTest {
        val hash = slot<String>()
        cuenta.recordarClave(4, "clave1234")
        coVerify { dao.actualizarClave(4, capture(hash), any()) }
        assertNotEquals("clave1234", hash.captured)
    }
    @Test fun `recordarClave usa un salt nuevo cada vez`() = runTest {
        val sales = mutableListOf<String>()
        cuenta.recordarClave(4, "clave1234")
        cuenta.recordarClave(4, "clave1234")
        coVerify { dao.actualizarClave(4, any(), capture(sales)) }
        assertNotEquals(sales[0], sales[1])
    }

    // ---------- registrar y enviar ----------
    private fun registroGuardado(texto: String?, existePendiente: Boolean = texto != null): SharedPreferences.Editor {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.remove(any()) } returns editor
        val prefs = preferencias(emptyMap())
        every { prefs.contains("cadete01") } returns existePendiente
        every { prefs.getString("cadete01", null) } returns texto
        every { prefs.edit() } returns editor
        return editor
    }

    @Test fun `registrar rechaza un alias que ya tiene clave en el telefono`() = runTest {
        registroGuardado(null)
        existe()
        assertEquals(ResultadoRegistro.AliasEnUso,
            cuenta.registrar("cadete01", "clave1234", "SEC-A", Rol.ESTUDIANTE, listOf(1)))
    }
    @Test fun `registrar rechaza un alias con un registro pendiente`() = runTest {
        registroGuardado(null, existePendiente = true)
        existe(null)
        assertEquals(ResultadoRegistro.AliasEnUso,
            cuenta.registrar("cadete01", "clave1234", "SEC-A", Rol.ESTUDIANTE, listOf(1)))
    }
    @Test fun `enviar avisa cuando no hay registro pendiente`() = runTest {
        registroGuardado(null)
        assertEquals(EnvioRegistro.SinPendiente, cuenta.enviar("cadete01"))
    }
    // en la JVM no existe AndroidKeyStore, asi que la clave no se puede descifrar
    @Test fun `enviar descarta un registro cuya clave no se puede descifrar`() = runTest {
        val editor = registroGuardado(
            """{"alias":"cadete01","claveCifrada":"a:b","codigoSeccion":"SEC-A","rol":"ESTUDIANTE","asignaturas":[1]}"""
        )
        existe()
        assertEquals(EnvioRegistro.Rechazado("Vuelve a registrarte."), cuenta.enviar("cadete01"))
        verify { editor.remove("cadete01") }
        coVerify { dao.actualizarClave(4, "", "") }
    }
}
