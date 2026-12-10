# Publicación

Publicar una versión de Ollin Actividades es empujar una etiqueta. Todo lo demás lo hace [`publicacion.yml`](../.github/workflows/publicacion.yml).

```bash
git tag -a v1.1.0 -m "Ollin Actividades 1.1.0"
git push origin v1.1.0
```

A partir de ahí: se comprueba que la etiqueta coincide con lo que encabeza el `CHANGELOG`, se pasan las pruebas, se corren las migraciones sobre un emulador, se compila el APK firmado, se crea la release con las notas de esa versión y se lanza el despliegue del [sitio](sitio.md) para que anuncie la descarga nueva.

Ese último despliegue se lanza sobre `main` con `gh workflow run` y corre aparte, así que el flujo de publicación termina sin esperarlo. Es a propósito: el entorno `github-pages` solo admite despliegues desde la rama por omisión, y además el contenido del sitio debe salir de `main` y no del árbol al que apunte una etiqueta. Ver [el sitio](sitio.md#siempre-desde-main-nunca-desde-la-etiqueta).

## El CHANGELOG manda

No hay ningún número de versión escrito a mano en el proyecto. [`app/build.gradle.kts`](../app/build.gradle.kts) lee el primer encabezado `## [x.y.z]` de [`CHANGELOG.md`](../CHANGELOG.md) y de ahí saca las dos cosas:

- **`versionName`** es ese número tal cual.
- **`versionCode`** se deriva con tres huecos de dos cifras: `1.2.3` → `10203`. Crece solo, ordena igual que el semver y nunca hay que acordarse de subirlo aparte. Da margen hasta 99 versiones menores y 99 parches, y la publicación se niega a etiquetar una que pase de ahí: una `1.100.0` daría el mismo código que la `2.0.0`.

Un número escrito a mano en el build se olvida: se publica la 1.2.0 con el build todavía en 1.1.0, y quien instala el APK ve una versión que no corresponde a las notas que leyó. Con el historial como única fuente, subir la versión y explicar por qué son el mismo gesto.

**El flujo se niega a publicar una etiqueta que no encabece el `CHANGELOG`.** No es burocracia: si la etiqueta dijera `v1.2.0` y el archivo encabezara con `1.1.0`, el APK saldría marcado como 1.1.0 dentro de una release llamada 1.2.0. Es la confusión más cara posible, porque se descubre meses después mirando un teléfono.

### Preparar una versión

1. Renombrar `## [Sin publicar]` a `## [1.1.0] - 2026-09-20` y abrir una sección `## [Sin publicar]` vacía encima.
2. Actualizar las referencias de enlace del final del archivo.
3. Empujar a `main` y esperar a que pase [`pruebas.yml`](../.github/workflows/pruebas.yml).
4. Etiquetar.

## Los secretos

El flujo necesita cuatro, y van como secretos del environment `release`, **no del repositorio**. El job que firma declara `environment: release`; con los secretos en el repositorio esa línea no protegería nada, porque cualquier flujo podría leerlos:

1. En *Settings → Environments → release*, agrega los cuatro como secretos del environment.
2. En *Deployment branches and tags*, limita el environment a los tags `v*`.
3. Borra los cuatro de los secretos del repositorio.

Así las contraseñas del almacén solo existen para el job que firma y solo cuando corre sobre una etiqueta: ningún otro flujo —ni un pull request que modifique un workflow— puede leerlas. Si se quiere un paso más, *Required reviewers* obliga a aprobar a mano cada publicación antes de que el job vea los secretos.

| Secreto | Qué es |
|---|---|
| `OLLIN_ACTIVIDADES_KEYSTORE_BASE64` | El `.jks` completo, codificado en base64 |
| `OLLIN_ACTIVIDADES_STORE_PASSWORD` | Contraseña del almacén |
| `OLLIN_ACTIVIDADES_KEY_ALIAS` | `ollin-actividades` |
| `OLLIN_ACTIVIDADES_KEY_PASSWORD` | Contraseña de la clave |

El almacén viaja en base64 porque un secreto de Actions es texto y un `.jks` es binario:

```bash
base64 -w 0 ollin-actividades-release.jks > almacen.b64
```

Se pega el contenido de `almacen.b64` y **se borra el archivo**. En el runner se restaura en `$RUNNER_TEMP`, fuera del árbol de trabajo, para que no pueda acabar dentro de un artefacto por descuido.

Los nombres llevan la app completa y no un `OLLIN_` a secas: Ollin Finanzas se publica aparte y con su propio almacén, y unos nombres genéricos harían que cada app tomara la llave de la otra sin avisar.

### Sin secretos no se publica

Compilando en local, la ausencia de credenciales **no** falla la compilación: sale `app-release-unsigned.apk` y sigue adelante. Es a propósito, para que quien solo quiere comprobar que R8 no rompió nada no necesite el almacén.

En el flujo de publicación eso sería un desastre silencioso —una release con un APK que no se puede instalar—, así que hay tres redes.

**Antes de compilar** se comprueban los cuatro secretos juntos y se listan todos los que falten de una vez, para arreglarlos en un viaje. Un secreto ausente en Actions es la cadena vacía, no un error: si se deja pasar, la compilación tarda dos minutos en morir dentro de AGP con un `NullPointerException` que no nombra el secreto ni dice que falte uno.

En el mismo paso se abre el almacén con `keytool` para comprobar que el base64 corresponde a un `.jks` de verdad, que la contraseña lo abre y que el alias existe. Tarda un segundo y ahorra los dos minutos que R8 necesita para llegar al momento de firmar y descubrirlo. La contraseña va por `-storepass:env`, nunca por la línea de comandos.

**Después de compilar** se pasa `apksigner verify --print-certs` sobre el APK, antes de crear la release, y la huella SHA-256 del certificado se compara con la que publica el [README](../README.md#comprobar-que-el-apk-es-el-bueno). Firmado no basta: tiene que ser con *la* llave. Un almacén equivocado en los secretos —uno de pruebas, o el de otra app— produciría un APK que se instala limpio en un teléfono nuevo y que no puede actualizar a nadie que ya tenga la app. Si las huellas no coinciden, no se publica.

La misma huella se agrega al final de las notas de la release, para que quien descarga pueda compararla por un camino distinto del sitio.

## Qué se publica

El **APK**, un `checksums.txt` con su SHA-256 y `ollin-actividades-x.y.z.cdx.json`, su SBOM en CycloneDX: la lista exacta de bibliotecas y versiones que lleva dentro, sacada de `releaseRuntimeClasspath`. Sirve para contestar «¿esta versión trae la biblioteca de la alerta?» sin recompilar nada.

Además, el APK sale **atestado** con [`actions/attest`](https://github.com/actions/attest): una procedencia SLSA firmada por Sigstore con la identidad del flujo, que dice de qué commit y de qué workflow salió el binario, y una segunda atestación que ata el SBOM a ese mismo APK. La firma de Android dice *quién* firmó; la atestación, *cómo* se construyó. Se comprueba con:

```bash
gh attestation verify ollin-actividades-x.y.z.apk --repo carlosalbertoxw/ollin-actividades
```

El `.aab` se compila —un fallo de bundling es un fallo igual y conviene verlo— pero no se adjunta: no se instala en ningún teléfono, solo sirve para subirlo a Play, y una descarga que no hace lo que promete confunde a quien llega de fuera. El que se sube a Play es otro y se compila a mano: ver [Google Play](#google-play).

La huella se publica junto al archivo para que cualquiera pueda comprobar que lo que bajó es lo que salió de esa compilación. El [sitio](sitio.md) la repite, pero calculada sobre el archivo ya publicado.

## Qué se comprueba antes

| Comprobación | Dónde | Bloquea |
|---|---|---|
| Etiqueta contra `CHANGELOG` | `publicacion.yml` | Sí |
| Estilo, licencias, pruebas unitarias, Lint, `assembleRelease` | `pruebas.yml`, invocado tal cual | Sí |
| `MigracionesTest` en emulador | `publicacion.yml` | Sí |
| Actualizar sobre la versión anterior | [`actualizacion.yml`](../.github/workflows/actualizacion.yml), invocado tal cual | Sí |
| Suite de interfaz completa | [`pruebas-instrumentadas.yml`](../.github/workflows/pruebas-instrumentadas.yml) | No |

Las pruebas son **el mismo flujo** que corre en cualquier pull request, invocado con `workflow_call` en vez de copiado. Una etiqueta no puede pasar por una comprobación más floja que un cambio cualquiera, y dos copias de los mismos pasos divergen.

La prueba de actualización bloquea por la misma razón que las migraciones: instala la versión de la etiqueta anterior, la abre para que escriba sus preferencias, instala la nueva encima sin desinstalar y comprueba que sigue abriendo. Ver [desarrollo](desarrollo.md#la-prueba-de-actualización).

Las migraciones sí bloquean y las de interfaz no. Una migración equivocada deja la app sin abrir en el teléfono de quien actualiza y no hay forma de arreglarlo desde fuera; las de pantalla dependen de animaciones y relojes, y su intermitencia no puede ser lo que impida publicar una corrección. Esas corren solas los lunes y a mano cuando se ha tocado una pantalla.

## La identidad de la app

El `applicationId` y el `namespace` son `com.carlosalbertoxw.ollin.actividades`, y el código fuente vive bajo ese mismo paquete.

Lleva el dominio de quien publica y no un `mx.ollin` a secas: `mx.ollin` no está respaldado por ningún dominio registrado, y el `applicationId` es un identificador global —quien registre `ollin.mx` antes podría reclamarlo—. `com.carlosalbertoxw` sí es un espacio propio, y deja sitio para que Ollin Finanzas cuelgue del mismo tronco sin colisionar.

**Ya publicada, esta cadena no se puede cambiar.** Para Android una app con otro `applicationId` es otra app: no actualiza a la instalada, sino que se instala al lado, y la bitácora de la primera se queda donde estaba, cifrada con una llave del Keystore que la nueva no puede leer.

## Por qué hace falta firmar

Android no instala un APK sin firma, y la firma es lo que ata una actualización a la app que ya está instalada: una versión firmada con otra llave es, para el sistema, una app distinta, y se niega a actualizar. **No hay forma de recuperar un almacén de claves perdido**; la única salida sería publicar con otro `applicationId` y pedirle a cada persona que reinstale desde cero, perdiendo su bitácora.

## Cuando algo sale mal

### Una versión publicada con un error

Android no permite instalar una versión anterior encima de una más nueva: un `versionCode` menor se rechaza. No hay vuelta atrás; hay vuelta adelante.

1. Marca la release mala como *pre-release* en GitHub, para que deje de ser la «última». Con eso `sitio.yml`, relanzado a mano, vuelve a anunciar la anterior a quien no haya actualizado.
2. Corrige en `main`, agrega la entrada en `[Sin publicar]`, renómbrala a la versión de parche siguiente y etiqueta. El flujo normal hace el resto, y quien ya instaló la mala recibe el aviso de la nueva al día siguiente.
3. No borres la release mala: quien la tiene instalada necesita poder leer qué traía.

Si el error impide abrir la app, quien la tenga instalada encontrará el informe del fallo en *Acerca de* en cuanto la versión corregida abra; pedirlo es el camino más corto para saber qué pasó en su teléfono.

### La llave de firma, filtrada

Quien tenga el `.jks` y sus contraseñas puede publicar una «actualización» que todos los teléfonos aceptarían. No se puede revocar: Android no consulta listas de revocación para apps instaladas fuera de Play.

1. Borra en el acto los cuatro secretos de GitHub y revisa en *Actions* qué corrió en los últimos días.
2. Avisa en el sitio y en el README: que nadie instale nada que no venga de las releases de este repositorio, y que comparen la huella.
3. La salida de fondo es una llave nueva. Desde Android 9 la firma v3 admite rotarla (`apksigner rotate`, que firma la llave nueva con la vieja), pero el `minSdk` es 26 y Android 8 no la entiende; y una llave filtrada sigue pudiendo firmar actualizaciones que los teléfonos sin rotar aceptan. Lo seguro es otro `applicationId`: para Android sería otra app, y la gente tendría que exportar su bitácora, instalar la nueva e importarla. Escríbelo como versión con su propia entrada en el CHANGELOG, explicando el porqué.

### La llave de firma, perdida

Sin el `.jks` no se puede volver a publicar una actualización de esta app. Es el mismo final que una llave filtrada —otra app, exportar e importar—, sin la urgencia. Por eso debe haber **una copia del almacén y de sus contraseñas fuera de este equipo**, en un gestor de contraseñas o en un medio cifrado sin conexión. El secreto de Actions no sirve de respaldo: GitHub no deja leerlo.

Guarda el `.jks` y sus contraseñas en un gestor de contraseñas o en una copia fuera de este equipo. No entran al repositorio: `.gitignore` bloquea `*.jks`, `*.keystore` y `keystore.properties` precisamente porque con ellos cualquiera puede publicar una actualización falsa que Android instalaría sin protestar.

### Crear el almacén

Una sola vez, **fuera** de la carpeta del proyecto. `.gitignore` impide que el `.jks` entre a un commit, pero no que viaje cuando la carpeta se copia, se comprime o se sincroniza con la nube; por eso `storeFile` en `keystore.properties` admite una ruta absoluta o relativa que salga del proyecto (ver `keystore.properties.example`):

```bash
mkdir -p ../llaves
"$HOME/.jdks/jbr-21.0.11/bin/keytool" -genkeypair -v -keystore ../llaves/ollin-actividades-release.jks -alias ollin-actividades -keyalg RSA -keysize 4096 -validity 10000
```

Si el almacén ya vive en la raíz del proyecto, basta con moverlo a esa carpeta y cambiar `storeFile`; `./gradlew :app:signingReport` confirma que se sigue encontrando.

Los 10 000 días (unos 27 años) son la recomendación de Google: una llave vencida deja de servir para publicar actualizaciones.

**El nombre lleva la app completa, no solo `ollin`.** Ollin Actividades y Ollin Finanzas son dos aplicaciones distintas, cada una con su `applicationId` y su propio almacén. Un archivo `ollin-release.jks` no dice a cuál pertenece, y confundirlos al firmar no se nota hasta que la actualización se niega a instalarse. **Nunca firmes las dos apps con el mismo almacén:** una llave comprometida se llevaría las dos por delante, y no hay forma de rotarla sin obligar a reinstalar.

## Publicar a mano

Sigue funcionando, para una emergencia o para probar el artefacto de release en un teléfono:

```bash
cp keystore.properties.example keystore.properties   # y rellenarlo
JAVA_HOME="$HOME/.jdks/jbr-21.0.11" ./gradlew assembleRelease
```

Queda en `app/build/outputs/apk/release/app-release.apk`. Para saber con qué llave se va a firmar antes de compilar nada, sin escribir ninguna contraseña:

```bash
JAVA_HOME="$HOME/.jdks/jbr-21.0.11" ./gradlew :app:signingReport
```

Y para comprobar la firma de un APK ya construido:

```bash
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## Google Play

La copia de Play no es la del sitio: sale **sin el aviso de versiones y sin el permiso de internet**. Play no deja que una app instalada desde ahí mande a bajar su APK de otro lado, y allí la tienda ya avisa y actualiza sola. Se elige con la propiedad `ollin.canal` de [`app/build.gradle.kts`](../app/build.gradle.kts); sin ella todo se compila como siempre, así que los flujos de CI no cambian.

```bash
JAVA_HOME="$HOME/.jdks/jbr-21.0.11" ./gradlew :app:aabParaPlay -Pollin.canal=play
```

Queda en `app/build/outputs/play/ollin-actividades-x.y.z-play.aab`, firmado con la misma llave que el APK. **No se sube el de `outputs/bundle/release/`**: ese lleva el aviso de versiones. Sin `-Pollin.canal=play` o sin el almacén de claves, la tarea falla antes de compilar nada.

- **La llave.** Al dar de alta la app en Play Console, en *Play App Signing* hay que subir la llave propia (*Use a different key* → *Export and upload a key from Java keystore*) en vez de dejar que Google genere una. Con la misma llave en los dos lados, quien instaló el APK del sitio puede pasar a la versión de Play, y al revés, sin desinstalar ni perder la base. Si Google firmara con la suya, Android rechazaría esa actualización por firma distinta. Ya se hizo el 2026-10-18; si hubiera que repetirlo, `pepk.jar` falla con `NoSuchAlgorithmException: RSA/NONE/OAEPWithSHA1AndMGF1Padding` porque trae BouncyCastle sin registrarlo. Se arregla con un archivo de una línea, `security.provider.14=org.bouncycastle.jce.provider.BouncyCastleProvider`, pasado como `-Djava.security.properties=<archivo>` a un OpenJDK como el JBR: el JDK de Oracle rechaza proveedores sin firmar.
- **El `versionCode`** es el mismo en los dos canales, porque sale del CHANGELOG. Play no acepta el mismo dos veces, así que cada subida necesita una versión publicada nueva.
- **Seguridad de los datos.** Sin permiso de internet no hay nada que pueda salir del teléfono: en el formulario de la tienda la respuesta es que la app no recopila ni comparte datos.
- **Contenido de la app** (lo que se declaró en *Política y programas → Contenido de la app*):
  - **Política de privacidad:** <https://carlosalbertoxw.com/ollin-actividades/privacidad/>, en [`web/privacidad/index.html`](../web/privacidad/index.html).
  - **Clasificación de contenido:** categoría *Utilidad, productividad, comunicación u otro*, y *no* a todo el cuestionario: sin violencia, sin interacción entre usuarios, sin ubicación, sin compras.
  - **Seguridad de los datos:** no recopila ni comparte datos.
  - **Apps gubernamentales:** no.
  - **Funciones financieras:** ninguna.
  - **Apps de salud:** *Actividad y ejercicio*, porque se registra la actividad física —minutos, kilómetros, pasos, calorías— con su meta diaria. No usa Health Connect ni sensores: todo lo anota quien usa la app.
  - **Estado de comerciante (UE):** no comerciante: proyecto personal, gratuito, sin anuncios, compras ni ingresos. Si eso cambia, hay que actualizarlo.

- Se compila a mano y no en `publicacion.yml`: subirla sola pediría una cuenta de servicio de Play Console como un secreto más, y por ahora se sube desde el navegador.
- **La ficha de la tienda.** Los textos, el ícono y la imagen destacada están en [`fastlane/metadata/android/es-419/`](../fastlane/metadata/android/es-419/), con la estructura que entienden Play y F-Droid, y se copian a mano en *Ficha de Play Store principal*. El ícono y la destacada se regeneran con [`fastlane/fuentes/genera.sh`](../fastlane/fuentes/genera.sh) (Chrome y Pillow) a partir de los mismos trazos del ícono de la app. Las capturas salen del teléfono con datos inventados, nunca los propios: `./gradlew :app:connectedDebugAndroidTest -Pollin.canal=play -Pandroid.testInstrumentationRunnerArguments.class=com.carlosalbertoxw.ollin.actividades.muestra.DatosDeMuestra -Pandroid.testInstrumentationRunnerArguments.muestra=si -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` vacía la app `.debug` y la llena con [`DatosDeMuestra`](../app/src/androidTest/java/com/carlosalbertoxw/ollin/actividades/muestra/DatosDeMuestra.kt) (sin `muestra=si` la suite pasa de largo y no borra nada). Luego `adb exec-out screencap -p` en cada pantalla, sin candado —con candado la ventana es segura y la captura sale negra—, y se recorta la barra de estado y la de navegación: Play no acepta un lado mayor que el doble del otro. Play pide de dos a ocho.

## Qué lleva la compilación de release

- **R8 con `isMinifyEnabled` e `isShrinkResources`.** Las reglas de [`proguard-rules.pro`](../app/proguard-rules.pro) conservan las entidades de Room —para que los nombres de columna no se ofusquen— y las clases de SQLCipher, a las que se llama desde JNI.
- **Solo recursos en español** (`localeFilters`), porque la app es monolingüe.
- **Firma v2 y v3, sin v1.** `minSdk` es 26 y ya entiende v2; firmar también el zip antiguo solo agrega una firma que nadie verifica.

## Antes de etiquetar

- Que `main` esté verde.
- Revisar que la última corrida de [`pruebas-instrumentadas.yml`](../.github/workflows/pruebas-instrumentadas.yml) esté en verde: corre sola en cada PR que toca la app, pero no bloquea la fusión.
- Que la base abra con el APK de release ya lo comprueba [`actualizacion.yml`](../.github/workflows/actualizacion.yml), que instala el de release encima del de la versión anterior y bloquea publicar: R8 puede romper cosas que la compilación de depuración no enseña. Lo que no ve es la pantalla; si se tocó alguna, abrir el de release en un teléfono y recorrerla.
- Si hay migración nueva, instalar **encima** de la versión anterior con datos dentro, no sobre una instalación limpia. Es el único camino que recorre la gente y el único que el emulador no reproduce del todo.
- Dejar el `CHANGELOG` como quedará publicado: ese texto es el cuerpo de la release y lo que la app enseña en *Acerca de*.
