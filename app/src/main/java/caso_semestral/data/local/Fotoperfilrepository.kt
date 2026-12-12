package com.example.caso_semestral.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.caso_semestral.data.local.UsuarioDao
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.FotoPerfilApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

private val Context.fotosPendientes by preferencesDataStore(name = "fotos_pendientes")
private val CLAVE_PENDIENTES = stringSetPreferencesKey("usuarios")

// Guarda la foto de perfil en el teléfono (512x512) y la mantiene igual en el servidor
class FotoPerfilRepository(
    context: Context,
    private val usuarioDao: UsuarioDao,
    private val api: FotoPerfilApi = ClienteApi.fotos
) {
    private val appContext = context.applicationContext
    private val candado = Mutex()

    companion object {
        private const val LADO = 512          // la foto final mide 512 x 512 px
        private const val LADO_MAX_LECTURA = 1024
    }

    // ruta de la foto del usuario; al empezar a observar también sincroniza
    fun observar(usuarioId: Int): Flow<String?> = channelFlow {
        launch { intentarSincronizar(usuarioId) }
        usuarioDao.observarPorId(usuarioId).map { it?.fotoRuta }.collect { send(it) }
    }

    // true si se guardó bien, false si no se pudo leer la imagen
    suspend fun guardar(usuarioId: Int, uri: Uri): Boolean {
        if (!guardarEnTelefono(usuarioId, uri)) return false
        marcarPendiente(usuarioId)
        intentarSincronizar(usuarioId)
        return true
    }

    // vuelve a mostrar la inicial del alias
    suspend fun quitar(usuarioId: Int) {
        withContext(Dispatchers.IO) { quitarDelTelefono(usuarioId) }
        marcarPendiente(usuarioId)
        intentarSincronizar(usuarioId)
    }

    // ---------- sincronización ----------

    private suspend fun marcarPendiente(usuarioId: Int) {
        appContext.fotosPendientes.edit {
            it[CLAVE_PENDIENTES] = it[CLAVE_PENDIENTES].orEmpty() + usuarioId.toString()
        }
    }

    private suspend fun desmarcar(usuarioId: Int) {
        appContext.fotosPendientes.edit {
            it[CLAVE_PENDIENTES] = it[CLAVE_PENDIENTES].orEmpty() - usuarioId.toString()
        }
    }

    private suspend fun estaPendiente(usuarioId: Int): Boolean =
        usuarioId.toString() in appContext.fotosPendientes.data.first()[CLAVE_PENDIENTES].orEmpty()

    // sin conexión falla en silencio y se reintenta la próxima vez
    private suspend fun intentarSincronizar(usuarioId: Int) {
        runCatching {
            candado.withLock {
                withContext(Dispatchers.IO) { sincronizar(usuarioId) }
            }
        }
    }

    private suspend fun sincronizar(usuarioId: Int) {
        val usuario = usuarioDao.buscarPorId(usuarioId) ?: return

        // 1) hay un cambio hecho en este teléfono: se envía
        if (estaPendiente(usuarioId)) {
            enviar(usuarioId, usuario.alias, usuario.fotoRuta)
            return
        }

        // 2) si no, manda el servidor
        val respuesta = api.descargar(usuario.alias)
        if (estaPendiente(usuarioId)) return   // cambió la foto mientras se descargaba

        when (respuesta.code()) {
            200 -> {
                val bytes = respuesta.body()?.bytes() ?: return
                val actual = usuario.fotoRuta?.let { File(it) }
                if (actual != null && actual.exists() && actual.readBytes().contentEquals(bytes)) return
                val destino = nuevoArchivo(usuarioId)
                destino.writeBytes(bytes)
                actual?.delete()
                usuarioDao.actualizarFoto(usuarioId, destino.absolutePath)
            }
            204 -> quitarDelTelefono(usuarioId)     // la quitaron en otro dispositivo
            404 -> if (usuario.fotoRuta != null) {  // foto anterior a la sincronización
                enviar(usuarioId, usuario.alias, usuario.fotoRuta)
            }
        }
    }

    private suspend fun enviar(usuarioId: Int, alias: String, ruta: String?) {
        val respuesta = if (ruta == null) {
            api.quitar(alias)
        } else {
            val archivo = File(ruta)
            val parte = MultipartBody.Part.createFormData(
                "archivo", "foto.jpg", archivo.asRequestBody("image/jpeg".toMediaTypeOrNull())
            )
            api.subir(alias, parte)
        }
        if (respuesta.isSuccessful) desmarcar(usuarioId)
    }

    // ---------- archivo local ----------

    private fun nuevoArchivo(usuarioId: Int): File {
        val carpeta = File(appContext.filesDir, "fotos").apply { mkdirs() }
        return File(carpeta, "${usuarioId}_${System.currentTimeMillis()}.jpg")
    }

    private suspend fun guardarEnTelefono(usuarioId: Int, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver

            // 1) leer solo las medidas (sin cargar la imagen entera en memoria)
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }
                ?: return@withContext false

            // 2) cargarla ya reducida
            var muestra = 1
            while (medidas.outWidth / muestra > LADO_MAX_LECTURA || medidas.outHeight / muestra > LADO_MAX_LECTURA) {
                muestra *= 2
            }
            val original = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
            } ?: return@withContext false

            // 3) enderezarla según la rotación EXIF
            val rotacion = resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val derecha = if (rotacion == 0f) original else Bitmap.createBitmap(
                original, 0, 0, original.width, original.height,
                Matrix().apply { postRotate(rotacion) }, true
            )

            // 4) recortar un cuadrado desde el centro y dejarlo en 512 x 512
            val lado = minOf(derecha.width, derecha.height)
            val cuadrada = Bitmap.createBitmap(derecha, (derecha.width - lado) / 2, (derecha.height - lado) / 2, lado, lado)
            val final = Bitmap.createScaledBitmap(cuadrada, LADO, LADO, true)

            // 5) guardar como JPEG y borrar la anterior
            val destino = nuevoArchivo(usuarioId)
            destino.outputStream().use { final.compress(Bitmap.CompressFormat.JPEG, 90, it) }

            borrarArchivoActual(usuarioId)
            usuarioDao.actualizarFoto(usuarioId, destino.absolutePath)
            true
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun quitarDelTelefono(usuarioId: Int) {
        borrarArchivoActual(usuarioId)
        usuarioDao.actualizarFoto(usuarioId, null)
    }

    private suspend fun borrarArchivoActual(usuarioId: Int) {
        val anterior = usuarioDao.buscarPorId(usuarioId)?.fotoRuta ?: return
        File(anterior).delete()
    }
}