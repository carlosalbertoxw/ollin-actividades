package com.carlosalbertoxw.ollin.actividades.data.excel

import androidx.room.withTransaction
import com.carlosalbertoxw.ollin.actividades.data.db.Actividad
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.db.Habito
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.domain.model.EstadoActividad
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import com.carlosalbertoxw.ollin.actividades.domain.model.normalizaClave
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class Severidad { INFO, AVISO, ERROR }

data class Diagnostico(val severidad: Severidad, val mensaje: String, val fila: Int? = null)

data class OpcionesImportacion(
    /** Da de alta las categorias y habitos que el archivo mencione y no existan. */
    val creaFaltantes: Boolean = true,
    /** Vacia la bitacora antes de importar. Si es falso, agrega. */
    val reemplazarTodo: Boolean = true
)

data class ResultadoImportacion(
    val filasLeidas: Int = 0,
    val importadas: Int = 0,
    val omitidas: Int = 0,
    val categoriasCreadas: List<String> = emptyList(),
    val habitosCreados: List<String> = emptyList(),
    /** Las que ya existian y el archivo cambio: ambito, color, orden, cadencia. */
    val categoriasActualizadas: Int = 0,
    val habitosActualizados: Int = 0,
    /** Que pestañas del libro se aprovecharon, en el orden en que se leyeron. */
    val hojasLeidas: List<String> = emptyList(),
    val sinCategoria: Int = 0,
    /**
     * Los renglones de la hoja Configuracion, sin aplicar. Los aplica la
     * pantalla de Archivo despues de que la base quedo bien: las preferencias
     * no son parte de la transaccion, y no deben cambiar si la importacion se
     * cae a medio camino.
     */
    val configuracion: Map<String, String> = emptyMap(),
    val diagnosticos: List<Diagnostico> = emptyList()
) {
    val huboProblemas: Boolean get() = diagnosticos.any { it.severidad != Severidad.INFO }

    /** Cierto si el libro solo traia catalogos: no hay renglones que contar. */
    val soloCatalogos: Boolean get() = filasLeidas == 0 && hojasLeidas.isNotEmpty()
}

/**
 * Lee un libro de Excel y lo vuelca en la bitacora de Ollin.
 *
 * Aprovecha las pestañas que sabe reconocer, en este orden y solo si vienen en
 * el archivo:
 *
 * 1. **Ambitos** y **Unidades** — los catalogos que eran fijos hasta la
 *    version 4 de la base, con su color, icono, meta, abreviatura y decimales.
 * 2. **Categorias** — el catalogo con su ambito, color, orden y si esta archivada.
 * 3. **Habitos** — la plantilla de cada habito con su cadencia y su meta.
 * 4. **Diccionarios** — solo para rellenar los nombres que las anteriores no trajeron.
 * 5. **Registros** — la bitacora.
 *
 * El orden importa: Registros nombra sus categorias y habitos por texto, asi
 * que solo puede enlazarlos con los que ya existen. Leyendo antes los catalogos,
 * un registro cae en la categoria con su color y su ambito de verdad en vez de
 * en una recien inventada.
 *
 * Reconoce los encabezados sin importar acentos ni mayusculas, y admite hojas
 * que no salieron de aqui: con una columna de fecha y otra de titulo ya hay
 * suficiente para registrar. Lo que no venga se completa con una regla explicita
 * en vez de rechazarse, porque una importacion que falla por una columna
 * ausente obliga a editar el archivo a mano justo cuando menos se quiere.
 */
class ImportadorExcel(private val db: OllinDatabase) {

    private val categoriaDao = db.categoriaDao()
    private val habitoDao = db.habitoDao()
    private val actividadDao = db.actividadDao()

    /** Se crea por importacion: su indice vive lo que vive una transaccion. */
    private lateinit var medidas: AmbitosYUnidades

