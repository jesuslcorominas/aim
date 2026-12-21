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

- `model/`: `Ticket` (número, importe y premio por décimo en céntimos), `AppState`, `DrawStatus`,
  `DrawResults`, `PrizeCalculator` y `PrizeNotification` (lo que hay que notificar: número, lo
  jugado y el premio).
- `repository/`: interfaces que implementan otras capas: `TicketRepository` (estado persistente),
  `LotteryRepository` (resultados) y `PrizeNotifier` (notificación local).
- `usecase/`: `AddTicketUseCase` (si el número ya existe suma el importe), `EditTicketUseCase`,
  `DeleteTicketUseCase` y `CheckTicketsUseCase`. Los tres primeros devuelven un `TicketError`
  (número o importe no válido, número repetido al editar, número que ya no existe) o `null` si todo
  fue bien, en lugar de lanzar excepciones. `DrawCalendar` tiene las horas del sorteo: inicio el 22
  de diciembre a las 9:00 de Madrid, fin de las comprobaciones automáticas a las 14:30 y el intervalo
  de 5 minutos; hasta junio, el sorteo que cuenta es el del año anterior. `DrawCycle.kt` tiene dos
  funciones puras sobre `AppState`: `forDrawAt` (el estado sin lo que quede de un sorteo anterior) e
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

La misma instalación sirve para el sorteo del año siguiente. El sorteo al que pertenece lo guardado se
deduce de la última comprobación con éxito (`lastCheckEpochMillis`), sin ningún campo extra en el JSON.
Si es de otro sorteo, `forDrawAt` conserva los números y lo jugado y olvida premios, notificaciones,
estado del sorteo y última comprobación; no se guarda histórico. `CheckTicketsUseCase` lo guarda en la
primera comprobación del ciclo nuevo; `TicketsUiMapper` y `DrawWatch` lo aplican también al leer, así
que nunca usan premios del año anterior.

Todos los importes van en céntimos (`Long`). Los premios se publican por décimo de 20 € y son
proporcionales a lo jugado: `premio = premioPorDécimo × jugado / 20 €`. Son importes brutos (sin la
retención del 20 % por encima de 40.000 € por décimo).

## data

- `remote/`: tres `ResultsSource` en cadena (`SelaeSource`, `MirrorSource`, `ElPaisSource`) detrás
  de `LotteryRepositoryImpl`; ver [fuentes-de-resultados.md](fuentes-de-resultados.md). El cliente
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
- `scan/`: `rememberTicketScanner` (`expect`: ML Kit en Android, Vision en iOS, nada en la JVM),
  `ScanReviewMapper` (en `ScanReview.kt`) y las hojas de elegir forma de añadir, leyendo y revisión
  (`ScanSheets.kt`).
- `theme/`: colores, tipografía e iconos (`AimTheme`, `AimIcons`); los tokens están en
  [diseno/DESIGN.md](diseno/DESIGN.md).
- `di/`: módulo Koin común; cada plataforma aporta `Settings` y `PrizeNotifier`.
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
