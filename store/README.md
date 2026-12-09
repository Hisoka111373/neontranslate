# Recursos de la ficha de Google Play

Generados con `python3 scripts/make-store-assets.py` a partir del estilo neón de
la app. Se pueden regenerar o sustituir sin tocar el código Android.

| Archivo | Uso en Play Console | Especificación |
|---|---|---|
| `icon-512.png` | Icono de la app | 512×512, PNG sin transparencia |
| `feature-graphic-1024x500.png` | Gráfico destacado | 1024×500, PNG sin transparencia |

## Todavía faltan (capturas reales del dispositivo)

Play exige entre 2 y 8 capturas de teléfono. No se pueden generar sin ejecutar la
app en un dispositivo o emulador. Recomendado:

- 1080×1920 o 1080×2400 (vertical), mínimo 320 px de lado.
- Mostrar: pantalla de traducción, traducción offline con modelo local, voz
  Kokoro, OCR con una imagen e historial.
- Sin marcos de teléfono falsos ni texto engañoso.

## Regenerar

```bash
python3 scripts/make-store-assets.py
```

Requiere Pillow (`pip install Pillow`). En Debian/Kali:

```bash
python3 -m pip install --user --break-system-packages Pillow
```
