# ¿Ya soy millonario? (AIM)

*Am I millionaire?* App para Android e iOS que comprueba tus números de la **Lotería de Navidad** y
te avisa con una notificación cuando alguno tiene premio.

- Añades tus números (5 cifras) y cuánto juegas en cada uno: décimo, participación o billete. También
  puedes escanear el décimo o la papeleta con la cámara (ver `docs/escaneo-de-boletos.md`).
- Cada 5 minutos se comprueban todos contra los resultados del sorteo, también los que ya tienen
  premio, porque un número puede acumular varios (premio principal, aproximaciones, centena,
  terminaciones, reintegro).
- La notificación sale la primera vez que un número tiene premio y otra vez solo si cambia el
  importe.
- El listado muestra cada número con lo jugado y su premio, con opción de editar y eliminar.

Estado: primera versión, lista para la prueba interna en Google Play. Rama base: `develop`.

## Plataformas y stack

| | |
|---|---|
| Plataformas | Android (minSdk 26) e iOS (18.5+) |
| Lenguaje | Kotlin Multiplatform 2.4 |
| UI | Compose Multiplatform 1.12 (Material 3) |
| Red | Ktor 3 (OkHttp en Android, Darwin en iOS) |
| DI | Koin 4 |
| Almacenamiento | multiplatform-settings (SharedPreferences / NSUserDefaults) |
| Segundo plano | Servicio en primer plano durante el sorteo y WorkManager (Android), Background App Refresh y aviso a las 9:00 (iOS) |
| Tests | kotlin-test, coroutines-test, Ktor MockEngine; cobertura con Kover |

No hay backend propio ni notificaciones push: las notificaciones son locales y las lanza la propia
app tras cada comprobación ([por qué](docs/segundo-plano.md)).

## Módulos

```
core/        Modelo y casos de uso. Kotlin puro (sin Compose, Ktor ni APIs de plataforma).
data/        Fuentes de resultados (SELAE, réplica de RTVE, El País) y almacenamiento local.
ui/          Pantallas Compose, ViewModel, DI y notificadores de cada plataforma.
androidApp/  App Android: Activity, Application, servicio del sorteo y workers de WorkManager.
iosApp/      App iOS (SwiftUI + framework AimUi): arranque y tarea de segundo plano.
```

Detalle en [docs/arquitectura.md](docs/arquitectura.md); fuentes de datos en
[docs/fuentes-de-resultados.md](docs/fuentes-de-resultados.md); diseño en
[docs/diseno/DESIGN.md](docs/diseno/DESIGN.md).

## Compilar y ejecutar

Requisitos: JDK 17, Android SDK (compileSdk 37) y, para iOS, Xcode con simulador.

```bash
./gradlew :androidApp:installDebug          # Android en el dispositivo o emulador conectado
./gradlew :core:jvmTest :data:jvmTest :ui:jvmTest   # tests en la JVM
./gradlew iosSimulatorArm64Test             # tests en el simulador de iOS
./gradlew ktlintCheck                       # estilo
./gradlew koverHtmlReport                   # cobertura en build/reports/kover/html
```

iOS: abre `iosApp/iosApp.xcodeproj` en Xcode y ejecuta el esquema `iosApp`; la fase de build llama a
`./gradlew :ui:embedAndSignAppleFrameworkForXcode`.

## CI

- `pr-checks.yml` (PRs a `develop`): ktlint, tests con cobertura (comentario en la PR), build de
  Android y build de iOS en simulador; el check requerido es `CI Gate`. El job de lint también
  ejecuta `distribution/play/tools/check_play_assets.py`, que comprueba las imágenes y los textos de
  la ficha de Google Play.
- `pr-agent.yml`: revisión automática de la PR con PR-Agent (consultiva, no bloquea).
- `release.yml` (PRs a `main`): `Tests & Lint`.
- `publish-android.yml` (merge en `main`): bundle firmado y subida a la pista interna de Google Play.
  Ver [docs/publicacion-android.md](docs/publicacion-android.md).
- `pages.yml` (push a `main` que toque `site/**`): publica en GitHub Pages la política de privacidad
  (`site/privacidad.html`). Hay que activar Pages una vez en los ajustes del repo; ver
  [docs/publicacion-android.md](docs/publicacion-android.md).
- `create-release-pr.yml`, `post-release.yml`, `branch-cleanup.yml`, `develop-build.yml`: flujo de
  releases y mantenimiento, igual que en el resto de proyectos.

## Licencia

Todos los derechos reservados. Ver [LICENSE](LICENSE).
