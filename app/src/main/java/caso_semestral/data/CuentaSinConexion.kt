package com.example.caso_semestral.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.AsignaturasUsuarioRequest
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.LoginRequest
import com.example.caso_semestral.data.remote.RegistroRequest
import com.example.caso_semestral.model.Rol
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// registro hecho sin internet, a la espera de llegar al servidor
data class RegistroPendiente(
    val alias: String,
    val claveCifrada: String,
    val codigoSeccion: String,
    val rol: String,
    val asignaturas: List<Int>
)

sealed interface EnvioRegistro {
    data object SinPendiente : EnvioRegistro
    data object Enviado : EnvioRegistro
    data object SinConexion : EnvioRegistro
    data class Rechazado(val mensaje: String) : EnvioRegistro
}

class CuentaSinConexion(
    private val context: Context,
    private val usuarioDao: UsuarioDao,
    private val api: EsfocarApi = ClienteApi.api
) {
    private val prefs by lazy {
        context.getSharedPreferences("registros_pendientes", Context.MODE_PRIVATE)
    }

    // guarda el hash (no la contraseña) para poder entrar sin internet
    suspend fun recordarClave(usuarioId: Int, password: String) = withContext(Dispatchers.Default) {
        val salt = Seguridad.nuevoSalt()
        usuarioDao.actualizarClave(usuarioId, Seguridad.hash(password, salt), salt)
    }

    // el servidor rechazó esta contraseña: ya no debe servir sin internet
    suspend fun olvidarClave(alias: String, password: String) {
        val usuario = usuarioDao.buscarPorAlias(alias) ?: return
        if (coincide(usuario, password)) usuarioDao.actualizarClave(usuario.id, "", "")
    }

    suspend fun ingresar(alias: String, password: String): ResultadoLogin {
        val usuario = usuarioDao.buscarPorAlias(alias)
        // nunca entró con internet en este teléfono
        if (usuario == null || usuario.passwordHash.isEmpty()) return ResultadoLogin.SinConexion
        return if (coincide(usuario, password)) ResultadoLogin.Exito(usuario.id)
        else ResultadoLogin.CredencialesInvalidas
    }

    suspend fun registrar(
        alias: String,
        password: String,
        codigoSeccion: String,
        rol: Rol,
        asignaturaIds: List<Int>
    ): ResultadoRegistro {
        if (usuarioDao.buscarPorAlias(alias) != null && !tienePendiente(alias)) {
            // si la cuenta local quedó sin clave (un registro rechazado) se puede reutilizar
            val anterior = usuarioDao.buscarPorAlias(alias)
            if (anterior?.passwordHash?.isNotEmpty() == true) return ResultadoRegistro.AliasEnUso
        }
        if (tienePendiente(alias)) return ResultadoRegistro.AliasEnUso

        val existente = usuarioDao.buscarPorAlias(alias)
        val id = if (existente != null) {
            usuarioDao.actualizarRol(existente.id, rol.name)
            existente.id
        } else {
            usuarioDao.insertar(
                UsuarioEntity(alias = alias, passwordHash = "", salt = "", rol = rol.name)
            ).toInt()
        }
        recordarClave(id, password)

        val pendiente = RegistroPendiente(alias, cifrar(password), codigoSeccion, rol.name, asignaturaIds)
        prefs.edit().putString(alias, Gson().toJson(pendiente)).apply()
        return ResultadoRegistro.Exito(id)
    }

    fun pendientes(): List<String> = prefs.all.keys.toList()

    private fun tienePendiente(alias: String): Boolean = prefs.contains(alias)

    // intenta crear en el servidor la cuenta que se registró sin internet
    suspend fun enviar(alias: String): EnvioRegistro = candado.withLock {
        val texto = prefs.getString(alias, null) ?: return@withLock EnvioRegistro.SinPendiente
        val p = Gson().fromJson(texto, RegistroPendiente::class.java)
        val password = runCatching { descifrar(p.claveCifrada) }.getOrNull()
            ?: return@withLock rechazar(alias, "Vuelve a registrarte.")

        try {
            val r = api.registro(RegistroRequest(p.alias, password, p.codigoSeccion, p.rol))
            when {
                r.isSuccessful -> confirmar(p)
                r.code() == 409 -> {
                    // pudo haberse creado antes sin que llegara la respuesta
                    if (api.login(LoginRequest(p.alias, password)).isSuccessful) confirmar(p)
                    else rechazar(alias, "Ese alias ya está en uso.")
                }
                r.code() == 400 -> rechazar(alias, mensajeError(r) ?: "Revisa los datos ingresados.")
                else -> EnvioRegistro.SinConexion
            }
        } catch (e: IOException) {
            EnvioRegistro.SinConexion
        }
    }

    private suspend fun confirmar(p: RegistroPendiente): EnvioRegistro {
        // si esto falla, las asignaturas se suben en el próximo inicio de sesión
        runCatching {
            api.guardarAsignaturasUsuario(p.alias, AsignaturasUsuarioRequest(p.asignaturas.map { it.toLong() }))
        }
        prefs.edit().remove(p.alias).apply()
        return EnvioRegistro.Enviado
    }

    private suspend fun rechazar(alias: String, mensaje: String): EnvioRegistro {
        prefs.edit().remove(alias).apply()
        usuarioDao.buscarPorAlias(alias)?.let { usuarioDao.actualizarClave(it.id, "", "") }
        return EnvioRegistro.Rechazado(mensaje)
    }

    private suspend fun coincide(usuario: UsuarioEntity, password: String): Boolean =
        usuario.passwordHash.isNotEmpty() && withContext(Dispatchers.Default) {
            Seguridad.coincide(password, usuario.salt, usuario.passwordHash)
        }

    // ---------- cifrado con una llave que no sale del teléfono ----------

    private fun llave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(NOMBRE_LLAVE, null) as? SecretKey)?.let { return it }

        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(
            KeyGenParameterSpec.Builder(
                NOMBRE_LLAVE,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generador.generateKey()
    }

    private fun cifrar(texto: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, llave())
        val datos = cipher.doFinal(texto.toByteArray())
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(datos, Base64.NO_WRAP)
    }

    private fun descifrar(valor: String): String {
        val (iv, datos) = valor.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(datos))
    }

    private companion object {
        const val NOMBRE_LLAVE = "esfocar_registro"
        val candado = Mutex()
    }
}