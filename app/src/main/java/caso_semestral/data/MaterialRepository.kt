package com.example.caso_semestral.data

import android.content.Context
import com.example.caso_semestral.data.local.DocumentoDao
import com.example.caso_semestral.data.local.DocumentoEntity
import com.example.caso_semestral.data.remote.ArchivoDto
import com.example.caso_semestral.data.remote.ClienteApi
import com.example.caso_semestral.data.remote.EsfocarApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException

// Un documento descargado del servidor se guarda con el nombre "m<idServidor>_<archivo>".
// Devuelve ese id, o null si el documento lo subió el propio usuario desde este teléfono.
internal fun idServidorDe(doc: DocumentoEntity): Long? {
    val prefijo = doc.nombre.substringBefore("_", "")
    if (!prefijo.startsWith("m")) return null
    return prefijo.drop(1).toLongOrNull()
}

// ---------- Docente: sube su material al servidor y lo retira ----------
class MaterialDocenteRepository(private val api: EsfocarApi = ClienteApi.api) {

    companion object {
        const val MAX_BYTES = 10L * 1024 * 1024   // límite del servidor
    }

    suspend fun subir(
        alias: String,
        asignaturaId: Int,
        archivo: File,
        nombre: String,
        mime: String
    ): ResultadoQuiz<ArchivoDto> {
        if (archivo.length() > MAX_BYTES) return ResultadoQuiz.Fallo("supera los 10 MB que se pueden compartir")
        val cuerpo = archivo.asRequestBody(mime.toMediaTypeOrNull())
        val parte = MultipartBody.Part.createFormData("archivo", nombre, cuerpo)
        return llamarApi { api.subirMaterial(alias, asignaturaId.toLong(), nombre, parte) }
    }

    suspend fun retirar(alias: String, asignaturaId: Int, nombre: String): ResultadoQuiz<Unit> {
        val respuesta = try {
            api.eliminarMaterial(alias, asignaturaId.toLong(), nombre)
        } catch (e: IOException) {
            return ResultadoQuiz.Fallo(MSG_SIN_CONEXION)
        }
        return if (respuesta.isSuccessful) ResultadoQuiz.Exito(Unit)
        else ResultadoQuiz.Fallo(mensajeError(respuesta) ?: "No se pudo eliminar del servidor")
    }
}

// ---------- Alumno: lista y descarga el material de sus asignaturas ----------
// (el docente también la usa para recuperar su propio material en otro teléfono)
class MaterialAlumnoRepository(
    context: Context,
    private val documentoDao: DocumentoDao,
    private val api: EsfocarApi = ClienteApi.api
) {
    private val appContext = context.applicationContext

    // el material publicado en todas las asignaturas del alumno
    suspend fun listar(alias: String, asignaturaIds: List<Int>): ResultadoQuiz<List<ArchivoDto>> {
        val todos = mutableListOf<ArchivoDto>()
        for (id in asignaturaIds.distinct()) {
            when (val r = llamarApi { api.materialDeAsignatura(id.toLong(), alias) }) {
                is ResultadoQuiz.Exito -> todos.addAll(r.dato)
                is ResultadoQuiz.Fallo -> return r
            }
        }
        return ResultadoQuiz.Exito(todos)
    }

    // qué materiales del servidor ya están en el teléfono: id del servidor -> id del documento local
    suspend fun descargados(usuarioId: Int): Map<Long, Int> =
        documentoDao.listar(usuarioId).first()
            .filter { File(it.rutaInterna).exists() }
            .mapNotNull { doc -> idServidorDe(doc)?.let { idServidor -> idServidor to doc.id } }
            .toMap()

    // Docente: deja en el teléfono todo lo que subió, aunque lo haya subido desde otro dispositivo.
    // - baja lo que está en el servidor y falta aquí
    // - quita lo que vino del servidor y ya no existe allí (o cuyo archivo se perdió)
    // - no toca lo que el docente guardó solo en este teléfono
    // Devuelve cuántos archivos se bajaron; si no hay conexión no cambia nada.
    suspend fun sincronizarPropio(usuarioId: Int, alias: String): ResultadoQuiz<Int> {
        val remotos = when (val r = llamarApi { api.miMaterial(alias) }) {
            is ResultadoQuiz.Exito -> r.dato
            is ResultadoQuiz.Fallo -> return r
        }
        val idsRemotos = remotos.map { it.id }.toSet()
        val locales = documentoDao.listar(usuarioId).first()

        val obsoletos = locales.filter { doc ->
            val idServidor = idServidorDe(doc)
            idServidor != null && (idServidor !in idsRemotos || !File(doc.rutaInterna).exists())
        }
        obsoletos.forEach {
            File(it.rutaInterna).delete()
            documentoDao.eliminar(it)
        }
        val vigentes = locales - obsoletos.toSet()

        // ya está aquí si hay un archivo con el mismo nombre en la misma asignatura
        // (sirve tanto para lo bajado del servidor como para lo subido desde este teléfono)
        val faltantes = remotos.filter { remoto ->
            vigentes.none {
                it.asignaturaId == remoto.asignaturaId.toInt() &&
                        it.nombre.substringAfter("_") == remoto.nombre &&
                        File(it.rutaInterna).exists()
            }
        }

        var bajados = 0
        for (archivo in faltantes) {
            if (descargar(usuarioId, alias, archivo) is ResultadoQuiz.Exito) bajados++
        }
        return ResultadoQuiz.Exito(bajados)
    }

    // baja el archivo y lo registra como documento local; devuelve el id local para abrirlo en el visor
    suspend fun descargar(usuarioId: Int, alias: String, archivo: ArchivoDto): ResultadoQuiz<Int> =
        withContext<ResultadoQuiz<Int>>(Dispatchers.IO) {
            val respuesta = try {
                api.descargarMaterial(archivo.id, alias)
            } catch (e: IOException) {
                return@withContext ResultadoQuiz.Fallo(MSG_SIN_CONEXION)
            }
            val cuerpo = respuesta.body()
            if (!respuesta.isSuccessful || cuerpo == null) {
                return@withContext ResultadoQuiz.Fallo(mensajeError(respuesta) ?: "No se pudo descargar el archivo")
            }

            val nombreSeguro = File(archivo.nombre).name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            val carpeta = File(appContext.filesDir, "documentos/$usuarioId").apply { mkdirs() }
            val destino = File(carpeta, "m${archivo.id}_$nombreSeguro")
            try {
                cuerpo.byteStream().use { entrada ->
                    destino.outputStream().use { salida -> entrada.copyTo(salida) }
                }
            } catch (e: IOException) {
                destino.delete()
                return@withContext ResultadoQuiz.Fallo("Se interrumpió la descarga. Inténtalo de nuevo.")
            }

            val id = documentoDao.insertar(
                DocumentoEntity(
                    usuarioId = usuarioId,
                    nombre = destino.name,
                    rutaInterna = destino.absolutePath,
                    mime = archivo.mime,
                    tamanoBytes = destino.length(),
                    asignaturaId = archivo.asignaturaId.toInt()
                )
            ).toInt()
            ResultadoQuiz.Exito(id)
        }
}