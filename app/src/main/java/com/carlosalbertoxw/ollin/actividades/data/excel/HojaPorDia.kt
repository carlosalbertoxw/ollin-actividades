package com.carlosalbertoxw.ollin.actividades.data.excel

import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo

/* La hoja Por dia del libro que arma ExportadorExcel. */

internal fun ExportadorExcel.hojaPorDia(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf(Celda.Texto("Tiempo por dia", Estilo.TITULO))
    filas += listOf(
        Celda.Texto(
            "Solo cuenta lo completado: lo pendiente todavia no ocurrio.",
            Estilo.TENUE
        )
    )
    filas += listOf(Celda.Vacia)
    filas += listOf("Dia", "Minutos", "Horas", "Sesiones")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    val primeraFilaDatos = filas.size + 1
    datos.diasConRegistro.forEach { dia ->
        val n = filas.size + 1
        val minutos = datos.minutosDelDia(dia)
        filas += listOf(
            Celda.Fecha(dia),
            Celda.Formula(
                sumaMinutos("\$A$n"),
                cache = minutos.toDouble(),
                estilo = Estilo.ENTERO
            ),
            Celda.Formula("B$n/60", cache = minutos / 60.0, estilo = Estilo.DECIMAL),
            Celda.Formula(
                cuentaSesiones("\$A$n"),
                cache = datos.sesionesDelDia(dia).toDouble(),
                estilo = Estilo.ENTERO
            )
        )
    }

    if (datos.diasConRegistro.isNotEmpty()) {
        val ultima = filas.size
        filas += listOf(
            Celda.Texto("Total", Estilo.SUBTITULO),
            Celda.Formula(
                "SUM(B$primeraFilaDatos:B$ultima)",
                cache = datos.minutosTotales.toDouble(),
                estilo = Estilo.ENTERO_TOTAL
            ),
            Celda.Formula(
                "SUM(C$primeraFilaDatos:C$ultima)",
                cache = datos.minutosTotales / 60.0,
                // Con formato entero el total de horas se veria redondeado.
                estilo = Estilo.DECIMAL
            ),
            Celda.Formula(
                "SUM(D$primeraFilaDatos:D$ultima)",
                cache = datos.completadas.size.toDouble(),
                estilo = Estilo.ENTERO_TOTAL
            )
        )
    }

    return Hoja(
        nombre = "Por dia",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 14.0),
            AnchoColumna(2, 12.0),
            AnchoColumna(3, 10.0),
            AnchoColumna(4, 12.0)
        ),
        congelarTrasFila = 4
    )
}

// -------------------------------------------------------- Por categoria