    private companion object {
        val SINONIMOS: Map<String, List<String>> = mapOf(
            "fecha" to listOf("fecha", "dia", "date", "day"),
            "titulo" to
                listOf(
                    "titulo",
                    "actividad",
                    "tarea",
                    "nombre",
                    "descripcion",
                    "concepto",
                    "title"
                ),
            "categoria" to listOf("categoria", "category", "rubro"),
            "ambito" to listOf("ambito", "area", "tipo"),
            "estado" to listOf("estado", "status"),
            "inicio" to listOf("inicio", "hora inicio", "hora de inicio", "comienzo", "start"),
            "fin" to listOf("fin", "hora fin", "hora de fin", "termino", "end"),
            "minutos" to listOf("minutos", "duracion", "duracion minutos", "tiempo", "min"),
            "cantidad" to listOf("cantidad", "medida", "valor"),
            "unidad" to listOf("unidad", "unit"),
            "habito" to listOf("habito", "habit"),
            "notas" to listOf("notas", "nota", "comentario", "comentarios", "observaciones")
        )

        val REQUERIDAS = listOf("fecha", "titulo")

        /**
         * Hora a la que se ancla lo que no trae hora. El mediodia es la que
         * menos miente cuando ya nadie recuerda a que hora fue, y evita que un
         * registro se corra de dia al cambiar de huso.
         */
        val HORA_NEUTRA: LocalTime = LocalTime.NOON
    }

    /** Fila ya interpretada pero todavia sin ids de base. */
    private data class FilaCruda(
        val numeroFila: Int,
        val dia: LocalDate,
        val titulo: String,
        val categoria: String?,
        /** Tal como viene: se traduce dentro de la transaccion. */
        val ambito: String?,
        val estado: EstadoActividad,
        val inicio: LocalTime?,
        val fin: LocalTime?,
        val minutos: Int?,
        val cantidad: Double?,
        /** Tal como viene, igual que [ambito]. */
        val unidad: String?,
        val habito: String?,
        val notas: String?
    )

    /**
     * Lee el libro y lo aplica.
     *
     * El parseo queda deliberadamente **fuera** de la transaccion: es la parte
     * lenta, no toca la base, y un archivo ilegible no tiene por que llegar
     * siquiera a abrirla. Dentro de la transaccion solo van las escrituras
     * —catalogos, borrado y alta de registros—, que asi son un todo o nada:
     * si algo falla a media importacion, la bitacora anterior sigue donde
     * estaba en vez de quedar vacia y sin reponer.
     */
    suspend fun importa(
        entrada: InputStream,
        opciones: OpcionesImportacion = OpcionesImportacion()
    ): ResultadoImportacion {
        val libro = XlsxLector.lee(entrada)
        val resultado = db.withTransaction { aplica(libro, opciones) }
        return resultado.copy(
            configuracion = leeConfiguracion(libro)
        )
    }

    private suspend fun aplica(
        libro: LibroLeido,
        opciones: OpcionesImportacion
    ): ResultadoImportacion {
        medidas = AmbitosYUnidades(db.ambitoDao(), db.unidadDao())
        val catalogos = ImportadorCatalogos(categoriaDao, habitoDao, medidas)
            .aplica(libro, opciones)

        val datos = eligeHojaDeDatos(libro)
        if (datos == null) {
            // Un libro de puros catalogos es legitimo: sirve para reordenar las
            // categorias o retocar los habitos sin tocar la bitacora. Lo que no
            // se hace en ese caso es vaciarla, aunque venga marcado reemplazar:
            // no hay nada con que reemplazarla.
            if (catalogos.hojas.isNotEmpty()) {
                return catalogos.aResultado(
                    *medidas.diagnosticos().toTypedArray(),
                    Diagnostico(
                        Severidad.INFO,
                        "El libro no traía hoja de Registros. Solo se actualizaron los " +
                            "catálogos; la bitácora quedó intacta."
                    )
                )
            }
            return ResultadoImportacion(
                diagnosticos = listOf(
                    Diagnostico(
                        Severidad.ERROR,
                        "No encontré ninguna hoja con columnas de Fecha y Título."
                    )
                )
            )
        }
        return procesa(datos.first, datos.second, opciones, catalogos)
    }

