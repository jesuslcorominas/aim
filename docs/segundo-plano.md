# Comprobación en segundo plano y notificaciones

## ¿Hacen falta notificaciones push?

No en Android; en iOS serían la única forma de garantizar el aviso con la app cerrada.

## Cuándo se consulta

El sorteo empieza el 22 de diciembre a las 9:00 (hora de Madrid, 08:00 UTC). Antes no hay ningún
resultado, así que `CheckTicketsUseCase` no hace ninguna petición: devuelve `BeforeDraw` y la
cabecera muestra la cuenta atrás. Tampoco se consulta sin números (`NothingToCheck`) ni cuando ya
está la lista oficial y todos los números tienen su premio (`Final`); un número nuevo sí se
consulta. Estas tres reglas valen también para las comprobaciones que pide el usuario.

Las comprobaciones **automáticas** (servicio, WorkManager y el sondeo de la pantalla abierta) solo
corren de 9:00 a 14:30 del 22 (13:30 UTC; la hora de fin está en `DrawCalendar`). El sorteo suele
terminar hacia las 14:00 y la lista oficial puede tardar horas, así que a partir de las 14:30 la
comprobación automática devuelve `OutsideWindow` sin hacer ninguna petición. Desde entonces solo se
consulta lo que pide el usuario: el botón de refrescar de la cabecera, guardar un número o confirmar
un escaneo.

## De un año al siguiente

