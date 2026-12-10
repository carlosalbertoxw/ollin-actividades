package com.carlosalbertoxw.ollin.actividades.data.excel

import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.db.Habito
import com.carlosalbertoxw.ollin.actividades.domain.model.EstadoActividad
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo

/* Habitos, Categorias, Ambitos, Unidades, Configuracion y Diccionarios del libro que arma ExportadorExcel. */

internal fun ExportadorExcel.hojaHabitos(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf(Celda.Texto("Habitos", Estilo.TITULO))
    filas += listOf(
        Celda.Texto(
            "La racha se calcula como en la app: los dias que el habito no toca " +
                "no la rompen, y el dia de hoy es de cortesia hasta que termine. " +
                "\"Cuenta desde\" es el dia en que arranca el ciclo de las cadencias " +
                "periodicas: si lo cambias, se recorre el calendario del habito. " +
                "\"Si se hace tarde\" decide si el siguiente ciclo se cuenta desde esa " +
                "fecha fija o desde el dia en que se cumplio.",
            Estilo.TENUE
        )
    )
    filas += listOf(Celda.Vacia)
    filas += listOf(
        "Habito", "Categoria", "Cadencia", "Cuenta desde", "Si se hace tarde",
        "Recordatorio", "Meta diaria", "Minutos sugeridos", "Activo", "Cumplimientos",
        "Racha actual", "Mejor racha", "Unidad de racha", "Notas"
    ).map { Celda.Texto(it, Estilo.ENCABEZADO) }

    datos.habitos.forEach { habito ->
        val racha = datos.racha(habito)
        filas += listOf(
            Celda.Texto(habito.nombre),
            Celda.Texto(datos.nombreCategoria(habito.categoriaId)),
            Celda.Texto(habito.cadencia()),
            // Solo las cadencias periodicas cuentan desde un ancla; para
            // las demas la columna seria un dato que no gobierna nada.
            if (habito.frecuencia.esPeriodica) {
                Celda.Fecha(habito.anclaEfectiva())
            } else {
                Celda.Vacia
            },
            // Igual que el ancla: solo gobierna algo en las periodicas.
            if (habito.frecuencia.esPeriodica) {
                Celda.Texto(habito.modoCiclo.etiqueta)
            } else {
                Celda.Vacia
            },
            // Como texto y no como hora de Excel: la columna se lee y se
            // edita a mano, y "08:00" no deja lugar a dudas. Una hora
            // serializada como fraccion de dia sale como 0.333 en cualquier
            // visor que no herede el formato.
            habito.horaRecordatorio
                ?.let { Celda.Texto(Tiempo.horaLocal(it)) }
                ?: Celda.Vacia,
            Celda.Numero(habito.metaDiaria.toDouble(), Estilo.ENTERO),
            habito.minutosSugeridos?.let { Celda.Numero(it.toDouble(), Estilo.ENTERO) }
                ?: Celda.Vacia,
            Celda.Booleano(habito.activo),
            Celda.Numero(datos.cumplimientos(habito).toDouble(), Estilo.ENTERO),
            Celda.Numero(racha.actual.toDouble(), Estilo.ENTERO),
            Celda.Numero(racha.mejor.toDouble(), Estilo.ENTERO),
            Celda.Texto(racha.unidad),
            Celda.Texto(habito.notas.orEmpty())
        )
    }

    return Hoja(
        nombre = "Habitos",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 26.0), AnchoColumna(2, 22.0), AnchoColumna(3, 22.0),
            AnchoColumna(4, 14.0), AnchoColumna(5, 18.0), AnchoColumna(6, 13.0),
            AnchoColumna(7, 12.0), AnchoColumna(8, 16.0), AnchoColumna(9, 9.0),
            AnchoColumna(10, 14.0), AnchoColumna(11, 13.0), AnchoColumna(12, 13.0),
            AnchoColumna(13, 15.0), AnchoColumna(14, 30.0)
        ),
        congelarTrasFila = 4
    )
}

// ---------------------------------------------------------- Categorias

internal fun ExportadorExcel.hojaCategorias(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf("Categoria", "Ambito", "Color", "Archivada", "Orden")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    datos.categorias.forEach { categoria ->
        filas += listOf(
            Celda.Texto(categoria.nombre),
            Celda.Texto(datos.nombreAmbito(categoria.ambitoId)),
            Celda.Texto(categoria.colorHex.orEmpty()),
            Celda.Booleano(categoria.archivada),
            Celda.Numero(categoria.orden.toDouble(), Estilo.ENTERO)
        )
    }

    return Hoja(
        nombre = "Categorias",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 26.0),
            AnchoColumna(2, 18.0),
            AnchoColumna(3, 12.0),
            AnchoColumna(4, 12.0),
            AnchoColumna(5, 9.0)
        ),
        congelarTrasFila = 1,
        autoFiltro = "A1:E${maxOf(filas.size, 2)}"
    )
}

