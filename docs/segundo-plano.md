# Comprobación en segundo plano y notificaciones

## ¿Hacen falta notificaciones push?

No en Android; en iOS serían la única forma de garantizar el aviso con la app cerrada.

Las notificaciones son **locales**: las lanza la propia app cuando una comprobación encuentra un
premio nuevo. Para eso la app tiene que poder ejecutarse en segundo plano:

- **Android**: WorkManager. El trabajo periódico tiene un mínimo de 15 minutos, así que se encadena
  un trabajo puntual que se reprograma 5 minutos después de cada ejecución, más un periódico de
  15 minutos que rearranca la cadena si se pierde. Doze puede retrasar ambos con el móvil en reposo.
- **iOS**: Background App Refresh (`BGAppRefreshTask`). Se pide la primera ejecución a 5 minutos,
  pero iOS decide cuándo corre (uso de la app, batería, red): puede tardar horas o no correr si el
  usuario cerró la app a mano. Con la app abierta se comprueba cada 5 minutos.

Un aviso fiable con la app de iOS cerrada necesitaría un servidor que consulte los resultados y
envíe push (APNs/FCM) con los números de cada usuario. Queda fuera de esta versión: obliga a tener
backend y a guardar los números de los usuarios fuera del móvil.

## Primer plano

`TicketsViewModel` comprueba al entrar y cada 5 minutos mientras la pantalla está visible; el botón
de refrescar fuerza una comprobación. Un número nuevo se comprueba al guardarlo.
