package com.carlosalbertoxw.ollin.actividades

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.data.excel.DatosExportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.EsquemaExportacion
import com.carlosalbertoxw.ollin.actividades.data.excel.ExportadorExcel
import com.carlosalbertoxw.ollin.actividades.data.excel.HojaExportable
import com.carlosalbertoxw.ollin.actividades.data.excel.ImportadorExcel
import com.carlosalbertoxw.ollin.actividades.data.excel.XlsxLector
import com.carlosalbertoxw.ollin.actividades.data.prefs.Ajustes
import com.carlosalbertoxw.ollin.actividades.data.prefs.AjustesRepositorio
import com.carlosalbertoxw.ollin.actividades.data.prefs.ConfiguracionExportable
import com.carlosalbertoxw.ollin.actividades.data.prefs.aplicaConfiguracion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.time.LocalDate

/**
 * Los ajustes viajan en el respaldo, en la hoja Configuracion, y vuelven al
 * importar. El candado no: un libro sin cifrar no puede quitarlo ni ponerlo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ConfiguracionEnExcelTest {

    private lateinit var db: OllinDatabase
    private lateinit var prefs: AjustesRepositorio

    @Before
    fun abre() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            OllinDatabase::class.java
        ).allowMainThreadQueries().build()
        prefs = AjustesRepositorio(ApplicationProvider.getApplicationContext<Application>())
        prefs.restauraDeFabrica()
    }

    @After
    fun cierra() {
        db.close()
        // El almacen de preferencias es uno por proceso: se deja como estaba.
        prefs.restauraDeFabrica()
    }

    private fun libroCon(configuracion: List<Pair<String, String>>): ByteArray {
        val salida = ByteArrayOutputStream()
        ExportadorExcel(
            DatosExportacion(
                emptyList(),
                emptyList(),
                emptyList(),
                LocalDate.of(2026, 8, 10),
                ambitos = AmbitosDePrueba.TODOS,
                unidades = AmbitosDePrueba.UNIDADES,
                configuracion = configuracion
            ),
            EsquemaExportacion.EXTENDIDO,
            // Aunque se pida lo minimo, la configuracion va siempre.
            setOf(HojaExportable.REGISTROS)
        ).escribeEn(salida)
        return salida.toByteArray()
    }

    @Test
    fun `la configuracion, los ambitos y las unidades van aunque no se elijan`() {
        val libro = XlsxLector.lee(libroCon(emptyList()).inputStream())

        assertNotNull(libro.hoja("Configuracion"))
        assertNotNull(libro.hoja("Ambitos"))
        assertNotNull(libro.hoja("Unidades"))
    }

    @Test
    fun `los ajustes salen como se leen y vuelven igual`() = runTest {
        val propios = Ajustes(
            temaOscuro = false,
            duracionRapidaMinutos = 40,
            muestraCompletadasEnHoy = false,
            recordatorios = false,
            esquema = EsquemaExportacion.COMPACTO
        )
        val filas = ConfiguracionExportable.filas(propios)
        assertTrue(ConfiguracionExportable.TEMA to "Claro" in filas)
        // El candado no viaja: nada de bloqueo, PIN ni huella en la hoja.
        assertTrue(
            filas.none { (ajuste, _) ->
                listOf("pin", "bloqueo", "candado", "huella").any { it in ajuste.lowercase() }
            }
        )

        val resultado = ImportadorExcel(db).importa(libroCon(filas).inputStream())
        assertTrue("Configuracion" in resultado.hojasLeidas)

        val aplicados = prefs.aplicaConfiguracion(resultado.configuracion)

        assertEquals(filas.size, aplicados.size)
        val leidos = prefs.ajustes.first()
        assertEquals(false, leidos.temaOscuro)
        assertEquals(40, leidos.duracionRapidaMinutos)
        assertFalse(leidos.muestraCompletadasEnHoy)
        assertFalse(leidos.recordatorios)
        assertEquals(EsquemaExportacion.COMPACTO, leidos.esquema)
    }

    @Test
    fun `lo que no se entiende se deja como estaba`() = runTest {
        val aplicados = prefs.aplicaConfiguracion(
            mapOf(
                "tema" to "morado",
                "Duración al marcar sin cronómetro (min)" to "0",
                "Un ajuste que no existe" to "Sí"
            )
        )

        assertTrue(aplicados.isEmpty())
        assertEquals(Ajustes().duracionRapidaMinutos, prefs.ajustes.first().duracionRapidaMinutos)
    }
}
