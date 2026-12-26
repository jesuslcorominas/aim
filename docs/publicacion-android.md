# Publicación en Google Play

La publicación va en dos pasos, los dos en CI:

1. **Prueba abierta (beta).** Cada push a una rama `release/x.y.z` lanza `publish-android.yml`, que
   genera el bundle firmado (`:androidApp:bundleRelease`, con R8) y lo sube a la pista **beta** de Play
   con las Novedades de `distribution/whatsnew/`.
2. **Producción.** Al fusionar la PR de la release en `main`, el job `promote` de `post-release.yml`
   asigna a la pista **production** ese mismo `app.versionCode`, que ya está en beta. No se compila ni se
   sube nada nuevo. La GitHub Release se crea solo si la promoción sale bien.

Un push a `main` no publica nada por sí solo.

### El versionCode

Play no admite dos veces el mismo `versionCode`. Antes de subir, `publish-android.yml` pregunta a Play
si el de `gradle.properties` ya está ocupado:

- Si está libre, lo sube a beta.
- Si ya está en Play, **botominas** pone en `gradle.properties` el primer código por encima de todos los
  de Play, hace el commit `chore: subir versionCode a N` en la misma rama release y lo empuja. Ese push
  lanza otro run, que es el que sube el bundle. Por eso cada push a la release acaba en una build nueva
  en beta, y no hace falta tocar el `versionCode` a mano.

Antes de empujar otra vez a la release, trae ese commit (`git pull`). Si no, el push se rechaza:
las ramas `release/**` no admiten push forzado (ruleset del repo).

### Despliegue gradual

Por defecto la promoción llega al 100 % de los usuarios. Para un despliegue gradual, crear la variable
de repo `PLAY_ROLLOUT_FRACTION` (Settings → Secrets and variables → Actions → Variables) con la fracción,
mayor que 0 y como mucho 1 (por ejemplo `0.2`). Con un valor fuera de ese rango la promoción falla antes
de llamar a Play. Para ampliar después un despliegue gradual, se hace en Play Console.

### Si algo falla

- Falta un secreto: el run termina en rojo con el nombre del secreto y no publica nada.
- El último commit fusionado no tiene un run de Publish Android que subiera su bundle, o la promoción
  no encuentra el `versionCode` en beta: falla sin tocar producción ni crear la GitHub
  Release. La PR de sync `main → develop` se abre igualmente. Se puede promocionar a mano desde Play
  Console y crear la release desde GitHub.

## Una sola vez

1. Crear la clave de subida (se guarda en `_env-files/` del workspace, nunca en el repo):

   ```bash
   keytool -genkeypair -v -keystore aim-upload.jks -alias aim -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Crear la app en Play Console con el paquete `com.jesuslcorominas.aim`, activar Play App Signing y
   subir a mano el primer bundle (Play no admite la primera subida por API).
3. Crear una cuenta de servicio con permiso de publicación en la app (Play Console → Usuarios y
   permisos, con la cuenta de servicio de un proyecto de Google Cloud).
4. Crear los secrets del repo (ver [Secrets de firma](#secrets-de-firma)).
5. Crear la **prueba abierta** en Play Console (Probar y publicar → Pruebas → Prueba abierta): países,
   y aceptar la revisión de la pista. Es la pista `beta` de la API, a la que sube `publish-android.yml`;
   sin ella la subida falla.
6. Activar GitHub Pages para la política de privacidad (ver [Política de privacidad](#política-de-privacidad)).

Para firmar en local, `androidApp/keystore.properties` (ignorado por git) con `storeFile`,
`storePassword`, `keyAlias` y `keyPassword`.

## Secrets de firma

Los crea el propietario del repo; nada de esto va en el código ni en este documento. Se crean en
GitHub → repo → Settings → Secrets and variables → Actions → New repository secret.

1. `KEYSTORE_BASE64`: contenido del `.jks` de la clave de subida en base64. Se obtiene con
   `base64 -i aim-upload.jks` y se pega la salida completa como valor.
2. `KEYSTORE_PASSWORD`: la contraseña del almacén que se eligió al ejecutar `keytool`.
3. `KEY_ALIAS`: el alias de la clave (en el comando de arriba, el que se pasó a `-alias`).
4. `KEY_PASSWORD`: la contraseña de esa clave (si no se puso otra, es la del almacén).
5. `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`: el fichero JSON de la clave de la cuenta de servicio, pegado
   entero. Se crea en Google Cloud → IAM → Cuentas de servicio → Claves → Añadir clave → JSON.

6. `BOTOMINAS_TOKEN`: el token de botominas, que ya usan otros workflows. `publish-android.yml` lo usa
   para empujar el commit del `versionCode`.

Sin `KEYSTORE_BASE64` o sin `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`, `publish-android.yml` termina en error y
no publica nada; la promoción solo necesita `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`. Sin `BOTOMINAS_TOKEN`
solo falla el caso en que hay que subir el `versionCode`.

## Cada release

1. Abrir la rama `release/x.y.z` desde `develop`, subir `app.versionName` en `gradle.properties` y
   actualizar `distribution/whatsnew/whatsnew-es-ES` y `CHANGELOG.md`. El `app.versionCode` no hace falta
   tocarlo: si está ocupado en Play, botominas lo sube.
2. Empujar la rama. `create-release-pr.yml` abre la PR a `main` y `publish-android.yml` sube la build a
   beta. Cada push posterior sube una build nueva.
3. Probar la build de beta. Cuando esté bien, y con el run de Publish Android del último commit ya en
   verde, fusionar la PR: la build pasa a producción. Si se fusiona antes de que ese run suba el bundle,
   la promoción falla a propósito, para no llevar a producción la build de un commit anterior.

## Ficha de Play

Todo lo que la ficha necesita vive en `distribution/play/`. Los textos y las imágenes de la ficha se
suben a mano en Play Console (Crecimiento → Presencia en la tienda → Ficha principal).

### Datos de la app

| Campo | Valor |
|---|---|
| Idioma | Español (España), `es-ES` |
| Categoría | Herramientas |
| Público objetivo | 18 años o más |
| Anuncios | No |
| URL de la política de privacidad | `https://jesuslcorominas.github.io/aim/privacidad.html` |
| Contacto | `admin@jesuslcorominas.com` |

