package com.example.caso_semestral.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.DocumentoPersonalApi
import com.example.caso_semestral.data.remote.DocumentoPersonalDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException

private val Context.borradosPendientes by preferencesDataStore(name = "borrados_pendientes")
private val CLAVE_BORRADOS = stringSetPreferencesKey("documentos")

// Un documento sincronizado se llama "p<idServidor>_<archivo>"
private fun idPersonalDe(doc: DocumentoEntity): Long? {
    val prefijo = doc.nombre.substringBefore("_", "")
    return if (prefijo.startsWith("p")) prefijo.drop(1).toLongOrNull() else null
}

class DocumentoSyncRepository(
    context: Context,
    private val documentoDao: DocumentoDao,
    private val usuarioDao: UsuarioDao,
    private val api: DocumentoPersonalApi = ClienteApi.personales
) {
    private val appContext = context.applicationContext
    private val candado = Mutex()
    private val maxBytes = 10L * 1024 * 1024   // límite del servidor

    // se anota antes de borrar, para avisar al servidor aunque ahora no haya internet
    suspend fun registrarBorrado(doc: DocumentoEntity) {
        val id = idPersonalDe(doc) ?: return
        appContext.borradosPendientes.edit {
            it[CLAVE_BORRADOS] = it[CLAVE_BORRADOS].orEmpty() + "${doc.usuarioId}:$id"
        }
    }

    private suspend fun borradosDe(usuarioId: Int): Set<Long> =
        appContext.borradosPendientes.data.first()[CLAVE_BORRADOS].orEmpty()
            .filter { it.startsWith("$usuarioId:") }
            .mapNotNull { it.substringAfter(":").toLongOrNull() }
            .toSet()

    suspend fun sincronizar(usuarioId: Int) = candado.withLock {
        val usuario = usuarioDao.buscarPorId(usuarioId)
        if (usuario != null && usuario.rol == "ESTUDIANTE") {
            withContext(Dispatchers.IO) { sincronizar(usuarioId, usuario.alias) }
        }
    }

    private suspend fun sincronizar(usuarioId: Int, alias: String) {
        enviarBorrados(usuarioId, alias)

        // sin respuesta del servidor no se toca nada
        val remotos = (llamarApi { api.listar(alias) } as? ResultadoQuiz.Exito)?.dato ?: return
        val idsRemotos = remotos.map { it.id }.toSet()
        val locales = documentoDao.listar(usuarioId).first()
        val presentes = mutableSetOf<Long>()

        for (doc in locales) {
            val id = idPersonalDe(doc)
            when {
                id != null && id !in idsRemotos -> {      // se borró en otro dispositivo
                    File(doc.rutaInterna).delete()
                    documentoDao.eliminar(doc)
                }
                id != null && File(doc.rutaInterna).exists() -> presentes.add(id)
                id != null -> documentoDao.eliminar(doc)  // se perdió el archivo: se vuelve a bajar
                idServidorDe(doc) == null -> subir(alias, doc)?.let { presentes.add(it) }
            }
        }

        val borrados = borradosDe(usuarioId)
        remotos.filter { it.id !in presentes && it.id !in borrados }
            .forEach { descargar(usuarioId, alias, it) }
    }

    private suspend fun enviarBorrados(usuarioId: Int, alias: String) {
        for (id in borradosDe(usuarioId)) {
            val ok = try {
                api.eliminar(id, alias).isSuccessful
            } catch (e: IOException) {
                false
            }
            if (ok) appContext.borradosPendientes.edit {
                it[CLAVE_BORRADOS] = it[CLAVE_BORRADOS].orEmpty() - "$usuarioId:$id"
            }
        }
    }

    // sube un documento que solo estaba en este teléfono; devuelve su id en el servidor
    private suspend fun subir(alias: String, doc: DocumentoEntity): Long? {
        val archivo = File(doc.rutaInterna)
        if (!archivo.exists() || archivo.length() > maxBytes) return null

        val parte = MultipartBody.Part.createFormData(
            "archivo", doc.nombre, archivo.asRequestBody(doc.mime.toMediaTypeOrNull())
        )
        val r = llamarApi { api.subir(alias, doc.nombre, parte) }
        val remoto = (r as? ResultadoQuiz.Exito)?.dato ?: return null

        documentoDao.insertar(doc.copy(id = 0, nombre = "p${remoto.id}_${remoto.nombre}"))
        documentoDao.eliminar(doc)
        return remoto.id
    }

    private suspend fun descargar(usuarioId: Int, alias: String, remoto: DocumentoPersonalDto) {
        val carpeta = File(appContext.filesDir, "documentos/$usuarioId").apply { mkdirs() }
        val destino = File(carpeta, "p${remoto.id}_${File(remoto.nombre).name}")
        try {
            val cuerpo = api.descargar(remoto.id, alias).body() ?: return
            cuerpo.byteStream().use { entrada ->
                destino.outputStream().use { salida -> entrada.copyTo(salida) }
            }
        } catch (e: IOException) {
            destino.delete()
            return
        }
        documentoDao.insertar(
            DocumentoEntity(
                usuarioId = usuarioId,
                nombre = destino.name,
                rutaInterna = destino.absolutePath,
                mime = remoto.mime,
                tamanoBytes = destino.length()
            )
        )
    }
}