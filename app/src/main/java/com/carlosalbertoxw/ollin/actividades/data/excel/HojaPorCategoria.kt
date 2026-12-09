package com.carlosalbertoxw.ollin.actividades.data.excel

import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo

/* La hoja Por categoria del libro que arma ExportadorExcel. */

internal fun ExportadorExcel.hojaPorCategoria(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf(Celda.Texto("Tiempo por categoria", Estilo.TITULO))
    filas += listOf(
        Celda.Texto(
            "El ultimo renglon junta lo que quedo sin categoria.",
            Estilo.TENUE
        )
    )
    filas += listOf(Celda.Vacia)
    filas += listOf("Categoria", "Ambito", "Minutos", "Horas", "Sesiones", "% del total")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    val primeraFilaDatos = filas.size + 1
    val total = datos.minutosTotales.coerceAtLeast(1)

    // Solo las categorias que aparecen: una lista con veinte ceros no dice
    // nada y esconde las cuatro que si importan.
    datos.categorias
        .map { it to datos.minutosDeCategoria(it.id) }
        .filter { (_, minutos) -> minutos > 0 }
        .sortedByDescending { (_, minutos) -> minutos }
        .forEach { (categoria, minutos) ->
            filas +=
                filaCategoria(categoria, minutos, filas.size + 1, total)
        }

    val sueltas = datos.minutosDeCategoria(null)
    if (sueltas > 0) filas += filaCategoria(null, sueltas, filas.size + 1, total)

    if (filas.size >= primeraFilaDatos) {
        val ultima = filas.size
        filas += listOf(
            Celda.Texto("Total", Estilo.SUBTITULO),
            Celda.Vacia,
            Celda.Formula(
                "SUM(C$primeraFilaDatos:C$ultima)",
                cache = datos.minutosTotales.toDouble(),
                estilo = Estilo.ENTERO_TOTAL
            ),
            Celda.Formula(
                "SUM(D$primeraFilaDatos:D$ultima)",
                cache = datos.minutosTotales / 60.0,
                estilo = Estilo.DECIMAL
            ),
            Celda.Formula(
                "SUM(E$primeraFilaDatos:E$ultima)",
                cache = datos.completadas.size.toDouble(),
                estilo = Estilo.ENTERO_TOTAL
            ),
            Celda.Formula(
                "SUM(F$primeraFilaDatos:F$ultima)",
                cache = 1.0,
                estilo = Estilo.PORCENTAJE_TOTAL
            )
        )
    }

    return Hoja(
        nombre = "Por categoria",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 26.0),
            AnchoColumna(2, 18.0),
            AnchoColumna(3, 12.0),
            AnchoColumna(4, 10.0),
            AnchoColumna(5, 12.0),
            AnchoColumna(6, 12.0)
        ),
        congelarTrasFila = 4
    )
}

private fun ExportadorExcel.filaCategoria(
    categoria: Categoria?,
    minutos: Int,
    fila: Int,
    total: Int
): List<Celda> {
    // Lo que no tiene categoria sale con la celda vacia en Registros, y a una
    // celda vacia no la encuentra el nombre del renglon: hay que preguntar
    // literalmente por el vacio. Sin esto la fila mostraria cero en cuanto
    // Excel recalculara, que es de entrada por `fullCalcOnLoad`. El nombre va
    // como literal: tal cual seria un patron, y «Lectura*» sumaria tambien
    // «Lectura tecnica».
    val criterio = if (categoria != null) Ooxml.criterioLiteral("\$A$fila") else "\"\""

    return listOf(
        Celda.Texto(categoria?.nombre ?: "(sin categoria)"),
        Celda.Texto(datos.nombreAmbito(categoria?.ambitoId)),
        Celda.Formula(
            sumaMinutos(criterio, columna = colCategoria),
            cache = minutos.toDouble(),
            estilo = Estilo.ENTERO
        ),
        Celda.Formula("C$fila/60", cache = minutos / 60.0, estilo = Estilo.DECIMAL),
        Celda.Formula(
            cuentaSesiones(criterio, columna = colCategoria),
            cache = datos.sesionesDeCategoria(categoria?.id).toDouble(),
            estilo = Estilo.ENTERO
        ),
        Celda.Formula(
            "IFERROR(C$fila/${totalMinutosFormula()},0)",
            cache = minutos.toDouble() / total,
            estilo = Estilo.PORCENTAJE
        )
    )
}

/**
 * El porcentaje se saca contra el total de Registros y no contra la suma de
 * la propia hoja: asi sigue siendo correcto aunque borres renglones de aqui.
 */
private fun ExportadorExcel.totalMinutosFormula(): String =
    "SUMIFS(${rango(colMinutos)},${rango(colEstado)},\"$completado\")"

// ------------------------------------------------------------- Habitos
