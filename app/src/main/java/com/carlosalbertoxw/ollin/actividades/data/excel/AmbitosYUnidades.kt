package com.carlosalbertoxw.ollin.actividades.data.excel

import com.carlosalbertoxw.ollin.actividades.data.db.Ambito
import com.carlosalbertoxw.ollin.actividades.data.db.AmbitoDao
import com.carlosalbertoxw.ollin.actividades.data.db.Unidad
import com.carlosalbertoxw.ollin.actividades.data.db.UnidadDao
import com.carlosalbertoxw.ollin.actividades.domain.model.IconoAmbito
import com.carlosalbertoxw.ollin.actividades.domain.model.normalizaClave

/**
 * Traduce los ambitos y las unidades que nombra un libro a los de la base.
 *
 * Los comparten la fase de catalogos —las hojas Ambitos, Unidades y
 * Categorias— y la de registros, que tambien trae una columna de ambito y otra
 * de unidad. Con un solo indice, lo que da de alta una fase ya lo encuentra la
 * otra, y nada se crea dos veces.
 *
 * Acepta tambien como se escribian cuando eran fijos: los libros de antes de
 * la version 4 de la base dicen `FISICO` o `KILOMETROS`, y deben seguir
 * cayendo en el ambito y la unidad que nacieron de esos valores.
 */
internal class AmbitosYUnidades(
    private val ambitoDao: AmbitoDao,
    private val unidadDao: UnidadDao
) {

    private companion object {
        /**
         * El unico nombre viejo que no coincide con el nuevo. Los demas
         * —TRABAJO, HABITO, KILOMETROS, PAGINAS…— ya coinciden al normalizar.
         */
        val NOMBRES_VIEJOS: Map<String, String> = mapOf("fisico" to "actividad fisica")

        /** Lo que en un libro quiere decir "sin unidad". */
        val SIN_UNIDAD = setOf("", "ninguna", "sin medida")

        /** Color de un ambito que solo llega por su nombre: el gris de la paleta. */
        const val COLOR_NEUTRO = "#8C8C8C"
    }

    private val ambitos = mutableMapOf<String, Ambito>()
    private val unidades = mutableMapOf<String, Unidad>()
    private var cargado = false

    val ambitosCreados = mutableListOf<String>()
    val unidadesCreadas = mutableListOf<String>()
    var ambitosActualizados = 0
        private set
    var unidadesActualizadas = 0
        private set

    private suspend fun carga() {
        if (cargado) return
        ambitoDao.todos().forEach { ambitos[it.nombre.normalizaClave()] = it }
        unidadDao.todas().forEach(::indexa)
        cargado = true
    }

    private fun indexa(unidad: Unidad) {
        unidades[unidad.nombre.normalizaClave()] = unidad
        // La abreviatura tambien la nombra, salvo que choque con otra unidad.
        unidad.abreviatura.normalizaClave().takeIf { it.isNotEmpty() }?.let {
            unidades.putIfAbsent(it, unidad)
        }
    }

    private fun clave(texto: String): String {
        val limpia = texto.normalizaClave()
        return NOMBRES_VIEJOS[limpia] ?: limpia
    }

    /** El ambito que nombra [texto]. Si no existe y se puede [crear], lo da de alta. */
    suspend fun ambitoPara(texto: String?, crear: Boolean): Long? {
        if (texto.isNullOrBlank()) return null
        carga()
        ambitos[clave(texto)]?.let { return it.id }
        if (!crear) return null
        return aplicaAmbito(texto.trim(), null, null, null, null, crear = true)
    }

    /** La unidad que nombra [texto], por nombre o por abreviatura. */
    suspend fun unidadPara(texto: String?, crear: Boolean): Long? {
        if (texto == null) return null
        if (texto.normalizaClave() in SIN_UNIDAD) return null
        carga()
        unidades[clave(texto)]?.let { return it.id }
        if (!crear) return null
        return aplicaUnidad(texto.trim(), null, null, null, crear = true)
    }

    /**
     * Un renglon de la hoja Ambitos. El nombre no se toca nunca —es la llave
     * con que se emparejan libro y base—; lo demas se actualiza si viene.
     * Devuelve el id, o nulo si no existia y no se podia crear.
     */
    suspend fun aplicaAmbito(
        nombre: String,
        colorHex: String?,
        icono: IconoAmbito?,
        metaMinutos: Int?,
        orden: Int?,
        crear: Boolean,
        quitaMeta: Boolean = false
    ): Long? {
        carga()
        val existente = ambitos[clave(nombre)]
        if (existente != null) {
            val actualizado = existente.copy(
                colorHex = colorHex ?: existente.colorHex,
                icono = icono ?: existente.icono,
                metaMinutos = if (quitaMeta) null else metaMinutos ?: existente.metaMinutos,
                orden = orden ?: existente.orden
            )
            if (actualizado != existente) {
                ambitoDao.actualiza(actualizado)
                ambitos[clave(nombre)] = actualizado
                ambitosActualizados++
            }
            return existente.id
        }
        if (!crear) return null
        val nuevo = Ambito(
            nombre = nombre,
            colorHex = colorHex ?: COLOR_NEUTRO,
            icono = icono ?: IconoAmbito.ESTRELLA,
            metaMinutos = metaMinutos,
            orden = orden ?: ambitoDao.siguienteOrden()
        )
        val id = ambitoDao.inserta(nuevo)
        ambitos[clave(nombre)] = nuevo.copy(id = id)
        ambitosCreados += nombre
        return id
    }

    /** Un renglon de la hoja Unidades, con la misma regla que [aplicaAmbito]. */
    suspend fun aplicaUnidad(
        nombre: String,
        abreviatura: String?,
        decimales: Int?,
        orden: Int?,
        crear: Boolean
    ): Long? {
        carga()
        val existente = unidades[clave(nombre)]
        if (existente != null) {
            val actualizada = existente.copy(
                abreviatura = abreviatura ?: existente.abreviatura,
                decimales = decimales?.coerceIn(0, 2) ?: existente.decimales,
                orden = orden ?: existente.orden
            )
            if (actualizada != existente) {
                unidadDao.actualiza(actualizada)
                indexa(actualizada)
                unidadesActualizadas++
            }
            return existente.id
        }
        if (!crear) return null
        // Una unidad que solo llega por su nombre se queda con dos decimales:
        // es lo que no recorta una cifra como 2.5 al mostrarla.
        val nueva = Unidad(
            nombre = nombre,
            abreviatura = abreviatura.orEmpty(),
            decimales = decimales?.coerceIn(0, 2) ?: 2,
            orden = orden ?: unidadDao.siguienteOrden()
        )
        val id = unidadDao.inserta(nueva)
        indexa(nueva.copy(id = id))
        unidadesCreadas += nombre
        return id
    }

    /** Lo que se creo, contado para el resumen de la importacion. */
    fun diagnosticos(): List<Diagnostico> = buildList {
        if (ambitosCreados.isNotEmpty()) {
            add(
                Diagnostico(
                    Severidad.INFO,
                    "Ámbitos nuevos: ${ambitosCreados.joinToString(", ")}."
                )
            )
        }
        if (unidadesCreadas.isNotEmpty()) {
            add(
                Diagnostico(
                    Severidad.INFO,
                    "Unidades nuevas: ${unidadesCreadas.joinToString(", ")}."
                )
            )
        }
    }
}