### Seguridad de los datos

La app no tiene servidor propio, cuentas ni anuncios. Lo que sí hay es el SDK de reconocimiento de
texto de Google (ML Kit, `com.google.mlkit:text-recognition`), que envía a Google datos de
diagnóstico, y la última fuente de resultados (El País) recibe los números del usuario cuando las otras dos
fallan o aún no tienen datos (`ElPaisSource` consulta `?n=<número>` por cada uno). Por eso el formulario **no** puede decir que
la app no recoge datos. Respuestas:

| Pregunta | Respuesta |
|---|---|
| ¿Recoge o comparte la app algún tipo de dato obligatorio? | Sí |
| ¿Están todos los datos cifrados en tránsito? | Sí (HTTPS) |
| ¿Puede el usuario pedir que se borren sus datos? | No aplica: el desarrollador no guarda datos fuera del móvil y no hay cuentas a las que asociarlos |
| Información y rendimiento de la app → **Diagnóstico** | Recogido por ML Kit. Finalidad: **Analítica**. No compartido. Tratamiento efímero: no. Obligatorio |
| Identificadores → **Dispositivo u otros ID** | Recogido por ML Kit. Finalidad: **Analítica**. No compartido. Obligatorio |
| Actividad en la app → **Otro contenido generado por el usuario** (los números que juega) | Recogido y **compartido** con El País solo cuando las otras fuentes fallan o aún no tienen datos. Finalidad: **Funcionalidad de la app**. Tratamiento efímero: sí (la app no lo guarda fuera del móvil). Obligatorio |
| Resto de tipos (ubicación, información personal, financiera, salud, mensajes, fotos y vídeos, audio, archivos, calendario, contactos, navegación web) | No recogidos |

Notas para rellenarlo:

- Los números y lo jugado se guardan solo en el dispositivo. Lo jugado no se transmite nunca; los números
  solo en la consulta a El País descrita arriba. Al rellenar el formulario, revisa en la ayuda de Play
  las definiciones de «recogido», «compartido» y «efímero» por si han cambiado.
