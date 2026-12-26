# Desarrollo

## Entorno

| Pieza | Versión |
|---|---|
| Gradle wrapper | 9.9.4 |
| Android Gradle Plugin | 9.5.3 (con Kotlin integrado) |
| Kotlin / KSP | 2.4.21 / 2.3.16 |
| Compose BOM | 2026.12.00 |
| Room | 2.8.5 |
| SQLCipher | 4.22.0 |
| JDK del proyecto | 17 (`sourceCompatibility`, `jvmTarget`) |
| JDK para correr Gradle | 17 o superior (probado con 21 y 26) |
| compileSdk / targetSdk / minSdk | 37.2 / 36 / 26 |
| Node (solo para el sitio) | 22 |
| Vite | 8 |

### El JDK de Gradle

Cualquier JDK desde el 17 sirve; está probado con el 21 —el que usan los flujos de GitHub— y con el 26.

Hasta octubre de 2026 no era así. Gradle 8.14.5 y Kotlin 2.1.20 no sabían interpretar las versiones 25 y 26 de Java, y la compilación moría antes de tocar una línea de código con un mensaje que era solo el número de versión (`* What went wrong: 26.0.1`). Desde Gradle 9.8 y Kotlin 2.4 eso quedó atrás. Si vuelve a pasar con un JDK más nuevo que el compilador, el síntoma es ese mismo.

Para fijar el JDK, si hace falta, se pone una sola vez en el `gradle.properties` del usuario (`~/.gradle/gradle.properties`, no el del proyecto, que sí se versiona):

```
org.gradle.java.home=C:/Users/<usuario>/.jdks/jbr-21.0.11
```

Android Studio usa su propio ajuste de *Gradle JDK* y no se ve afectado.

### AGP 9

Desde Android Gradle Plugin 9 el plugin de Android compila Kotlin por sí mismo, así que no se aplica `org.jetbrains.kotlin.android`: los dos juntos son un error de configuración. `compileSdk` es 37.2 porque Compose 1.13 (BOM 2026.12) exige la 37.1 o posterior, pero `targetSdk` sigue en 36: subirlo cambia cómo se porta la app en el teléfono y va aparte, con sus propias pruebas.

### Versiones mínimas del build

[`settings.gradle.kts`](../settings.gradle.kts) obliga a unas versiones mínimas de bibliotecas que el build arrastra y que tienen fallos conocidos: Bouncy Castle, commons-lang3, httpclient, jose4j y jdom2, que traen AGP, su Lint y Robolectric. Ninguna viaja en el APK, pero corren en la máquina que firma la release, y Bouncy Castle es justo lo que lee el almacén de claves. La regla solo sube versiones, nunca baja; cuando AGP traiga por sí solo versiones iguales o mayores, sobra y se quita.

## Comandos

```bash
./gradlew assembleDebug        # APK de depuración
./gradlew installDebug         # instala en el dispositivo conectado
./gradlew testDebugUnitTest    # pruebas unitarias (JVM + Robolectric)
./gradlew lintDebug            # Android Lint; falla la compilacion si encuentra errores
./gradlew spotlessApply        # da formato al codigo con ktlint
./gradlew spotlessCheck        # solo comprueba el formato, como en CI
./gradlew :app:koverHtmlReportDebug  # cobertura de las pruebas unitarias
./gradlew assembleRelease      # con minify y shrink de recursos
./gradlew licenseeAndroidRelease  # que lo que viaja en el APK tenga una licencia permitida
./gradlew :app:cyclonedxDirectBom # el SBOM del release, en app/build/reports/sbom/
./gradlew clean
```

El [sitio](sitio.md) es un proyecto aparte, en `web/`, y no pasa por Gradle:

```bash
cd web && npm install && npm run dev
```

