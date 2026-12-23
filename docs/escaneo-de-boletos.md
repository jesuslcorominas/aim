# Escaneo de boletos

El botón «AÑADIR» abre la hoja «Añadir número», que ofrece hacer una foto del décimo o de la
papeleta, elegirla de la galería o escribir el número a mano; con foto, la app lee los números. La
opción de foto solo sale si el móvil tiene cámara. Con la casilla «Usar siempre esta forma», la
elección queda guardada en el móvil y el botón va directo a ella («AÑADIR CON FOTO», «AÑADIR DE
GALERÍA» o «AÑADIR A MANO»); una pulsación larga en el botón la olvida. La lectura se hace **en el móvil**, sin red: la foto no sale de él.

En Android, al leer la foto se guarda una copia reducida que se asocia a los números que confirmes
(todos comparten la misma); si descartas la revisión, se borra. Ver [arquitectura](arquitectura.md).

## Cómo funciona

1. **Foto**: con la cámara o desde la galería.
   - Android: la app de cámara del sistema (`TakePicture`, sin permiso de cámara) guarda la foto en la
     caché, compartida por el `FileProvider` `<paquete>.scanfiles`; o el selector de fotos del sistema.
   - iOS: `UIImagePickerController` (cámara o fototeca). Pide permiso de cámara
     (`NSCameraUsageDescription`).
2. **Texto**: ML Kit Text Recognition con el modelo latino incluido en la app (Android) y Vision
   `VNRecognizeTextRequest` sin corrección de idioma (iOS). `TextLines` (`core`) vuelve a juntar en
   una línea los trozos que están a la misma altura, para que «Nº 67890 …… 2 €» llegue junto. La
   tolerancia es media altura del trozo más bajo: el número gigante de una papeleta no arrastra a su
   línea la letra pequeña de encima y de debajo.
3. **Interpretación**: `TicketTextParser` (`core`, con tests) decide el tipo y saca números e importes.
4. **Revisión**: hoja «Revisa el boleto» con cada número y lo que juegas, editables. No se guarda
   nada sin que el usuario lo confirme; un número que ya estaba suma lo jugado, y la fila lo avisa
   (`DuplicateHint`) sin bloquear.

## Reglas del lector

| Caso | Qué hace |
|---|---|
| Décimo (`DÉCIMO`, `SERIE`, `FRACCIÓN`) | Un número, 20 € |
| Billete (`BILLETE`, sin «décimo») | Un número, 200 € |
| Papeleta o participación (`PARTICIPA…`, `DONATIVO`, `JUEGA`, `PAPELETA`) | Uno o varios números |
| «Juega X € en cada número» / «por número» | X € en cada número |
| «Juega X €» con un solo número | X € |
| «Juega X €» con varios números y sin reparto | Importe en blanco y aviso «Juegas X € en total: indica cuánto va a cada número» |
| Número e importe en la misma línea | Ese importe para ese número |
| Importe en letra («DOS EUROS CON CINCUENTA CÉNTIMOS»), también en la línea siguiente a «juega» | 2,50 € |
| Sin «juega», con «Precio» (o «Importe», «Valor», «Total») y «Donativo», y el precio mayor que el donativo | Jugado = precio − donativo |
| «Donativo X €» | Se muestra y **no** cuenta como jugado |

Un número son 5 cifras que no tocan otras cifras (los códigos de barras y series largas no cuentan);
también «0 7 8 3 4» y una O leída entre cifras. Se descartan las líneas con teléfono, código postal,
CIF o NIF, y las cifras seguidas de «€». Si alguna línea dice «Nº» o «Número», solo cuentan los
números de esas líneas.

- **Número en letra** («CUATRO CUATRO CUATRO SIETE SEIS»): si aparece, manda sobre las cifras. Las
  cifras grandes de las papeletas salen a menudo con huecos al azar («444 76»).
- **Cifras con huecos raros**: una línea que solo tiene cifras y espacios, 5 cifras en total, es un
  número.
- **Número de serie de la papeleta** («Nº Participación», «Papeleta Nº», «Nº de talonario»,
  «Nº de boleto», «Referencia Nº»): el número de esa línea o de la siguiente no es del sorteo.
- **Tipo desconocido**: si el texto no dice si es décimo, billete o papeleta, se aplican las reglas
  de la papeleta.

## Pendiente de comprobar

El lector está probado con textos escritos a mano, con imágenes de prueba generadas y con la foto de
una papeleta real de club (su texto está en `TicketTextParserTest` y sus posiciones en
`TextLinesTest`, con el nombre del club cambiado). Cada asociación imprime sus papeletas a su manera:
falta probarlo con más papeletas reales y con un décimo, y añadir sus textos como casos de test.
