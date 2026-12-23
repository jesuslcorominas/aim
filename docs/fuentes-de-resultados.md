# Fuentes de resultados

Verificadas el 19/12/2026 y, con el sorteo en marcha, el 22/12/2026. Se consultan en orden y gana la
primera que tenga datos del sorteo del año en curso. Si las que responden no tienen datos, el sorteo no
ha empezado; si no responde ninguna, la comprobación falla y se reintenta en la siguiente ronda.

| Orden | Fuente | Qué devuelve | Unidad del premio |
|---|---|---|---|
| 1 | SELAE (oficial), `loteriasyapuestas.es` | Lista completa de números premiados | céntimos por décimo de `importePorDefecto` |
| 2 | Réplica comunitaria de RTVE, `api-loteria.pabloclementeperez.com` | Lista completa | euros por billete (10 décimos) |
| 3 | El País, `api.elpais.com/ws/LoteriaNavidadPremiados` | Un número por petición | euros por décimo |

## SELAE

1. `GET /f/loterias/estaticos/json/estadoCelebracionLNAC.json` → `sorteoEnCelebracionLNAC.drawIdNavidad`
   (id del sorteo, 1332409102 en 2026), `anyo` y `estadoCelebracionLNAC` (true durante un sorteo).
2. `GET /servicios/premioDecimoWeb?idsorteo={id}` → `compruebe[]` con `decimo` (6 cifras) y `prize`
   acumulado; antes de haber datos responde la cadena `"E019"`. Con `urlListadoOficial` la lista es
   oficial.

Está detrás de Akamai: a clientes que no son un navegador puede responder 403. No se intenta sortear
esa protección: un 403 o una respuesta HTML cuentan como fallo y se pasa a la siguiente fuente.

El 22/12/2026 respondió 403 a la app de Android en todas las rondas registradas (de 10:22 a 10:53) y
también a `curl`, en las dos rutas. Por eso la forma de `premioDecimoWeb` en un sorteo de Navidad sigue
sin verificar: la descrita aquí es la de un sorteo ordinario.

## Réplica de RTVE

- `LoteriaNavidadCurrentStatus.json`: `year` y `status` (0 no empezado, 1 en curso, 2 provisional,
  3 semioficial, 4 oficial).
- `LoteriaNavidad.json`: número (sin ceros a la izquierda) → premio acumulado en euros por billete.
  Conserva la lista del año anterior hasta el nuevo sorteo, por eso se comprueba `year`. Los valores
  son cadenas y, además de los números, trae las claves `status` y `year`.

No oficial y con unos minutos de retraso, pero abierta.

### Resumen de los premios mayores

`LoteriaNavidadResumen.json` da los números de los premios mayores, aparte de la lista:

- `year`, `status`, `timestamp` y `error` (0 cuando hay datos).
- `numero1` a `numero13`, en este orden: el Gordo, el segundo, el tercero, los dos cuartos y los
  ocho quintos. Son enteros sin ceros a la izquierda (`9445` es el 09445) y valen `-1` mientras el
  premio no ha salido.
- Otros campos (`fraseSorteoPDF`, `correctedAt`, `prizeTotal`, `sourceUrl`…) que la app no usa.

El orden se comprobó con la respuesta del sorteo terminado del 22/12/2026, cruzando cada número con la
lista completa: `4000000`, `1250000`, `500000`, dos `200000` y ocho `60000` euros por billete, es decir
400.000, 125.000, 50.000, 20.000 y 6.000 € por décimo (dos números llevaban además 200 € de otro
premio). Los importes son fijos y los pone la app; el resumen solo da los números.

La app solo acepta un resumen cuyo `year` es el del sorteo y con `error` 0; si falta alguno de los 13
campos o no es un número entre `-1` y `99999`, descarta la respuesta entera. Un número que ya conoce no
vuelve a «Pendiente» aunque una respuesta posterior traiga `-1`. El resumen no se guarda en el
histórico y se descarta al empezar el ciclo del sorteo siguiente.

Se pide a la réplica gane la fuente que gane la ronda (también si los resultados vienen de SELAE o
de El País). Si falla, la comprobación de los números y sus avisos siguen igual y se conserva el último
resumen guardado.

El 22/12/2026 dio los resultados en todas las rondas registradas de la app. Lo comprobado ese día:

