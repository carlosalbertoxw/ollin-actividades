package com.carlosalbertoxw.ollin.actividades.data.repo

import android.content.ContentResolver
import android.net.Uri
import com.carlosalbertoxw.ollin.actividades.data.db.Actividad
import com.carlosalbertoxw.ollin.actividades.data.db.ActividadDetallada
import com.carlosalbertoxw.ollin.actividades.data.db.Ambito
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.db.ConteoEstado
import com.carlosalbertoxw.ollin.actividades.data.db.CumplimientoDia
import com.carlosalbertoxw.ollin.actividades.data.db.Habito
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.data.db.TotalAmbito
import com.carlosalbertoxw.ollin.actividades.data.db.TotalCategoria
import com.carlosalbertoxw.ollin.actividades.data.db.TotalDia
import com.carlosalbertoxw.ollin.actividades.data.db.TotalUnidad
import com.carlosalbertoxw.ollin.actividades.data.db.Unidad
import com.carlosalbertoxw.ollin.actividades.data.excel.DatosExportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.EsquemaExportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.ExportadorExcel
import com.carlosalbertoxw.ollin.actividades.data.excel.HojaExportable
import com.carlosalbertoxw.ollin.actividades.data.excel.ImportadorExcel
import com.carlosalbertoxw.ollin.actividades.data.excel.OpcionesImportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.ResultadoImportacion
import com.carlosalbertoxw.ollin.actividades.data.prefs.MetasHeredadas
import com.carlosalbertoxw.ollin.actividades.domain.model.EstadoActividad
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import com.carlosalbertoxw.ollin.actividades.domain.model.normalizaClave
import com.carlosalbertoxw.ollin.actividades.domain.usecase.CalendarioHabito
import com.carlosalbertoxw.ollin.actividades.domain.usecase.Rachas
import com.carlosalbertoxw.ollin.actividades.domain.usecase.ResumenRacha
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate

/** Un habito con lo que hace falta para pintarlo: avance de hoy y racha. */
data class HabitoConAvance(
    val habito: Habito,
    val vecesHoy: Int,
    val minutosHoy: Int,
    val racha: ResumenRacha,
    /** Toca hoy, o toco antes y sigue sin cumplirse. */
    val tocaHoy: Boolean,
    /**
     * Desde cuando esta vencido, o nulo si toca hoy mismo o no toca.
     *
     * Solo lo tienen las cadencias periodicas: un habito diario que no se hizo
     * ayer no esta vencido, esta fallado, y arrastrarlo llenaria la pantalla de
     * Hoy de deudas que nadie puede pagar.
     */
    val vencidoDesde: LocalDate? = null,
    /**
     * Cuando vuelve a tocar, o nulo si no se puede saber todavia.
     *
     * Es lo unico que hace util a un habito que hoy no toca: "hoy no toca" no
     * dice si faltan dos dias o dos meses. Nulo no es "nunca" sino "aun no se
     * sabe": contando desde el ultimo cumplimiento, la siguiente fecha nace de
     * cumplir la que esta vencida.
     */
    val proxima: LocalDate? = null
) {
    val cumplidoHoy: Boolean get() = vecesHoy >= habito.metaDiaria.coerceAtLeast(1)
}

/**
 * Toda la escritura pasa por aqui. Las pantallas no tocan los DAO, y asi las
 * reglas que mantienen coherentes las marcas de tiempo viven en un solo lugar.
 */
class ActividadesRepositorio(private val db: OllinDatabase, private val resolver: ContentResolver) {

    private val categorias = db.categoriaDao()
    private val habitos = db.habitoDao()
    private val actividades = db.actividadDao()
    private val ambitos = db.ambitoDao()
    private val unidades = db.unidadDao()

    // ---------------- Consultas ----------------

    fun observaCategorias(): Flow<List<Categoria>> = categorias.observaActivas()

    fun observaTodasLasCategorias(): Flow<List<Categoria>> = categorias.observaTodas()

    fun observaAmbitos(): Flow<List<Ambito>> = ambitos.observaTodos()

    fun observaUnidades(): Flow<List<Unidad>> = unidades.observaTodas()

