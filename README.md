# ¿Ya soy millonario? (AIM)

*Am I millionaire?* App para Android e iOS que comprueba tus números de la **Lotería de Navidad** y
te avisa con una notificación cuando alguno tiene premio.

> **App no oficial.** No está afiliada a SELAE (Sociedad Estatal Loterías y Apuestas del Estado) ni
> a Loterías y Apuestas del Estado, ni cuenta con su respaldo. Los resultados salen de fuentes
> públicas y pueden tener retraso o errores: la referencia es siempre la lista oficial.

## Qué hace

- Añades tus números (5 cifras) y cuánto juegas en cada uno: décimo, participación o billete. Puedes
  escribirlos a mano o hacer una foto del décimo o la papeleta (cámara o galería); la foto se lee en
  el móvil y revisas el resultado antes de guardarlo ([escaneo](docs/escaneo-de-boletos.md)).
- Si un número ya está en la lista, lo jugado se suma y la app te avisa antes de guardar.
- El 22 de diciembre, de 9:00 a 14:30, comprueba todos tus números cada 5 minutos contra los
  resultados del sorteo ([fuentes](docs/fuentes-de-resultados.md)); después, cuando lo pides. Un número puede acumular varios
  premios (principal, aproximaciones, centena, terminaciones, reintegro). Antes del sorteo no
  consulta nada y muestra la cuenta atrás.
- Te avisa con una notificación local la primera vez que un número tiene premio y otra vez solo si
  cambia el importe. En Android sigue el sorteo con la app cerrada; en iOS, solo con la app abierta
  o cuando el sistema le deja ejecutarse ([segundo plano](docs/segundo-plano.md)).
- La lista muestra cada número con lo jugado y su premio, con los totales jugado y ganado, y permite
  editar y eliminar. Un toque gira el número y enseña su foto (la del escaneo, o una que hagas o elijas
  después, a pantalla completa con otro toque) y sus notas; todo se queda en el móvil y las fotos no
  entran en la copia de seguridad. Se puede ordenar por número, por cantidad jugada o por premio (el orden por
  defecto, con los pendientes de comprobar al final); la elección se guarda en el móvil.
- Muestra en una pantalla propia, abierta con el trofeo de la cabecera, los números del Gordo, el
  segundo, el tercero, los dos cuartos y los ocho quintos con su importe por décimo, «Pendiente» los
  que no han salido y marcados los que juegas.
- Guarda un histórico: el 24 de marzo, cuando los décimos ya han caducado, archiva el sorteo de
  diciembre con lo jugado y lo ganado en cada número, en solo lectura, y deja la lista preparada para el
  siguiente con los mismos números.