- Los premios son euros por billete y se acumulan: el primer premio figura con `4000000` (400.000 € por
  décimo) y uno de los cuartos con `200200`, que son los 200.000 € del cuarto más 200 € de otro premio.
- `status` seguía en 1 a las 11:22 y valía 4 (oficial) en la última respuesta guardada, que incluye una
  corrección hecha a las 16:02, ya fuera de la ventana automática de la app. No se sabe a qué hora pasó
  a 4 ni si antes pasó por 2 o 3.

## El País

`?s=1` → `info={"status":S,"error":0}`; `?n=NUMERO` → `busqueda={"numero":N,"premio":E,...}`. Suele
activarse solo los días del sorteo; mientras está inactiva responde `busqueda={"error":1}`, también a
`?s=1` (con `busqueda=`, no `info=`). La app lo trata como «sin datos».

El 22/12/2026 a las 10:28, con el sorteo en marcha, seguía inactiva. No se volvió a mirar ese día.

## Frecuencia

Cada ronda pide la lista completa a la primera fuente que tenga datos: 2 peticiones en SELAE (estado
y lista) y 2 en la réplica de RTVE (estado y lista). Solo si las dos anteriores fallan o no tienen
datos se llega a El País, que hace 1 petición de estado y 1 más por cada número del usuario.

Además, cada ronda que obtiene resultados de un sorteo empezado hace 1 petición más, la del resumen de
los premios mayores a la réplica. Con la lista oficial, cuando ya no se piden resultados, se sigue
pidiendo solo el resumen mientras le falte algún premio.

Las rondas automáticas son cada 5 minutos, pero en Android no hay un único reloj: el servicio del
sorteo, la cadena de WorkManager, el trabajo periódico de 15 minutos y la pantalla abierta lanzan
cada uno sus rondas, que no se solapan (un `Mutex`) pero pueden sumar varias en 5 minutos (ver
[segundo-plano.md](segundo-plano.md)). Ninguna fuente publica un límite; El País pide registrarse a
las apps de mucho tráfico, por eso es la última.

## Log en el dispositivo (Android)

Cada consulta deja en logcat, con la etiqueta fija `AimSources`, una línea por fuente consultada y
otra al cerrar la ronda. En iOS no se registra nada.

```
adb logcat -s AimSources
```

```
I AimSources: fuente="SELAE" resultado=error motivo=http-403 ms=412
I AimSources: fuente="RTVE mirror" resultado=datos estado=IN_PROGRESS ms=230
I AimSources: ronda final="RTVE mirror" estado=IN_PROGRESS
```

- `resultado`: `datos` (la fuente tiene el sorteo del año en curso; lleva `estado`), `sin-datos`
  (responde pero aún no hay datos de este año, p. ej. el `E019` de SELAE) o `error`.
- `motivo` de un error: `http-<código>` (p. ej. `http-403`, el bloqueo anti-bots), `no-json` (una
  página HTML u otra respuesta que no es JSON), `respuesta-inesperada` (JSON con otra forma),
  `timeout`, `red` (sin conexión, DNS…) u `otro`.
- `ronda final=`: la fuente que dio los datos, o `ninguna` con `estado=NOT_STARTED` (las que
  respondieron no tenían datos) o `error=todas-fallaron`.
- `resumen fuente="RTVE mirror" resultado=… ms=…`: la petición del resumen de los premios mayores, con
  los mismos `resultado` y `motivo` (sin `estado`).

El log no incluye los números ni los importes del usuario, ni URLs ni el contenido de las respuestas.

## Pendiente de verificar

Lo que no se pudo comprobar en el sorteo del 22/12/2026:

- La forma de `estadoCelebracionLNAC.json` y de `premioDecimoWeb` durante un sorteo de Navidad, incluido
  cuándo aparece `urlListadoOficial`. Solo se puede ver si SELAE deja de responder 403.
- Si SELAE responde o bloquea a la app de iOS (Darwin): solo hay registros de Android.
- Si El País llega a activar su API durante el sorteo y con qué forma responde.
- Que el premio que muestra la app coincide con la lista oficial: no se cotejó ninguno.
- Que las consultas automáticas se paran con la lista oficial o a las 14:30: no se observó.