    fun observaActividades(
        texto: String = "",
        estado: EstadoActividad? = null,
        ambitoId: Long? = null,
        categoriaId: Long? = null,
        desde: LocalDate? = null,
        hasta: LocalDate? = null,
        limite: Int = 500
    ): Flow<List<ActividadDetallada>> = actividades.observaDetalladas(
        texto = texto.trim(),
        estado = estado,
        ambitoId = ambitoId,
        categoriaId = categoriaId,
        desde = desde,
        hasta = hasta,
        limite = limite
    )

    fun observaDelDia(dia: LocalDate): Flow<List<ActividadDetallada>> =
        actividades.observaDelDia(dia)

    fun observaEnCurso(): Flow<ActividadDetallada?> = actividades.observaEnCurso()

    fun observaPendientes(hasta: LocalDate = Tiempo.hoy()): Flow<List<ActividadDetallada>> =
        actividades.observaPendientes(hasta)

    fun observaTotalPorCategoria(desde: LocalDate, hasta: LocalDate): Flow<List<TotalCategoria>> =
        actividades.observaTotalPorCategoria(desde, hasta)

    fun observaTotalPorDia(desde: LocalDate, hasta: LocalDate): Flow<List<TotalDia>> =
        actividades.observaTotalPorDia(desde, hasta)

    fun observaTotalPorAmbito(desde: LocalDate, hasta: LocalDate): Flow<List<TotalAmbito>> =
        actividades.observaTotalPorAmbito(desde, hasta)

    fun observaConteoPorEstado(desde: LocalDate, hasta: LocalDate): Flow<List<ConteoEstado>> =
        actividades.observaConteoPorEstado(desde, hasta)

    fun observaTotalPorUnidad(desde: LocalDate, hasta: LocalDate): Flow<List<TotalUnidad>> =
        actividades.observaTotalPorUnidad(desde, hasta)

    fun observaCumplimientoGlobal(desde: LocalDate, hasta: LocalDate): Flow<List<CumplimientoDia>> =
        actividades.observaCumplimientoGlobal(desde, hasta)

    suspend fun actividad(id: Long): Actividad? = actividades.porId(id)

    suspend fun habito(id: Long): Habito? = habitos.porId(id)

    suspend fun categoria(id: Long): Categoria? = categorias.porId(id)

    /**
     * Los habitos con su avance del dia y su racha. La racha se calcula en
     * Kotlin y no en SQL porque depende de que dias toca el habito, y eso vive
     * en la plantilla; SQLite tendria que reconstruir el calendario.
     *
     * [soloActivos] separa dos usos distintos: la pantalla de hoy solo quiere
     * lo que toca hacer, pero la de habitos los administra, y ahi hay que ver
     * tambien los pausados. Si no, pausar uno equivaldria a perderlo: la app no
     * volveria a ensenarlo por ningun lado y nadie podria reactivarlo.
     *
     * El `flowOn` no es decorativo. El bloque de un `combine` corre en el
     * contexto de quien recolecta, y quien recolecta es un `stateIn` sobre
     * `viewModelScope`, o sea el hilo principal. Dentro se agrupan cuatrocientos
     * dias de cumplimientos y se llama a [Rachas.calcula] una vez por habito,
     * que barre hasta mil quinientos dias cada uno; y esto no ocurre una vez,
     * sino cada vez que se inserta o edita cualquier actividad. Sin sacarlo de
     * Main, marcar un habito da un tiron justo en el momento en que la app
     * tiene que sentirse instantanea.
     */
    fun observaHabitosConAvance(
        dia: LocalDate = Tiempo.hoy(),
        soloActivos: Boolean = true
    ): Flow<List<HabitoConAvance>> = combine(
        if (soloActivos) habitos.observaActivos() else habitos.observaTodos(),
        actividades.observaCumplimientosDesde(dia.minusDays(VENTANA_RACHA))
    ) { lista, cumplimientos ->
        val porHabito = cumplimientos.groupBy { it.habitoId }
        lista.map { habito ->
            val historia = porHabito[habito.id].orEmpty()
            val hoy = historia.firstOrNull { it.dia == dia }
            val porDia = historia.associate { it.dia to it.veces }

            // Los dias que cuentan como cumplidos, con la misma vara que usa
            // la racha: un habito con meta de tres no esta hecho con uno.
            val meta = habito.metaDiaria.coerceAtLeast(1)
            val cumplidos = porDia.filterValues { it >= meta }.keys

            val pendiente = CalendarioHabito.pendienteEl(habito, cumplidos, dia)
            val vigente = if (pendiente && habito.frecuencia.esPeriodica) {
                CalendarioHabito.ocurrenciaVigente(habito, cumplidos, dia)
            } else {
                null
            }
            // Solo se busca cuando hoy no toca, que es cuando la pantalla la
            // ensena: recorrer el calendario de cada habito en cada emision
            // se paga en el hilo de fondo, pero se paga.
            val proxima = if (pendiente) {
                null
            } else {
                CalendarioHabito.proximaTras(habito, cumplidos, dia)
            }

            HabitoConAvance(
                habito = habito,
                vecesHoy = hoy?.veces ?: 0,
                minutosHoy = hoy?.minutos ?: 0,
                racha = Rachas.calcula(habito, porDia, dia),
                tocaHoy = pendiente,
                vencidoDesde = vigente?.takeIf { it.isBefore(dia) },
                proxima = proxima
            )
        }
    }.flowOn(Dispatchers.Default)

