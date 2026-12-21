# Fuentes de resultados

Verificadas el 19/12/2026. Se consultan en orden y gana la primera que tenga datos del sorteo del año
en curso. Si las que responden no tienen datos, el sorteo no ha empezado; si no responde ninguna, la
comprobación falla y se reintenta en la siguiente ronda.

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

## Réplica de RTVE

- `LoteriaNavidadCurrentStatus.json`: `year` y `status` (0 no empezado, 1 en curso, 2 provisional,
  3 semioficial, 4 oficial).
- `LoteriaNavidad.json`: número (sin ceros a la izquierda) → premio acumulado en euros por billete.
  Conserva la lista del año anterior hasta el nuevo sorteo, por eso se comprueba `year`.

No oficial y con unos minutos de retraso, pero abierta.

## El País

`?s=1` → `info={"status":S,"error":0}`; `?n=NUMERO` → `busqueda={"numero":N,"premio":E,...}`. Suele
activarse solo los días del sorteo; fuera de ellos responde `{"error":1}`.

## Frecuencia

Una petición de lista completa cada 5 minutos por dispositivo (2 peticiones en SELAE). Ninguna fuente
publica un límite; El País pide registrarse a las apps de mucho tráfico, por eso es la última.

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

El log no incluye los números ni los importes del usuario, ni URLs ni el contenido de las respuestas.

## Pendiente de verificar el día del sorteo (22/12)

- Si SELAE responde a la app (OkHttp/Darwin) o la bloquea.
- La forma de `premioDecimoWeb` en un sorteo de Navidad (verificada en un sorteo ordinario).
- Si El País reactiva su API.
