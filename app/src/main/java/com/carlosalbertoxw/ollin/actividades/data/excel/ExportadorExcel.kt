package com.carlosalbertoxw.ollin.actividades.data.excel

import com.carlosalbertoxw.ollin.actividades.data.db.Actividad
import com.carlosalbertoxw.ollin.actividades.domain.model.EstadoActividad
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import java.io.OutputStream

/**
 * Convierte la bitacora de Ollin en un libro de Excel.
 *
 * Las hojas de analisis llevan formulas reales (SUMIFS, COUNTIFS) apuntando a
 * Registros, ademas del valor ya calculado como cache. Asi la hoja se ve
 * correcta al abrirla en cualquier visor y sigue viva si editas un renglon a
 * mano: cambias unos minutos y los totales se mueven solos.
 */
class ExportadorExcel(
    internal val datos: DatosExportacion,
    private val esquema: EsquemaExportacion,
    seleccion: Set<HojaExportable>
) {

    private val hojasElegidas = HojaExportable.normaliza(seleccion)

    // Referencias a columnas de Registros, resueltas segun el esquema.
    private val colFecha = Ooxml.letraColumna(esquema.columnaFecha)
    internal val colCategoria = Ooxml.letraColumna(esquema.columnaCategoria)
    internal val colEstado = Ooxml.letraColumna(esquema.columnaEstado)
    internal val colMinutos = Ooxml.letraColumna(esquema.columnaMinutos)

    /** Nunca menor que 2: un rango "A2:A1" es invalido aunque no haya datos. */
    private val ultimaFila = maxOf(datos.ultimaFilaRegistros, 2)

    internal val completado = EstadoActividad.COMPLETADO.etiqueta

    fun escribeEn(salida: OutputStream) {
        val hojas = buildList {
            // El orden de las pestañas sigue el de lectura natural: primero el
            // resumen, luego el detalle, y los catalogos al final.
            if (HojaExportable.POR_DIA in hojasElegidas) add(hojaPorDia())
            if (HojaExportable.POR_CATEGORIA in hojasElegidas) add(hojaPorCategoria())
            if (HojaExportable.HABITOS in hojasElegidas) add(hojaHabitos())
            add(hojaRegistros())
            if (HojaExportable.CATEGORIAS in hojasElegidas) add(hojaCategorias())
            if (HojaExportable.AMBITOS in hojasElegidas) add(hojaAmbitos())
            if (HojaExportable.UNIDADES in hojasElegidas) add(hojaUnidades())
            if (HojaExportable.CONFIGURACION in hojasElegidas) add(hojaConfiguracion())
            if (HojaExportable.DICCIONARIOS in hojasElegidas) add(hojaDiccionarios())
        }
        XlsxEscritor(hojas).escribeEn(salida)
    }

    // ------------------------------------------------------------ Registros

    private fun hojaRegistros(): Hoja {
        val columnas = esquema.columnas
        val filas = mutableListOf<List<Celda>>()
        filas += columnas.map { Celda.Texto(it, Estilo.ENCABEZADO) }

        datos.actividadesOrdenadas.forEach { a ->
            filas += when (esquema) {
                EsquemaExportacion.EXTENDIDO -> filaExtendida(a)
                EsquemaExportacion.COMPACTO -> filaCompacta(a)
            }
        }

        return Hoja(
            nombre = "Registros",
            filas = filas,
            anchos = anchosRegistros(),
            congelarTrasFila = 1,
            validaciones = if (HojaExportable.DICCIONARIOS in hojasElegidas) {
                validaciones()
            } else {
                emptyList()
            },
            // Tabla de Excel de verdad: el filtro y el formato crecen solos al
            // agregar renglones a mano.
            tabla = TablaExcel(
                nombre = "tblRegistros",
                rango = "A1:${Ooxml.letraColumna(columnas.size)}$ultimaFila",
                encabezados = columnas
            )
        )
    }

    private fun filaExtendida(a: Actividad): List<Celda> = listOf(
        Celda.Fecha(a.dia),
        Celda.Texto(a.titulo),
        Celda.Texto(datos.nombreCategoria(a.categoriaId)),
        Celda.Texto(datos.etiquetaAmbito(a.categoriaId)),
        Celda.Texto(a.estado.etiqueta),
        Celda.Hora(Tiempo.local(a.inicio).toLocalTime()),
        a.fin?.let { Celda.Hora(Tiempo.local(it).toLocalTime()) } ?: Celda.Vacia,
        Celda.Numero((a.duracionMinutos ?: 0).toDouble(), Estilo.ENTERO),
        a.cantidad?.let { Celda.Numero(it, Estilo.DECIMAL) } ?: Celda.Vacia,
        Celda.Texto(datos.nombreUnidad(a.unidadId)),
        Celda.Texto(datos.nombreHabito(a.habitoId)),
        Celda.Texto(a.notas.orEmpty())
    )

    private fun filaCompacta(a: Actividad): List<Celda> = listOf(
        Celda.Fecha(a.dia),
        Celda.Texto(a.titulo),
        Celda.Texto(datos.nombreCategoria(a.categoriaId)),
        Celda.Texto(a.estado.etiqueta),
        Celda.Numero((a.duracionMinutos ?: 0).toDouble(), Estilo.ENTERO)
    )

    private fun anchosRegistros(): List<AnchoColumna> = when (esquema) {
        EsquemaExportacion.EXTENDIDO -> listOf(
            AnchoColumna(1, 12.0), AnchoColumna(2, 30.0), AnchoColumna(3, 22.0),
            AnchoColumna(4, 16.0), AnchoColumna(5, 13.0), AnchoColumna(6, 9.0),
            AnchoColumna(7, 9.0), AnchoColumna(8, 10.0), AnchoColumna(9, 11.0),
            AnchoColumna(10, 14.0), AnchoColumna(11, 22.0), AnchoColumna(12, 34.0)
        )

        EsquemaExportacion.COMPACTO -> listOf(
            AnchoColumna(1, 12.0),
            AnchoColumna(2, 32.0),
            AnchoColumna(3, 22.0),
            AnchoColumna(4, 13.0),
            AnchoColumna(5, 10.0)
        )
    }

    /**
     * Desplegables sobre las columnas de catalogo. El rango llega mas abajo que
     * el ultimo dato para que los renglones que agregues a mano tambien los
     * traigan.
     */
    internal fun validaciones(): List<ValidacionLista> {
        val fin = maxOf(ultimaFila, 2_000)
        val lista = mutableListOf(
            ValidacionLista(
                "${colCategoria}2:$colCategoria$fin",
                Ooxml.refHoja("Diccionarios", "\$A\$2:\$A\$${datos.categorias.size + 1}")
            ),
            ValidacionLista(
                "${colEstado}2:$colEstado$fin",
                Ooxml.refHoja("Diccionarios", "\$C\$2:\$C\$${EstadoActividad.entries.size + 1}")
            )
        )
        if (esquema == EsquemaExportacion.EXTENDIDO) {
            val colAmbito = Ooxml.letraColumna(esquema.indiceDe("Ambito"))
            val colUnidad = Ooxml.letraColumna(esquema.indiceDe("Unidad"))
            lista += ValidacionLista(
                "${colAmbito}2:$colAmbito$fin",
                Ooxml.refHoja("Diccionarios", "\$B\$2:\$B\$${maxOf(datos.ambitos.size, 1) + 1}")
            )
            lista += ValidacionLista(
                "${colUnidad}2:$colUnidad$fin",
                Ooxml.refHoja("Diccionarios", "\$D\$2:\$D\$${maxOf(datos.unidades.size, 1) + 1}")
            )
        }
        return lista
    }

    // -------------------------------------------------------------- Por dia

    /** Rango absoluto de una columna de Registros, de la fila 2 a la ultima. */
    internal fun rango(columna: String): String =
        Ooxml.refHoja("Registros", "\$$columna\$2:\$$columna\$$ultimaFila")

    /**
     * Suma de minutos de lo completado que coincide con [criterio]. Por omision
     * cruza contra la fecha, que es como agrupa la hoja Por dia.
     */
    internal fun sumaMinutos(criterio: String, columna: String = colFecha): String =
        "SUMIFS(${rango(colMinutos)},${rango(columna)},$criterio," +
            "${rango(colEstado)},\"$completado\")"

    internal fun cuentaSesiones(criterio: String, columna: String = colFecha): String =
        "COUNTIFS(${rango(columna)},$criterio,${rango(colEstado)},\"$completado\")"
}