El estilo está en [`.editorconfig`](../.editorconfig) —el oficial de Kotlin, que ya declaraba `gradle.properties`— y lo hace cumplir **ktlint** a través de [Spotless](../build.gradle.kts): `spotlessCheck` corre en `pruebas.yml`, así que un cambio con otro formato no entra. Antes de subir algo, `./gradlew spotlessApply` lo deja como debe. ktlint lee el mismo `.editorconfig`, con su estilo `intellij_idea` —el oficial de Kotlin— y no el suyo propio, que pediría reescribir medio proyecto sin ganar nada; las funciones `@Composable` se nombran como clases, que es la convención de Compose. La única excepción al tope de 100 columnas es [`XlsxEscritor`](../app/src/main/java/com/carlosalbertoxw/ollin/actividades/data/excel/XlsxEscritor.kt), que escribe el XML de la norma OOXML con sus espacios de nombres completos. Lint corre con `abortOnError`: un aviso que no rompe nada no se lee, y lo que marca como error son fugas de contexto, APIs por encima del `minSdk` o permisos ausentes, cosas que se notarían en el teléfono de alguien. Las quejas por traducciones ausentes están apagadas: la app es monolingüe por decisión explícita.

La variante `debug` lleva `applicationIdSuffix = ".debug"` y `versionNameSuffix = "-debug"`, así que convive con la de producción instalada.

`local.properties` (no versionado) debe apuntar al SDK de Android:

```
sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk
```

## Configuración notable del build

