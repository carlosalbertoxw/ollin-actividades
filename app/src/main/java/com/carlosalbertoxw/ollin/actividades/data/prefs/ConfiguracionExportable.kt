package com.carlosalbertoxw.ollin.actividades.data.prefs

import com.carlosalbertoxw.ollin.actividades.data.excel.EsquemaExportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.HojaExportable
import com.carlosalbertoxw.ollin.actividades.domain.model.normalizaClave

/**
 * Las preferencias de Ajustes que viajan en la hoja Configuracion del .xlsx,
 * como renglones `Ajuste | Valor`.
 *
 * Solo lo que es una eleccion de quien usa la app. **Nunca el candado** —ni
 * el modo, ni la huella del PIN, ni su sal, ni los intentos fallidos—: el
 * libro sale sin cifrar, y un candado que se restaura desde una hoja de
 * calculo se podria quitar editandola. Se pone a mano en cada telefono.
 * Tampoco lo que es estado y no eleccion: cuando se respaldo, que version se
 * aviso, que tutoriales se descartaron. Las metas del dia no van aqui: viven
 * en cada ambito y viajan en la hoja Ambitos.
 *
 * Los valores se escriben como se leen en pantalla ("Oscuro", "Sí", "25") y
 * se leen sin importar acentos ni mayusculas. Lo que no se entiende se deja
 * como estaba en vez de adivinarlo.
 */
object ConfiguracionExportable {

    const val TEMA = "Tema"
    const val COLOR_DINAMICO = "Color dinámico"
    const val DURACION_RAPIDA = "Duración al marcar sin cronómetro (min)"
    const val COMPLETADAS_HOY = "Mostrar completadas en Hoy"
    const val TUTORIALES = "Mostrar tutoriales"
    const val RECORDATORIOS = "Recordatorios"
    const val BUSCAR_ACTUALIZACIONES = "Buscar versiones nuevas"
    const val AVISA_RESPALDO = "Recordar el respaldo cada semana"
    const val ESQUEMA = "Esquema de exportación"
    const val HOJAS = "Hojas a exportar"
    const val REEMPLAZAR = "Reemplazar todo al importar"
    const val CREA_FALTANTES = "Crear faltantes al importar"

    fun filas(a: Ajustes): List<Pair<String, String>> = listOf(
        TEMA to when (a.temaOscuro) {
            true -> "Oscuro"
            false -> "Claro"
            null -> "Sistema"
        },
        COLOR_DINAMICO to siNo(a.colorDinamico),
        DURACION_RAPIDA to a.duracionRapidaMinutos.toString(),
        COMPLETADAS_HOY to siNo(a.muestraCompletadasEnHoy),
        TUTORIALES to siNo(a.muestraTutoriales),
        RECORDATORIOS to siNo(a.recordatorios),
        BUSCAR_ACTUALIZACIONES to siNo(a.buscarActualizaciones),
        AVISA_RESPALDO to siNo(a.avisaRespaldo),
        ESQUEMA to a.esquema.etiqueta,
        HOJAS to HojaExportable.normaliza(a.hojas)
            .sortedBy { it.ordinal }
            .joinToString(", ") { it.titulo },
        REEMPLAZAR to siNo(a.reemplazarAlImportar),
        CREA_FALTANTES to siNo(a.creaFaltantesAlImportar)
    )

    private fun siNo(valor: Boolean) = if (valor) "Sí" else "No"

    internal fun leeSiNo(texto: String): Boolean? = when (texto.normalizaClave()) {
        "si", "verdadero", "true", "1", "encendido" -> true
        "no", "falso", "false", "0", "apagado" -> false
        else -> null
    }

    /** "Sistema" es nulo dentro de [Opcion]: no es lo mismo que no entenderlo. */
    internal fun leeTema(texto: String): Opcion<Boolean?>? = when (texto.normalizaClave()) {
        "sistema", "automatico", "el del sistema" -> Opcion(null)
        "oscuro" -> Opcion(true)
        "claro" -> Opcion(false)
        else -> null
    }

