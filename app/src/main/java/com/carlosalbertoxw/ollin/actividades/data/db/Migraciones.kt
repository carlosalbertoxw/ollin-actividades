package com.carlosalbertoxw.ollin.actividades.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * La version del esquema y el camino para llegar hasta ella.
 *
 * Vive aparte de [OllinDatabase] para que la version y sus migraciones no se
 * puedan tocar en archivos distintos. Subir un numero sin escribir el paso que
 * lo acompana es el error que deja la app sin abrir en el telefono de alguien,
 * y aqui las dos cosas estan a tres lineas de distancia.
 *
 * **Un numero de version usado esta quemado, aunque no llegara a publicarse.**
 * Room guarda la version dentro del archivo de la base, asi que en cuanto un
 * APK con la version N se instala en un telefono —el de quien desarrolla
 * incluye—, ese telefono tiene una base marcada con N para siempre. Bajar la
 * version despues no la "libera": convierte cada una de esas instalaciones en
 * un downgrade, y Room se niega a abrir una base mas nueva que la app. Esto ya
 * paso aqui una vez, ver el historial de abajo.
 *
 * **Ya hay bitacoras publicadas.** Desde la 1.0.0, borrar la base para empezar
 * de cero no es un inconveniente: la llave vive en el Keystore y no se
 * respalda, asi que lo que se pierde es la bitacora entera y no hay de donde
 * recuperarla. Por eso no existe `fallbackToDestructiveMigration` en ningun
 * lado —ni su variante `OnDowngrade`— y no debe existir nunca.
 *
 * Para agregar una version, ver docs/modelo-de-datos.md. El resumen:
 *
 * 1. Cambiar las entidades.
 * 2. Subir [VERSION].
 * 3. Escribir la `Migration` y sumarla a [TODAS], en orden.
 * 4. Compilar para que KSP escriba `app/schemas/N.json`, y versionarlo.
 *
 * `EsquemaTest` y `MigracionesTest` cazan los cuatro descuidos posibles: una
 * version sin migracion, un esquema sin versionar, una version que retrocede,
 * y una migracion cuyo SQL no deja la base como Room la espera.
 */
object Migraciones {

    /**
     * La version del esquema. Es la que declara [OllinDatabase].
     *
     * Historial, porque el numero no cuenta toda la verdad:
     *
     * | Version | Que la uso |
     * |---|---|
     * | 1 | El primer esquema, y el de las publicadas 1.0.0 y 1.0.1 |
     * | 2 | `habito.horaRecordatorio`, en compilaciones de desarrollo; luego **la misma forma** que la 1 |
     * | 3 | `habito.modoCiclo`: desde donde recuenta una cadencia periodica |
     * | 4 | `ambito` y `unidad` dejan de ser fijos: tablas propias y referencias por id |
     *
     * La 2 nacio agregando `horaRecordatorio` sobre una 1 que no la tenia. Al
     * preparar la primera publicacion se replegó todo a la version 1 —con la
     * columna ya dentro del `CREATE TABLE` inicial— porque no habia nada
     * publicado que migrar. El razonamiento tenia un agujero: no habia nada
     * *publicado*, pero si habia teléfonos de desarrollo con una base marcada
     * como 2, y para esos la 1.0.0 era un downgrade. Se cerraban al abrirse.
     *
     * De ahi que hoy la version vuelva a ser 2 y [SIN_CAMBIOS_1_2] no haga
     * nada: las dos describen exactamente el mismo esquema —mismo
     * `identityHash`— y lo unico que hace falta es que el numero avance en vez
     * de retroceder.
     */
    const val VERSION = 4