No hay backend propio, cuentas ni notificaciones push: tus números se guardan solo en el móvil.
[Política de privacidad](https://jesuslcorominas.github.io/aim/privacidad.html).

Estado: publicada en Google Play (Android). iOS no tiene flujo de publicación en este repo: se
compila y se prueba en el simulador.

## Plataformas y stack

| | |
|---|---|
| Plataformas | Android 8.0 o superior (minSdk 26, targetSdk 36) e iOS 18.5 o superior |
| Lenguaje | Kotlin Multiplatform 2.4 |
| UI | Compose Multiplatform 1.12 (Material 3) |
| Red | Ktor 3 (OkHttp en Android, Darwin en iOS) |
| DI | Koin 4 |
| Almacenamiento | multiplatform-settings (SharedPreferences / NSUserDefaults), un documento JSON |
| Escaneo | ML Kit Text Recognition (Android) y Vision (iOS), en el dispositivo |
| Segundo plano | Servicio en primer plano y WorkManager (Android); Background App Refresh y aviso a las 9:00 (iOS) |
| Tests | kotlin-test, coroutines-test, Ktor MockEngine; cobertura con Kover |

## Módulos

```
core/        Modelo, casos de uso y lector de boletos. Kotlin puro (sin Compose, Ktor ni APIs de plataforma).
data/        Fuentes de resultados (SELAE, réplica de RTVE, El País) y almacenamiento local.
ui/          Pantallas Compose, ViewModel, DI, notificadores y escáner de cada plataforma.
androidApp/  App Android: Application, Activity, servicio del sorteo y trabajos de WorkManager.
iosApp/      App iOS (SwiftUI + framework AimUi): arranque y tarea de segundo plano.
```

Dependencias: `androidApp`/`iosApp` → `ui` → `data` → `core`. Detalle en
[docs/arquitectura.md](docs/arquitectura.md).

## Compilar y probar

Requisitos: JDK 17, Android SDK con la plataforma 37 y, para iOS, Xcode con un simulador de iOS 18.5
o superior. Todos los comandos, desde la raíz del repo.

Android:

```bash
./gradlew :androidApp:assembleDebug      # APK debug
./gradlew :androidApp:installDebug       # instala la debug en el dispositivo o emulador conectado
./gradlew :androidApp:assembleRelease    # release con R8 (sin firmar si no hay keystore)
./gradlew :androidApp:bundleRelease      # AAB para Play (firma con keystore.properties o KEYSTORE_*)
```

iOS: abre `iosApp/iosApp.xcodeproj` en Xcode y ejecuta el esquema `iosApp`, o compila para el
simulador desde la terminal. La fase «Compile Kotlin Framework» llama a
`./gradlew :ui:embedAndSignAppleFrameworkForXcode`.

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

Tests, lint y cobertura:

```bash
./gradlew :core:jvmTest :data:jvmTest :ui:jvmTest   # tests en la JVM (lo que corre la CI en Linux)
./gradlew iosSimulatorArm64Test                     # tests de core y data en el simulador de iOS
./gradlew ktlintCheck                               # estilo (el mismo check que la CI)
./gradlew ktlintFormat                              # corrige el estilo que se pueda
./gradlew koverHtmlReport                           # cobertura en build/reports/kover/html/index.html
```

La versión de la app está en `gradle.properties` (`app.versionName`, `app.versionCode`); en iOS,
`MARKETING_VERSION` del proyecto Xcode.

## Documentación

| Documento | Contenido |
|---|---|
| [docs/arquitectura.md](docs/arquitectura.md) | Módulos, paquetes y clases principales, cómo se calculan los premios y cómo se evita que dos comprobaciones se pisen. |
| [docs/segundo-plano.md](docs/segundo-plano.md) | Cuándo se consulta, la ventana del 22 de diciembre, el servicio y WorkManager en Android, lo que permite iOS y por qué no hay push. |
| [docs/escaneo-de-boletos.md](docs/escaneo-de-boletos.md) | Cómo se lee la foto de un décimo o una papeleta en el móvil y las reglas del lector de números e importes. |
| [docs/fuentes-de-resultados.md](docs/fuentes-de-resultados.md) | Las tres fuentes de resultados, en qué orden se consultan, qué devuelve cada una y el log `AimSources` de Android. |
| [docs/publicacion-android.md](docs/publicacion-android.md) | Firma, publicación en Google Play, ficha de la tienda, formulario de seguridad de los datos y política de privacidad. |
| [docs/diseno/DESIGN.md](docs/diseno/DESIGN.md) | Sistema de diseño: tono, tokens de color, tipografía, pantallas e icono. |

## CI

- `pr-checks.yml` (PRs a `develop`): ktlint y la comprobación de la ficha de Play
  (`distribution/play/tools/check_play_assets.py` y sus tests), tests en la JVM con cobertura
  (comentario en la PR), build de Android debug y release, y tests y build de iOS en simulador. El
  check requerido es `CI Gate`, que no espera al build de iOS: necesita un runner macOS y, cuando no
  hay ninguno libre, se cancelaba y bloqueaba la PR. Su resultado se sigue viendo en la PR.
- `pr-agent.yml`: revisión automática de la PR con PR-Agent; es consultiva y no bloquea.
- `develop-build.yml` (merge en `develop`): `./gradlew build` completo en macOS; si falla, abre una
  issue.
- `create-release-pr.yml` (push a `release/**`): abre la PR de la release contra `main`.
- `release.yml` (PRs a `main`): `Tests & Lint`.
- `publish-android.yml` (push a `release/**`): bundle firmado y subida a la pista beta (prueba
  abierta) de Google Play; la prueba abierta se crea una vez en Play Console. Si el `versionCode` ya
  está en Play, botominas lo sube en la rama release y el run siguiente es el que sube
  ([publicación](docs/publicacion-android.md)).
- `post-release.yml` (merge en `main`): si la PR viene de `release/*`, promociona a producción el
  `versionCode` que ya está en beta, sin recompilar, y crea la release de GitHub solo si la
  promoción sale bien. Siempre abre la PR que sincroniza `main` con `develop`.
- `pages.yml` (push a `main` que toque `site/**`): publica `site/` en GitHub Pages, donde está la
  política de privacidad.
- `branch-cleanup.yml`: borra la rama de una PR fusionada.

## Licencia

Todos los derechos reservados. Ver [LICENSE](LICENSE).