    /** La hoja buena es la que trae, al menos, Fecha + Titulo. */
    private fun eligeHojaDeDatos(libro: LibroLeido): Pair<HojaLeida, MapaColumnas>? {
        libro.hojaLlamada("Registros")
            ?.let { hoja -> hoja.reconoce(SINONIMOS, REQUERIDAS)?.let { return hoja to it } }
        return libro.hojas.firstNotNullOfOrNull { hoja ->
            hoja.reconoce(SINONIMOS, REQUERIDAS)?.let { hoja to it }
        }
    }

    private suspend fun procesa(
        hoja: HojaLeida,
        mapa: MapaColumnas,
        opciones: OpcionesImportacion,
        catalogos: ResumenCatalogos
    ): ResultadoImportacion {
        val diagnosticos = catalogos.diagnosticos.toMutableList()
        val crudas = mutableListOf<FilaCruda>()
        var omitidas = 0

        hoja.renglones(mapa).forEach { renglon ->
            val dia = renglon.fecha("fecha")
            val titulo = renglon.texto("titulo")

            if (dia == null || titulo == null) {
                omitidas++
                diagnosticos += Diagnostico(
                    Severidad.AVISO,
                    "Renglón incompleto (falta la fecha o el título). Se omitió.",
                    renglon.numero
                )
                return@forEach
            }

            val minutos = renglon.entero("minutos")
            crudas += FilaCruda(
                numeroFila = renglon.numero,
                dia = dia,
                titulo = titulo,
                categoria = renglon.texto("categoria"),
                ambito = renglon.texto("ambito"),
                estado = renglon.texto("estado")?.let(::leeEstado) ?: infiereEstado(dia, minutos),
                inicio = renglon.celda("inicio")?.let(::leeHora),
                fin = renglon.celda("fin")?.let(::leeHora),
                minutos = minutos,
                cantidad = renglon.decimal("cantidad"),
                unidad = renglon.texto("unidad"),
                habito = renglon.texto("habito"),
                notas = renglon.texto("notas")
            )
        }

        val filasLeidas = hoja.altoDeDatos(mapa)
        val hojas = catalogos.hojas + hoja.nombre

        if (crudas.isEmpty()) {
            // Con catalogos leidos esto no es un fracaso: un libro exportado con
            // la bitacora vacia sirve igual para acomodar categorias y habitos.
            val aviso = if (catalogos.hojas.isEmpty()) {
                Diagnostico(Severidad.ERROR, "No hubo ningún renglón aprovechable.")
            } else {
                Diagnostico(
                    Severidad.AVISO,
                    "La hoja de Registros no traía renglones aprovechables. Los catálogos " +
                        "sí se actualizaron y la bitácora quedó intacta."
                )
            }
            return catalogos.aResultado().copy(
                filasLeidas = filasLeidas,
                omitidas = omitidas,
                hojasLeidas = hojas,
                diagnosticos = diagnosticos + medidas.diagnosticos() + aviso
            )
        }

        // ---- 1. Resolver categorias -----------------------------------------
        // El indice se relee de la base y no del resumen: la fase de catalogos
        // ya dio de alta las suyas, y aqui solo quedan las que unicamente
        // aparecen mencionadas en un renglon de la bitacora.
        val categoriasCreadas = catalogos.categoriasCreadas.toMutableList()
        val indiceCategorias = categoriaDao.todas()
            .associateBy { it.nombre.normalizaClave() }
            .toMutableMap()
        var sinCategoria = 0

        for (nombre in crudas.mapNotNull { it.categoria }.distinct()) {
            val clave = nombre.normalizaClave()
            if (indiceCategorias.containsKey(clave)) continue
            if (!opciones.creaFaltantes) {
                diagnosticos += Diagnostico(
                    Severidad.AVISO,
                    "La categoría \"$nombre\" no existe en Ollin y no se creó."
                )
                continue
            }
            // El ambito sale del primer renglon que la use; si el archivo no lo
            // trae, se queda sin ambito en vez de meterla en uno que no es suyo.
            val ambitoId = crudas.firstOrNull {
                it.categoria?.normalizaClave() == clave && it.ambito != null
            }?.ambito?.let { medidas.ambitoPara(it, crear = true) }
            val id = categoriaDao.inserta(
                Categoria(nombre = nombre, ambitoId = ambitoId, orden = indiceCategorias.size)
            )
            indiceCategorias[clave] = Categoria(id = id, nombre = nombre, ambitoId = ambitoId)
            categoriasCreadas += nombre
        }

        // ---- 2. Resolver habitos --------------------------------------------
        val habitosCreados = catalogos.habitosCreados.toMutableList()
        val indiceHabitos = habitoDao.todos()
            .associateBy { it.nombre.normalizaClave() }
            .toMutableMap()

        for (nombre in crudas.mapNotNull { it.habito }.distinct()) {
            val clave = nombre.normalizaClave()
            if (indiceHabitos.containsKey(clave)) continue
            if (!opciones.creaFaltantes) continue
            val categoriaId = crudas.firstOrNull { it.habito?.normalizaClave() == clave }
                ?.categoria
                ?.let { indiceCategorias[it.normalizaClave()]?.id }
            val id = habitoDao.inserta(
                Habito(nombre = nombre, categoriaId = categoriaId, orden = indiceHabitos.size)
            )
            indiceHabitos[clave] = Habito(id = id, nombre = nombre, categoriaId = categoriaId)
            habitosCreados += nombre
        }

        // ---- 3. Resolver unidades -------------------------------------------
        // Una consulta por texto distinto, no por renglon: una bitacora larga
        // repite "km" miles de veces.
        val unidadPorTexto = mutableMapOf<String, Long?>()
        for (texto in crudas.mapNotNull { it.unidad }.distinct()) {
            unidadPorTexto[texto] = medidas.unidadPara(texto, opciones.creaFaltantes)
        }

        // ---- 4. Insertar ------------------------------------------------------
        if (opciones.reemplazarTodo) actividadDao.eliminaTodas()

        val aInsertar = crudas.map { cruda ->
            val categoriaId = cruda.categoria?.let { indiceCategorias[it.normalizaClave()]?.id }
            if (categoriaId == null) sinCategoria++
            construye(
                cruda,
                categoriaId,
                cruda.habito?.let {
                    indiceHabitos[it.normalizaClave()]?.id
                },
                cruda.unidad?.let(unidadPorTexto::get)
            )
        }
        actividadDao.insertaTodas(aInsertar)

        if (sinCategoria > 0) {
            diagnosticos += Diagnostico(
                Severidad.AVISO,
                "$sinCategoria actividades quedaron sin categoría. Puedes asignarlas " +
                    "abriéndolas desde el registro."
            )
        }

        return ResultadoImportacion(
            filasLeidas = filasLeidas,
            importadas = aInsertar.size,
            omitidas = omitidas,
            categoriasCreadas = categoriasCreadas,
            habitosCreados = habitosCreados,
            categoriasActualizadas = catalogos.categoriasActualizadas,
            habitosActualizados = catalogos.habitosActualizados,
            hojasLeidas = hojas,
            sinCategoria = sinCategoria,
            diagnosticos = diagnosticos + medidas.diagnosticos()
        )
    }

