# Arquitectura

Clean Architecture ligera en tres módulos KMP más los dos lanzadores.

```
androidApp ─┬─> ui ──> data ──> core
            └──────────────────> core
iosApp ─────> ui (framework AimUi)
```

`data` expone `core` como `api`, así que `ui` ve el modelo y los casos de uso a través de `data`.
`androidApp` también depende de `core` directamente: sus workers llaman a `CheckTicketsUseCase` y a
`DrawCalendar`. `iosApp` es un proyecto Xcode, no un módulo Gradle: enlaza el framework `AimUi` que
genera `ui`.

## core

Kotlin puro, solo `commonMain`.

- `model/`: `Ticket` (número, importe y premio por décimo en céntimos, nombre del fichero de su foto y
  notas), `AppState`, `PastDraw` (un sorteo
  archivado), `MainPrizes` (los 13 números de los premios mayores de un año, `null` los que no han
  salido, con `MainPrizeCategory` y su importe por décimo), `DrawStatus`,
  `DrawResults`, `PrizeCalculator` y `PrizeNotification` (lo que hay que notificar: número, lo
  jugado y el premio).
- `repository/`: interfaces que implementan otras capas: `TicketRepository` (estado persistente),
  `LotteryRepository` (resultados y premios mayores) y `PrizeNotifier` (notificación local).
- `usecase/`: `AddTicketUseCase` (si el número ya existe suma el importe y conserva sus notas, y su
  foto si la tiene), `EditTicketUseCase`, `DeleteTicketUseCase`, `SetTicketPhotoUseCase` (pone o quita
  la foto) y `CheckTicketsUseCase`. Los cuatro primeros devuelven un `TicketError`
  (número o importe no válido, número repetido al editar, número que ya no existe, notas de más de
  500 caracteres) o `null` si todo
  fue bien, en lugar de lanzar excepciones. `DrawCalendar` tiene las horas del sorteo: inicio el 22
  de diciembre a las 9:00 de Madrid, fin de las comprobaciones automáticas a las 14:30 y el intervalo
  de 5 minutos; hasta el 23 de marzo, el sorteo que cuenta es el del año anterior. `DrawCycle.kt` tiene dos
  funciones puras sobre `AppState`: `forDrawAt` (el estado con el sorteo anterior ya archivado; los
  números siguen con sus notas y sin foto, y el histórico no guarda ni notas ni fotos) e
  `isWatchDue` (si toca seguir el sorteo).
- `util/`: `Money` (formato y lectura de importes; como mucho 20.000 € por número, también al
  sumar) y `TicketNumber` (validar y normalizar un número de 5 cifras).
- `scan/`: `TicketTextParser` (números e importes del texto de una foto), `TextLines` (junta en
  líneas los trozos que da el OCR) y `SpanishWords` (números y cantidades escritos en letra); ver
  [escaneo-de-boletos.md](escaneo-de-boletos.md).

`CheckTicketsUseCase` pide los resultados de todos los números de una vez, guarda el premio por
décimo de cada uno y decide qué notificar: un número con premio se notifica si su premio (para lo
jugado) es distinto del último notificado. Si un premio desaparece (corrección de la lista
provisional) se olvida, y se vuelve a notificar si reaparece. Es un `single` de Koin con un `Mutex`:
la comprobación de la pantalla, la del servicio y las de WorkManager nunca se solapan.

La misma instalación sirve para el sorteo del año siguiente. `AppState.drawYear` dice a qué sorteo
pertenece la lista. La 1.0.2 y anteriores no lo guardaban: en ese caso se deduce de la última
comprobación con éxito (`lastCheckEpochMillis`), que siempre es del último sorteo empezado en esa fecha
(`DrawCalendar.lastStartedDrawYear`). No se usa `drawYear` para deducirlo porque la 1.0.2 permite
comprobar el sorteo de diciembre hasta junio. Si tampoco hay ninguna comprobación, la lista se asigna al
sorteo vigente.

Si la lista es de un sorteo anterior, `forDrawAt` lo archiva en `AppState.history` como un `PastDraw`
(año, estado del sorteo y, por número, lo jugado y el premio por décimo) y deja la lista con los números
y lo jugado, sin premios, notificaciones, estado del sorteo ni última comprobación. Todo va en el mismo
`update`, así que se guarda en una sola escritura. Lo hace lo primero que ocurra en el ciclo nuevo: una
comprobación (`CheckTicketsUseCase`) o añadir, editar o eliminar un número. `TicketsUiMapper` y
`DrawWatch` lo aplican también al leer. Ningún caso de uso modifica `history`: los años archivados son
de solo lectura.

`AppState.mainPrizes` guarda el último resumen de los premios mayores del sorteo. `CheckTicketsUseCase`
lo pide después de guardar y notificar los resultados, en un `update` aparte, para que un fallo del
resumen no toque la comprobación; lo fusiona con el guardado sin devolver a pendiente un número
conocido. `forDrawAt` no lo archiva: al cambiar de ciclo el estado nuevo empieza sin él.

Todos los importes van en céntimos (`Long`). Los premios se publican por décimo de 20 € y son
proporcionales a lo jugado: `premio = premioPorDécimo × jugado / 20 €`. Son importes brutos (sin la
retención del 20 % por encima de 40.000 € por décimo).

## data

