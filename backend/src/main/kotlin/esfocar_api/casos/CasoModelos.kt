package esfocar_api.casos

data class Alternativa(val id: Long, val texto: String, val correcta: Boolean, val retroalimentacion: String)

data class Caso(
    val id: Long,
    val asignaturaId: Long,
    val titulo: String,
    val situacion: String,
    val alternativas: List<Alternativa>
)

data class AlternativaEntrada(val texto: String, val correcta: Boolean, val retroalimentacion: String)

data class CasoEntrada(
    val alias: String,
    val asignaturaId: Long,
    val titulo: String,
    val situacion: String,
    val alternativas: List<AlternativaEntrada>
)

data class RespuestaCasoEntrada(val alias: String, val alternativaId: Long)

data class RespuestaCaso(val casoId: Long, val alternativaId: Long, val correcta: Boolean)