    // ---------------- Escritura de actividades ----------------

    /**
     * Guarda una actividad dejando coherentes inicio, fin, dia y duracion.
     *
     * Las tres reglas: el dia siempre se deriva del inicio; si hay hora de fin
     * manda el reloj y la duracion se recalcula; si solo hay duracion capturada
     * a mano, se deduce la hora de fin. Nunca se escribe una actividad
     * completada sin duracion, porque toda la analitica suma esa columna.
     */
    suspend fun guarda(actividad: Actividad): Long {
        val normalizada = actividad.coherente()
        return if (normalizada.id == 0L) {
            actividades.inserta(normalizada)
        } else {
            actividades.actualiza(normalizada)
            normalizada.id
        }
    }

    /**
     * Arranca el cronometro. Solo puede haber una actividad corriendo: si ya
     * habia otra, se cierra con la hora de este momento. Dos cronometros a la
     * vez producirian mas minutos de los que tiene el dia.
     */
    suspend fun iniciaAhora(
        titulo: String,
        categoriaId: Long? = null,
        habitoId: Long? = null,
        notas: String? = null,
        unidadId: Long? = null
    ): Long {
        val ahora = Tiempo.ahora()
        cierraLoQueCorra(ahora)
        return actividades.inserta(
            Actividad(
                titulo = titulo.trim(),
                categoriaId = categoriaId,
                habitoId = habitoId,
                estado = EstadoActividad.EN_CURSO,
                inicio = ahora,
                dia = Tiempo.dia(ahora),
                unidadId = unidadId,
                notas = notas?.takeIf { it.isNotBlank() }
            )
        )
    }

    /** Convierte una pendiente en la actividad que corre ahora. */
    suspend fun arranca(id: Long) {
        val actividad = actividades.porId(id) ?: return
        val ahora = Tiempo.ahora()
        cierraLoQueCorra(ahora)
        actividades.actualiza(
            actividad.copy(
                estado = EstadoActividad.EN_CURSO,
                inicio = ahora,
                dia = Tiempo.dia(ahora),
                fin = null,
                duracionMinutos = null,
                actualizadoEn = System.currentTimeMillis()
            )
        )
    }

    /** Cierra la actividad y deja escrita su duracion. */
    suspend fun detiene(id: Long, cantidad: Double? = null): Int {
        val actividad = actividades.porId(id) ?: return 0
        val fin = Tiempo.ahora()
        val minutos = Tiempo.minutosEntre(actividad.inicio, fin)
        actividades.actualiza(
            actividad.copy(
                estado = EstadoActividad.COMPLETADO,
                fin = fin,
                duracionMinutos = minutos,
                cantidad = cantidad ?: actividad.cantidad,
                actualizadoEn = System.currentTimeMillis()
            )
        )
        return minutos
    }

    /** Marca como completada sin haberla cronometrado. */
    suspend fun completa(id: Long, minutos: Int) {
        val actividad = actividades.porId(id) ?: return
        guarda(
            actividad.copy(
                estado = EstadoActividad.COMPLETADO,
                fin = null,
                duracionMinutos = minutos.coerceAtLeast(0)
            )
        )
    }

