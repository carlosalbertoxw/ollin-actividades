package com.carlosalbertoxw.ollin.actividades

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.carlosalbertoxw.ollin.actividades.data.db.Migraciones
import com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase
import com.carlosalbertoxw.ollin.actividades.domain.model.IconoAmbito
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * La migracion de la 3 a la 4 corrida de verdad, en la JVM y en cada PR.
 *
 * Es la que mas puede romper: reconstruye `categoria` y `actividad` para
 * cambiar el ambito y la unidad fijos por referencias a sus tablas nuevas.
 * Arma una base de la version 3 tal como la describe `3.json` —el mismo
 * `CREATE` y la misma huella en `room_master_table`—, le escribe una bitacora
 * con un poco de todo y la abre con la version actual. Room migra y compara
 * el resultado contra las entidades; despues se revisa renglon por renglon.
 *
 * Lo que mas importa vigilar: soltar la tabla `categoria` vieja no debe dejar
 * sin categoria a las actividades ni a los habitos. Si las llaves foraneas
 * estuvieran encendidas durante la migracion, el `DROP` dispararia su
 * `SET NULL` y la bitacora entera quedaria sin clasificar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MigracionDeAmbitosTest {

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val carpeta: File by lazy {
        val ruta = "schemas/com.carlosalbertoxw.ollin.actividades.data.db.OllinDatabase"
        listOf(File(ruta), File("app/$ruta")).first { it.isDirectory }
    }

    private fun creaBaseEnVersion3(nombre: String) {
        val archivo = app.getDatabasePath(nombre)
        archivo.parentFile?.mkdirs()
        archivo.delete()
        val base = JSONObject(File(carpeta, "3.json").readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(archivo, null)
        try {
            val entidades = base.getJSONArray("entities")
            for (i in 0 until entidades.length()) {
                val entidad = entidades.getJSONObject(i)
                val tabla = entidad.getString("tableName")
                db.execSQL(entidad.getString("createSql").replace("\${TABLE_NAME}", tabla))
                val indices = entidad.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(
                        indices.getJSONObject(j).getString("createSql")
                            .replace("\${TABLE_NAME}", tabla)
                    )
                }
            }
            val preparacion = base.getJSONArray("setupQueries")
            for (i in 0 until preparacion.length()) db.execSQL(preparacion.getString(i))

            db.execSQL(
                "INSERT INTO categoria (id, nombre, ambito, colorHex, archivada, orden) VALUES " +
                    "(1, 'Enfoque profundo', 'TRABAJO', '#3D6DB5', 0, 0), " +
                    "(2, 'Correr', 'FISICO', NULL, 0, 1), " +
                    "(3, 'Lectura', 'HABITO', '#E9A13B', 0, 2), " +
                    "(4, 'Familia', 'PERSONAL', NULL, 1, 3)"
            )
            db.execSQL(
                "INSERT INTO habito (id, nombre, categoriaId, frecuencia, metaDiaria, " +
                    "metaSemanal, diasSemana, intervaloDias, intervaloMeses, modoCiclo, activo, " +
                    "orden, creadoEn) VALUES " +
                    "(1, 'Leer', 3, 'DIARIA', 1, 5, 127, 15, 1, 'CALENDARIO', 1, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO actividad (id, titulo, categoriaId, estado, inicio, fin, dia, " +
                    "duracionMinutos, cantidad, unidad, habitoId, notas, creadoEn, " +
                    "actualizadoEn) VALUES " +
                    "(1, 'Correr 5 km', 2, 'COMPLETADO', 1000, 2000, 20000, 32, 5.25, " +
                    "'KILOMETROS', NULL, NULL, 0, 0), " +
                    "(2, 'Leer', 3, 'COMPLETADO', 3000, 4000, 20000, 20, 30, 'PAGINAS', 1, " +
                    "'Capítulo 4', 0, 0), " +
                    "(3, 'Junta', 1, 'PENDIENTE', 5000, NULL, 20001, NULL, NULL, 'NINGUNA', " +
                    "NULL, NULL, 0, 0)"
            )
            db.version = 3
        } finally {
            db.close()
        }
    }

    @Test
    fun `una base de la version 3 abre en la actual sin perder nada`() = runTest {
        val nombre = "migracion-3-a-4.db"
        creaBaseEnVersion3(nombre)

        val room = Room.databaseBuilder(app, OllinDatabase::class.java, nombre)
            .addMigrations(*Migraciones.TODAS)
            .allowMainThreadQueries()
            .build()
        try {
            // El primer acceso abre la base: migra y valida el esquema.
            val ambitos = room.ambitoDao().todos().associateBy { it.id }
            assertEquals(
                listOf("Trabajo", "Actividad física", "Hábito", "Personal"),
                ambitos.values.sortedBy { it.orden }.map { it.nombre }
            )
            assertEquals(IconoAmbito.MALETIN, ambitos.getValue(1).icono)
            assertEquals(300, ambitos.getValue(1).metaMinutos)
            assertEquals(30, ambitos.getValue(2).metaMinutos)
            assertNull(ambitos.getValue(3).metaMinutos)

            val unidades = room.unidadDao().todas().associateBy { it.id }
            assertEquals(9, unidades.size)
            assertEquals("km", unidades.getValue(1).abreviatura)
            assertEquals("Páginas", unidades.getValue(7).nombre)

            val categorias = room.categoriaDao().todas().associateBy { it.nombre }
            assertEquals(1L, categorias.getValue("Enfoque profundo").ambitoId)
            assertEquals(2L, categorias.getValue("Correr").ambitoId)
            assertEquals(3L, categorias.getValue("Lectura").ambitoId)
            assertEquals(4L, categorias.getValue("Familia").ambitoId)
            // Lo demas de la categoria viaja tal cual.
            assertEquals("#3D6DB5", categorias.getValue("Enfoque profundo").colorHex)
            assertEquals(true, categorias.getValue("Familia").archivada)

            val actividades = room.actividadDao().todas().associateBy { it.id }
            val correr = actividades.getValue(1)
            assertEquals("No se pierde la categoria", 2L, correr.categoriaId)
            assertEquals(1L, correr.unidadId)
            assertEquals(5.25, correr.cantidad!!, 0.0)
            val leer = actividades.getValue(2)
            assertEquals(3L, leer.categoriaId)
            assertEquals(7L, leer.unidadId)
            assertEquals("No se pierde el habito", 1L, leer.habitoId)
            assertEquals("Capítulo 4", leer.notas)
            assertNull("Sin medida queda sin unidad", actividades.getValue(3).unidadId)

            assertEquals(
                "El habito sigue en su categoria",
                3L,
                room.habitoDao().todos().single().categoriaId
            )
        } finally {
            room.close()
            app.deleteDatabase(nombre)
        }
    }
}