    /**
     * Arma la actividad y la pasa por [Actividad.coherente], que es la misma
     * regla que aplica el repositorio al guardar desde la pantalla: una
     * actividad completada nunca se queda sin minutos, porque toda la analitica
     * suma esa columna. La aritmetica de fin y duracion vive alli y no aqui,
     * para que no haya dos versiones que puedan separarse.
     *
     * Lo unico propio de la importacion es que un renglon que no esta
     * completado llega **sin** duracion. Del archivo no se sabe si esos minutos
     * eran un plan o una medicion a medias, y dejarlos escritos como duracion
     * afirmaria algo que la hoja no dice.
     */
    private fun construye(
        cruda: FilaCruda,
        categoriaId: Long?,
        habitoId: Long?,
        unidadId: Long?
    ): Actividad {
        val horaInicio = cruda.inicio ?: HORA_NEUTRA
        val inicio = Tiempo.instante(cruda.dia.atTime(horaInicio))
        val completada = cruda.estado == EstadoActividad.COMPLETADO

        // Los minutos capturados mandan sobre el reloj: si el archivo trae los
        // dos y no cuadran, la duracion es el dato que alguien escribio a
        // proposito. Solo si falta se deduce de la hora de fin.
        val minutos = cruda.minutos
            ?: cruda.fin?.let { fin ->
                val bruto = fin.toSecondOfDay() - horaInicio.toSecondOfDay()
                // Una actividad que termina "antes" de empezar cruzo la medianoche.
                val segundos = if (bruto < 0) bruto + 86_400 else bruto
                segundos / 60
            }
            ?: 0

        return Actividad(
            titulo = cruda.titulo,
            categoriaId = categoriaId,
            estado = cruda.estado,
            inicio = inicio,
            fin = null,
            dia = cruda.dia,
            duracionMinutos = if (completada) minutos.coerceAtLeast(0) else null,
            cantidad = cruda.cantidad,
            unidadId = unidadId,
            habitoId = habitoId,
            notas = cruda.notas
        ).coherente()
    }