    suspend fun elimina(id: Long) {
        actividades.porId(id)?.let { actividades.elimina(it) }
    }

    private suspend fun cierraLoQueCorra(momento: Instant) {
        actividades.enCurso().forEach { previa ->
            actividades.actualiza(
                previa.copy(
                    estado = EstadoActividad.COMPLETADO,
                    fin = momento,
                    duracionMinutos = Tiempo.minutosEntre(previa.inicio, momento),
                    actualizadoEn = System.currentTimeMillis()
                )
            )
        }
    }

    // ---------------- Habitos ----------------

    /**
     * Marca un habito como hecho hoy. Deja un registro completado igual que
     * cualquier otro: asi aparece en la bitacora, suma en la analitica y se
     * puede editar despues.
     */
    suspend fun registraHabito(
        habito: Habito,
        minutos: Int? = null,
        dia: LocalDate = Tiempo.hoy()
    ) {
        val duracion = (minutos ?: habito.minutosSugeridos ?: 0).coerceAtLeast(0)
        // Un habito de ayer se ancla al mediodia: es la hora que menos miente
        // cuando ya no se sabe a que hora fue.
        val inicio = if (dia == Tiempo.hoy()) {
            Tiempo.ahora().minusSeconds(duracion * 60L)
        } else {
            Tiempo.instante(dia.atTime(12, 0)).minusSeconds(duracion * 60L)
        }
        actividades.inserta(
            Actividad(
                titulo = habito.nombre,
                categoriaId = habito.categoriaId,
                habitoId = habito.id,
                estado = EstadoActividad.COMPLETADO,
                inicio = inicio,
                fin = inicio.plusSeconds(duracion * 60L),
                dia = dia,
                duracionMinutos = duracion
            )
        )
    }

    /** Deshace el ultimo registro de un habito en un dia. */
    suspend fun deshaceHabito(habitoId: Long, dia: LocalDate = Tiempo.hoy()) {
        actividades.ultimoCumplimiento(habitoId, dia)?.let { actividades.elimina(it) }
    }

    suspend fun guardaHabito(habito: Habito): Long = if (habito.id == 0L) {
        habitos.inserta(habito)
    } else {
        habitos.actualiza(habito)
        habito.id
    }

    suspend fun eliminaHabito(habito: Habito) = habitos.elimina(habito)

    // ---------------- Categorias ----------------

    suspend fun guardaCategoria(categoria: Categoria): Long = if (categoria.id == 0L) {
        categorias.inserta(categoria)
    } else {
        categorias.actualiza(categoria)
        categoria.id
    }

    suspend fun eliminaCategoria(categoria: Categoria) = categorias.elimina(categoria)

    // ---------------- Ambitos y unidades ----------------

    /**
     * Guarda un ambito. Si el nombre ya lo tiene otro —sin importar acentos ni
     * mayusculas—, no escribe nada y devuelve ese otro para poder decir cual
     * estorba: el indice unico solo distingue el texto exacto.
     */
    suspend fun guardaAmbito(ambito: Ambito): Ambito? {
        val clave = ambito.nombre.normalizaClave()
        val choque = ambitos.todos().firstOrNull {
            it.id != ambito.id && it.nombre.normalizaClave() == clave
        }
        if (choque != null) return choque
        if (ambito.id == 0L) {
            ambitos.inserta(ambito.copy(orden = ambitos.siguienteOrden()))
        } else {
            ambitos.actualiza(ambito)
        }
        return null
    }

    /** Sus categorias no se borran: quedan sin ambito, por la llave foranea. */
    suspend fun eliminaAmbito(ambito: Ambito) = ambitos.elimina(ambito)

    suspend fun cuantasCategoriasDelAmbito(ambitoId: Long): Int =
        categorias.cuantasDelAmbito(ambitoId)

    /** Igual que [guardaAmbito]: devuelve la unidad que ya usa ese nombre. */
    suspend fun guardaUnidad(unidad: Unidad): Unidad? {
        val clave = unidad.nombre.normalizaClave()
        val choque = unidades.todas().firstOrNull {
            it.id != unidad.id && it.nombre.normalizaClave() == clave
        }
        if (choque != null) return choque
        if (unidad.id == 0L) {
            unidades.inserta(unidad.copy(orden = unidades.siguienteOrden()))
        } else {
            unidades.actualiza(unidad)
        }
        return null
    }