El ciclo de un sorteo va del 24 de marzo a las 00:00 (hora de Madrid) al 23 de marzo del año siguiente.
Los décimos caducan a los tres meses, el 22 de marzo, o el 23 si el 22 es domingo; con el 24 ya no queda
nada por cobrar. La primera comprobación del ciclo nuevo, automática o manual, archiva el sorteo que
termina (números, jugado y ganado) y conserva en la lista los números y lo jugado. Si antes se añade,
edita o elimina un número, se archiva en ese momento, antes de aplicar el cambio. Se guarda aunque el
sorteo no haya empezado (`BeforeDraw`). Los premios archivados no se vuelven a comprobar ni a notificar,
y un número que repite el importe del año anterior sí se notifica. `OutsideWindow` sigue sin guardar
nada. Aunque no haya habido ninguna comprobación en el ciclo nuevo, la lista oficial del año anterior no
impide que el servicio arranque el 22; las demás condiciones, y el aviso «¡Empieza el sorteo!» que sale
si Android no lo deja arrancar, están en [Notificaciones locales](#notificaciones-locales).

Si la app pasa meses sin abrirse, Android puede hibernarla (sin trabajos ni alarmas y con permisos
retirados), así que conviene abrirla antes del sorteo. Esto se deduce de la documentación de Android; no
se ha probado con la app.

El ciclo depende de la fecha del móvil. Si está adelantada y cae en otro ciclo, el sorteo se archiva
antes de tiempo, y no se deshace al corregirla: los premios siguen en el histórico. Con la fecha
corregida, una comprobación manual los trae también a la lista mientras las fuentes publiquen ese sorteo,
y se notifican otra vez. Al llegar el 24 de marzo ese año se actualiza en el histórico, sin duplicarse y
sin perder los números ni los premios ya archivados. Con la fecha atrasada no se archiva nada.

## Notificaciones locales

Las notificaciones son **locales**: las lanza la propia app cuando una comprobación encuentra un
premio nuevo. Para eso la app tiene que poder ejecutarse en segundo plano:

- **Android: servicio en primer plano durante el sorteo** (`DrawWatchService`, tipo `dataSync`).
  Comprueba cada 5 minutos con la app cerrada y muestra un aviso fijo («Siguiendo el sorteo · ganado
  X €») con el botón «Detener». Se para solo a las 14:30 o antes, con la lista oficial. Solo arranca
  si hay números y la lista aún no es oficial:
  - al abrir la app con el sorteo en marcha, antes de las 14:30;
  - a las 9:00 del 22 con una alarma exacta, si el usuario permite «Alarmas y recordatorios»
    (en Android 14 o superior viene denegado por defecto).

  Sin ese permiso, a las 9:00 llega una alarma inexacta permitida en reposo (`setAndAllowWhileIdle`).
  Android no deja arrancar el servicio desde ella, así que en su lugar sale el aviso «¡Empieza el
  sorteo!» y, al tocarlo, se abre la app y arranca el servicio. Además se programa siempre un trabajo de
  WorkManager (`DrawStartWorker`) como respaldo. El aviso sale una sola vez por sorteo, aunque lo pidan
  la alarma y el trabajo, y desaparece en cuanto arranca el servicio.

  **Por qué la alarma inexacta** ([#36](https://github.com/jesuslcorominas/aim/issues/36)). El
  22/12/2026, en un Pixel 10 Pro con Android 17, sin el permiso, con ahorro de batería y en reposo, el
  arranque dependía solo de `DrawStartWorker`, que no corrió hasta las 9:18, al abrir la app. En un
  emulador con API 36 se comprobó que el trabajo se retiene sin límite en cada condición por separado:
  el reposo no deja cumplir ni su retraso, y el ahorro de batería (`force_all_apps_standby`) retiene los
  trabajos de las apps en segundo plano aunque el móvil no esté en reposo. `CheckWorker` también queda
  retenido; desde las 9:00 el seguimiento lo hace el servicio o la app abierta.

  Una alarma inexacta tiene una ventana de 0,75 veces la antelación con la que se programa (como mucho
  1 hora) y, con el móvil dormido, Android la entrega al final de la ventana. La app la programa para
  que la ventana termine a las 9:00 y, si llega antes (con el móvil despierto), la vuelve a programar
  más cerca. Margen: el aviso sale como mucho 5 minutos después de las 9:00. Medido en el emulador, sin
  el permiso, el aviso salió una sola vez: a las 9:00:00 en reposo y en reposo con ahorro, y a las
  9:00:59 solo con ahorro. Con el permiso, en reposo y con ahorro, el servicio arrancó a las 9:00:00
  sin aviso.

  Tras reiniciar el móvil la alarma se vuelve a programar sin abrir la app: WorkManager arranca la app
  al encender para reprogramar sus trabajos, y la app rearma la alarma (comprobado en el emulador).

  Límites, sin comprobar en un móvil real: lo medido es de API 36 y se asume que Android 17 trata igual
  las alarmas inexactas. Si Android tiene la app en sus categorías de uso «rara» o «restringida» y el
  móvil está despierto antes de las 9:00, alguna reprogramación puede retrasarse.

  Para que no pille al usuario por sorpresa, al abrir la app antes del sorteo, con números guardados,
  sale un diálogo si las notificaciones están desactivadas o falta «Alarmas y recordatorios»: explica
  qué no podrá hacer a las 9:00 y lleva a la pantalla del permiso. «Ahora no» lo calla hasta el sorteo
  siguiente.

  Android 15 limita los servicios `dataSync` a 6 horas al día (`onTimeout`); la ventana de 9:00 a
  14:30 cabe en ese límite.
- **Android: WorkManager** como respaldo. El trabajo periódico tiene un mínimo de 15 minutos, así que
  hay una cadena de trabajos puntuales que se reprograma 5 minutos después de cada ejecución, más un
  periódico de 15 minutos que comprueba por su cuenta. El periódico no rearranca la cadena: si se
  pierde (reinicio, cierre forzado), se vuelve a encolar la próxima vez que arranca la app. Antes del
  sorteo, con números guardados, la cadena duerme hasta las 9:00 del 22; sin números sigue cada 5
  minutos sin hacer peticiones. A partir de las 14:30 la cadena no se reprograma y el periódico sigue
  despertando pero no hace peticiones. El reposo (Doze) y el ahorro de batería pueden retener ambos.
- **iOS**: no permite servicios en segundo plano. A las 9:00 del 22, si hay números, una
  notificación local («¡Empieza el sorteo!») pide abrir la app, que con la pantalla abierta comprueba cada 5 minutos.
  Además, Background App Refresh (`BGAppRefreshTask`) pide la primera ejecución a las 9:00 del 22
  (o a 5 minutos, si ya empezó), pero iOS decide cuándo corre (uso de la app, batería, red): puede
  tardar horas o no correr si el usuario cerró la app a mano.

Un aviso fiable con la app de iOS cerrada necesitaría un servidor que consulte los resultados y
envíe push (APNs/FCM) con los números de cada usuario. Queda fuera de esta versión: obliga a tener
backend y a guardar los números de los usuarios fuera del móvil.

## Primer plano

`TicketsViewModel` comprueba al entrar y cada 5 minutos mientras la pantalla está visible, hasta las
14:30 del 22. El botón de refrescar pide una comprobación manual, que no tiene en cuenta la ventana
de las 14:30 pero sí las reglas de «Cuándo se consulta»: antes de las 9:00 del 22 o con la lista
oficial completa no hace ninguna petición. Un número nuevo se comprueba al guardarlo.