    /** Excel puede devolver el numero como "25.0". */
    internal fun leeMinutos(texto: String): Int? =
        texto.trim().toDoubleOrNull()?.toInt()?.takeIf { it in 1..8 * 60 }

    internal fun leeEsquema(texto: String): EsquemaExportacion? {
        val clave = texto.normalizaClave()
        return EsquemaExportacion.entries.firstOrNull {
            it.etiqueta.normalizaClave() == clave || it.name.normalizaClave() == clave
        }
    }

    /** Las que no se reconocen se ignoran; si no se reconoce ninguna, nada. */
    internal fun leeHojas(texto: String): Set<HojaExportable>? {
        val elegidas = texto.split(',', ';').mapNotNull { parte ->
            val clave = parte.normalizaClave()
            HojaExportable.entries.firstOrNull {
                it.titulo.normalizaClave() == clave || it.name.normalizaClave() == clave
            }
        }.toSet()
        return elegidas.takeIf { it.isNotEmpty() }
    }
}

/** Un valor que puede ser nulo a proposito, para distinguirlo de "no se entendio". */
data class Opcion<T>(val valor: T)

/**
 * Aplica lo que trajo la hoja Configuracion y devuelve, por su nombre en la
 * hoja, los ajustes que cambio. Cada renglon se busca sin importar acentos ni
 * mayusculas; uno que no se reconoce, o cuyo valor no se entiende, se salta.
 */
suspend fun AjustesRepositorio.aplicaConfiguracion(valores: Map<String, String>): List<String> {
    val nombres = ConfiguracionExportable
    val porClave = valores.mapKeys { it.key.normalizaClave() }
    fun valor(nombre: String): String? = porClave[nombre.normalizaClave()]

    val aplicados = mutableListOf<String>()
    valor(nombres.TEMA)?.let(nombres::leeTema)?.let {
        guardaTema(it.valor)
        aplicados += nombres.TEMA
    }
    valor(nombres.COLOR_DINAMICO)?.let(nombres::leeSiNo)?.let {
        guardaColorDinamico(it)
        aplicados += nombres.COLOR_DINAMICO
    }
    valor(nombres.DURACION_RAPIDA)?.let(nombres::leeMinutos)?.let {
        guardaDuracionRapida(it)
        aplicados += nombres.DURACION_RAPIDA
    }
    valor(nombres.COMPLETADAS_HOY)?.let(nombres::leeSiNo)?.let {
        guardaMuestraCompletadas(it)
        aplicados += nombres.COMPLETADAS_HOY
    }
    valor(nombres.TUTORIALES)?.let(nombres::leeSiNo)?.let {
        guardaMuestraTutoriales(it)
        aplicados += nombres.TUTORIALES
    }
    valor(nombres.RECORDATORIOS)?.let(nombres::leeSiNo)?.let {
        guardaRecordatorios(it)
        aplicados += nombres.RECORDATORIOS
    }
    valor(nombres.BUSCAR_ACTUALIZACIONES)?.let(nombres::leeSiNo)?.let {
        guardaBuscarActualizaciones(it)
        aplicados += nombres.BUSCAR_ACTUALIZACIONES
    }
    valor(nombres.AVISA_RESPALDO)?.let(nombres::leeSiNo)?.let {
        guardaAvisaRespaldo(it)
        aplicados += nombres.AVISA_RESPALDO
    }
    valor(nombres.ESQUEMA)?.let(nombres::leeEsquema)?.let {
        guardaEsquema(it)
        aplicados += nombres.ESQUEMA
    }
    valor(nombres.HOJAS)?.let(nombres::leeHojas)?.let {
        guardaHojas(it)
        aplicados += nombres.HOJAS
    }
    valor(nombres.REEMPLAZAR)?.let(nombres::leeSiNo)?.let {
        guardaReemplazar(it)
        aplicados += nombres.REEMPLAZAR
    }
    valor(nombres.CREA_FALTANTES)?.let(nombres::leeSiNo)?.let {
        guardaCreaFaltantes(it)
        aplicados += nombres.CREA_FALTANTES
    }
    return aplicados
}