    // ------------------------------------------------------------- lectura

    /** Una hora puede venir como fraccion de dia (Excel) o como "08:30". */
    private fun leeHora(celda: CeldaLeida): LocalTime? {
        celda.numero?.let { return Ooxml.horaDesdeSerial(it) }
        val texto = celda.texto?.trim().orEmpty()
        if (texto.isEmpty()) return null
        return runCatching { LocalTime.parse(texto) }.getOrNull()
            ?: runCatching {
                LocalTime.parse(texto, DateTimeFormatter.ofPattern("H:mm"))
            }.getOrNull()
    }

    private fun leeEstado(texto: String): EstadoActividad? {
        val clave = texto.normalizaClave()
        return EstadoActividad.entries.firstOrNull {
            it.name.normalizaClave() == clave || it.etiqueta.normalizaClave() == clave
        } ?: when {
            clave.startsWith("hecho") || clave.startsWith("listo") || clave == "si" ->
                EstadoActividad.COMPLETADO

            clave.startsWith("corriendo") || clave.startsWith("activo") ->
                EstadoActividad.EN_CURSO

            else -> null
        }
    }

    /**
     * Sin columna de estado hay que decidir. Lo del pasado se da por hecho —es
     * una bitacora, no una agenda— y lo del futuro por pendiente.
     */
    private fun infiereEstado(dia: LocalDate, minutos: Int?): EstadoActividad = when {
        dia.isAfter(Tiempo.hoy()) && (minutos == null || minutos <= 0) -> EstadoActividad.PENDIENTE
        else -> EstadoActividad.COMPLETADO
    }
}

/** El resumen de catalogos visto como resultado, para un libro sin Registros. */
private fun ResumenCatalogos.aResultado(vararg extra: Diagnostico) = ResultadoImportacion(
    categoriasCreadas = categoriasCreadas,
    habitosCreados = habitosCreados,
    categoriasActualizadas = categoriasActualizadas,
    habitosActualizados = habitosActualizados,
    hojasLeidas = hojas,
    diagnosticos = diagnosticos + extra
)
