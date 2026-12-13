package com.example.caso_semestral.data

import com.example.caso_semestral.data.local.UsuarioAsignaturaDao
import com.example.caso_semestral.data.local.UsuarioAsignaturaEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.local.UsuarioEntity
import com.example.caso_semestral.data.remote.AsignaturasUsuarioRequest
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.ErrorResponse
import com.example.caso_semestral.data.remote.EsfocarApi
import com.example.caso_semestral.data.remote.LoginRequest
import com.example.caso_semestral.data.remote.RegistroRequest
import com.example.caso_semestral.model.Asignatura
import com.example.caso_semestral.model.Rol
import com.google.gson.Gson
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

// Resultado del login
sealed interface ResultadoLogin {
    data class Exito(val usuarioId: Int) : ResultadoLogin
    data object CredencialesInvalidas : ResultadoLogin   // 401
    data object SinConexion : ResultadoLogin             // sin red y sin datos guardados para entrar
    data object RolNoSoportado : ResultadoLogin          // ej. ADMIN: la app no tiene pantalla para ese rol
    data object ErrorServidor : ResultadoLogin           // cualquier otra respuesta inesperada
    data class RegistroRechazado(val mensaje: String) : ResultadoLogin   // registro sin internet no aceptado
}

// Resultado del registro
sealed interface ResultadoRegistro {
    data class Exito(val usuarioId: Int) : ResultadoRegistro
    data object AliasEnUso : ResultadoRegistro                        // 409
    data class DatosInvalidos(val mensaje: String) : ResultadoRegistro // 400 (alias, clave o sección no válidos)
    data object SinConexion : ResultadoRegistro
    data object ErrorServidor : ResultadoRegistro
}