// ------------------------------------------------------------- Ambitos

/**
 * Lo que Diccionarios no alcanza a decir de un ambito: su color, su icono y
 * su meta. Sin esta hoja, un respaldo devolveria los ambitos con su nombre
 * y nada mas.
 */
internal fun ExportadorExcel.hojaAmbitos(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf("Ambito", "Color", "Icono", "Meta (min)", "Orden")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    datos.ambitos.forEach { ambito ->
        filas += listOf(
            Celda.Texto(ambito.nombre),
            Celda.Texto(ambito.colorHex.orEmpty()),
            Celda.Texto(ambito.icono.name),
            ambito.metaMinutos?.let { Celda.Numero(it.toDouble(), Estilo.ENTERO) }
                ?: Celda.Vacia,
            Celda.Numero(ambito.orden.toDouble(), Estilo.ENTERO)
        )
    }

    return Hoja(
        nombre = "Ambitos",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 24.0),
            AnchoColumna(2, 12.0),
            AnchoColumna(3, 14.0),
            AnchoColumna(4, 12.0),
            AnchoColumna(5, 9.0)
        ),
        congelarTrasFila = 1
    )
}

// ------------------------------------------------------------ Unidades

internal fun ExportadorExcel.hojaUnidades(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf("Unidad", "Abreviatura", "Decimales", "Orden")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    datos.unidades.forEach { unidad ->
        filas += listOf(
            Celda.Texto(unidad.nombre),
            Celda.Texto(unidad.abreviatura),
            Celda.Numero(unidad.decimales.toDouble(), Estilo.ENTERO),
            Celda.Numero(unidad.orden.toDouble(), Estilo.ENTERO)
        )
    }

    return Hoja(
        nombre = "Unidades",
        filas = filas,
        anchos = listOf(
            AnchoColumna(1, 22.0),
            AnchoColumna(2, 14.0),
            AnchoColumna(3, 11.0),
            AnchoColumna(4, 9.0)
        ),
        congelarTrasFila = 1
    )
}

// -------------------------------------------------------- Configuracion

internal fun ExportadorExcel.hojaConfiguracion(): Hoja {
    val filas = mutableListOf<List<Celda>>()
    filas += listOf("Ajuste", "Valor").map { Celda.Texto(it, Estilo.ENCABEZADO) }
    datos.configuracion.forEach { (ajuste, valor) ->
        filas += listOf(Celda.Texto(ajuste), Celda.Texto(valor))
    }
    return Hoja(
        nombre = "Configuracion",
        filas = filas,
        anchos = listOf(AnchoColumna(1, 40.0), AnchoColumna(2, 40.0)),
        congelarTrasFila = 1
    )
}

// --------------------------------------------------------- Diccionarios

/**
 * Una columna por catalogo. Las validaciones de Registros apuntan aqui, asi
 * que el orden de las columnas —A categorias, B ambitos, C estados, D
 * unidades, E habitos— no se puede cambiar sin tocar [validaciones].
 */
internal fun ExportadorExcel.hojaDiccionarios(): Hoja {
    val columnas = listOf(
        datos.categorias.map { it.nombre },
        datos.ambitos.map { it.nombre },
        EstadoActividad.entries.map { it.etiqueta },
        datos.unidades.map { it.nombre },
        datos.habitos.map { it.nombre }
    )

    val filas = mutableListOf<List<Celda>>()
    filas += listOf("Categorias", "Ambitos", "Estados", "Unidades", "Habitos")
        .map { Celda.Texto(it, Estilo.ENCABEZADO) }

    val alto = columnas.maxOfOrNull { it.size } ?: 0
    repeat(alto) { i ->
        filas += columnas.map { lista ->
            lista.getOrNull(i)?.let { Celda.Texto(it) } ?: Celda.Vacia
        }
    }

    return Hoja(
        nombre = "Diccionarios",
        filas = filas,
        anchos = (1..5).map { AnchoColumna(it, 22.0) },
        congelarTrasFila = 1
    )
}

// -------------------------------------------------------------- comunes
