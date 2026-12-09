package com.carlosalbertoxw.ollin.actividades

import com.carlosalbertoxw.ollin.actividades.data.db.Ambito
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.data.db.Unidad
import com.carlosalbertoxw.ollin.actividades.domain.model.IconoAmbito

/**
 * Los cuatro ambitos y dos de las unidades de fabrica, con los ids que les da
 * la migracion a la version 4. Sirven para armar libros y bases de prueba sin
 * repetir en cada archivo como se llaman y como se ven.
 */
object AmbitosDePrueba {

    val TRABAJO = Ambito(
        id = 1,
        nombre = "Trabajo",
        colorHex = "#3D6DB5",
        icono = IconoAmbito.MALETIN,
        metaMinutos = 300,
        orden = 0
    )
    val FISICO = Ambito(
        id = 2,
        nombre = "Actividad física",
        colorHex = "#2F9E6E",
        icono = IconoAmbito.CORRER,
        metaMinutos = 30,
        orden = 1
    )
    val HABITO = Ambito(
        id = 3,
        nombre = "Hábito",
        colorHex = "#E9A13B",
        icono = IconoAmbito.REPETIR,
        orden = 2
    )
    val PERSONAL = Ambito(
        id = 4,
        nombre = "Personal",
        colorHex = "#C4453F",
        icono = IconoAmbito.MEDITAR,
        orden = 3
    )
    val TODOS = listOf(TRABAJO, FISICO, HABITO, PERSONAL)

    val KILOMETROS = Unidad(id = 1, nombre = "Kilómetros", abreviatura = "km", decimales = 2)
    val REPETICIONES = Unidad(id = 4, nombre = "Repeticiones", abreviatura = "reps", orden = 3)
    val UNIDADES = listOf(KILOMETROS, REPETICIONES)

    /** Los deja en la base, como los dejaria el arranque. */
    suspend fun siembraEn(db: OllinDatabase) {
        TODOS.forEach { db.ambitoDao().inserta(it) }
        UNIDADES.forEach { db.unidadDao().inserta(it) }
    }

    /** El nombre del ambito de una categoria guardada, o nulo si no tiene. */
    suspend fun nombreDelAmbito(db: OllinDatabase, categoria: Categoria): String? =
        categoria.ambitoId?.let { db.ambitoDao().porId(it)?.nombre }
}