- Las imágenes del boleto y el texto reconocido no salen del dispositivo, según la divulgación de
  ML Kit para Play (<https://developers.google.com/ml-kit/android-data-disclosure>, mayo de 2025).
  Conviene releerla si se sube la versión de ML Kit (hoy 16.0.1).
- Las consultas a `www.loteriasyapuestas.es` y `api-loteria.pabloclementeperez.com` descargan la lista
  completa y no llevan datos del usuario. `api.elpais.com` es el último recurso y recibe cada número.
  Si algún día se cambia ese fallback para no enviar los números, hay que actualizar este formulario,
  la política (`site/privacidad.html`) y la ficha (`full_description.txt`).
- La copia de seguridad de Android (`allowBackup`) la hace el propio sistema con la cuenta del
  usuario y no cuenta como recogida por el desarrollador.

### Clasificación de contenido (IARC)

Categoría sugerida: utilidad o referencia. Respuestas:

- Violencia, contenido sexual, lenguaje soez, drogas: no.
- Compras dentro de la app: no.
- Apuestas con dinero real o simuladas: no. La app no permite apostar ni comprar décimos, solo
  comprobar los que ya tiene el usuario.
- Referencias a juegos de azar: sí (la Lotería de Navidad).
- Comparte la ubicación o permite interacción entre usuarios: no.

Si Play asigna otra clasificación, se ajusta aquí y en el cuestionario. El público objetivo es 18 años
o más, por lo que la ficha no entra en el programa «Diseñada para familias».

### Permisos declarados

Internet, notificaciones, servicio en primer plano (`dataSync`, para seguir el sorteo con la app
cerrada) y alarmas exactas (para empezar a las 9:00). WorkManager añade al manifiesto fusionado
`ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` y `WAKE_LOCK`; la política los explica. En el formulario de servicios en primer plano,
el tipo es sincronización de datos. La app no pide permiso de cámara ni de fotos: la foto la hace la
app de cámara del sistema y la galería usa el selector de fotos del sistema.

### Política de privacidad

La página es `site/privacidad.html`, HTML estático sin JavaScript ni recursos externos, con el contacto
y la fecha de vigencia. La publica `.github/workflows/pages.yml` con cada push a `main` que toque
`site/**` (y a mano con «Run workflow»). Si cambia el comportamiento de la app (permisos, SDK,
fuentes de resultados), se actualiza la página y su fecha en la misma PR.

Pages ya está activado (Settings → Pages → Build and deployment → Source: **GitHub Actions**). Para
publicar un cambio fuera de una release, lanzar `Pages` desde la pestaña Actions; después, comprobar
que `https://jesuslcorominas.github.io/aim/privacidad.html` abre con la fecha nueva.

### Recursos de la ficha y cómo regenerarlos

| Recurso | Ruta | Fuente | Comando |
|---|---|---|---|
| Icono de la app (capas adaptativa y monocroma) | `androidApp/src/main/res/drawable/ic_launcher_foreground.xml` y `ic_launcher_monochrome.xml` | Geometría en `distribution/play/tools/play_icon.py` | `python3 distribution/play/tools/play_icon.py` |
| Icono de la ficha, 512×512 | `distribution/play/listing/es-ES/images/icon.png` | La misma geometría | `python3 distribution/play/tools/play_render.py all` |
| Gráfico destacado, 1024×500 | `distribution/play/listing/es-ES/images/featureGraphic.png` | `distribution/play/tools/play_render.py` | `python3 distribution/play/tools/play_render.py all` |
| Capturas de móvil, 1080×1920 | `distribution/play/listing/es-ES/images/phoneScreenshots/` | Capturas en bruto en `distribution/play/source/screenshots/raw/` y titulares en `distribution/play/source/screenshots.json` | `python3 distribution/play/tools/play_render.py all` |
| Textos (título, descripción corta y larga) | `distribution/play/listing/es-ES/` | Los propios ficheros | A mano |
| Notas de la versión | `distribution/whatsnew/` | Los propios ficheros | A mano |

`play_render.py` necesita Pillow (`pip install -r distribution/play/tools/requirements.txt`);
`play_icon.py` y la comprobación solo usan la librería estándar.

Capturas en bruto, siempre desde un emulador y con datos inventados:

1. Instalar la build debug en un emulador (nunca en un dispositivo físico) y averiguar su serial con
   `adb devices` (empieza por `emulator-`).
2. Sembrar los datos: `distribution/play/tools/seed-emulator.sh <serial> distribution/play/source/screenshots/seed-premios.json`.
   El script se niega a actuar sobre un serial que no sea de emulador. El estado vacío se consigue
   sin fixture, borrando los datos de la app.
3. Para la pantalla de escaneo, `python3 distribution/play/tools/play_render.py scan-sample` genera una
   papeleta de ejemplo inventada en `distribution/play/build/`.
4. Guardar cada captura con `adb -s <serial> exec-out screencap -p` en `distribution/play/source/screenshots/raw/`
   y añadirla a `screenshots.json` con su titular.
5. Regenerar con `python3 distribution/play/tools/play_render.py all`.

Los premios solo se ven con la fecha del emulador posterior al 22 de diciembre a las 9:00 (antes, la app
enseña la cuenta atrás). Hay que restaurar la fecha automática al terminar.

### Comprobación

`python3 distribution/play/tools/check_play_assets.py` comprueba medidas, formato y alfa de las imágenes,
el número de capturas, la longitud de los textos (título ≤ 30, descripción corta ≤ 80, larga ≤ 4000), la
presencia del aviso «App no oficial…» y que el nombre comercial de Loterías y Apuestas del Estado solo
aparezca dentro de ese aviso. Falla con una línea `<fichero>: <regla>: <detalle>` por incumplimiento. Se
ejecuta en la CI (`pr-checks.yml`, job de lint) y tiene sus tests en
`python3 -m unittest discover -s distribution/play/tools -p 'test_*.py'`.