    /**
     * De la 1 a la 2 no hay nada que hacer, y aun asi tiene que existir.
     *
     * Las dos versiones describen el mismo esquema: la 1 de las publicadas
     * 1.0.0 y 1.0.1 ya trae `horaRecordatorio` dentro del `CREATE TABLE`. Pero
     * Room exige un paso declarado para cada salto, y sin este las bases de
     * quienes instalaron esas dos versiones no abririan.
     *
     * Una migracion vacia es rara y por eso se explica: no esta arreglando el
     * esquema, esta reconciliando dos numeraciones que se cruzaron. Es la
     * cicatriz de haber bajado la version una vez, y sale mas barata que
     * pedirle a nadie que desinstale y pierda su bitacora.
     */
    val SIN_CAMBIOS_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) = Unit
    }

    /**
     * Agrega `habito.modoCiclo`: si una cadencia periodica recuenta desde su
     * fecha fija o desde el ultimo cumplimiento.
     *
     * `NOT NULL DEFAULT 'CALENDARIO'`, y el mismo valor por omision esta
     * declarado en la entidad con `@ColumnInfo`. Las dos cosas tienen que
     * decir lo mismo: Room compara la tabla real contra la que generaria de
     * las entidades, y una diferencia en el `DEFAULT` es motivo suficiente
     * para que se niegue a abrir.
     *
     * CALENDARIO es lo que hacian todos los habitos hasta ahora, asi que
     * quien actualiza no ve moverse ni una fecha. Contar desde el ultimo
     * cumplimiento cambia cuando toca lo siguiente, y eso solo debe pasar si
     * alguien lo pide, no por instalar una version.
     */
    val MODO_DE_CICLO_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE habito ADD COLUMN modoCiclo TEXT NOT NULL DEFAULT 'CALENDARIO'"
            )
        }
    }

    /**
     * Los ambitos y las unidades dejan de ser enumeraciones del codigo y pasan
     * a ser tablas que el usuario edita.
     *
     * Los cuatro ambitos y las nueve unidades de antes entran como renglones
     * con ids fijos, para poder traducir lo guardado: `categoria.ambito` decia
     * `'TRABAJO'` y ahora `categoria.ambitoId` dice 1. Los nombres van escritos
     * aqui y no se leen de la semilla a proposito: esta migracion describe la
     * base de la version 3, y la semilla puede cambiar mañana. Las metas de
     * Trabajo y Actividad fisica nacen con el valor por omision que tenian en
     * Ajustes; la que hubieras cambiado la trae el arranque
     * (`AjustesRepositorio.metasHeredadas` y `ActividadesRepositorio.heredaMetas`),
     * porque vive en DataStore y no en la base.
     *
     * SQLite no sabe cambiar el tipo de una columna, y quitar una con `DROP
     * COLUMN` exige un SQLite que los telefonos de API 26 no traen. Por eso
     * `categoria` y `actividad` se reconstruyen: tabla nueva con la forma de la
     * version 4, copia renglon por renglon traduciendo la columna, se suelta la
     * vieja y la nueva toma su nombre. Es lo mismo que hacen las migraciones
     * automaticas de Room.
     *
     * Soltar `categoria` no se lleva las categorias de las actividades: Room
     * corre las migraciones antes de encender las llaves foraneas, asi que el
     * `DROP` no dispara el `SET NULL` de `actividad` y `habito`. Al final se
     * comprueba que ninguna referencia haya quedado colgando; si alguna lo
     * hiciera, la migracion falla y la base se queda en la version 3 intacta,
     * en vez de abrir con huecos. `MigracionDeAmbitosTest` lo vigila en cada PR.
     */
    val AMBITOS_Y_UNIDADES_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ambito` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, " +
                    "`colorHex` TEXT, `icono` TEXT NOT NULL, `metaMinutos` INTEGER, " +
                    "`orden` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_ambito_nombre` ON `ambito` (`nombre`)"
            )
            db.execSQL(
                "INSERT INTO `ambito` (`id`, `nombre`, `colorHex`, `icono`, `metaMinutos`, " +
                    "`orden`) VALUES " +
                    "(1, 'Trabajo', '#3D6DB5', 'MALETIN', 300, 0), " +
                    "(2, 'Actividad física', '#2F9E6E', 'CORRER', 30, 1), " +
                    "(3, 'Hábito', '#E9A13B', 'REPETIR', NULL, 2), " +
                    "(4, 'Personal', '#C4453F', 'MEDITAR', NULL, 3)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `unidad` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, " +
                    "`abreviatura` TEXT NOT NULL, `decimales` INTEGER NOT NULL, " +
                    "`orden` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_unidad_nombre` ON `unidad` (`nombre`)"
            )
            db.execSQL(
                "INSERT INTO `unidad` (`id`, `nombre`, `abreviatura`, `decimales`, `orden`) " +
                    "VALUES " +
                    "(1, 'Kilómetros', 'km', 2, 0), (2, 'Metros', 'm', 0, 1), " +
                    "(3, 'Pasos', 'pasos', 0, 2), (4, 'Repeticiones', 'reps', 0, 3), " +
                    "(5, 'Series', 'series', 0, 4), (6, 'Calorías', 'kcal', 0, 5), " +
                    "(7, 'Páginas', 'págs', 0, 6), (8, 'Vasos', 'vasos', 0, 7), " +
                    "(9, 'Tareas', 'tareas', 0, 8)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `_categoria_4` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, " +
                    "`ambitoId` INTEGER, `colorHex` TEXT, `archivada` INTEGER NOT NULL, " +
                    "`orden` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`ambitoId`) REFERENCES `ambito`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE SET NULL )"
            )
            db.execSQL(
                "INSERT INTO `_categoria_4` " +
                    "(`id`, `nombre`, `ambitoId`, `colorHex`, `archivada`, `orden`) " +
                    "SELECT `id`, `nombre`, CASE `ambito` WHEN 'TRABAJO' THEN 1 " +
                    "WHEN 'FISICO' THEN 2 WHEN 'HABITO' THEN 3 WHEN 'PERSONAL' THEN 4 END, " +
                    "`colorHex`, `archivada`, `orden` FROM `categoria`"
            )
            db.execSQL("DROP TABLE `categoria`")
            db.execSQL("ALTER TABLE `_categoria_4` RENAME TO `categoria`")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_categoria_nombre` " +
                    "ON `categoria` (`nombre`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_categoria_ambitoId` ON `categoria` (`ambitoId`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `_actividad_4` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `titulo` TEXT NOT NULL, " +
                    "`categoriaId` INTEGER, `estado` TEXT NOT NULL, `inicio` INTEGER NOT NULL, " +
                    "`fin` INTEGER, `dia` INTEGER NOT NULL, `duracionMinutos` INTEGER, " +
                    "`cantidad` REAL, `unidadId` INTEGER, `habitoId` INTEGER, `notas` TEXT, " +
                    "`creadoEn` INTEGER NOT NULL, `actualizadoEn` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`categoriaId`) REFERENCES `categoria`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE SET NULL , " +
                    "FOREIGN KEY(`habitoId`) REFERENCES `habito`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE SET NULL , " +
                    "FOREIGN KEY(`unidadId`) REFERENCES `unidad`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE SET NULL )"
            )
            db.execSQL(
                "INSERT INTO `_actividad_4` (`id`, `titulo`, `categoriaId`, `estado`, " +
                    "`inicio`, `fin`, `dia`, `duracionMinutos`, `cantidad`, `unidadId`, " +
                    "`habitoId`, `notas`, `creadoEn`, `actualizadoEn`) " +
                    "SELECT `id`, `titulo`, `categoriaId`, `estado`, `inicio`, `fin`, `dia`, " +
                    "`duracionMinutos`, `cantidad`, CASE `unidad` WHEN 'KILOMETROS' THEN 1 " +
                    "WHEN 'METROS' THEN 2 WHEN 'PASOS' THEN 3 WHEN 'REPETICIONES' THEN 4 " +
                    "WHEN 'SERIES' THEN 5 WHEN 'CALORIAS' THEN 6 WHEN 'PAGINAS' THEN 7 " +
                    "WHEN 'VASOS' THEN 8 WHEN 'TAREAS' THEN 9 END, " +
                    "`habitoId`, `notas`, `creadoEn`, `actualizadoEn` FROM `actividad`"
            )
            db.execSQL("DROP TABLE `actividad`")
            db.execSQL("ALTER TABLE `_actividad_4` RENAME TO `actividad`")
            listOf("dia", "inicio", "estado", "categoriaId", "habitoId", "unidadId").forEach {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_actividad_$it` ON `actividad` (`$it`)"
                )
            }

            db.query("PRAGMA foreign_key_check").use { colgantes ->
                check(!colgantes.moveToFirst()) {
                    "La migracion a la version 4 dejo referencias sin destino"
                }
            }
        }
    }

    /** Los pasos, en orden y sin huecos, de la version 1 a [VERSION]. */
    val TODAS: Array<Migration> =
        arrayOf(SIN_CAMBIOS_1_2, MODO_DE_CICLO_2_3, AMBITOS_Y_UNIDADES_3_4)
}