    /** La cifra de las actividades medidas en ella se queda, sin unidad. */
    suspend fun eliminaUnidad(unidad: Unidad) = unidades.elimina(unidad)

    suspend fun cuantasActividadesConUnidad(unidadId: Long): Int =
        actividades.cuantasConUnidad(unidadId)

    /**
     * Pasa a los ambitos las metas que cambiaste cuando vivian en Ajustes. La
     * migracion a la version 4 dejo Trabajo con id 1 y Actividad fisica con
     * id 2, con las metas por omision; aqui se les pone la tuya. Si alguno ya
     * no existe, esa meta no tiene a donde ir y se descarta.
     */
    suspend fun heredaMetas(metas: MetasHeredadas) {
        // Una meta en cero era la forma de no tener meta.
        metas.trabajoMinutos?.let { minutos ->
            ambitos.porId(1)?.let {
                ambitos.actualiza(
                    it.copy(
                        metaMinutos = minutos.takeIf { m ->
                            m >
                                0
                        }
                    )
                )
            }
        }
        metas.fisicoMinutos?.let { minutos ->
            ambitos.porId(2)?.let {
                ambitos.actualiza(
                    it.copy(
                        metaMinutos = minutos.takeIf { m ->
                            m >
                                0
                        }
                    )
                )
            }
        }
    }

    // ---------------- Archivo ----------------

    fun observaConteoActividades(): Flow<Int> = actividades.observaConteo()

    /**
     * El importador recibe la base entera y no los tres DAO sueltos: necesita
     * abrir una transaccion. Con "reemplazar todo" la importacion borra la
     * bitacora antes de escribir la nueva, y sin transaccion un fallo a media
     * insercion —una restriccion violada, memoria agotada con un libro grande—
     * dejaba la tabla vacia y nada con que repoblarla. No hay de donde
     * recuperarla: la base va cifrada con una llave del Keystore que no se
     * respalda, asi que el unico respaldo real es el .xlsx que se estaba
     * importando.
     */
    suspend fun importa(uri: Uri, opciones: OpcionesImportacion): ResultadoImportacion =
        withContext(Dispatchers.IO) {
            val importador = ImportadorExcel(db)
            resolver.openInputStream(uri)?.use { importador.importa(it, opciones) }
                ?: error("No se pudo abrir el archivo seleccionado")
        }

    /**
     * [configuracion] son los renglones de la hoja Configuracion. Los arma
     * quien tiene las preferencias, no el repositorio, que solo sabe de la base.
     */
    suspend fun exporta(
        uri: Uri,
        esquema: EsquemaExportacion,
        hojas: Set<HojaExportable>,
        configuracion: List<Pair<String, String>> = emptyList()
    ) = withContext(Dispatchers.IO) {
        val datos = DatosExportacion(
            categorias = categorias.todas(),
            habitos = habitos.todos(),
            actividades = actividades.todas(),
            ambitos = ambitos.todos(),
            unidades = unidades.todas(),
            configuracion = configuracion
        )
        abreParaEscribir(uri).use { salida ->
            ExportadorExcel(datos, esquema, hojas).escribeEn(salida)
        }
    }

    /**
     * Abre el destino elegido en el selector del sistema.
     *
     * Se pide "wt" (escribir truncando) porque al sobrescribir un archivo mas
     * grande, sin truncar quedaria la cola del viejo pegada al final y el .xlsx
     * saldria corrupto. Pero no todos los proveedores de documentos soportan
     * ese modo: varios gestores de archivos y los de nube revientan con "wt" y
     * solo aceptan "w". Un archivo recien creado por el selector nace vacio,
     * asi que "w" basta y es preferible a no poder exportar.
     */
    private fun abreParaEscribir(uri: Uri): OutputStream {
        runCatching { resolver.openOutputStream(uri, "wt") }
            .getOrNull()
            ?.let { return it }
        return resolver.openOutputStream(uri, "w")
            ?: error("No se pudo escribir en el archivo seleccionado")
    }

    companion object {
        /** Dias de historia que se leen para calcular rachas. Poco mas de un ano. */
        private const val VENTANA_RACHA = 400L
    }
}
