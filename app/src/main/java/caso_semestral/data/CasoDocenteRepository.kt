package com.example.caso_semestral.data

import com.example.caso_semestral.data.remote.CasoApi
import com.example.caso_semestral.data.remote.CasoDto
import com.example.caso_semestral.data.remote.CasoEntradaDto
import com.example.caso_semestral.data.remote.ClienteApi
import java.io.IOException

class CasoDocenteRepository(private val api: CasoApi = ClienteApi.casos) {

    suspend fun listar(alias: String): ResultadoQuiz<List<CasoDto>> = llamarApi { api.mios(alias) }

    // id 0 = caso nuevo
    suspend fun guardar(id: Long, entrada: CasoEntradaDto): ResultadoQuiz<CasoDto> =
        llamarApi { if (id == 0L) api.crear(entrada) else api.editar(id, entrada) }

    // devuelve null si se eliminó, o el mensaje de error
    suspend fun eliminar(id: Long, alias: String): String? =
        try {
            val r = api.eliminar(id, alias)
            if (r.isSuccessful) null else mensajeError(r) ?: "No se pudo eliminar el caso"
        } catch (e: IOException) {
            MSG_SIN_CONEXION
        }
}