class AuthRepository(
    private val usuarioDao: UsuarioDao,
    private val asignaturaDao: UsuarioAsignaturaDao,
    private val api: EsfocarApi = ClienteApi.api,
    private val sinConexion: CuentaSinConexion? = null
) {

    // registro contra el backend; sin internet la cuenta nace en el teléfono y se envía después
    suspend fun registrar(
        alias: String,
        password: String,
        codigoSeccion: String,
        asignaturaIds: List<Int>,
        rol: Rol = Rol.ESTUDIANTE
    ): ResultadoRegistro {
        val ids = asignaturaIds.distinct()
        val respuesta = try {
            api.registro(RegistroRequest(alias.trim(), password, codigoSeccion.trim(), rol.name))
        } catch (e: IOException) {
            val local = sinConexion?.registrar(alias.trim(), password, codigoSeccion.trim(), rol, ids)
                ?: return ResultadoRegistro.SinConexion
            if (local is ResultadoRegistro.Exito) {
                asignaturaDao.insertar(ids.map { UsuarioAsignaturaEntity(local.usuarioId, it) })
            }
            return local
        }

        when (respuesta.code()) {
            409 -> return ResultadoRegistro.AliasEnUso
            400 -> return ResultadoRegistro.DatosInvalidos(
                mensajeDeError(respuesta) ?: "Revisa los datos ingresados"
            )
        }
        val usuario = respuesta.body()
        if (!respuesta.isSuccessful || usuario == null) return ResultadoRegistro.ErrorServidor

        val usuarioId = usuarioLocal(usuario.alias, usuario.rol)
        sinConexion?.recordarClave(usuarioId, password)
        asignaturaDao.insertar(ids.map { UsuarioAsignaturaEntity(usuarioId, it) })
        subirAsignaturas(usuario.alias, ids)   // si no hay red, se sincroniza en el próximo inicio de sesión
        return ResultadoRegistro.Exito(usuarioId)
    }

    // login contra el backend; sin internet se compara con el hash guardado
    suspend fun iniciarSesion(alias: String, password: String): ResultadoLogin {
        // si la cuenta se creó sin internet, primero hay que enviarla
        val envio = sinConexion?.enviar(alias.trim())
        if (envio is EnvioRegistro.Rechazado) return ResultadoLogin.RegistroRechazado(envio.mensaje)
        if (envio == EnvioRegistro.SinConexion) {
            return sinConexion?.ingresar(alias.trim(), password) ?: ResultadoLogin.SinConexion
        }

        val respuesta = try {
            api.login(LoginRequest(alias.trim(), password))
        } catch (e: IOException) {
            return sinConexion?.ingresar(alias.trim(), password) ?: ResultadoLogin.SinConexion
        }

        if (respuesta.code() == 401) {
            sinConexion?.olvidarClave(alias.trim(), password)
            return ResultadoLogin.CredencialesInvalidas
        }
        val usuario = respuesta.body()
        if (!respuesta.isSuccessful || usuario == null) return ResultadoLogin.ErrorServidor

        if (Rol.entries.none { it.name == usuario.rol }) return ResultadoLogin.RolNoSoportado

        val usuarioId = usuarioLocal(usuario.alias, usuario.rol)
        sinConexion?.recordarClave(usuarioId, password)
        sincronizarAsignaturas(usuario.alias, usuarioId)
        return ResultadoLogin.Exito(usuarioId)
    }

    // lee el {"error": "..."} que manda el backend
    private fun mensajeDeError(respuesta: Response<*>): String? =
        runCatching {
            Gson().fromJson(respuesta.errorBody()?.string(), ErrorResponse::class.java)?.error
        }.getOrNull()

    // Room guarda documentos, foto y asignaturas. Si el alias ya existe se reutiliza su id.
    private suspend fun usuarioLocal(alias: String, rol: String): Int {
        val existente = usuarioDao.buscarPorAlias(alias)
        if (existente != null) {
            if (existente.rol != rol) usuarioDao.actualizarRol(existente.id, rol)
            return existente.id
        }
        val id = usuarioDao.insertar(
            UsuarioEntity(alias = alias, passwordHash = "", salt = "", rol = rol)
        )
        return id.toInt()
    }

    suspend fun obtenerAlias(usuarioId: Int): String? = usuarioDao.buscarPorId(usuarioId)?.alias

    // las cuentas anteriores a esta versión quedan como ESTUDIANTE
    suspend fun obtenerRol(usuarioId: Int): Rol {
        val texto = usuarioDao.buscarPorId(usuarioId)?.rol ?: return Rol.ESTUDIANTE
        return runCatching { Rol.valueOf(texto) }.getOrDefault(Rol.ESTUDIANTE)
    }

    // inscribe al usuario en las asignaturas elegidas; reemplaza las anteriores.
    // Se guarda siempre en el teléfono; devuelve true si además llegó al servidor.
    suspend fun guardarAsignaturas(usuarioId: Int, asignaturaIds: List<Int>): Boolean {
        val ids = asignaturaIds.distinct()
        asignaturaDao.reemplazar(usuarioId, ids.map { UsuarioAsignaturaEntity(usuarioId, it) })
        val alias = usuarioDao.buscarPorId(usuarioId)?.alias ?: return false
        return subirAsignaturas(alias, ids) != null
    }

    suspend fun obtenerAsignaturas(usuarioId: Int): List<Asignatura> {
        val ids = asignaturaDao.idsDe(usuarioId)
        return CatalogoAsignaturas.todas().filter { it.id in ids }
    }

    // ---------- sincronización con el servidor ----------

    // El servidor manda: si tiene asignaturas, el teléfono las copia.
    // Si el servidor está vacío y el teléfono tiene, se suben. Sin conexión no se toca nada.
    private suspend fun sincronizarAsignaturas(alias: String, usuarioId: Int) {
        val remotas = bajarAsignaturas(alias) ?: return
        if (remotas.isNotEmpty()) {
            asignaturaDao.reemplazar(usuarioId, remotas.map { UsuarioAsignaturaEntity(usuarioId, it) })
        } else {
            val locales = asignaturaDao.idsDe(usuarioId)
            if (locales.isNotEmpty()) subirAsignaturas(alias, locales)
        }
    }

    // null = no se pudo (sin red o error del servidor)
    private suspend fun bajarAsignaturas(alias: String): List<Int>? =
        try {
            val r = api.asignaturasDeUsuario(alias)
            if (r.isSuccessful) r.body()?.map { it.id.toInt() } else null
        } catch (e: IOException) {
            null
        } catch (e: JsonParseException) {
            null
        }

    // devuelve la lista que quedó en el servidor, o null si no se pudo guardar
    private suspend fun subirAsignaturas(alias: String, ids: List<Int>): List<Int>? =
        try {
            val r = api.guardarAsignaturasUsuario(alias, AsignaturasUsuarioRequest(ids.map { it.toLong() }))
            if (r.isSuccessful) r.body()?.map { it.id.toInt() } else null
        } catch (e: IOException) {
            null
        } catch (e: JsonParseException) {
            null
        }
}