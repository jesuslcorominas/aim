# Arquitectura

Clean Architecture ligera en tres módulos KMP más los dos lanzadores.

```
androidApp ─┐
iosApp ─────┴─> ui ──> data ──> core
```

## core

- `model/`: `Ticket` (número, importe y premio por décimo en céntimos), `AppState`, `DrawStatus`,
  `DrawResults`, `PrizeCalculator`.
- `repository/`: interfaces que implementan otras capas: `TicketRepository` (estado persistente),
  `LotteryRepository` (resultados) y `PrizeNotifier` (notificación local).
- `usecase/`: `AddTicketUseCase` (si el número ya existe suma el importe), `EditTicketUseCase`,
  `DeleteTicketUseCase` y `CheckTicketsUseCase`; `DrawCalendar` (año del sorteo e inicio, 22 de
  diciembre a las 9:00 de Madrid).
- `scan/`: `TicketTextParser` (números e importes del texto de una foto) y `TextLines` (junta en
  líneas los trozos que da el OCR); ver [escaneo-de-boletos.md](escaneo-de-boletos.md).

`CheckTicketsUseCase` pide los resultados de todos los números de una vez, guarda el premio por
décimo de cada uno y decide qué notificar: un número con premio se notifica si su premio (para lo
jugado) es distinto del último notificado. Si un premio desaparece (corrección de la lista
provisional) se olvida, y se vuelve a notificar si reaparece. Un `Mutex` evita que la comprobación
en primer plano y la de segundo plano se solapen.

Todos los importes van en céntimos (`Long`). Los premios se publican por décimo de 20 € y son
proporcionales a lo jugado: `premio = premioPorDécimo × jugado / 20 €`. Son importes brutos (sin la
retención del 20 % por encima de 40.000 € por décimo).

## data

- `remote/`: tres `ResultsSource` en cadena; ver [fuentes-de-resultados.md](fuentes-de-resultados.md).
- `local/SettingsTicketRepository`: el estado completo como un documento JSON en el almacén clave-valor
  de la plataforma. Cada `update` parte de lo guardado, así que el proceso de segundo plano y la UI
  no se pisan.

## ui

- `tickets/`: `TicketsViewModel` (estado de pantalla, bucle de comprobación cada 5 minutos mientras la
  pantalla está visible), `TicketsUiMapper` (textos en español), pantallas Compose.
- `scan/`: `rememberTicketScanner` (`expect`: ML Kit en Android, Vision en iOS), `ScanReviewMapper`
  y la hoja de revisión.
- `di/`: módulo Koin común; cada plataforma aporta `Settings` y `PrizeNotifier`.
- `androidMain`/`iosMain`: notificadores locales y puntos de entrada (`AimIos` para Swift).
