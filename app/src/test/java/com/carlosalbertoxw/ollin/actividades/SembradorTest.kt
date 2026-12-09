package com.carlosalbertoxw.ollin.actividades

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.data.db.Sembrador
import com.carlosalbertoxw.ollin.actividades.data.db.Semilla
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * El catalogo inicial corre en cada arranque. Si dejara de ser idempotente,
 * abrir la app dos veces duplicaria las dieciseis categorias.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SembradorTest {

    private lateinit var db: OllinDatabase
    private lateinit var sembrador: Sembrador

    @Before
    fun abre() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            OllinDatabase::class.java
        ).allowMainThreadQueries().build()
        sembrador = Sembrador(db.categoriaDao(), db.ambitoDao(), db.unidadDao())
    }

    @After
    fun cierra() = db.close()

    @Test
    fun `la primera vez deja el catalogo completo y en orden`() = runTest {
        sembrador.sembrarSiHaceFalta()

        val catalogo = db.categoriaDao().todas()
        assertEquals(Semilla.CATEGORIAS.size, catalogo.size)
        assertEquals(
            Semilla.CATEGORIAS.map {
                it.nombre
            }.toSet(),
            catalogo.map { it.nombre }.toSet()
        )
        // El orden es el de la plantilla: agrupa por ambito y eso se ve al elegir.
        assertEquals(Semilla.CATEGORIAS.first().nombre, catalogo.minByOrNull { it.orden }!!.nombre)
    }

    @Test
    fun `los cuatro ambitos nacen con sus categorias`() = runTest {
        sembrador.sembrarSiHaceFalta()

        val ambitos = db.ambitoDao().todos()
        assertEquals(Semilla.AMBITOS.map { it.nombre }, ambitos.map { it.nombre })
        val usados = db.categoriaDao().todas().map { it.ambitoId }.toSet()
        assertEquals("Ninguna queda sin ambito", ambitos.map { it.id }.toSet(), usados)
        // Las dos metas que antes vivian en Ajustes, con sus mismos valores.
        val metas = ambitos.associate { it.nombre to it.metaMinutos }
        assertEquals(300, metas["Trabajo"])
        assertEquals(30, metas["Actividad física"])
    }

    @Test
    fun `las unidades de siempre quedan sembradas`() = runTest {
        sembrador.sembrarSiHaceFalta()

        val unidades = db.unidadDao().todas()
        assertEquals(Semilla.UNIDADES.map { it.nombre }, unidades.map { it.nombre })
        assertEquals("km", unidades.first().abreviatura)
        assertEquals(2, unidades.first().decimales)
    }

    @Test
    fun `todas nacen con color, para que la analitica no pinte huecos`() = runTest {
        sembrador.sembrarSiHaceFalta()

        assertTrue(db.categoriaDao().todas().all { !it.colorHex.isNullOrBlank() })
    }

    @Test
    fun `sembrar dos veces no duplica nada`() = runTest {
        sembrador.sembrarSiHaceFalta()
        sembrador.sembrarSiHaceFalta()

        assertEquals(Semilla.CATEGORIAS.size, db.categoriaDao().cuenta())
    }

    /**
     * Quien ya borro casi todo el catalogo no quiere que se lo devuelvan al
     * abrir la app: basta con que quede una categoria para no volver a sembrar.
     */
    @Test
    fun `con una sola categoria propia ya no siembra`() = runTest {
        db.categoriaDao().inserta(Categoria(nombre = "La mia"))

        sembrador.sembrarSiHaceFalta()

        assertEquals(1, db.categoriaDao().cuenta())
        assertEquals("La mia", db.categoriaDao().todas().single().nombre)
        // Tampoco ambitos ni unidades: quien ya tiene catalogo decidio el suyo.
        assertEquals(0, db.ambitoDao().cuenta())
        assertEquals(0, db.unidadDao().cuenta())
    }
}
