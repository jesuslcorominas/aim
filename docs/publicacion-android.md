# Publicación en Google Play

`publish-android.yml` genera el bundle firmado (`:androidApp:bundleRelease`, con R8) en cada merge a
`main` y lo sube a la pista **interna**. La promoción a producción se hace en Play Console.

## Una sola vez

1. Crear la clave de subida (se guarda en `_env-files/` del workspace, nunca en el repo):

   ```bash
   keytool -genkeypair -v -keystore aim-upload.jks -alias aim -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Crear la app en Play Console con el paquete `com.jesuslcorominas.aim`, activar Play App Signing y
   subir a mano el primer bundle (Play no admite la primera subida por API).
3. Crear una cuenta de servicio con permiso de publicación en la app.
4. Secrets del repo: `KEYSTORE_BASE64` (`base64 -i aim-upload.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
   `KEY_PASSWORD`, `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`.

Para firmar en local, `androidApp/keystore.properties` (ignorado por git) con `storeFile`,
`storePassword`, `keyAlias` y `keyPassword`.

## Cada release

Subir `app.versionCode` (y `app.versionName`) en `gradle.properties`, actualizar
`distribution/whatsnew/whatsnew-es-ES` y `CHANGELOG.md`, y abrir la rama `release/x.y.z`.

## Ficha de Play

- Política de privacidad: la app no recoge datos personales; los números se guardan solo en el
  dispositivo y las consultas a las fuentes de resultados no llevan datos del usuario.
- Permisos: Internet y notificaciones.