- `remote/`: tres `ResultsSource` en cadena (`SelaeSource`, `MirrorSource`, `ElPaisSource`) detrás
  de `LotteryRepositoryImpl`, que pide además el resumen de los premios mayores al `MainPrizesSource`
  (`MirrorSource`); ver [fuentes-de-resultados.md](fuentes-de-resultados.md). El cliente
  HTTP es Ktor con OkHttp en Android y Darwin en iOS. `SourceLog` deja una línea por consulta en el
  log de Android (`AimSources`) y no hace nada en iOS.
- `local/SettingsTicketRepository`: el estado completo como un documento JSON en el almacén clave-valor
  de la plataforma (SharedPreferences o NSUserDefaults). Cada `update` parte de lo guardado.
- `DataFactory`: crea los dos repositorios; el módulo de Koin de `ui` lo usa para cablearlos.

## ui

- `tickets/`: `TicketsViewModel` (estado de pantalla, bucle de comprobación cada 5 minutos mientras la
  pantalla está visible), `TicketsUiMapper` (textos en español), `TicketsScreen`, `TicketFormSheet`
  (alta y edición a mano), `DuplicateHint` (aviso de número repetido, en el formulario y en la
  revisión del escaneo), `AddSource`/`AddSourceStore` (la forma de añadir que el usuario fijó,
  guardada en el móvil) y `TicketSort`/`TicketSortStore` (los órdenes de la lista y el elegido,
  también guardado en el móvil). `TicketsUiMapper` ordena los `Ticket` antes de mapearlos.
  `HistoryScreen`: los sorteos anteriores, en solo lectura. `MainPrizesScreen`: los premios mayores del
  sorteo, en solo lectura. Las dos usan la misma cabecera (`BackHeader`); `App` decide cuál de las tres
  pantallas se ve.
  `TicketBack` gira la tarjeta de un número (`FlippableTicket`) para enseñar su foto y sus notas, y
  `PhotoViewer` abre la foto a pantalla completa.
- Fotos de los números: `Ticket` solo guarda el nombre del fichero. `TicketPhotoStore` (interfaz)
  guarda las copias: `AndroidTicketPhotoStore` las deja en `files/ticket-photos/`, reducidas a 1600 px
  en su lado largo, derechas y en JPEG sin metadatos; en iOS, `NoTicketPhotoStore` no guarda ninguna.
  `TicketsViewModel` las limpia al arrancar y tras cada cambio (`retainOnly`): borra las que no usa
  ningún número de la lista ni la revisión de escaneo abierta, así que una foto con varios números se
  borra con el último y las del sorteo anterior al abrir la app en el nuevo (el trabajo en segundo
  plano solo quita las referencias). Importar, guardar y limpiar van de
  uno en uno (un `Mutex`). `TicketPhoto` (`expect`) pinta una foto leída al tamaño que ocupa y
  `rememberPhotoPicker` (`expect`) hace o elige una sin leer su texto. Las fotos no entran en la copia
  de seguridad de Android (`androidApp/src/main/res/xml/`).
- Compartir un número: `rememberTicketSharer` (`expect`) abre en Android la hoja de compartir del
  sistema (`ACTION_SEND` con `createChooser`) con el texto de `TicketsUiMapper.shareText` (número, lo
  jugado y el enlace de Google Play; nunca las notas ni el premio) y, si el número tiene foto, la foto
  como `content://` de solo lectura del `FileProvider` `<paquete>.scanfiles`, que para eso declara
  también la ruta `files/ticket-photos/`. En iOS y la JVM no se ofrece y la cara trasera no muestra el
  botón.
- `PlatformBackHandler` (`expect`): el botón o gesto de volver en Android; en iOS no hace nada, se
  vuelve con la flecha de la cabecera.
- `scan/`: `rememberTicketScanner` (`expect`: ML Kit en Android, Vision en iOS, nada en la JVM),
  `ScanReviewMapper` (en `ScanReview.kt`) y las hojas de elegir forma de añadir, leyendo y revisión
  (`ScanSheets.kt`).
- `theme/`: colores, tipografía e iconos (`AimTheme`, `AimIcons`); los tokens están en
  [diseno/DESIGN.md](diseno/DESIGN.md).
- `di/`: módulo Koin común; cada plataforma aporta `Settings`, `PrizeNotifier` y `TicketPhotoStore`.
- `NotificationText`: textos de las notificaciones. `App`: raíz de Compose.
- `androidMain`: `AndroidNotifier` (canal de notificaciones de premios) y el módulo Koin de Android.
- `iosMain`: `IosNotifier`, `AimIos` (arranque y tarea de segundo plano, llamado desde Swift) y
  `MainViewController` (la pantalla Compose para SwiftUI).

## androidApp

- `AimApplication`: arranca Koin, crea los canales de notificación, programa WorkManager
  (`CheckScheduler`) y el arranque de las 9:00 del 22 (`DrawWatch.scheduleStart`).
- `MainActivity`: pide permiso de notificaciones (Android 13 o superior), muestra `App` y, al
  hacerse visible, avisa a `DrawWatch`, que arranca el servicio si el sorteo está en marcha.
- `DrawWatch.kt`: `DrawWatchService` (servicio en primer plano que sigue el sorteo),
  `DrawStartReceiver` (alarma exacta de las 9:00), `DrawStartWorker` (respaldo de esa alarma con
  WorkManager) y el objeto `DrawWatch`, que los coordina.
- `CheckWorker.kt`: `CheckWorker` y `CheckScheduler` (comprobaciones de WorkManager).

Todo corre en el mismo proceso que la UI (no hay `android:process`) y comparte las mismas
instancias de Koin. Cuándo y cómo se ejecuta cada pieza: [segundo-plano.md](segundo-plano.md).
