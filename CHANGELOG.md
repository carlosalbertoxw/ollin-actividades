# Historial de cambios

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y versionado según [SemVer](https://semver.org/lang/es/).

**Este archivo manda.** No es un resumen escrito después: es de donde salen las tres cosas que definen una publicación.

1. [`app/build.gradle.kts`](app/build.gradle.kts) lee de aquí el `versionName` y deriva el `versionCode`. No hay ningún número de versión escrito a mano en el build.
2. El flujo de [publicación](.github/workflows/publicacion.yml) toma la sección de la versión etiquetada y la usa como cuerpo de la release de GitHub.
3. El [sitio](docs/sitio.md) publica este historial y el `version.json` que consulta la app para avisar de una actualización.

Por eso un tag `v1.2.0` sin su `## [1.2.0]` aquí arriba **falla antes de compilar nada**. Es a propósito: una versión sin notas es una versión que nadie sabe si le conviene instalar.

Lo que todavía no se publica se va acumulando bajo `## [Sin publicar]`; al etiquetar, esa sección se renombra con el número y la fecha.

Los enlaces van con dirección completa: el mismo texto se lee en GitHub, en el sitio y en el cuerpo de la release, y una ruta relativa solo funcionaría en uno de los tres.

## [Sin publicar]

### Seguridad

- **Las herramientas de compilación ya no arrastran una guava con una vulnerabilidad conocida.** El plugin de Android traía la 33.7.1, Lint la 33.4.0 y el procesador de Room la 33.2.1, las tres afectadas por [GHSA-xxph-c9ww-hj94](https://github.com/advisories/GHSA-xxph-c9ww-hj94); ahora el build exige la 33.7.2. No viajaba en el APK, pero corría en la máquina que firma las releases.
- **La base cifrada pasa a SQLCipher 4.22.0, con SQLite 3.55.0.** Sus autores piden actualizar, sobre todo a quien abre bases o SQL que no controla: esa versión de SQLite trae muchas correcciones importantes. Sigue siendo SQLCipher 4, así que la base no cambia de formato y no hay nada que migrar.

### Cambiado

- Bibliotecas y herramientas al día, iguales en las dos apps: AndroidX Core 1.20.0, Fragment 1.9.2, KSP 2.3.16, Gradle 9.9.4, Spotless 8.12.0, el plugin del SBOM de CycloneDX 3.6.1 y Vite 8.4.4. Kotlin sigue en 2.4.21: CodeQL todavía no analiza Kotlin 2.5.

### Corregido

- **La fusión automática de Dependabot ya arranca.** El flujo que activa el auto-merge en los parches y las menores usaba `pull_request_target`, que GitHub ya no deja arrancar en un repositorio público: salía en rojo en cada PR y nunca llegó a fusionar nada. Ahora usa `pull_request`.

## [1.4.0] - 2026-12-10

Tus propios ámbitos, cada uno con su meta del día, unidades de medida editables, un respaldo que lleva toda tu configuración y cifras que ya no se cortan en las tarjetas.

### Añadido

- **Ollin Actividades se puede compilar para Google Play.** La copia de Play no busca versiones nuevas —ahí avisa y actualiza la tienda— y ni siquiera tiene permiso de internet. La del sitio no cambia. Ver [Google Play](https://github.com/carlosalbertoxw/ollin-actividades/blob/main/docs/publicacion.md#google-play).
- **Tus propios ámbitos.** Trabajo, Actividad física, Hábito y Personal eran fijos; ahora son tuyos. En Categorías, tocando el nombre de un ámbito, se renombra, se le cambia el color y el ícono, o se borra —sus categorías quedan sin ámbito, ningún registro se pierde—, y con **Nuevo ámbito** se crean los que falten. Los cuatro de siempre siguen ahí. Ver [ámbitos](https://github.com/carlosalbertoxw/ollin-actividades/blob/main/docs/modelo-de-datos.md#ambito).
- **Una meta del día para cada ámbito.** Solo Trabajo y Movimiento tenían meta, y vivía en Ajustes. Ahora cualquier ámbito puede tener la suya, y la pantalla de hoy pone una tarjeta de avance por cada ámbito con meta. Las que ya tenías pasan solas a Trabajo y Actividad física.
- **Tus propias unidades de medida.** Las nueve de siempre se pueden renombrar, cambiar de abreviatura o de decimales, y se crean las que falten —brazadas, libros, litros— en **Ajustes → Unidades de medida**. La analítica ya no suma solo kilómetros: muestra lo acumulado en cada unidad que usaste.
- **El respaldo lleva toda tu configuración.** El `.xlsx` trae siempre tres pestañas más: **Ambitos** y **Unidades**, con todo lo que tienen, y **Configuracion** —tema, recordatorios, registro rápido, respaldo y exportación—. Al importarlo vuelven: lo que ya tenías con el mismo nombre se actualiza y lo que falta se agrega. El candado y el PIN nunca viajan: el libro sale sin cifrar. Los libros de antes siguen entrando: sus ámbitos y unidades caen en los que nacieron de ellos.

### Cambiado

- Bibliotecas y herramientas al día, iguales en las dos apps: AGP 9.5.3, KSP 2.3.15, kotlinx-serialization 1.13.0, Compose BOM 2026.12.00, lifecycle 2.11.1, activity-compose 1.13.0, biometric 1.4.0, DataStore 1.3.0, SQLCipher 4.21.0 —con SQLite 3.54.1—, Robolectric 4.18.1, Gradle 9.8.2, Spotless 8.10.4, Vite 8.4.1 y las acciones de GitHub en sus últimas versiones. Kotlin se queda en 2.4.21 hasta que CodeQL pueda analizar Kotlin 2.5. Compose 1.13 exige compilar contra la API 37.1 o posterior, así que la app se compila contra la 37.2; se sigue portando como en la 36. El classpath del build fija jackson 2.23.0.
- El sitio declara su dirección canónica, Open Graph y datos estructurados, para que el enlace se vea completo al compartirlo, y publica su propio sitemap y la política de privacidad de la app, en su propia página.
- Los parches y las versiones menores que propone Dependabot se fusionan solos cuando el CI queda en verde, y las pruebas de interfaz corren en cada PR que toca la app.

### Corregido

- **Las cifras de las tarjetas ya no se pueden cortar.** Si una duración o un indicador no cabe en su tarjeta —en un teléfono angosto, con muchas horas acumuladas—, la letra se encoge hasta que cabe entera, en vez de recortarse o partirse en dos renglones.

## [1.3.0] - 2026-10-14

### Seguridad

- **El candado del teléfono ya no se puede abrir fingiendo el diálogo.** Al desbloquear con huella, patrón o PIN del teléfono, la app ya no se fía del aviso del diálogo: exige que una llave del Keystore, que solo se habilita tras una autenticación real, funcione. Como las huellas débiles no pueden habilitarla, ahora se pide huella de clase fuerte; con una débil se entra con el patrón o el PIN.
- **Los recordatorios no dicen de qué se trata si la app tiene candado.** Con candado puesto, el aviso de un hábito o de una tarea dice que hay algo pendiente, sin nombre ni detalle. Antes iban marcados como privados, pero con el ajuste de fábrica de Android una notificación privada se lee completa en la pantalla de bloqueo.
- **Un `.xlsx` manipulado ya no cierra la app ni le agota la memoria.** Se rechazan los libros que declaran un DOCTYPE —en Android el lector no sabía prohibirlo por su cuenta—, los que traen miles de partes y los que ponen celdas más allá de la última fila o columna de Excel, que con un archivo de un kilobyte pedían miles de millones de renglones. Tampoco pasa ya con miles de filas que llegan, aunque sea con una celda vacía, hasta la última columna, ni con hojas que solo traen la última fila vacía: el libro entero tiene un tope de casillas, y las filas de relleno también cuentan. Y se rechazan los libros que apuntan varias hojas al mismo contenido, que antes se leía una vez por cada una.
- **El aviso de versión nueva solo lleva a las releases de este repositorio.** Antes bastaba con que el enlace fuera `https`; quien se quedara con el dominio del sitio podría haber anunciado a todas las instalaciones una «versión nueva» con el enlace que quisiera. Ahora el botón solo abre descargas de `github.com/carlosalbertoxw/ollin-actividades/releases`, el sitio solo puede redirigir a sí mismo y las notas se recortan a 300 caracteres.
- **Girar el teléfono ya no vuelve a pedir la llave.** Con candado puesto, girar la pantalla, cambiar de tema o de tamaño de ventana contaba como salir de la app y la cerraba.
- **Un candado que no se puede leer ya no deja la app abierta.** Si el modo de bloqueo guardado no se reconoce, la app pide el PIN si hay uno, o la credencial del teléfono; antes se abría sin pedir nada.
- **La huella del PIN ya no se puede comprobar fuera del teléfono.** Además de PBKDF2, se sella con una llave del Keystore que no se puede extraer: con el archivo de preferencias copiado, probar los diez mil PIN ya no es cuestión de minutos. Los PIN puestos con versiones anteriores siguen abriendo, y se sellan solos la siguiente vez que aciertas.
- **Un solo freno para todo PIN.** La pantalla de bloqueo y el diálogo de *Ajustes* que pide el PIN actual comprueban por el mismo sitio, de uno en uno, con la misma cuenta de fallos y la misma espera; abrir uno después de fallar en el otro no regala un intento.
- **El aviso de versión nueva tampoco sigue redirecciones fuera de la carpeta del sitio.** Los dos dominios del sitio sirven también otras páginas de la misma cuenta; ahora un salto tiene que caer dentro de `/ollin-actividades/`.
- **Un fallo del PIN se cuenta antes de dejar probar otra vez.** El botón volvía a habilitarse un instante antes de que se apuntara el fallo y empezara la espera.
- **La consulta de versión nueva ya no dice qué teléfono tienes.** Sin un nombre propio, Android la mandaba con el suyo, que incluye el modelo del teléfono, la versión de Android y la compilación. Ahora lleva `OllinActividades` y nada más.
- **Un selector de archivos que no llega a abrirse ya no deja armado el minuto de gracia.** Si el teléfono no tenía con qué elegir el `.xlsx`, o la pantalla de desbloqueo del sistema no se abría, la siguiente salida de verdad —pulsar Inicio— se llevaba el minuto sin pedir la llave. Ahora el aviso se retira en el acto y, de todos modos, caduca a los cinco segundos.
- **Las herramientas de compilación ya no arrastran bibliotecas con vulnerabilidades conocidas.** El plugin del SBOM traía jackson 2.22.1 y el de cobertura, freemarker 2.3.32; aun en sus versiones nuevas siguen sin traer las corregidas, así que el build fija jackson 2.22.3 y freemarker 2.3.35. No viajaban en el APK, pero corrían en la máquina que firma las releases.

### Añadido

- **El aviso de respaldo, también en Hoy.** Cuando toca respaldar, además de la notificación semanal sale un aviso arriba de Hoy cada vez que abres la app, hasta que exportes. Tocarlo lleva a Archivo, y desaparece solo en cuanto exportas. La cruz lo quita por esta vez; vuelve la siguiente vez que abras la app. Se apaga junto con la notificación, en Ajustes.
- **Informe del último fallo.** Si un error cierra la app o le impide arrancar, la siguiente vez *Acerca de* enseña el informe —versión, Android y la traza— para leerlo, copiarlo o borrarlo. Se queda en el teléfono; no se manda a ningún lado.
- **Licencias de terceros** en *Acerca de*, con el aviso de SQLCipher y la lista de bibliotecas bajo Apache 2.0. El código se publica ahora bajo licencia [MIT](https://github.com/carlosalbertoxw/ollin-actividades/blob/main/LICENSE).
- **La huella del certificado de firma**, en el README, en el sitio y en las notas de cada release, para comprobar que el APK descargado es el bueno. La publicación se niega a salir si el APK va firmado con otra llave.
- **Cada release lleva su SBOM y una atestación de procedencia.** El inventario de bibliotecas que trae el APK, en CycloneDX, y una atestación firmada por Sigstore que dice de qué commit y de qué flujo salió. Se comprueba con `gh attestation verify` (ver el README).

### Cambiado

- **Los textos llevan sus acentos.** Les faltaban a la pestaña *Hábitos*, al diálogo de hábitos, a *Analítica*, a casi todo *Acerca de* y a varios avisos, como «Usa tu patrón, PIN o contraseña».
- **Las fechas de otro año dicen el año.** Al capturar algo de diciembre en enero se lee «Martes 2 de diciembre de 2025»; las de este año siguen sin él. Es la misma forma que usa Ollin Finanzas.
- **Las categorías de una instalación nueva llevan acento:** Correo y administración, Meditación e Hidratación. Las que ya tienes no cambian, y un respaldo viejo las reconoce igual.
- **Herramientas y bibliotecas al día.** Android Gradle Plugin 9.4.1 —que ya compila Kotlin por sí mismo—, Gradle 9.8.1, Kotlin 2.4.21, Compose BOM 2026.09, Room 2.8, Navigation 2.10, SQLCipher 4.19.1 y Vite 8.3.4, entre otras, iguales que en Ollin Finanzas. La app se compila contra la API 37 de Android, pero se sigue portando como en la 36: subir el `targetSdk` cambia el comportamiento en el teléfono y va aparte. Ya no hace falta un JDK 21 para compilar; sirve cualquiera desde el 17.
- *Acerca de* avisa de que el `.xlsx` exportado no va cifrado, a diferencia de la base.
- La publicación se niega a etiquetar una versión con menor o parche por encima de 99, que repetiría el `versionCode` de otra; las dependencias del sitio pasan por `npm audit` en cada cambio, y la prueba de actualizar sobre la versión anterior deja siempre el log y distingue un fallo suyo de uno de la app.
- La prueba que bloquea publicar instala ahora el APK de **release** —con R8, como el que se descarga— encima del de la versión anterior; antes usaba los de depuración, y comprobar el de release era un paso a mano. Y el despliegue del sitio se niega a publicar un `version.json` que la app descartaría, lo que habría apagado el aviso de versión nueva en todas las instalaciones sin que nada fallara.
- Las licencias de terceros incluyen ahora todo lo que viaja en el APK —faltaban Protocol Buffers, kotlinx.serialization, Okio y algunas anotaciones—, y la integración continua falla si entra una biblioteca con una licencia fuera de la lista permitida.
- **Si las notificaciones están apagadas, *Ajustes* ofrece permitirlas.** El botón pide primero el permiso del sistema y, si ya se negó, abre los ajustes de notificaciones de la app. Es el mismo aviso que en Ollin Finanzas.
- **La pantalla del candado dice qué app está bloqueada**: «Ollin Actividades está bloqueada», ahora que las dos apps de Ollin pueden vivir en el mismo teléfono.
- CI mide la cobertura de las pruebas unitarias; los flujos ya no dejan el token de GitHub guardado en el disco del runner; el SBOM de cada release entra en `checksums.txt`, y los checks de CodeQL se llaman igual que en Ollin Finanzas.

### Corregido

- **Guardar un hábito con recordatorio pide el permiso de avisos.** Solo se pedía desde *Ajustes*: un hábito con hora se guardaba sin permiso y su aviso nunca sonaba. Ahora el permiso se pide al guardarlo, igual que los compromisos de Ollin Finanzas.
- **Los conteos concuerdan.** *Hoy* decía «45 minutos registradas» y ahora «Tiempo registrado: 45 minutos»; *Registro* y *Analítica* dicen «1 registro» y la captura «1 minuto», donde antes salía «1 registros» y «1 minutos».
- **Un fallo al abrir la base ya no cierra la app en segundo plano.** Si la base no podía abrirse, los recordatorios que se despiertan al reiniciar el teléfono o al sonar una alarma cerraban la app cada vez, sin pantalla delante. Ahora el fallo queda en el informe de *Acerca de* y la app no se cae.
- **Un archivo de ajustes dañado ya no deja la app inservible.** La app se cerraba en cada arranque, y la única salida era borrar sus datos, base incluida. Ahora los ajustes vuelven a los de fábrica, salvo el candado: se pide la credencial del teléfono, porque el PIN se perdió con el archivo.
- **Las hojas exportadas suman bien aunque una categoría lleve `*`, `?` o empiece con `<`.** Las fórmulas de *Por categoría* tomaban el nombre como patrón, así que «Lectura\*» sumaba también «Lectura técnica» al recalcular la hoja. Ahora se compara el nombre literal.
- Al importar un libro demasiado grande para la memoria, el mensaje aconsejaba exportar menos pestañas; ahora dice qué hacer con el archivo que se está importando.
- **El sitio vuelve a desplegarse con la última release.** El flujo pedía la descarga por un campo que `gh release view` no tiene y salía nulo; ahora usa el enlace público y, si una release no lo trae, falla con un mensaje claro en vez de publicar un `version.json` roto.
- Las pruebas que corren en emulador descargan la imagen con reintentos: una descarga corrupta dejaba el job en rojo sin haber corrido ninguna prueba.

## [1.2.1] - 2026-09-29

### Corregido

- **Hacer un hábito antes de tiempo ya cuenta en el modo «desde que lo hice».** Si tocaba el 16 y lo hacías el 15, el 16 volvía a salir pendiente como si no lo hubieras hecho, y la fecha siguiente se contaba desde el día equivocado. Ahora el ciclo se cierra el día en que lo hiciste y los quince días siguientes empiezan ahí: tocará el 30. Tampoco suena el recordatorio del 16. Lo hecho antes del ancla sigue sin contar, y en **fechas fijas** hacerlo antes no mueve el calendario, igual que hacerlo tarde.

## [1.2.0] - 2026-09-06

### Añadido

- **Lo vencido se anuncia en Hoy, y sube al principio de la lista.** Aparecer ya aparecía —eso fue la 1.1.0— pero sin distinguirse de lo que toca hoy: había que entrar a la lista de hábitos para enterarse de que algo llevaba tres semanas esperando. Ahora lleva su propio renglón —«*Vencido · tocaba el 20 ago*»— y los vencidos van arriba, con el que lleva más esperando primero: una deuda de tres semanas no puede quedar debajo de una de ayer solo porque el hábito se creó después. Lo demás de la lista no se mueve, sigue en el orden que le pusiste.

### Cambiado

- **La lista de hábitos dice cuándo vuelve a tocar, en vez de «hoy no toca».** La leyenda anterior era cierta y no servía: no distingue entre faltan dos días y faltan dos meses, que es justo lo único que uno quiere saber de un hábito trimestral. Ahora se lee «*Cada trimestre · toca el 16 nov*». Sigue diciendo «hoy no toca» cuando la fecha de verdad no se puede saber, que son dos casos y los dos son «todavía no» y no «nunca»: en el modo **desde que lo hice** la siguiente fecha nace de cumplir la que está vencida, y un hábito de días elegidos sin ningún día marcado no toca jamás.
- **La lista de hábitos se ordena por fecha y no por antigüedad.** Una sola línea de tiempo: lo vencido arriba —lo que lleva más esperando primero—, luego lo de hoy, luego lo que viene de más cerca a más lejos, y al final lo que todavía no tiene fecha que dar. Empatados en fecha mandan el orden de siempre. Los pausados no entran: siguen en su propia sección al fondo, donde su fecha no significa nada mientras estén parados.
- **Las fechas cortas llevan el año cuando no es este.** Un hábito anual que toca el 5 de marzo del año que viene se anunciaba como «5 mar», que se lee como esta semana.

## [1.1.0] - 2026-08-31

### Añadido

- **Los hábitos periódicos eligen qué pasa si los haces tarde.** Hasta ahora el calendario era siempre fijo: uno cada quince días anclado al 1 tocaba el 16 y el 31, y hacerlo el 20 no movía nada — el siguiente seguía siendo el 31, once días después. Ahora cada hábito elige entre **fechas fijas**, que es lo de antes y sigue siendo lo de fábrica, y **desde que lo hice**, donde el intervalo vuelve a empezar en cada cumplimiento. Lo primero es para la renta del día 1; lo segundo, para cambiar el filtro cada quince días. El modo viaja en el `.xlsx`, en la columna *Si se hace tarde* de la pestaña *Habitos*.
- **Lo vencido se queda a la vista.** Un hábito periódico que tocó y no se hizo sigue apareciendo en Hoy y en la lista, con la fecha en que tocaba, hasta que se haga o llegue la siguiente ocurrencia. Antes solo era cierto el día exacto, así que uno cada tres meses que se pasaba un día no volvía a asomar en tres meses: no se fallaba, se perdía de vista. Los recordatorios siguen avisando **solo el día que toca**, para que un olvido no se convierta en una campana diaria.
- **Recordatorio de respaldo, cada semana sin exportar.** La base va cifrada con una llave del Keystore que no se respalda ni viaja a otro teléfono: el `.xlsx` no es *un* respaldo, es el único. No avisa si la bitácora está vacía, no avisa el día que se instala —el primer arranque estrena el plazo en vez de disparar— y un aviso desatendido no se repite hasta la semana siguiente. Exportar reinicia el plazo.
- **Aviso al encontrar una versión nueva**, una vez por versión, con el recordatorio de respaldar pegado: instalar un APK encima es el momento en que más importa tener el `.xlsx` a salvo. Hasta ahora había que entrar a *Acerca de* a mirarlo.
- El aviso de respaldo **dice cuántos días llevas**: «Tu último respaldo es de hace 21 días». «Acuérdate de respaldar» deja de leerse a la tercera semana porque no dice nada que quien lo ve no sepa ya. Quien no ha respaldado nunca lee su propia frase, no una cuenta inventada.
- Los dos tienen interruptor propio y **no cuelgan del de hábitos**: apagar los avisos de hábitos es decir «no me persigas con lo que me propuse», no renunciar a la red de seguridad. Tienen su propio interruptor en Ajustes.
- Una prueba de actualización sobre emulador: instala la versión de la etiqueta anterior, la abre para que escriba sus preferencias, instala la nueva encima sin desinstalar y comprueba que sigue abriéndose. **Bloquea la publicación**, junto a las migraciones.
- `EsquemaTest` vigila dos cosas que antes no vigilaba nadie: que la versión del esquema **nunca retroceda**, y que **una versión que ya salió no cambie de forma**. Son las dos caras del fallo de abajo.

### Arreglado

- **La app se cerraba al abrirse en los teléfonos que venían de una compilación de desarrollo.** El esquema de la base había usado la versión 2 antes de la primera publicación, y al preparar la 1.0.0 se bajó a 1 porque no había nada publicado que migrar. No había nada publicado, pero sí teléfonos con una base marcada como 2: para esos, instalar la 1.0.0 o la 1.0.1 era un downgrade, y Room se niega a abrir una base más nueva que la app. La versión volvió a subir, con una migración de la 1 a la 2 que no hace nada porque las dos describen el mismo esquema. Nadie pierde datos y las dos procedencias abren.
- **Un fallo al arrancar ya no mata la app en silencio.** La excepción salía del `launch` de `OllinApp` y el proceso desaparecía sin diálogo ni mensaje. Ahora se atrapa y se enseña una pantalla que dice qué pasó, que los datos siguen intactos y qué hacer.

### Cambiado

- **Los recordatorios de hábitos y tareas nacen encendidos.** Antes nacían apagados, por no mandar notificaciones que nadie pidió; el problema es que un recordatorio que hay que ir a activar lo activa quien ya se acordaba solo, o sea quien menos lo necesita. Encendido no significa que suene sin permiso: desde Android 13 hace falta `POST_NOTIFICATIONS`, y Ajustes avisa mientras falte. Quien lo tenga apagado a propósito sigue igual: solo cambia lo que encuentra una instalación nueva o quien nunca tocó el interruptor.
- Las lecturas de preferencias comprueban el tipo en tiempo de ejecución y tratan como ausente lo que no cuadre. Ninguna clave ha cambiado de tipo aquí, así que no había nada roto: es la red que le faltó a [Ollin Finanzas](https://github.com/carlosalbertoxw/ollin-finanzas), donde el mismo descuido cerró la app al arrancar en los teléfonos que venían de la versión anterior. La regla sigue siendo que una clave no cambia de tipo nunca.

## [1.0.1] - 2026-08-30

### Arreglado

- **El aviso de actualizaciones no llegaba a preguntar nada.** La dirección que la app consulta va compilada dentro del APK, y al poner un dominio propio delante de GitHub Pages el `.github.io` empezó a responder con un 301. La app no seguía redirecciones —para que un salto no pudiera acabar en `http`— y trataba cualquier respuesta que no fuera 200 como un fallo, así que la 1.0.0 nunca se entera de que hay versión nueva. Ahora se sigue **un** salto, y solo si el destino también es `https`.
- El campo `sitio` del `version.json` salía como `http://` mientras «Enforce HTTPS» estuviera sin activar en Pages. Se fuerza a `https` al generarlo.

## [1.0.0] - 2026-08-30

Primera versión pública.

### Añadido

- **Registro con cronómetro o a mano.** Una actividad se puede medir mientras pasa o anotarse después con los minutos que recuerdes. Solo puede haber un cronómetro corriendo: arrancar otro cierra el anterior.
- **Hábitos con rachas.** Cadencia diaria, en días elegidos de la semana, cierto número de veces por semana, o cada tantos días o meses contando desde un ancla. La racha del día en curso es de cortesía: un hábito sin marcar está pendiente, no fallado.
- **Analítica sobre lo completado.** Minutos por día, por categoría y por ámbito en ventanas de 7, 30 o 90 días. Lo pendiente no infla ninguna cifra.
- **Exportación e importación en Excel.** Un `.xlsx` con fórmulas vivas (SUMIFS, COUNTIFS), escrito y leído sin dependencias externas. Lo que sale puede volver a entrar, catálogos incluidos.
- **Recordatorios.** Un aviso por cada hábito que toque y no hayas cumplido, a la hora que le pongas, y por cada tarea pendiente a su hora de inicio. Nacen apagados.
- **Bloqueo opcional.** Con la credencial del teléfono (patrón, PIN, huella) o con un PIN propio de Ollin, con espera creciente ante los intentos fallidos.
- **Base cifrada.** AES-256 con SQLCipher y la frase envuelta en el Keystore de Android. No hay camino sin cifrar.
- **Aviso de actualizaciones.** Ollin consulta una vez al día si hay una versión más nueva publicada y lo enseña en *Acerca de*. Se apaga en Ajustes. Ver [seguridad y privacidad](https://github.com/carlosalbertoxw/ollin-actividades/blob/main/docs/seguridad.md).
- **Sitio de descarga** en GitHub Pages, con el APK firmado, su huella y las instrucciones de instalación fuera de la tienda.

[Sin publicar]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.4.0...HEAD
[1.4.0]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.3.0...v1.4.0
[1.3.0]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.2.1...v1.3.0
[1.2.1]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.2.0...v1.2.1
[1.2.0]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.0.1...v1.1.0
[1.0.1]: https://github.com/carlosalbertoxw/ollin-actividades/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/carlosalbertoxw/ollin-actividades/releases/tag/v1.0.0
