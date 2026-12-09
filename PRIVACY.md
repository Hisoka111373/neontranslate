# Privacidad de NeonTranslate

NeonTranslate no requiere cuenta, no incluye anuncios ni analítica y no recopila
telemetría.

## Datos que se guardan en el dispositivo

- **Ajustes**: tema, idioma de la app, velocidad/pitch de la voz.
- **Historial**: hasta 100 traducciones (texto original y traducido, idioma y
  motor). Puedes borrarlo desde la app.
- **Modelos**: archivos `.litertlm` descargados en el almacenamiento privado de
  la app. No se suben a ningún sitio.

`allowBackup` está desactivado, así que estos datos no se incluyen en las copias
de seguridad de Android.

## Cuándo sale texto del dispositivo

Solo en el modo **online**:

- Si configuras un servidor **LibreTranslate** propio, el texto va únicamente a
  ese servidor.
- Si no, se usa **MyMemory** (`api.mymemory.translated.net`), que es un servicio
  de terceros con cuota gratuita. La app muestra en el resultado que el texto se
  ha enviado a un tercero.

Los modos **offline**, **IA local**, **ML Kit**, **diccionario** y **OCR** se
ejecutan en el dispositivo. ML Kit puede descargar sus modelos de idioma desde
los servicios de Google la primera vez, pero el texto no se envía a Google.

## Permisos

- `INTERNET`: descargar modelos y traducciones online.
- `RECORD_AUDIO`: dictado por voz (solo cuando lo activas).
- Lectura de imágenes mediante el selector del sistema (sin acceso amplio al
  almacenamiento).

## Menores y contenido

La app no está dirigida a menores de 13 años. No se recopilan datos personales.

## Contacto

Abre un issue en el repositorio o usa un Security Advisory para temas sensibles.