- **`localeFilters += listOf("es")`** — la app está escrita en español; no se empaquetan los recursos de las bibliotecas en los otros ochenta idiomas.
- **La versión sale de `CHANGELOG.md`** — `app/build.gradle.kts` lee el primer encabezado `## [x.y.z]` y de ahí saca el `versionName`; el `versionCode` se deriva con tres huecos de dos cifras (`1.2.3` → `10203`). No hay ningún número de versión escrito a mano. Ver [publicación](publicacion.md#el-changelog-manda).
- **`buildConfig = true`** — la pantalla de Acerca de enseña `BuildConfig.VERSION_NAME`, y de `BuildConfig.URL_ACTUALIZACIONES` sale la dirección que se consulta para saber si hay una versión más nueva. Se puede apuntar a otro sitio con `-Pollin.urlActualizaciones=…`.
- **`room.schemaLocation`** — KSP escribe los esquemas en `app/schemas/`, que sí se versionan: son la referencia contra la que se prueban las migraciones. Los mismos archivos se montan como assets de la suite instrumentada (`sourceSets.getByName("androidTest").assets.srcDir(...)`), que es de donde los lee `MigrationTestHelper`.
- **`androidx.fragment` fijado a mano** — `biometric` 1.1.0 arrastraba `fragment` 1.2.5, anterior a la API de `ActivityResult`: su `FragmentActivity` rechazaba los request codes de más de 16 bits que genera `activity`, y cualquier launcher reventaba al abrirse. `biometric` 1.4.0 ya pide la 1.6.2, que no tiene ese problema, pero sin la línea de `libs.versions.toml` `fragment` bajaría a esa desde la 1.9.2 con la que se prueba la app.
- **`release`** con `isMinifyEnabled` e `isShrinkResources`, y firmado con las credenciales de [`keystore.properties`](publicacion.md). Sin ese archivo el APK sale sin firmar en vez de fallar la compilación.

## Pruebas

Hay dos suites y no corren en el mismo sitio.

### Unitarias — en la JVM

```bash
./gradlew testDebugUnitTest
```

Sin emulador. Robolectric para lo que necesita `Context`.

| Prueba | Qué cubre |
|---|---|
| [`RachasTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/RachasTest.kt) | Rachas por día, por semana y por ciclos |
| [`TiempoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/TiempoTest.kt) | Formato de duración y cronómetro, redondeo de minutos, máscara de días, unidades |
| [`RepositorioTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/RepositorioTest.kt) | Reglas de escritura del repositorio sobre una base en memoria, incluidos ámbitos y unidades: nombres repetidos, borrar sin perder categorías ni cifras, totales por unidad y las metas heredadas de Ajustes |
| [`SembradorTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/SembradorTest.kt) | El catálogo semilla —ámbitos, unidades y categorías— y su idempotencia |
| [`MigracionDeAmbitosTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/MigracionDeAmbitosTest.kt) | La migración de la versión 3 a la 4 sobre una bitácora real, en la JVM: ámbitos y unidades traducidos y ninguna referencia perdida |
| [`ClavePinTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ClavePinTest.kt) | Derivación del PIN: sal, determinismo y comparación |
| [`BloqueoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/BloqueoTest.kt) | Preferencias del candado y la gracia de `ControlBloqueo`: solo para el viaje al selector, y se gasta al usarla |
| [`ControlBloqueoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ControlBloqueoTest.kt) | El candado sin base ni Robolectric: arranca cerrado, la gracia del selector de archivos y el freno a la fuerza bruta |
| [`AjustesRepositorioTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/AjustesRepositorioTest.kt) | Valores de fábrica, acotado de la duración rápida y selección de hojas |
| [`ExcelRoundTripTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ExcelRoundTripTest.kt) | Escritor y lector de `.xlsx` |
| [`ConfiguracionEnExcelTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ConfiguracionEnExcelTest.kt) | Los ajustes, los ámbitos y las unidades van y vuelven en el `.xlsx`; el candado nunca |
| [`ImportadorTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ImportadorTest.kt) | La hoja de Registros: exportar e importar deja los datos iguales |
| [`ImportadorCatalogosTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ImportadorCatalogosTest.kt) | Las pestañas de Ambitos, Unidades, Categorias, Habitos y Diccionarios, y la cadencia de ida y vuelta |
| [`XlsxLectorSeguridadTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/XlsxLectorSeguridadTest.kt) | Lo que un `.xlsx` preparado no puede conseguir: DOCTYPE, zip bomb, miles de partes, filas y columnas fuera de Excel, el tope total de casillas —que cobra también las filas vacías de relleno— y hojas que apuntan a la misma parte |
| [`XlsxLectorBlindajeTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/XlsxLectorBlindajeTest.kt) | Que el lector siga abriendo libros aunque el SAX del sistema rechace las banderas de seguridad |
| [`RecordatoriosTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/RecordatoriosTest.kt) | Qué avisa el planificador y qué no: hora, cadencia, meta diaria, hábito cumplido o pausado, tareas pendientes |
| [`ReceptorRecordatoriosTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ReceptorRecordatoriosTest.kt) | Que lo que despierta el receptor no cierre la app si falla —tampoco con un `Error`— y que el `goAsync()` se libere siempre |
| [`ActualizacionesTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/ActualizacionesTest.kt) | Orden de las versiones, lectura del `version.json`, que solo se acepte una descarga de las releases y solo se salte al propio sitio, la ventana de un día y el reloj movido hacia atrás |
| [`RegistroDeFallosTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/RegistroDeFallosTest.kt) | Que el informe de un fallo salga completo a la primera, con la traza recortada |
| [`EsquemaTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/EsquemaTest.kt) | Que la versión de la base, sus esquemas exportados y sus migraciones cuadren; que la versión nunca retroceda y que una ya publicada no cambie de forma |
| [`CalendarioHabitoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/CalendarioHabitoTest.kt) | Los dos modos de ciclo de un hábito periódico, lo vencido, cuándo vuelve a tocar y cuándo se rompe la racha |
| [`RespaldoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/RespaldoTest.kt) | Cuándo toca el recordatorio de respaldo y qué dice, y que una versión solo se anuncie una vez |
| [`AvisoDeRespaldoTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/AvisoDeRespaldoTest.kt) | El aviso de Hoy: cuándo sale, cuándo se va y cuánto dura quitarlo, con el reloj inyectado |
| [`PreferenciasHeredadasTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/PreferenciasHeredadasTest.kt) | Que lo que dejó escrito una versión anterior se siga leyendo, que una clave con el tipo equivocado se trate como ausente en vez de cerrar la app, y que un modo de bloqueo ilegible —también tras reemplazar un archivo dañado— falle hacia el lado cerrado |
| [`OrdenDeListasTest`](../app/src/test/java/com/carlosalbertoxw/ollin/actividades/OrdenDeListasTest.kt) | El orden de Hoy y de la lista de hábitos: lo vencido primero, lo que lleva más esperando arriba, y que empatados en fecha no se muevan |

Las pruebas con Room arrancan con una `Application` pelona en vez de `OllinApp`: la de verdad siembra el catálogo contra la base cifrada, y SQLCipher es una biblioteca nativa de Android que en la JVM no existe.

`app/src/test/resources/robolectric.properties` fija dos cosas:

- `sdk=34` — Robolectric todavía no trae imagen del 36 al que apunta la app, y la base no cambia de comportamiento entre esas versiones.
- `sqliteMode=NATIVE` — el SQLite emulado sirve una sola conexión por hilo, y Room reparte sus consultas entre varios hilos de disco. Con `LEGACY`, cualquier prueba que lea desde un `Flow` revienta con *"Illegal connection pointer"*.

### Cobertura

[Kover](https://github.com/Kotlin/kotlinx-kover) mide qué líneas recorren las pruebas unitarias:

```bash
./gradlew :app:koverHtmlReportDebug
```

El informe queda en `app/build/reports/kover/htmlDebug/`, y CI lo guarda como artefacto en cada corrida. **No hay umbral** a propósito: sirve para ver qué se quedó sin probar —sobre todo en `data/excel/` y en las reglas de `data/seguridad/`—, no para perseguir un porcentaje. Las pantallas de Compose casi no aparecen cubiertas porque se prueban en la suite de interfaz, que Kover no mide. Se excluye solo el código generado (Room, `BuildConfig`, los singletons de Compose).

### De interfaz — sobre un teléfono o un emulador

```bash
./gradlew connectedDebugAndroidTest
```

Viven en `app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/`, **no** en `src/test/`, así que `testDebugUnitTest` no las corre. Se intentaron en la JVM con Robolectric y no salió: su reloj virtual no conversa con el cronómetro de la pantalla de hoy ni con los diálogos.

| Prueba | Qué cubre |
|---|---|
| [`NavegacionTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/NavegacionTest.kt) | Que cada pantalla siga siendo alcanzable con el dedo |
| [`HoyPantallaTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/HoyPantallaTest.kt) | Cronómetro, pendientes y marcado de hábitos, de la pulsación a la base |
| [`CapturaPantallaTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/CapturaPantallaTest.kt) | Validación del título, alta, edición y borrado |
| [`HabitosPantallaTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/HabitosPantallaTest.kt) | Alta con cadencia, pausa y reanudación, borrado |
| [`AjustesYArchivoTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/AjustesYArchivoTest.kt) | Que lo que se toca en Ajustes y Archivo quede escrito en preferencias |
| [`CandadoPinTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/CandadoPinTest.kt) | El candado por PIN en pantalla con el Keystore de verdad: el PIN correcto abre, el incorrecto avisa y cuenta, con fallos guardados hay que esperar aunque el PIN sea el bueno, y el diálogo de *Ajustes* respeta el mismo freno. Cada prueba arma su propio `ControlBloqueo` con un reloj que no avanza solo |
| [`AvisoDeRespaldoEnHoyTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/AvisoDeRespaldoEnHoyTest.kt) | El aviso de respaldo en Hoy: aparece, lleva a Archivo, se quita con la cruz y se va solo al exportar |
| [`MigracionesTest`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/db/MigracionesTest.kt) | Que el SQL de cada migración deje la base como Room la espera |

`MigracionesTest` no es de interfaz y no vive en `ui/`: necesita un emulador por otra razón —la validación usa el SQLite del sistema—. Es la única de esta carpeta que **bloquea una publicación**; ver [modelo de datos](modelo-de-datos.md#versiones-y-migraciones).

[`BancoDePruebas`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/ui/BancoDePruebas.kt) es el andamio común. Levanta un `Contenedor` de verdad —mismos ViewModel, mismo repositorio, mismas preferencias— y solo sustituye la base por una en memoria, por la costura `abreBase` del contenedor: la de producción va cifrada y compartirla entre pruebas dejaría a cada una heredando los datos de la anterior. Dos detalles que costaron encontrarse:

- **`espera(...)` en vez de `waitUntil`.** La condición no siempre es lo que hay en pantalla: muchas veces es lo que quedó escrito en la base o en las preferencias, y eso ocurre en hilos que el reloj de Compose no mueve. Se sondea en tiempo real y se cierra con un `waitForIdle`, porque que un texto ya se vea no significa que haya terminado de animarse. La excepción es lo que depende del propio reloj de Compose, como la cuenta atrás del PIN: su `delay` solo salta con `waitUntil`, que sí mueve ese reloj.
- **`restauraDeFabrica()` antes de cada prueba.** El DataStore de la app es uno solo y sobrevive de una prueba a la siguiente; sin esto, lo que una guarda condiciona a la que corra después y el resultado de la suite depende del orden.

## Integración continua

Siete flujos, en [`.github/workflows/`](../.github/workflows/):

| Flujo | Cuándo | Qué hace |
|---|---|---|
| [`pruebas.yml`](../.github/workflows/pruebas.yml) | Push y PR a `main` | Estilo, licencias, pruebas unitarias con su cobertura, Lint, compila la suite instrumentada sin ejecutarla, `assembleRelease` y el sitio |
| [`publicacion.yml`](../.github/workflows/publicacion.yml) | Tag `v*` | Valida la etiqueta contra el `CHANGELOG`, invoca `pruebas.yml`, corre `MigracionesTest`, firma, atesta el APK y su SBOM, publica la release y despliega el sitio |
| [`sitio.yml`](../.github/workflows/sitio.yml) | Cambios en `web/`, a mano, y al publicar | Compila el sitio, comprueba que la app aceptaría su `version.json` y lo despliega en GitHub Pages |
| [`pruebas-instrumentadas.yml`](../.github/workflows/pruebas-instrumentadas.yml) | PR que tocan la app, lunes y a mano | La suite de interfaz completa, en emuladores API 26 y 34; no bloquea la fusión |
| [`dependabot.yml`](../.github/workflows/dependabot.yml) | Cada PR de Dependabot | Activa el auto-merge en los parches y las menores |
| [`actualizacion.yml`](../.github/workflows/actualizacion.yml) | Al etiquetar, lunes y a mano | Instala el APK de release nuevo sobre el de la versión anterior y comprueba que abre |
| [`codeql.yml`](../.github/workflows/codeql.yml) | Push a `main`, cada PR y los lunes | Análisis estático de seguridad de Kotlin, del sitio y de los propios flujos |
| [`dependencias.yml`](../.github/workflows/dependencias.yml) | Push a `main` que toque Gradle, y a mano | Envía a GitHub el grafo real de dependencias de Gradle, para que lleguen sus alertas |

CodeQL va como **configuración avanzada** y no con el *default setup* del repositorio: Kotlin hay que compilarlo para analizarlo, y así se compila con el mismo JDK y Gradle que el resto de los flujos. Los dos no conviven —con el default setup encendido, GitHub rechaza lo que sube `codeql.yml`—, así que en *Settings → Code security* el default setup tiene que estar apagado.

Las acciones van **fijadas por SHA**, con la versión en un comentario (`@<sha> # v7.0.1`). Una etiqueta como `@v7` la puede mover quien controle esa acción, y el job que firma la release corre con las contraseñas del almacén en el entorno: una acción alterada podría llevárselas. [Dependabot](../.github/dependabot.yml) propone cada lunes las versiones nuevas de las acciones, de Gradle y del sitio, así que fijar no significa congelar. El wrapper lleva también `distributionSha256Sum`, para que Gradle compruebe la distribución que descarga.

El job del sitio en `pruebas.yml` y el despliegue de `sitio.yml` comprueban además, con [`comprueba-version-json.sh`](../.github/scripts/comprueba-version-json.sh), que la app aceptaría el `version.json`: `version` como X.Y.Z y `apk` como una descarga de las releases de este repositorio, con las mismas reglas que `DestinosPermitidos.apk`. Es un contrato con cada APK ya instalado, que no se puede corregir desde fuera: si la app lo rechaza, descarta el archivo entero y el aviso de actualización se apaga en todos sin que nada falle. `pruebas.yml` solo ve el que sale sin release; el que lleva los datos de la release de verdad solo existe en `sitio.yml`, y por eso se comprueba también ahí, antes de subirlo.

Tres decisiones que explican el reparto:

- **`assembleRelease` corre en cada push.** R8 y el shrink de recursos rompen cosas que la compilación de depuración no enseña, y descubrirlo al etiquetar es descubrirlo tarde.
- **`publicacion.yml` invoca `pruebas.yml`, no lo copia.** Una etiqueta no puede pasar por una comprobación más floja que un pull request cualquiera, y dos copias de los mismos pasos divergen.
- **Las pruebas de interfaz no bloquean nada.** Dependen de animaciones, diálogos y relojes; su intermitencia acabaría enseñando a ignorar el aspa roja, que es peor que no tenerlas. Corren en cada PR que toca la app para avisar, sin ser un check obligatorio, y una vez por semana. Las de migración sí bloquean, por la razón contraria: un fallo ahí no se puede arreglar desde fuera.

Los secretos de firma y el proceso completo, en [publicación](publicacion.md).

### Dependencias verificadas

Gradle comprueba el SHA-256 de cada artefacto que descarga —bibliotecas, plugins, sus POM— contra [`gradle/verification-metadata.xml`](../gradle/verification-metadata.xml). Fijar versiones en el catálogo dice *qué* se pide; esto dice que lo que llegó es lo mismo que se revisó. Con un repositorio Maven comprometido, o un artefacto sustituido en el camino, el build falla en vez de meter el cambio en un APK firmado con la llave oficial, que además lee la bitácora descifrada.

El precio es que **cada cambio de dependencias tiene que traer su metadata**. Los PR de Dependabot no la traen y fallarán con `Dependency verification failed`. Al revisar uno, se regenera en su rama y se empuja junto con el cambio:

```bash
gh pr checkout <número>
bash scripts/actualiza-huellas.sh
git diff gradle/verification-metadata.xml   # solo deben aparecer las versiones del PR
git commit -am "Verifica las dependencias de <lo que suba el PR>" && git push
```

[`scripts/actualiza-huellas.sh`](../scripts/actualiza-huellas.sh) corre las tareas de todos los flujos con `--write-verification-metadata sha256 --refresh-dependencies` y agrega el `aapt2` de Linux (ver abajo). No hace commit: el diff es la revisión.

**Excepción: Kotlin 2.5.** El PR [#52](https://github.com/carlosalbertoxw/ollin-actividades/pull/52) no se arregla con las huellas: espera a que CodeQL analice esa versión. No hay que tocarlo hasta entonces; ver la [decisión 6](decisiones/0006-kotlin-2-4-por-codeql.md).

**Los parches y las menores se fusionan solos.** [`dependabot.yml`](../.github/workflows/dependabot.yml) activa el auto-merge en esos PR de Dependabot, y GitHub los fusiona cuando pasan los checks que el ruleset exige en `main`: compilar debug y release con las pruebas, el sitio y los tres análisis de CodeQL. Los de Gradle esperan a que se empujen sus huellas; los de las acciones y del sitio entran sin tocarlos. Las versiones mayores se revisan y se fusionan a mano.

Las tareas son las que corren los flujos: si falta una, el flujo que la usa resolverá algo que no está en la lista y fallará. **`--refresh-dependencies` no es opcional.** Sin él, Gradle sirve de la caché local los POM padre y los BOM (`guava-parent`, `jackson-bom`, `junit-bom`…) sin volver a pedirlos, no los apunta, y el runner, que empieza con la caché vacía, falla con *Dependency verification failed*.

**`aapt2` va aparte.** Es un JAR distinto por sistema operativo (`aapt2-<versión>-windows.jar`, `-linux.jar`…) y Gradle solo apunta el de la máquina que genera la lista, pero los runners son Linux. Cada vez que suba el Android Gradle Plugin hay que agregar el de Linux dentro del `<component name="aapt2">`, comprobando antes que el SHA-1 coincida con el publicado. El script lo hace solo; a mano sería así:

```bash
V=<versión de aapt2 que aparece en la lista>
B=https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/$V
curl -fsSLO "$B/aapt2-$V-linux.jar" && curl -fsSL "$B/aapt2-$V-linux.jar.sha1"; echo
sha1sum aapt2-$V-linux.jar     # tiene que coincidir con la línea anterior
sha256sum aapt2-$V-linux.jar   # este va en <sha256 value="...">
```

El `git diff` es la revisión de verdad: tiene que mostrar los artefactos que el PR sube y ninguno más. Gradle agrega entradas pero no borra las que dejaron de usarse; de vez en cuando conviene borrar el archivo y regenerarlo entero, con el mismo comando.

**La excepción son las pruebas sobre emulador.** El ejecutor de pruebas en dispositivo de AGP (UTP, `com.android.tools.utp` y `com.google.testing.platform`) solo se descarga con un emulador conectado, así que el comando de arriba no lo ve. Las dos invocaciones de `connectedDebugAndroidTest` —`pruebas-instrumentadas.yml` y las migraciones de `publicacion.yml`— corren con `--dependency-verification=lenient`: un checksum que no cuadre se avisa en el log en vez de cortar. Esos jobs no producen nada que se publique; el APK firmado sale de un job estricto. Si algún día se quiere también ahí, basta con correr una vez el comando con `connectedDebugAndroidTest` y un emulador conectado, y quitar el `lenient`. Lo mismo `dependencias.yml`: `gradle/actions/dependency-submission` inyecta su propio plugin, que no está en la lista, y ese job solo informa a GitHub del grafo.

No se automatizó a propósito: un flujo que regenere el archivo en las ramas de Dependabot necesita permiso de escritura, y el commit que empuja con `GITHUB_TOKEN` no relanza los checks requeridos, así que habría que relanzarlos a mano igual.

### Las reglas del repositorio

Dos *rulesets*, en *Settings → Rules → Rulesets*:

- **Proteger main.** Nada entra a `main` sin pull request, con los checks «App Android» y «Sitio» en verde; sin force-push ni borrado.
- **Solo el dueño publica (tags v\*).** Empujar un tag `v*` publica una versión firmada (ver [publicación](publicacion.md)), así que crear, mover o borrar uno queda reservado al rol *Admin*. Ni un colaborador con escritura ni el `GITHUB_TOKEN` de un flujo pueden hacerlo, y un tag ya publicado no se puede mover a otro commit.

### La prueba de actualización

[`actualizacion.yml`](../.github/workflows/actualizacion.yml) compila el APK de la etiqueta anterior y el de ahora, instala el viejo en un emulador, lo abre para que escriba sus preferencias, instala el nuevo **encima sin desinstalar** y comprueba que sigue abriendo. Lo hace [`actualiza-y-abre.sh`](../.github/scripts/actualiza-y-abre.sh), y bloquea publicar.

Los dos APK son de **release**, con R8 y el shrink de recursos, porque es lo que se instala de verdad: una regla que falte en [`proguard-rules.pro`](../app/proguard-rules.pro) —SQLCipher por JNI, Room, un enum que se guarda por su nombre— no se nota en debug y cierra la app de release al abrir la base. Se firman con un almacén desechable que el propio job crea con `keytool` y que muere con el runner: para instalar una versión encima de otra basta con que compartan firma, así que la prueba no necesita los secretos del environment `release`. El build lo toma de las mismas variables `OLLIN_ACTIVIDADES_*` que usa la publicación, que las etiquetas anteriores también leen.

Es el único escenario que ninguna otra prueba puede ver, porque todas las demás empiezan con el disco vacío —y el disco vacío es justamente el caso donde estos fallos no existen—. Ya ha aparecido dos veces en la familia Ollin:

- **En Finanzas**, una clave de preferencias que cambió de entero a texto entre dos versiones. DataStore guarda el tipo junto al valor, así que la lectura lanzaba dentro del `Flow` que alimenta el arranque.
- **Aquí**, la versión del esquema de Room bajando de 2 a 1 porque «no había nada publicado». Ver [modelo de datos](modelo-de-datos.md#un-número-de-versión-usado-está-quemado).

Los dos son invisibles en una instalación limpia, los dos cierran la app al abrirse, y los dos se descubren en el teléfono de alguien.

Lo que afirma es deliberadamente pobre: que el proceso siga vivo y que no haya una excepción mortal. No mira la pantalla, porque un fallo de arranque se manifiesta como el proceso que desaparece y eso se ve sin depender de animaciones.

Lo que sí hace es no morir en silencio, porque una prueba que bloquea publicaciones no puede ser una moneda al aire:

- **Abre con `am start -S -W`** y no con `monkey`. `-S` cierra la app antes de arrancarla: instalar encima deja la tarea viva en Recientes, y sin él `am start` entrega el intent a esa tarea sin levantar nada. `-W` espera a que termine de arrancar y dice cómo fue. Si contesta `Activity not started`, la prueba falla diciendo que la culpa es suya y no de la app.
- **Concede `POST_NOTIFICATIONS` con `pm grant`** tras cada instalación desde cero. Hoy la app lo pide desde Ajustes, pero si una versión lo pidiera al abrir, el diálogo del sistema quedaría encima de la tarea y la prueba mediría un proceso que nunca existió.
- **Todo fallo deja el logcat**, con un `trap` hasta para la línea que no lo esperaba, y las líneas del log que hablan de la app salen como anotaciones del run.
- **Hay un experimento de control.** Si la versión nueva no se mantiene abierta sobre la anterior, se desinstala todo y se instala de cero: si tampoco así arranca, el problema es de la versión y no de lo que dejó escrito la anterior.

En la primera publicación de todas no hay versión anterior: la búsqueda de la etiqueta lleva `|| true` para que `grep` sin resultados no aborte el paso con `pipefail` antes de llegar al «no hay versión anterior».

### El bit de ejecución, si desarrollas en Windows

Git en Windows corre con `core.filemode = false` y guarda todo como `100644`, sin permiso de ejecución. Da igual en Windows y rompe en el runner, que es Linux: `./gradlew` responde *Permission denied* y el flujo se cae antes de compilar nada.

`gradlew` ya está marcado como `100755` en el índice. Cualquier script que se agregue desde Windows y tenga que ejecutarse en CI necesita lo mismo:

```bash
git update-index --chmod=+x <archivo>
```

`gradlew.bat` no: es un `.bat` y nunca se ejecuta en Linux.

## Convenciones del código

- **Todo en español**: nombres de clases, funciones, variables y comentarios. Los nombres de prueba van en backticks y en prosa (`` `un dia saltado si la rompe` ``).
- **Los comentarios explican el porqué, no el qué.** Si una decisión tiene una alternativa obvia que se descartó, el comentario dice por qué se descartó.
- **Sin acentos en los comentarios**; el texto que ve el usuario sí va acentuado. La excepción son los nombres de hoja y los encabezados de columna del `.xlsx`: esos son el formato del archivo, no copy, y cambiarlos rompería la reimportación de libros ya exportados.
- **Una pantalla por archivo** en `ui/screens/`, con los composables privados abajo, y su ViewModel en el archivo hermano `XxxVm.kt`. Cuando una pantalla pasa de unas 450 líneas, sus secciones grandes se mudan a archivos hermanos con el nombre de la pantalla y de la sección —`AjustesBloqueo.kt`, `HabitosDialogo.kt`, `HoyTarjetas.kt`, `AcercaDeVersion.kt`— y pasan de `private` a `internal`. Es la misma pantalla repartida por tamaño, no otra capa.
- **El ViewModel recibe sus colaboradores** (`repositorio`, `ajustes`), no el `Contenedor` entero.
- **La escritura pasa por el repositorio.** Las pantallas no tocan los DAO, y lo que borra en bloque va en transacción.
- **Los mensajes al usuario son los mismos en Ollin Actividades y en Ollin Finanzas**, y se eligen por lo que está en juego:
  - **Deshacer en un snackbar** para lo que se hace de un toque y se revierte sin perder nada —cumplir o descartar un pago—: la acción ocurre en el acto y el aviso de abajo ofrece «Deshacer».
  - **Un diálogo que pregunta antes** solo cuando el control cae justo donde va el pulgar y el error borraría algo sin que nadie se entere —deshacer un hábito ya marcado— o cuando la acción no tiene vuelta, como borrar o reemplazar al importar.
  - **Los errores van en rojo** (`MaterialTheme.colorScheme.error`) y dicen qué hacer, no qué excepción saltó.
  - **Los permisos se piden en contexto**, en el gesto que los necesita —encender un aviso, guardar algo que va a avisar—, nunca al abrir la app. Si el sistema los niega, *Ajustes* lo dice y ofrece el atajo para arreglarlo ([`PermisoAvisos.kt`](../app/src/main/java/com/carlosalbertoxw/ollin/actividades/ui/PermisoAvisos.kt)).
  - **Las esperas del PIN se cuentan en el botón** («Espera 15 s»), con el campo apagado mientras corren.
- Las cadenas visibles están en el código, no en `strings.xml`: la app es monolingüe por diseño. En `strings.xml` solo viven el nombre y el lema.

## Añadir una pantalla

1. Crea `ui/screens/XxxPantalla.kt` con el composable y `ui/screens/XxxVm.kt` con su ViewModel.
2. Declara la ruta en `ui/nav/Destinos.kt` (`Destino` si es pestaña, `Rutas` si cuelga de una).
3. Regístrala en el `NavHost` de `ui/OllinRaiz.kt`.
4. Si abre con tarjeta de ayuda, agrega la entrada a `Tutorial` en `ui/components/Tutoriales.kt`. Ojo: la clave se guarda en preferencias, así que renombrarla haría reaparecer una tarjeta que alguien ya había descartado. Los textos sí se pueden cambiar.

## Añadir una versión de la base

La versión y sus migraciones viven juntas en `Migraciones.kt`. Los cinco pasos, en [modelo de datos](modelo-de-datos.md#agregar-una-versión).

## Publicar una versión

Renombrar `## [Sin publicar]` en el `CHANGELOG` con el número y la fecha, empujar a `main` y etiquetar con `v<version>`. El resto lo hace el flujo. Ver [publicación](publicacion.md).
