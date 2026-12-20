# Escaneo de boletos

El botón de la cámara (cabecera y estado vacío) lee los números de una foto del décimo o de la
papeleta. La lectura se hace **en el móvil**, sin red: la foto no sale de él.

## Cómo funciona

1. **Foto**: con la cámara o desde la galería.
   - Android: la app de cámara del sistema (`TakePicture`, sin permiso de cámara) guarda la foto en la
     caché, compartida por el `FileProvider` `<paquete>.scanfiles`; o el selector de fotos del sistema.
   - iOS: `UIImagePickerController` (cámara o fototeca). Pide permiso de cámara
     (`NSCameraUsageDescription`).
2. **Texto**: ML Kit Text Recognition con el modelo latino incluido en la app (Android) y Vision
   `VNRecognizeTextRequest` sin corrección de idioma (iOS). `TextLines` (`core`) vuelve a juntar en
   una línea los trozos que están a la misma altura, para que «Nº 67890 …… 2 €» llegue junto.
3. **Interpretación**: `TicketTextParser` (`core`, con tests) decide el tipo y saca números e importes.
4. **Revisión**: hoja «Revisa el boleto» con cada número y lo que juegas, editables. No se guarda
   nada sin que el usuario lo confirme; un número que ya estaba suma lo jugado.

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
| Solo «Precio» y «Donativo» | Jugado = precio − donativo |
| «Donativo X €» | Se muestra y **no** cuenta como jugado |

Un número son 5 cifras que no tocan otras cifras (los códigos de barras y series largas no cuentan);
también «0 7 8 3 4» y una O leída entre cifras. Se descartan las líneas con teléfono, código postal,
CIF o NIF, y las cifras seguidas de «€». Si alguna línea dice «Nº» o «Número», solo cuentan los
números de esas líneas.

## Pendiente de comprobar

El lector está probado con textos escritos a mano y con imágenes de prueba generadas (no copias de
boletos reales). Cada asociación imprime sus papeletas a su manera: antes de dar el lector por bueno
hay que probarlo con fotos reales de papeletas y de un décimo, y añadir sus textos como casos de
`TicketTextParserTest`.
