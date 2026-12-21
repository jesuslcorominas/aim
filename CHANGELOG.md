# Changelog

## 1.0.2 (2026-12-21)

- El aviso de número repetido se ve ahora con fondo naranja (PR #27, issue #9).
- La lista «MIS NÚMEROS» se puede ordenar por número, cantidad jugada o premio. Por defecto ordena por premio y la elección se recuerda (PR #28, issue #10).

## 1.0.1 (2026-12-21)

- Android: la app ya no se cierra al leer la foto del boleto (cámara o galería) en la versión de Google Play.

## 1.0.0 (2026-12-21)

- Listado de números con lo jugado y el premio; alta, edición y borrado.
- Comprobación cada 5 minutos contra SELAE, la réplica de RTVE o El País.
- Notificación local al aparecer un premio o cambiar su importe.
- Tema visual inspirado en la web de Loterías y Apuestas del Estado, con aviso de app no oficial.
- No se consulta nada antes del 22 de diciembre a las 9:00; la cabecera muestra la cuenta atrás.
- Android: servicio en primer plano que sigue el sorteo con la app cerrada. iOS: aviso a las 9:00.
- Escaneo del décimo o la papeleta con la cámara, leído en el móvil, con revisión antes de guardar; el donativo no cuenta como jugado.
- «AÑADIR» ofrece foto, galería o escribirlo a mano; el icono de cámara de la cabecera desaparece. La forma elegida puede quedar fijada («Usar siempre esta forma») y una pulsación larga en «AÑADIR» la cambia.
- Aviso, sin bloquear, cuando el número que añades ya está en la lista o repetido en el mismo boleto: dice cuánto quedará.
- Lectura de papeletas reales: número e importe en letra, número de serie de la papeleta descartado y número gigante que no se mezcla con la letra pequeña.
- Icono definitivo (bombo dorado con un décimo delante, con capa monocroma propia), ficha de Google Play y política de privacidad publicada con GitHub Pages.
- Las comprobaciones automáticas paran a las 14:30 del 22 de diciembre; después solo se consulta al pulsar «Comprobar ahora».
- Android: el campo «Número» abre el teclado numérico normal, sin el acceso a «Contraseñas».
- Android: cada consulta a las fuentes de resultados deja una línea en logcat (etiqueta `AimSources`), sin números ni importes.
