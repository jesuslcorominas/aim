# Comprobación en segundo plano y notificaciones

## ¿Hacen falta notificaciones push?

No en Android; en iOS serían la única forma de garantizar el aviso con la app cerrada.

## Cuándo se consulta

El sorteo empieza el 22 de diciembre a las 9:00 (hora de Madrid, 08:00 UTC). Antes no hay ningún
resultado, así que `CheckTicketsUseCase` no hace ninguna petición: devuelve `BeforeDraw` y la
cabecera muestra la cuenta atrás. Tampoco se consulta cuando ya está la lista oficial y todos los
números tienen su premio (`Final`); un número nuevo sí se consulta.

Las comprobaciones **automáticas** (servicio, WorkManager y el sondeo de la pantalla abierta) solo
corren de 9:00 a 14:30 del 22 (13:30 UTC; la hora de fin está en `DrawCalendar`). El sorteo suele
terminar hacia las 14:00 y la lista oficial puede tardar horas, así que a partir de las 14:30 la
comprobación automática devuelve `OutsideWindow` sin hacer ninguna petición. Desde entonces solo se
consulta lo que pide el usuario: «Comprobar ahora», guardar un número o confirmar un escaneo.

## Notificaciones locales

Las notificaciones son **locales**: las lanza la propia app cuando una comprobación encuentra un
premio nuevo. Para eso la app tiene que poder ejecutarse en segundo plano:

- **Android: servicio en primer plano durante el sorteo** (`DrawWatchService`, tipo `dataSync`).
  Comprueba cada 5 minutos con la app cerrada y muestra un aviso fijo («Siguiendo el sorteo · ganado
  X €») con el botón «Detener». Se para solo a las 14:30 o antes, con la lista oficial. Arranca:
  - al abrir la app con el sorteo en marcha, antes de las 14:30;
  - a las 9:00 del 22 con una alarma exacta, si el usuario permite «Alarmas y recordatorios»
    (en Android 14 o superior viene denegado por defecto);
  - si no hay alarma exacta, WorkManager intenta arrancarlo a las 9:00; Android no deja arrancar un
    servicio desde segundo plano, así que en su lugar sale el aviso «¡Empieza el sorteo!» y, al
    tocarlo, se abre la app y arranca el servicio.

  Android 15 limita los servicios `dataSync` a 6 horas al día (`onTimeout`); la ventana de 9:00 a
  14:30 cabe en ese límite.
- **Android: WorkManager** como respaldo. El trabajo periódico tiene un mínimo de 15 minutos, así que
  se encadena un trabajo puntual que se reprograma 5 minutos después de cada ejecución, más un
  periódico de 15 minutos que rearranca la cadena si se pierde. Antes del sorteo la cadena duerme
  hasta las 9:00 del 22. A partir de las 14:30 la cadena no se reprograma y el periódico sigue
  despertando pero no hace peticiones. Doze puede retrasar ambos con el móvil en reposo.
- **iOS**: no permite servicios en segundo plano. A las 9:00 del 22 una notificación local
  («¡Empieza el sorteo!») pide abrir la app, que con la pantalla abierta comprueba cada 5 minutos.
  Además, Background App Refresh (`BGAppRefreshTask`) pide la primera ejecución a las 9:00 del 22
  (o a 5 minutos, si ya empezó), pero iOS decide cuándo corre (uso de la app, batería, red): puede
  tardar horas o no correr si el usuario cerró la app a mano.

Un aviso fiable con la app de iOS cerrada necesitaría un servidor que consulte los resultados y
envíe push (APNs/FCM) con los números de cada usuario. Queda fuera de esta versión: obliga a tener
backend y a guardar los números de los usuarios fuera del móvil.

## Primer plano

`TicketsViewModel` comprueba al entrar y cada 5 minutos mientras la pantalla está visible, hasta las
14:30 del 22; el botón de refrescar fuerza una comprobación a cualquier hora. Un número nuevo se
comprueba al guardarlo.
